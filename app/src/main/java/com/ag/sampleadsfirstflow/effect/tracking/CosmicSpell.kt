package com.ag.sampleadsfirstflow.effect.tracking

/**
 * The Cosmic Vortex gesture: raise one finger, add a second, bring them together, flick to launch.
 */
class CosmicSpell {
    enum class Stage { NONE, FIRST_ORB, TWO_ORBS, VORTEX, LAUNCH }

    /** What to draw. Positions are in scene space; alphas run 0..1. */
    data class Visual(
        val first: Vec2 = Vec2.ZERO,
        val firstAlpha: Float = 0f,
        val second: Vec2 = Vec2.ZERO,
        val secondAlpha: Float = 0f,
        val vortex: Vec2 = Vec2.ZERO,
        val vortexAlpha: Float = 0f,
        val vortexScale: Float = 1f,
        val burst: Vec2 = Vec2.ZERO,
        /** 0 when idle, then 0..1 while the explosion expands. */
        val burstProgress: Float = 0f,
        val orbRadius: Float = 0.05f,
    ) {
        val isVisible get() = firstAlpha > 0f || secondAlpha > 0f || vortexAlpha > 0f || burstProgress > 0f
    }

    var stage = Stage.NONE
        private set

    /** Steps finished in the current cast, 0..4. All four stay lit until the cast is over. */
    val completedSteps: Int get() = stage.ordinal

    private var stageSinceMs = 0L
    private var conditionSinceMs = -1L
    private var lostSinceMs = -1L
    private var lastTimeMs = -1L
    private var lastTip: Vec2? = null
    private var velocity = Vec2.ZERO
    private var visual = Visual()
    private var launchVelocity = Vec2.ZERO
    private var burstSinceMs = -1L

    fun reset() {
        enter(Stage.NONE, 0L)
        lastTimeMs = -1L
        lastTip = null
        velocity = Vec2.ZERO
        visual = Visual()
        burstSinceMs = -1L
    }

    fun update(hands: List<HandPose>, timeMs: Long, aspect: Float): Visual {
        val dt = if (lastTimeMs < 0) 0f else ((timeMs - lastTimeMs) / 1000f).coerceIn(0f, 0.1f)
        lastTimeMs = timeMs
        val hand = pickHand(hands)
        trackVelocity(hand, dt)
        when (stage) {
            Stage.NONE -> onNone(hand, timeMs)
            Stage.FIRST_ORB -> onFirstOrb(hand, timeMs)
            Stage.TWO_ORBS -> onTwoOrbs(hand, timeMs)
            Stage.VORTEX -> onVortex(hand, timeMs)
            Stage.LAUNCH -> onLaunch(timeMs, dt, aspect)
        }
        visual = animate(hand, timeMs, dt)
        return visual
    }

    private fun pickHand(hands: List<HandPose>): HandPose? {
        val previous = lastTip ?: return hands.firstOrNull { isExtended(it, Finger.INDEX) } ?: hands.firstOrNull()
        return hands.minByOrNull { it.tip(Finger.INDEX).distanceTo(previous) }
    }

    private fun trackVelocity(hand: HandPose?, dt: Float) {
        val tip = hand?.tip(Finger.INDEX)
        val previous = lastTip
        velocity = if (tip != null && previous != null && dt > 0f) {
            velocity.lerp((tip - previous) * (1f / dt), 0.5f)
        } else {
            Vec2.ZERO
        }
        lastTip = tip
    }

    private fun onNone(hand: HandPose?, now: Long) {
        val oneFinger = hand != null && isExtended(hand, Finger.INDEX) && !isExtended(hand, Finger.MIDDLE)
        if (held(oneFinger, now, 150)) enter(Stage.FIRST_ORB, now)
    }

    private fun onFirstOrb(hand: HandPose?, now: Long) {
        if (lost(hand == null || !isExtended(hand, Finger.INDEX), now, 350)) return enter(Stage.NONE, now)
        if (held(hand != null && twoFingers(hand) && gap(hand) > APART, now, 150)) enter(Stage.TWO_ORBS, now)
    }

    private fun onTwoOrbs(hand: HandPose?, now: Long) {
        if (held(hand != null && twoFingers(hand) && gap(hand) < TOGETHER, now, 60)) return enter(Stage.VORTEX, now)
        if (lost(hand == null || !twoFingers(hand), now, 350)) enter(Stage.FIRST_ORB, now)
    }

    private fun onVortex(hand: HandPose?, now: Long) {
        if (lost(hand == null, now, 600)) return enter(Stage.NONE, now)
        if (now - stageSinceMs >= MIN_CHARGE_MS && velocity.length() > FLICK_SPEED) {
            launchVelocity = velocity * (LAUNCH_SPEED / velocity.length())
            burstSinceMs = -1L
            enter(Stage.LAUNCH, now)
        }
    }

    private fun onLaunch(now: Long, dt: Float, aspect: Float) {
        if (burstSinceMs < 0) {
            val next = visual.vortex + launchVelocity * dt
            visual = visual.copy(vortex = next)
            val outside = next.x < 0f || next.x > aspect || next.y < 0f || next.y > 1f
            if (outside || now - stageSinceMs > MAX_FLIGHT_MS) {
                burstSinceMs = now
                visual = visual.copy(burst = Vec2(next.x.coerceIn(0f, aspect), next.y.coerceIn(0f, 1f)))
            }
        } else if (now - burstSinceMs > BURST_MS + REST_MS) {
            burstSinceMs = -1L
            enter(Stage.NONE, now)
        }
    }

    private fun animate(hand: HandPose?, now: Long, dt: Float): Visual {
        val index = hand?.tip(Finger.INDEX)
        val middle = hand?.tip(Finger.MIDDLE)
        val pair = if (index != null && middle != null) index.lerp(middle, 0.5f) else null
        val flying = stage == Stage.LAUNCH && burstSinceMs < 0
        val charge = ((now - stageSinceMs) / 900f).coerceIn(0f, 1f)
        fun fade(from: Float, on: Boolean) = if (on) (from + dt * 5f).coerceAtMost(1f) else (from - dt * 6f).coerceAtLeast(0f)
        return visual.copy(
            first = index ?: visual.first,
            firstAlpha = fade(visual.firstAlpha, stage == Stage.FIRST_ORB || stage == Stage.TWO_ORBS),
            second = middle ?: visual.second,
            secondAlpha = fade(visual.secondAlpha, stage == Stage.TWO_ORBS),
            vortex = if (stage == Stage.LAUNCH) visual.vortex else pair ?: visual.vortex,
            vortexAlpha = fade(visual.vortexAlpha, stage == Stage.VORTEX || flying),
            vortexScale = if (stage == Stage.VORTEX) 0.6f + 0.6f * charge else visual.vortexScale,
            burstProgress = if (burstSinceMs < 0) 0f
            else ((now - burstSinceMs).toFloat() / BURST_MS).let { if (it > 1f) 0f else it.coerceAtLeast(0.01f) },
            orbRadius = hand?.let { (it.size * 0.45f).coerceIn(0.025f, 0.09f) } ?: visual.orbRadius,
        )
    }

    private fun enter(next: Stage, now: Long) {
        stage = next
        stageSinceMs = now
        conditionSinceMs = -1L
        lostSinceMs = -1L
    }

    private fun held(condition: Boolean, now: Long, forMs: Long): Boolean {
        if (!condition) {
            conditionSinceMs = -1L
            return false
        }
        if (conditionSinceMs < 0) conditionSinceMs = now
        return now - conditionSinceMs >= forMs
    }

    private fun lost(condition: Boolean, now: Long, forMs: Long): Boolean {
        if (!condition) {
            lostSinceMs = -1L
            return false
        }
        if (lostSinceMs < 0) lostSinceMs = now
        return now - lostSinceMs >= forMs
    }

    private fun twoFingers(hand: HandPose) = isExtended(hand, Finger.INDEX) && isExtended(hand, Finger.MIDDLE)
    private fun isExtended(hand: HandPose, finger: Finger) = HandGeometry.isExtended(hand, finger)
    private fun gap(hand: HandPose) = hand.tip(Finger.INDEX).distanceTo(hand.tip(Finger.MIDDLE)) / hand.size

    private companion object {
        /** Fingertip gaps relative to the hand size; the band between them avoids flicker. */
        const val APART = 0.38f
        const val TOGETHER = 0.26f
        const val MIN_CHARGE_MS = 600L
        const val FLICK_SPEED = 1.4f
        const val LAUNCH_SPEED = 1.6f
        const val MAX_FLIGHT_MS = 700L
        const val BURST_MS = 700L
        const val REST_MS = 800L
    }
}
