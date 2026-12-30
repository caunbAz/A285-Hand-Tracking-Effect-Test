package com.ag.sampleadsfirstflow.effect

import com.ag.sampleadsfirstflow.effect.tracking.Finger
import com.ag.sampleadsfirstflow.effect.tracking.FingerCharacterLayout
import com.ag.sampleadsfirstflow.effect.tracking.FingerCharacterLayout.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FingerCharacterLayoutTest {
    private val layout = FingerCharacterLayout()

    @Test
    fun `open hand puts one character near each fingertip`() {
        val pose = hand()
        val sprites = layout.update(pose, 5_000)
        assertEquals(5, sprites.size)
        Finger.entries.forEachIndexed { i, finger ->
            assertTrue(sprites[i].center.distanceTo(pose.tip(finger)) < pose.size * 0.5f)
        }
    }

    @Test
    fun `fist and single finger switch the arrangement after a short hold`() {
        layout.update(hand(), 0)
        layout.update(hand(extended = emptySet()), 100)
        assertEquals(Mode.FINGERS, layout.currentMode)
        layout.update(hand(extended = emptySet()), 300)
        assertEquals(Mode.ORBIT, layout.currentMode)
        layout.update(hand(extended = setOf(Finger.INDEX)), 400)
        layout.update(hand(extended = setOf(Finger.INDEX)), 600)
        assertEquals(Mode.GATHER, layout.currentMode)
    }

    @Test
    fun `switching does not make characters jump`() {
        val fist = hand(extended = emptySet())
        layout.update(fist, 0)
        val before = layout.update(fist, 140)
        val after = layout.update(fist, 160)
        before.zip(after) { a, b -> assertTrue(a.center.distanceTo(b.center) < 0.02f) }
    }
}
