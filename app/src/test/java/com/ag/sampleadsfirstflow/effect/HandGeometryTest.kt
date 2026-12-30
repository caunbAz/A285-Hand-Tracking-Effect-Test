package com.ag.sampleadsfirstflow.effect

import com.ag.sampleadsfirstflow.effect.tracking.DoublePinchDetector
import com.ag.sampleadsfirstflow.effect.tracking.Finger
import com.ag.sampleadsfirstflow.effect.tracking.HandFrame
import com.ag.sampleadsfirstflow.effect.tracking.HandGeometry
import com.ag.sampleadsfirstflow.effect.tracking.LandmarkMapper
import com.ag.sampleadsfirstflow.effect.tracking.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HandGeometryTest {
    private fun pinching(x: Float) = hand(x, tips = mapOf(Finger.INDEX to Vec2(x - 0.1f, 0.5f), Finger.THUMB to Vec2(x - 0.1f, 0.51f)))

    @Test
    fun `open hand and fist are told apart`() {
        assertEquals(Finger.entries.toSet(), HandGeometry.extendedFingers(hand()))
        assertTrue(HandGeometry.extendedFingers(hand(extended = emptySet())).isEmpty())
        assertEquals(setOf(Finger.INDEX), HandGeometry.extendedFingers(hand(extended = setOf(Finger.INDEX))))
    }

    @Test
    fun `two hands make a four corner frame that does not cross itself`() {
        val frame = HandFrame.polygon(listOf(hand(0.2f), hand(0.5f, 0.8f)))
        assertEquals(4, frame?.size)
        assertTrue(HandFrame.area(frame!!) > 0.01f)
        assertEquals(frame, HandFrame.polygon(listOf(hand(0.5f, 0.8f), hand(0.2f))))
    }

    @Test
    fun `one hand makes a pentagon or a triangle`() {
        assertEquals(5, HandFrame.polygon(listOf(hand()))?.size)
        assertEquals(3, HandFrame.polygon(listOf(hand(extended = setOf(Finger.THUMB, Finger.INDEX, Finger.MIDDLE))))?.size)
        assertNull(HandFrame.polygon(listOf(hand(extended = setOf(Finger.INDEX)))))
        assertNull(HandFrame.polygon(emptyList()))
    }

    @Test
    fun `double pinch fires once until both hands open`() {
        val detector = DoublePinchDetector()
        val closed = listOf(pinching(0.2f), pinching(0.5f))
        val open = listOf(hand(0.2f), hand(0.5f))
        assertFalse(detector.update(open, 0))
        assertTrue(detector.update(closed, 100))
        assertFalse(detector.update(closed, 2_000))
        assertFalse(detector.update(open, 2_100))
        assertTrue(detector.update(closed, 2_200))
    }

    @Test
    fun `one pinching hand is not enough`() {
        val detector = DoublePinchDetector()
        assertFalse(detector.update(listOf(pinching(0.2f), hand(0.5f)), 0))
        assertFalse(detector.update(listOf(pinching(0.2f)), 10))
    }

    @Test
    fun `mapper mirrors the front camera and follows the centre crop`() {
        val same = LandmarkMapper(0.5625f, 0.5625f, mirrored = false)
        assertEquals(0.5625f * 0.25f, same.map(0.25f, 0.4f).x, 1e-5f)
        assertEquals(0.4f, same.map(0.25f, 0.4f).y, 1e-5f)
        assertEquals(0.5625f * 0.75f, LandmarkMapper(0.5625f, 0.5625f, mirrored = true).map(0.25f, 0.4f).x, 1e-5f)
        // A taller screen hides the sides of the picture: the visible edge maps to the screen edge.
        val tall = LandmarkMapper(0.5625f, 0.45f, mirrored = false)
        assertEquals(0f, tall.map(0.1f, 0.5f).x, 1e-5f)
        assertEquals(0.225f, tall.map(0.5f, 0.5f).x, 1e-5f)
        assertNotNull(tall)
    }
}
