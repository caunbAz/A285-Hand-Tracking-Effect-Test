package com.ag.sampleadsfirstflow.creation

import com.ag.sampleadsfirstflow.effect.model.EffectCatalog
import com.ag.sampleadsfirstflow.effect.model.EffectChoice
import com.ag.sampleadsfirstflow.effect.model.Feature
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CreationTest {
    @Test
    fun `every effect survives a round trip through the file name`() {
        val choices = Feature.entries.flatMap(EffectCatalog::effects).map(EffectChoice::of) +
            EffectChoice(Feature.FINGER_CHARACTER, "set_12") + EffectChoice(Feature.FINGER_CHARACTER, EffectChoice.CUSTOM_ID)
        for (choice in choices) for (video in listOf(true, false)) {
            val creation = Creation.fromFile(File(Creation.fileName(video, choice, 1_700_000_000_123)))!!
            assertEquals(choice.feature, creation.feature)
            assertEquals(choice.id, creation.effectId)
            assertEquals(video, creation.isVideo)
            assertEquals(1_700_000_000_123, creation.createdAt)
        }
    }

    @Test
    fun `foreign files are ignored`() {
        assertNull(Creation.fromFile(File("VID-unknown-halo-12.mp4")))
        assertNull(Creation.fromFile(File("VID-hand-halo-12.mp4.part")))
        assertNull(Creation.fromFile(File("notes.txt")))
    }
}
