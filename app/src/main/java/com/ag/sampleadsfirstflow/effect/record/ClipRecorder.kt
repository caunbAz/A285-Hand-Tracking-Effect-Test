package com.ag.sampleadsfirstflow.effect.record

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.view.Surface
import java.io.File
import java.nio.ByteBuffer
import kotlin.concurrent.thread

/**
 * Records H.264 frames drawn into [inputSurface] together with a mono AAC track into an MP4 file.
 * The audio track is always there; it is silent when the microphone is off, which lets music be
 * mixed in later without a special case.
 */
class ClipRecorder private constructor(
    private val file: File,
    val width: Int,
    val height: Int,
    private val video: MediaCodec,
    val inputSurface: Surface,
    private val useMic: Boolean,
) {
    private val clock = RecordingClock()
    private val audio = createAudioEncoder()
    private val muxer = MuxerGate(MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4))
    @Volatile private var stopping = false
    @Volatile private var failure: Throwable? = null
    private var lastVideoNs = -1L
    private val threads = mutableListOf<Thread>()

    fun start() {
        clock.start(System.nanoTime())
        video.start()
        audio.start()
        threads += worker("clip-video") { drain(video, isVideo = true) }
        threads += worker("clip-audio-out") { drain(audio, isVideo = false) }
        threads += worker("clip-audio-in") { feedAudio() }
    }

    val isPaused: Boolean get() = clock.isPaused
    val elapsedMs: Long get() = clock.elapsedNs(System.nanoTime()) / 1_000_000
    val hasFailed: Boolean get() = failure != null

    fun pause() = clock.pause(System.nanoTime())
    fun resume() = clock.resume(System.nanoTime())

    /** Timestamp for the frame about to be drawn, or null when this frame must be skipped. */
    fun nextFrameTimeNs(): Long? {
        if (stopping || clock.isPaused || failure != null) return null
        val now = clock.elapsedNs(System.nanoTime())
        // Encoders reject frames that do not move forward.
        if (now <= lastVideoNs) return null
        lastVideoNs = now
        return now
    }

    /** Blocks until the file is complete. Returns null when nothing usable was recorded. */
    fun stop(): File? {
        clock.pause(System.nanoTime())
        stopping = true
        runCatching { video.signalEndOfInputStream() }.onFailure { failure = failure ?: it }
        threads.forEach { it.join(STOP_TIMEOUT_MS) }
        val finished = threads.none { it.isAlive }
        runCatching { video.stop() }
        runCatching { audio.stop() }
        video.release()
        audio.release()
        inputSurface.release()
        val written = muxer.finish()
        if (failure != null || !finished || !written) {
            file.delete()
            return null
        }
        return file
    }

    private fun worker(name: String, body: () -> Unit) = thread(name = name) {
        try {
            body()
        } catch (e: Exception) {
            failure = failure ?: e
        }
    }

    private fun drain(codec: MediaCodec, isVideo: Boolean) {
        val info = MediaCodec.BufferInfo()
        while (true) {
            if (failure != null) return
            val index = codec.dequeueOutputBuffer(info, 10_000)
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                muxer.addTrack(codec.outputFormat, isVideo)
            } else if (index >= 0) {
                val buffer = codec.getOutputBuffer(index)
                val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                if (buffer != null && info.size > 0 && !isConfig) muxer.write(isVideo, buffer, info)
                codec.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            }
        }
    }

    private fun feedAudio() {
        val mic = if (useMic) openMic() else null
        val chunk = ByteArray(CHUNK_SAMPLES * 2)
        var written = 0L
        try {
            while (true) {
                val end = stopping
                val paused = clock.isPaused
                val target = clock.elapsedNs(System.nanoTime()) * SAMPLE_RATE / 1_000_000_000L
                var hasVoice = false
                if (mic != null && !end) {
                    // Keep reading while paused, otherwise old sound would leak into the resumed part.
                    hasVoice = mic.read(chunk, 0, chunk.size) == chunk.size && !paused
                }
                if (hasVoice) {
                    // The mic starts late and may drop buffers: fill the gap so sound stays in sync.
                    while (target - written > MAX_LAG_SAMPLES) written = queue(ByteArray(chunk.size), written, false)
                    if (written - target < MAX_LAG_SAMPLES) written = queue(chunk, written, false)
                } else {
                    while (mic == null && target - written >= CHUNK_SAMPLES || end && written < target) {
                        written = queue(ByteArray(chunk.size), written, false)
                    }
                    if (!end && mic == null) Thread.sleep(10)
                }
                if (end) {
                    queue(ByteArray(0), written, true)
                    return
                }
            }
        } finally {
            runCatching { mic?.stop() }
            mic?.release()
        }
    }

    private fun queue(data: ByteArray, position: Long, last: Boolean): Long {
        while (failure == null) {
            val index = audio.dequeueInputBuffer(10_000)
            if (index < 0) continue
            audio.getInputBuffer(index)?.apply { clear(); put(data) }
            val flags = if (last) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
            audio.queueInputBuffer(index, 0, data.size, position * 1_000_000L / SAMPLE_RATE, flags)
            break
        }
        return position + data.size / 2
    }

    @SuppressLint("MissingPermission") // The caller checks RECORD_AUDIO; a refusal ends up as silence.
    private fun openMic(): AudioRecord? = runCatching {
        val minimum = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = AudioRecord(
            MediaRecorder.AudioSource.CAMCORDER, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(minimum * 2, CHUNK_SAMPLES * 8),
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return null
        }
        record.apply { startRecording() }
    }.getOrNull()

    /** MediaMuxer can only start once both formats are known; earlier samples wait here. */
    private class MuxerGate(private val muxer: MediaMuxer) {
        private class Pending(val isVideo: Boolean, val data: ByteBuffer, val info: MediaCodec.BufferInfo)

        private var videoTrack = -1
        private var audioTrack = -1
        private var started = false
        private var videoSamples = 0
        private val pending = mutableListOf<Pending>()

        @Synchronized
        fun addTrack(format: MediaFormat, isVideo: Boolean) {
            if (isVideo) videoTrack = muxer.addTrack(format) else audioTrack = muxer.addTrack(format)
            if (videoTrack >= 0 && audioTrack >= 0 && !started) {
                muxer.start()
                started = true
                pending.forEach { write(it.isVideo, it.data, it.info) }
                pending.clear()
            }
        }

        @Synchronized
        fun write(isVideo: Boolean, data: ByteBuffer, info: MediaCodec.BufferInfo) {
            if (!started) {
                val copy = ByteBuffer.allocate(info.size)
                data.position(info.offset).limit(info.offset + info.size)
                copy.put(data).flip()
                val copyInfo = MediaCodec.BufferInfo().apply { set(0, info.size, info.presentationTimeUs, info.flags) }
                pending += Pending(isVideo, copy, copyInfo)
                return
            }
            muxer.writeSampleData(if (isVideo) videoTrack else audioTrack, data, info)
            if (isVideo) videoSamples++
        }

        @Synchronized
        fun finish(): Boolean {
            val stopped = started && runCatching { muxer.stop() }.isSuccess
            runCatching { muxer.release() }
            return stopped && videoSamples > 0
        }
    }

    companion object {
        const val SAMPLE_RATE = 44_100
        private const val CHUNK_SAMPLES = 1024
        private const val MAX_LAG_SAMPLES = SAMPLE_RATE / 5
        private const val STOP_TIMEOUT_MS = 4_000L

        /** Tries [width] x [height] first, then smaller sizes for encoders that cannot keep up. */
        fun create(file: File, width: Int, height: Int, useMic: Boolean): ClipRecorder {
            var lastError: Exception? = null
            for (scale in listOf(1f, 0.75f, 0.5f)) {
                val w = align(width * scale)
                val h = align(height * scale)
                val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                try {
                    val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
                        setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                        setInteger(MediaFormat.KEY_BIT_RATE, (w * h * 5.5f).toInt())
                        setInteger(MediaFormat.KEY_FRAME_RATE, 30)
                        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                    }
                    codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    return ClipRecorder(file, w, h, codec, codec.createInputSurface(), useMic)
                } catch (e: Exception) {
                    codec.release()
                    lastError = e
                }
            }
            throw IllegalStateException("No usable video encoder", lastError)
        }

        private fun align(value: Float) = (value / 16).toInt() * 16

        internal fun createAudioEncoder(): MediaCodec {
            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }
            return MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                .apply { configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE) }
        }
    }
}
