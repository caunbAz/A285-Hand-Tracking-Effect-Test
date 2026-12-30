package com.ag.sampleadsfirstflow.effect.tracking

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Where to draw one character. [size] is its full height in scene units. */
data class SpritePlacement(val center: Vec2, val size: Float, val rotation: Float)

/**
 * Places five characters on one hand and animates between arrangements:
 * a fist makes them circle the palm, a single raised finger gathers them around it, anything else
 * puts one character on each fingertip.
 */
class FingerCharacterLayout {
    enum class Mode { FINGERS, GATHER, ORBIT }

    private var mode = Mode.FINGERS
    private var previousMode = Mode.FINGERS
    private var gatherFinger = Finger.INDEX
    private var candidate = Mode.FINGERS
    private var candidateSinceMs = 0L
    private var switchedAtMs = Long.MIN_VALUE / 2

    val currentMode: Mode get() = mode

    fun update(hand: HandPose, timeMs: Long): List<SpritePlacement> {
        val extended = HandGeometry.extendedFingers(hand)
        val wanted = when {
            extended.none { it != Finger.THUMB } -> Mode.ORBIT
            extended.size == 1 -> Mode.GATHER
            else -> Mode.FINGERS
        }
        if (wanted != candidate) {
            candidate = wanted
            candidateSinceMs = timeMs
        }
        if (candidate != mode && timeMs - candidateSinceMs >= HOLD_MS) {
            previousMode = mode
            mode = candidate
            switchedAtMs = timeMs
        }
        if (mode == Mode.GATHER && extended.size == 1) gatherFinger = extended.first()

        val t = ((timeMs - switchedAtMs).toFloat() / TRANSITION_MS).coerceIn(0f, 1f)
        val eased = t * t * (3 - 2 * t)
        val target = arrange(mode, hand, timeMs)
        if (eased >= 1f) return target
        return arrange(previousMode, hand, timeMs).zip(target) { from, to ->
            SpritePlacement(
                from.center.lerp(to.center, eased),
                from.size + (to.size - from.size) * eased,
                from.rotation + (to.rotation - from.rotation) * eased,
            )
        }
    }

    private fun arrange(mode: Mode, hand: HandPose, timeMs: Long): List<SpritePlacement> {
        val seconds = (timeMs % 1_000_000L) / 1000f
        return Finger.entries.mapIndexed { i, finger ->
            val phase = (2 * PI * i / Finger.entries.size).toFloat()
            val wobble = sin(seconds * 3f + phase) * 0.08f
            when (mode) {
                Mode.FINGERS -> {
                    val tip = hand.tip(finger)
                    val direction = tip - hand.points[finger.middleJoint]
                    val unit = direction * (1f / direction.length().coerceAtLeast(1e-4f))
                    val size = hand.size * 0.62f
                    SpritePlacement(tip + unit * (size * 0.38f), size, wobble)
                }

                Mode.GATHER -> {
                    val angle = phase + seconds * 1.2f
                    val radius = hand.size * 0.55f
                    val center = hand.tip(gatherFinger) + Vec2(0f, -hand.size * 0.35f)
                    SpritePlacement(
                        center + Vec2(cos(angle) * radius, sin(angle) * radius * 0.7f),
                        hand.size * 0.5f,
                        wobble,
                    )
                }

                Mode.ORBIT -> {
                    val angle = phase + seconds * 2.4f
                    val radius = hand.size * 1.35f
                    SpritePlacement(
                        hand.palmCenter + Vec2(cos(angle) * radius, sin(angle) * radius),
                        hand.size * 0.6f,
                        wobble * 2,
                    )
                }
            }
        }
    }

    private companion object {
        const val HOLD_MS = 150L
        const val TRANSITION_MS = 600L
    }
}
