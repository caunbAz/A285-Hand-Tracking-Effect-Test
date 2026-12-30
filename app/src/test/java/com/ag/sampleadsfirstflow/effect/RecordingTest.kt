package com.ag.sampleadsfirstflow.effect

import com.ag.sampleadsfirstflow.effect.audio.AudioMixer
import com.ag.sampleadsfirstflow.effect.record.RecordingClock
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordingTest {
    @Test
    fun `clock leaves paused time out`() {
        val clock = RecordingClock()
        clock.start(100)
        assertEquals(50L, clock.elapsedNs(150))
        clock.pause(200)
        clock.pause(250)
        assertEquals(100L, clock.elapsedNs(900))
        clock.resume(1_000)
        assertEquals(150L, clock.elapsedNs(1_050))
    }

    @Test
    fun `short music repeats and loud parts are clamped`() {
        val mixed = AudioMixer.mix(
            voice = shortArrayOf(30_000, -30_000, 0), music = shortArrayOf(10_000, -10_000), length = 5, musicGain = 1f,
        )
        assertArrayEquals(shortArrayOf(32_767, -32_768, 10_000, -10_000, 10_000), mixed)
    }

    @Test
    fun `music fades out at the end`() {
        val mixed = AudioMixer.mix(ShortArray(0), ShortArray(10) { 1_000 }, 10, musicGain = 1f, fadeOut = 5)
        assertEquals(1_000.toShort(), mixed[4])
        assertEquals(200.toShort(), mixed[9])
    }

    @Test
    fun `stereo is averaged and resampled`() {
        val mono = AudioMixer.toMono(shortArrayOf(100, 300, 200, 400), channels = 2, sourceRate = 22_050, targetRate = 44_100)
        assertArrayEquals(shortArrayOf(200, 250, 300, 300), mono)
    }
}
