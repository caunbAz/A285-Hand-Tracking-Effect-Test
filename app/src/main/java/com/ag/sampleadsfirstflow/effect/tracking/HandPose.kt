package com.ag.sampleadsfirstflow.effect.tracking

import kotlin.math.hypot

/**
 * A point in scene space: x runs 0..aspect (width / height), y runs 0..1 downwards. Both axes use the
 * same unit, so plain distances are correct on any screen shape.
 */
data class Vec2(val x: Float, val y: Float) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(k: Float) = Vec2(x * k, y * k)
    fun length() = hypot(x, y)
    fun distanceTo(o: Vec2) = hypot(x - o.x, y - o.y)
    fun lerp(o: Vec2, t: Float) = Vec2(x + (o.x - x) * t, y + (o.y - y) * t)

    companion object {
        val ZERO = Vec2(0f, 0f)
    }
}

/** MediaPipe's 21 hand landmarks in scene space. */
class HandPose(val points: List<Vec2>) {
    init {
        require(points.size == LANDMARK_COUNT) { "Expected $LANDMARK_COUNT landmarks, got ${points.size}" }
    }

    val wrist get() = points[WRIST]
    val palmCenter: Vec2
        get() = (points[WRIST] + points[INDEX_MCP] + points[MIDDLE_MCP] + points[PINKY_MCP]) * 0.25f

    /** Wrist to middle knuckle: a hand size that does not change when fingers fold. */
    val size: Float get() = points[WRIST].distanceTo(points[MIDDLE_MCP]).coerceAtLeast(1e-4f)

    fun tip(finger: Finger): Vec2 = points[finger.tip]

    companion object {
        const val LANDMARK_COUNT = 21
        const val WRIST = 0
        const val INDEX_MCP = 5
        const val MIDDLE_MCP = 9
        const val PINKY_MCP = 17
    }
}

enum class Finger(val tip: Int, val middleJoint: Int) {
    THUMB(4, 3),
    INDEX(8, 6),
    MIDDLE(12, 10),
    RING(16, 14),
    PINKY(20, 18),
}

object HandGeometry {
    private const val FINGER_RATIO_SQ = 1.15f
    private const val THUMB_RATIO = 1.05f
    const val PINCH_RATIO = 0.32f
    const val PINCH_RELEASE_FACTOR = 1.5f

    fun isExtended(hand: HandPose, finger: Finger): Boolean {
        if (finger == Finger.THUMB) {
            val base = hand.points[HandPose.PINKY_MCP]
            return hand.tip(finger).distanceTo(base) >
                THUMB_RATIO * hand.points[finger.middleJoint].distanceTo(base)
        }
        val tip = hand.tip(finger).distanceTo(hand.wrist)
        val joint = hand.points[finger.middleJoint].distanceTo(hand.wrist)
        return tip * tip > FINGER_RATIO_SQ * joint * joint
    }

    fun extendedFingers(hand: HandPose): Set<Finger> =
        Finger.entries.filterTo(mutableSetOf()) { isExtended(hand, it) }

    /** Thumb-to-index distance relative to the hand size. */
    fun pinchRatio(hand: HandPose): Float =
        hand.tip(Finger.THUMB).distanceTo(hand.tip(Finger.INDEX)) / hand.size
}

/**
 * Converts normalised landmarks of the upright analysis image into scene space, matching the
 * centre-crop used to draw the camera and the mirroring of the front camera.
 */
class LandmarkMapper(private val imageAspect: Float, val sceneAspect: Float, private val mirrored: Boolean) {
    // Part of the image that stays visible after the centre-crop.
    private val visibleX = (sceneAspect / imageAspect).coerceAtMost(1f)
    private val visibleY = (imageAspect / sceneAspect).coerceAtMost(1f)

    fun map(u: Float, v: Float): Vec2 {
        val x = if (mirrored) 1f - u else u
        return Vec2(
            ((x - 0.5f) / visibleX + 0.5f) * sceneAspect,
            (v - 0.5f) / visibleY + 0.5f,
        )
    }
}
