package com.ag.sampleadsfirstflow.effect.camera

import com.ag.sampleadsfirstflow.effect.gl.EffectRenderer
import com.ag.sampleadsfirstflow.effect.model.EffectChoice
import com.ag.sampleadsfirstflow.effect.model.Feature
import com.ag.sampleadsfirstflow.effect.tracking.CosmicSpell
import com.ag.sampleadsfirstflow.effect.tracking.DoublePinchDetector
import com.ag.sampleadsfirstflow.effect.tracking.FingerCharacterLayout
import com.ag.sampleadsfirstflow.effect.tracking.HandFrame
import com.ag.sampleadsfirstflow.effect.tracking.HandTracker
import com.ag.sampleadsfirstflow.effect.tracking.Vec2

/** Turns tracked hands into draw calls for the selected feature, with short fades in between. */
class SceneAnimator {
    var choice: EffectChoice? = null
        set(value) {
            if (field?.feature != value?.feature) reset()
            field = value
        }

    /** Finished Cosmic Vortex steps, 0..4. */
    val completedSteps: Int get() = spell.completedSteps

    private val pinch = DoublePinchDetector()
    private val spell = CosmicSpell()
    private val layouts = HashMap<Int, FingerCharacterLayout>()
    private var polygon: List<Vec2> = emptyList()
    private var frameAlpha = 0f
    private var lastTimeMs = -1L

    fun reset() {
        spell.reset()
        layouts.clear()
        polygon = emptyList()
        frameAlpha = 0f
        lastTimeMs = -1L
    }

    /** Returns true when the user asked for the next effect by pinching with both hands. */
    fun draw(renderer: EffectRenderer, hands: List<HandTracker.TrackedHand>, timeMs: Long): Boolean {
        val current = choice ?: return false
        val dt = if (lastTimeMs < 0) 0f else ((timeMs - lastTimeMs) / 1000f).coerceIn(0f, 0.1f)
        lastTimeMs = timeMs
        // Wrapped to keep precision in the shaders; the jump once per ten minutes is not visible.
        val seconds = (timeMs % 600_000L) / 1000f
        val poses = hands.map { it.pose }
        val spec = current.spec
        when (current.feature) {
            Feature.HAND_TRACKING, Feature.REVERSE -> {
                val found = HandFrame.polygon(poses)
                if (found != null) polygon = found
                frameAlpha = (frameAlpha + if (found != null) dt * 8f else -dt * 5f).coerceIn(0f, 1f)
                if (spec != null) renderer.drawFrameEffect(spec, polygon, frameAlpha, seconds)
            }

            Feature.COSMIC_VORTEX -> {
                val visual = spell.update(poses, timeMs, renderer.aspect)
                if (spec != null) renderer.drawCosmic(spec, visual, seconds)
            }

            Feature.FINGER_CHARACTER -> {
                layouts.keys.retainAll(hands.map { it.id }.toSet())
                hands.forEach { hand ->
                    val layout = layouts.getOrPut(hand.id) { FingerCharacterLayout() }
                    renderer.drawSprites(layout.update(hand.pose, timeMs))
                }
            }
        }
        // Two pinching hands are part of the cosmic gesture vocabulary by accident only, so skip it there.
        return current.feature != Feature.COSMIC_VORTEX && pinch.update(poses, timeMs)
    }
}
