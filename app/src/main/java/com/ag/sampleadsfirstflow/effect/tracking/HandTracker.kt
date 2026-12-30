package com.ag.sampleadsfirstflow.effect.tracking

import kotlin.math.max

/**
 * Turns sparse, late detections into a pose for any render time.
 *
 * Each detected hand is matched to the closest known one. Poses are extrapolated with the measured
 * velocity, less so for slow hands because their velocity is mostly detector noise.
 */
class HandTracker(private val maxHands: Int = 2) {
    private class Track(val id: Int, var pose: HandPose, var timeMs: Long) {
        var velocity: List<Vec2> = List(HandPose.LANDMARK_COUNT) { Vec2.ZERO }
    }

    data class TrackedHand(val id: Int, val pose: HandPose)

    private val tracks = mutableListOf<Track>()
    private var nextId = 0

    @Synchronized
    fun reset() = tracks.clear()

    @Synchronized
    fun update(hands: List<HandPose>, timeMs: Long) {
        tracks.removeAll { timeMs - it.timeMs > LOST_AFTER_MS }
        val free = tracks.toMutableList()
        for (hand in hands.take(maxHands)) {
            val match = free.minByOrNull { it.pose.palmCenter.distanceTo(hand.palmCenter) }
                ?.takeIf { it.pose.palmCenter.distanceTo(hand.palmCenter) < max(MATCH_DISTANCE, hand.size * 1.5f) }
            if (match == null) {
                tracks += Track(nextId++, hand, timeMs)
            } else {
                free -= match
                advance(match, hand, timeMs)
            }
        }
        while (tracks.size > maxHands) tracks.remove(tracks.minBy { it.timeMs })
    }

    private fun advance(track: Track, hand: HandPose, timeMs: Long) {
        val dt = (timeMs - track.timeMs) / 1000f
        if (dt <= 0f) return
        track.velocity = hand.points.mapIndexed { i, point ->
            val raw = (point - track.pose.points[i]) * (1f / dt)
            track.velocity[i].lerp(raw, VELOCITY_SMOOTHING)
        }
        track.pose = hand
        track.timeMs = timeMs
    }

    /**
     * Hands at [timeMs]. [update] drops a hand that the detector no longer sees; [STALE_AFTER_MS] only
     * covers a detector that stopped answering, so a slow phone does not make the hands flicker.
     */
    @Synchronized
    fun sample(timeMs: Long): List<TrackedHand> = tracks
        .filter { timeMs - it.timeMs <= STALE_AFTER_MS }
        .map { track ->
            val dt = (timeMs - track.timeMs).coerceIn(MIN_PREDICT_MS, MAX_PREDICT_MS) / 1000f
            val points = track.pose.points.mapIndexed { i, point ->
                val v = track.velocity[i]
                point + v * (dt * (v.length() / FULL_PREDICT_SPEED).coerceAtMost(1f))
            }
            TrackedHand(track.id, HandPose(points))
        }

    companion object {
        const val LOST_AFTER_MS = 160L
        const val STALE_AFTER_MS = 500L
        private const val MIN_PREDICT_MS = -60L
        private const val MAX_PREDICT_MS = 90L
        private const val MATCH_DISTANCE = 0.18f
        private const val VELOCITY_SMOOTHING = 0.6f

        /** Below this speed (screen heights per second) the prediction fades out. */
        private const val FULL_PREDICT_SPEED = 0.06f
    }
}
