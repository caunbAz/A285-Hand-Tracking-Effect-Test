package com.ag.sampleadsfirstflow.effect

import com.ag.sampleadsfirstflow.effect.tracking.CosmicSpell
import com.ag.sampleadsfirstflow.effect.tracking.CosmicSpell.Stage
import com.ag.sampleadsfirstflow.effect.tracking.Finger
import com.ag.sampleadsfirstflow.effect.tracking.HandPose
import com.ag.sampleadsfirstflow.effect.tracking.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CosmicSpellTest {
    private val spell = CosmicSpell()
    private var now = 0L
    private var last = CosmicSpell.Visual()

    private fun run(ms: Long, pose: (Float) -> HandPose?) {
        val end = now + ms
        val start = now
        while (now < end) {
            now += 20
            last = spell.update(listOfNotNull(pose((now - start) / 1000f)), now, 0.5f)
        }
    }

    private fun oneFinger() = hand(extended = setOf(Finger.INDEX))
    private fun twoFingers(gap: Float, dx: Float = 0f) = hand(
        x = 0.3f + dx,
        extended = setOf(Finger.INDEX, Finger.MIDDLE),
        tips = mapOf(Finger.INDEX to Vec2(0.3f + dx, 0.4f), Finger.MIDDLE to Vec2(0.3f + dx + gap, 0.4f)),
    )

    private fun charge() {
        run(300) { oneFinger() }
        run(300) { twoFingers(0.05f) }
        run(200) { twoFingers(0.01f) }
    }

    @Test
    fun `full cast goes through every step and ends`() {
        run(300) { oneFinger() }
        assertEquals(Stage.FIRST_ORB, spell.stage)
        run(300) { twoFingers(0.05f) }
        assertEquals(Stage.TWO_ORBS, spell.stage)
        run(700) { twoFingers(0.01f) }
        assertEquals(Stage.VORTEX, spell.stage)
        run(120) { t -> twoFingers(0.01f, dx = t * 3f) }
        assertEquals(Stage.LAUNCH, spell.stage)
        assertEquals(4, spell.completedSteps)
        run(400) { null }
        assertTrue(last.burstProgress > 0f)
        run(2_000) { null }
        assertEquals(Stage.NONE, spell.stage)
        assertEquals(0f, last.vortexAlpha, 0f)
    }

    @Test
    fun `flick before the vortex is charged does nothing`() {
        charge()
        run(100) { t -> twoFingers(0.01f, dx = t * 3f) }
        assertEquals(Stage.VORTEX, spell.stage)
    }

    @Test
    fun `short glitch keeps the stage and a lost hand clears it`() {
        charge()
        run(300) { null }
        assertEquals(Stage.VORTEX, spell.stage)
        run(700) { null }
        assertEquals(Stage.NONE, spell.stage)
    }

    @Test
    fun `resting hand keeps the vortex charged`() {
        charge()
        run(3_000) { twoFingers(0.01f) }
        assertEquals(Stage.VORTEX, spell.stage)
    }

    @Test
    fun `open palm does not start a cast`() {
        run(1_000) { hand() }
        assertEquals(Stage.NONE, spell.stage)
    }
}
