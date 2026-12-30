package com.ag.sampleadsfirstflow.effect.model

import android.content.Context
import com.ag.sampleadsfirstflow.R

/** What the user picked: a shader effect, or five characters for the fingers of one hand. */
data class EffectChoice(
    val feature: Feature,
    val id: String,
    val spec: EffectSpec? = null,
    /** Asset paths, thumb first. */
    val characters: List<String> = emptyList(),
) {
    fun title(context: Context): String = when {
        spec != null -> context.getString(spec.title)
        id == CUSTOM_ID -> context.getString(R.string.custom_character)
        else -> context.getString(R.string.character_set, id.removePrefix(SET_PREFIX))
    }

    companion object {
        const val CUSTOM_ID = "custom"
        const val SET_PREFIX = "set_"
        const val MAX_CHARACTERS = 5

        fun of(spec: EffectSpec) = EffectChoice(spec.feature, spec.id, spec)
    }
}
