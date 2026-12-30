package com.ag.sampleadsfirstflow.effect.tracking

import kotlin.math.atan2

/** Finds the polygon that the user draws with their fingers. */
object HandFrame {
    const val MAX_POINTS = 6

    /** Corners in order around the frame, or null when the hands make no frame. */
    fun polygon(hands: List<HandPose>): List<Vec2>? {
        if (hands.size >= 2) twoHandFrame(hands[0], hands[1])?.let { return it }
        return hands.firstNotNullOfOrNull(::oneHandFrame)
    }

    private fun twoHandFrame(a: HandPose, b: HandPose): List<Vec2>? {
        if (!makesCorner(a) || !makesCorner(b)) return null
        val corners = listOf(a.tip(Finger.INDEX), b.tip(Finger.INDEX), b.tip(Finger.THUMB), a.tip(Finger.THUMB))
        return aroundCenter(corners).takeIf { area(it) > MIN_AREA }
    }

    private fun oneHandFrame(hand: HandPose): List<Vec2>? {
        val fingers = HandGeometry.extendedFingers(hand)
        val corners = when {
            fingers.size == Finger.entries.size -> Finger.entries.map(hand::tip)
            fingers == TRIANGLE -> TRIANGLE.map(hand::tip)
            else -> return null
        }
        return aroundCenter(corners).takeIf { area(it) > MIN_AREA }
    }

    /** Thumb and index apart from each other; what the other fingers do is irrelevant. */
    private fun makesCorner(hand: HandPose): Boolean =
        HandGeometry.isExtended(hand, Finger.INDEX) && HandGeometry.pinchRatio(hand) > HandGeometry.PINCH_RATIO * 1.5f

    /** Sorting by angle keeps the outline from crossing itself when the hands are twisted. */
    private fun aroundCenter(points: List<Vec2>): List<Vec2> {
        val center = points.reduce(Vec2::plus) * (1f / points.size)
        return points.sortedBy { atan2(it.y - center.y, it.x - center.x) }
    }

    fun area(points: List<Vec2>): Float {
        var sum = 0f
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            sum += a.x * b.y - b.x * a.y
        }
        return kotlin.math.abs(sum) / 2f
    }

    private val TRIANGLE = linkedSetOf(Finger.THUMB, Finger.INDEX, Finger.MIDDLE)
    private const val MIN_AREA = 0.0015f
}

/** Fires once each time both hands pinch together; the pinch has to open again before the next one. */
class DoublePinchDetector {
    private var pinched = false
    private var lastFireMs = Long.MIN_VALUE / 2

    fun update(hands: List<HandPose>, timeMs: Long): Boolean {
        if (hands.size < 2) return false
        val ratios = hands.take(2).map(HandGeometry::pinchRatio)
        if (pinched) {
            if (ratios.all { it > HandGeometry.PINCH_RATIO * HandGeometry.PINCH_RELEASE_FACTOR }) pinched = false
            return false
        }
        if (ratios.any { it > HandGeometry.PINCH_RATIO }) return false
        pinched = true
        if (timeMs - lastFireMs < COOLDOWN_MS) return false
        lastFireMs = timeMs
        return true
    }

    private companion object {
        const val COOLDOWN_MS = 700L
    }
}
