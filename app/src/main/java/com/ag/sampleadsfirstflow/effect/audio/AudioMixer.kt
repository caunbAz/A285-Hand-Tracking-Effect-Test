package com.ag.sampleadsfirstflow.effect.audio

import kotlin.math.roundToInt

/** Mono 16-bit PCM arithmetic. */
object AudioMixer {
    /** Averages interleaved channels, then resamples linearly to [targetRate]. */
    fun toMono(samples: ShortArray, channels: Int, sourceRate: Int, targetRate: Int): ShortArray {
        require(channels > 0 && sourceRate > 0 && targetRate > 0)
        val frames = samples.size / channels
        val mono = if (channels == 1) samples else ShortArray(frames) { frame ->
            var sum = 0
            for (c in 0 until channels) sum += samples[frame * channels + c]
            (sum / channels).toShort()
        }
        if (sourceRate == targetRate || frames == 0) return mono
        val size = (frames.toLong() * targetRate / sourceRate).toInt()
        return ShortArray(size) { i ->
            val position = i.toDouble() * sourceRate / targetRate
            val left = position.toInt().coerceAtMost(frames - 1)
            val right = (left + 1).coerceAtMost(frames - 1)
            val t = position - left
            (mono[left] * (1 - t) + mono[right] * t).roundToInt().toShort()
        }
    }

    /**
     * Lays [music] under [voice] for [length] samples. Music repeats when it is too short and fades out
     * at the end; the sum is clamped instead of wrapping around.
     */
    fun mix(
        voice: ShortArray,
        music: ShortArray,
        length: Int,
        voiceGain: Float = 1f,
        musicGain: Float = 0.6f,
        fadeOut: Int = 0,
    ): ShortArray = ShortArray(length) { i ->
        val v = if (i < voice.size) voice[i] * voiceGain else 0f
        val fade = if (fadeOut > 0) ((length - i).toFloat() / fadeOut).coerceAtMost(1f) else 1f
        val m = if (music.isNotEmpty()) music[i % music.size] * musicGain * fade else 0f
        (v + m).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
}
