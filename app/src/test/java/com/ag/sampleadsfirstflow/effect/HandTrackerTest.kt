package com.ag.sampleadsfirstflow.effect

import com.ag.sampleadsfirstflow.effect.tracking.HandTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HandTrackerTest {
    @Test
    fun `moving hand is predicted ahead of the last detection`() {
        val tracker = HandTracker()
        tracker.update(listOf(hand(0.30f)), 0)
        tracker.update(listOf(hand(0.35f)), 50)
        tracker.update(listOf(hand(0.40f)), 100)
        val x = tracker.sample(150).single().pose.wrist.x
        assertTrue("x=$x", x > 0.42f && x < 0.46f)
    }

    @Test
    fun `resting hand stays where it was seen`() {
        val tracker = HandTracker()
        tracker.update(listOf(hand(0.3f)), 0)
        tracker.update(listOf(hand(0.3f)), 50)
        assertEquals(0.3f, tracker.sample(140).single().pose.wrist.x, 1e-5f)
    }

    @Test
    fun `hand the detector lost disappears`() {
        val tracker = HandTracker()
        tracker.update(listOf(hand()), 0)
        tracker.update(emptyList(), 100)
        assertEquals(1, tracker.sample(100).size)
        tracker.update(emptyList(), 200)
        assertTrue(tracker.sample(200).isEmpty())
    }

    @Test
    fun `slow detector keeps the hand but a dead one does not`() {
        val tracker = HandTracker()
        tracker.update(listOf(hand()), 0)
        assertEquals(1, tracker.sample(300).size)
        assertTrue(tracker.sample(700).isEmpty())
    }

    @Test
    fun `identity follows the position, not the order of the results`() {
        val tracker = HandTracker()
        tracker.update(listOf(hand(0.1f), hand(0.5f)), 0)
        val left = tracker.sample(0).first { it.pose.wrist.x < 0.3f }.id
        tracker.update(listOf(hand(0.51f), hand(0.11f)), 33)
        val hands = tracker.sample(33)
        assertEquals(left, hands.first { it.pose.wrist.x < 0.3f }.id)
        assertNotEquals(left, hands.first { it.pose.wrist.x > 0.3f }.id)
    }
}
