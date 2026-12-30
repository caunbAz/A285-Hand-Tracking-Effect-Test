package com.ag.sampleadsfirstflow.effect

import com.ag.sampleadsfirstflow.effect.gl.Shaders
import com.ag.sampleadsfirstflow.effect.model.EffectCatalog
import com.ag.sampleadsfirstflow.effect.model.Feature
import com.ag.sampleadsfirstflow.effect.model.StickerCatalog
import com.ag.sampleadsfirstflow.effect.model.StickerCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectModelTest {
    @Test
    fun `every frame effect has its own shader`() {
        val effects = EffectCatalog.effects(Feature.HAND_TRACKING)
        assertEquals(Shaders.effectCount, effects.size)
        assertEquals(effects.size, effects.map { it.shaderIndex }.toSet().size)
    }

    @Test
    fun `cosmic effects have three colours`() {
        assertTrue(EffectCatalog.effects(Feature.COSMIC_VORTEX).all { it.colors.size == 3 })
    }

    @Test
    fun `next wraps around inside the feature`() {
        val list = EffectCatalog.effects(Feature.REVERSE)
        assertEquals(list[1], EffectCatalog.next(list[0]))
        assertEquals(list[0], EffectCatalog.next(list.last()))
    }

    @Test
    fun `sets hold five different characters and skip incomplete groups`() {
        val categories = listOf("a", "b").map { id -> StickerCategory(id, List(20) { "${id}_${it / 2}_${it % 2}" }) } +
            StickerCategory("small", List(4) { "small_$it" })
        val sets = StickerCatalog.buildSets(categories, 6)
        assertEquals(6, sets.size)
        sets.forEach { set ->
            assertEquals(5, set.characters.map { it.substringBeforeLast('_') }.toSet().size)
        }
        assertEquals("a", sets[0].characters.first().substringBefore('_'))
        assertEquals("b", sets[1].characters.first().substringBefore('_'))
    }
}
