package com.ag.sampleadsfirstflow.effect.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.annotation.VisibleForTesting
import com.ag.sampleadsfirstflow.effect.record.ClipRecorder
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Adds a song under the original sound of a clip. The video track is copied without re-encoding. */
class MusicMuxer(private val context: Context) {

    /**
     * Writes [target] from [source] plus the song at [musicAsset]. Runs for a few seconds; call it off
     * the main thread. [onProgress] gets 0..1.
     */
    fun addMusic(source: File, musicAsset: String, target: File, onProgress: (Float) -> Unit) {
        val rate = ClipRecorder.SAMPLE_RATE
        val durationUs = videoDurationUs(source)
        val length = (durationUs * rate / 1_000_000L).toInt()
        val voice = decode({ it.setDataSource(source.path) }, durationUs) { onProgress(it * 0.25f) } ?: ShortArray(0)
        val music = context.assets.openFd(musicAsset).use { fd ->
            decode({ it.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }, durationUs) {
                onProgress(0.25f + it * 0.25f)
            }
        } ?: throw IOException("Cannot decode $musicAsset")
        val mixed = AudioMixer.mix(voice, music, length, fadeOut = rate / 2)
        try {
            write(source, mixed, target) { onProgress(0.5f + it * 0.5f) }
        } catch (e: Exception) {
            target.delete()
            throw e
        }
    }

    /** The whole sound track of [file] as mono PCM, or null when it has none. */
    @VisibleForTesting
    internal fun readSound(file: File): ShortArray? = decode({ it.setDataSource(file.path) }, Long.MAX_VALUE) {}

    private fun videoDurationUs(file: File): Long = withExtractor({ it.setDataSource(file.path) }) { extractor ->
        val track = extractor.selectTrack("video/") ?: throw IOException("No video in ${file.name}")
        var last = 0L
        while (extractor.sampleTime >= 0) {
            last = maxOf(last, extractor.sampleTime)
            extractor.advance()
        }
        val declared = if (track.containsKey(MediaFormat.KEY_DURATION)) track.getLong(MediaFormat.KEY_DURATION) else 0L
        maxOf(last, declared)
    }

    /** Mono PCM at the recorder's sample rate, or null when there is no audio track. */
    private fun decode(
        open: (MediaExtractor) -> Unit,
        limitUs: Long,
        onProgress: (Float) -> Unit,
    ): ShortArray? = withExtractor(open) { extractor ->
        val format = extractor.selectTrack("audio/") ?: return@withExtractor null
        val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        try {
            codec.configure(format, null, null, 0)
            codec.start()
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val chunks = mutableListOf<ShortArray>()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            while (true) {
                if (!inputDone) {
                    val index = codec.dequeueInputBuffer(5_000)
                    if (index >= 0) {
                        val size = extractor.readSampleData(codec.getInputBuffer(index)!!, 0)
                        val time = extractor.sampleTime
                        if (size < 0 || time > limitUs) {
                            codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(index, 0, size, time, 0)
                            extractor.advance()
                            onProgress((time.toFloat() / limitUs.coerceAtLeast(1)).coerceIn(0f, 1f))
                        }
                    }
                }
                val index = codec.dequeueOutputBuffer(info, 5_000)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val output = codec.outputFormat
                    channels = output.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    rate = output.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    val encoding = if (output.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        output.getInteger(MediaFormat.KEY_PCM_ENCODING)
                    } else AudioFormat.ENCODING_PCM_16BIT
                    if (encoding != AudioFormat.ENCODING_PCM_16BIT) throw IOException("Unsupported PCM encoding $encoding")
                } else if (index >= 0) {
                    if (info.size > 0) {
                        val buffer = codec.getOutputBuffer(index)!!.order(ByteOrder.nativeOrder())
                        buffer.position(info.offset).limit(info.offset + info.size)
                        chunks += ShortArray(info.size / 2).also { buffer.asShortBuffer().get(it) }
                    }
                    codec.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            val all = ShortArray(chunks.sumOf { it.size })
            var offset = 0
            chunks.forEach { it.copyInto(all, offset); offset += it.size }
            AudioMixer.toMono(all, channels, rate, ClipRecorder.SAMPLE_RATE)
        } finally {
            runCatching { codec.stop() }
            codec.release()
        }
    }

    private fun write(source: File, pcm: ShortArray, target: File, onProgress: (Float) -> Unit) {
        val muxer = MediaMuxer(target.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val encoder = ClipRecorder.createAudioEncoder()
        try {
            encoder.start()
            withExtractor({ it.setDataSource(source.path) }) { extractor ->
                val videoFormat = extractor.selectTrack("video/") ?: throw IOException("No video track")
                val videoTrack = muxer.addTrack(videoFormat)
                encodeAudio(encoder, pcm, onReady = { format ->
                    val audioTrack = muxer.addTrack(format)
                    muxer.start()
                    copyVideo(extractor, videoFormat, muxer, videoTrack)
                    audioTrack
                }, muxer = muxer, onProgress = onProgress)
            }
            muxer.stop()
        } finally {
            runCatching { encoder.stop() }
            encoder.release()
            runCatching { muxer.release() }
        }
    }

    private fun copyVideo(extractor: MediaExtractor, format: MediaFormat, muxer: MediaMuxer, track: Int) {
        val capacity = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0
        val buffer = ByteBuffer.allocateDirect(maxOf(capacity, 2 * 1024 * 1024))
        val info = MediaCodec.BufferInfo()
        while (true) {
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) return
            val key = extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
            info.set(0, size, extractor.sampleTime, if (key) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
            muxer.writeSampleData(track, buffer, info)
            extractor.advance()
        }
    }

    private fun encodeAudio(
        codec: MediaCodec,
        pcm: ShortArray,
        onReady: (MediaFormat) -> Int,
        muxer: MediaMuxer,
        onProgress: (Float) -> Unit,
    ) {
        val info = MediaCodec.BufferInfo()
        var position = 0
        var inputDone = false
        var track = -1
        while (true) {
            if (!inputDone) {
                val index = codec.dequeueInputBuffer(5_000)
                if (index >= 0) {
                    val buffer = codec.getInputBuffer(index)!!.apply { clear() }.order(ByteOrder.nativeOrder())
                    val count = minOf(buffer.remaining() / 2, 2048, pcm.size - position)
                    buffer.asShortBuffer().put(pcm, position, count)
                    val timeUs = position * 1_000_000L / ClipRecorder.SAMPLE_RATE
                    position += count
                    inputDone = position >= pcm.size
                    codec.queueInputBuffer(index, 0, count * 2, timeUs, if (inputDone) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                    onProgress(position.toFloat() / pcm.size.coerceAtLeast(1))
                }
            }
            val index = codec.dequeueOutputBuffer(info, 5_000)
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track = onReady(codec.outputFormat)
            } else if (index >= 0) {
                val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                if (info.size > 0 && !isConfig) muxer.writeSampleData(track, codec.getOutputBuffer(index)!!, info)
                codec.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            }
        }
    }

    private inline fun <T> withExtractor(open: (MediaExtractor) -> Unit, block: (MediaExtractor) -> T): T {
        val extractor = MediaExtractor()
        try {
            open(extractor)
            return block(extractor)
        } finally {
            extractor.release()
        }
    }

    private fun MediaExtractor.selectTrack(mimePrefix: String): MediaFormat? {
        for (i in 0 until trackCount) {
            val format = getTrackFormat(i)
            if (format.getString(MediaFormat.KEY_MIME)?.startsWith(mimePrefix) == true) {
                selectTrack(i)
                return format
            }
        }
        return null
    }
}
