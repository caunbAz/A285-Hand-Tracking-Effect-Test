package com.ag.sampleadsfirstflow.effect.model

import androidx.annotation.StringRes
import com.ag.sampleadsfirstflow.R

/** The four things a user can create. [id] is persisted in file names, so never rename one. */
enum class Feature(val id: String, @StringRes val title: Int) {
    HAND_TRACKING("hand", R.string.feature_hand_tracking),
    REVERSE("reverse", R.string.feature_reverse_effects),
    FINGER_CHARACTER("finger", R.string.feature_finger_character),
    COSMIC_VORTEX("cosmic", R.string.feature_cosmic_vortex);

    companion object {
        fun fromId(id: String?): Feature? = entries.firstOrNull { it.id == id }
    }
}

/**
 * One entry of an effect grid.
 *
 * [shaderIndex] selects the fragment shader for the frame effects; [colors] tint the frame outline,
 * or the two orbs and the merged vortex for Cosmic Vortex.
 */
data class EffectSpec(
    val id: String,
    val feature: Feature,
    @StringRes val title: Int,
    val shaderIndex: Int,
    val colors: List<Int>,
)

object EffectCatalog {
    private class Entry(val id: String, val title: Int, val outline: Long, val cosmic: List<Long>)

    private val entries = listOf(
        Entry("golden_aura", R.string.effect_golden_aura, 0xFFFFC93C, listOf(0xFF3DFFA2, 0xFFFFD34E, 0xFFB6FF5C)),
        Entry("flame_palm", R.string.effect_flame_palm, 0xFFFF7A2F, listOf(0xFFFF9A3D, 0xFFFF3D3D, 0xFFFF6A1F)),
        Entry("light_burst", R.string.effect_light_burst, 0xFFFFF2B0, listOf(0xFFFFF6C2, 0xFF7FD8FF, 0xFFFFFFFF)),
        Entry("star_dust", R.string.effect_star_dust, 0xFF9BB8FF, listOf(0xFF6F8CFF, 0xFFFF8CE6, 0xFFB7A0FF)),
        Entry("energy_ring", R.string.effect_energy_ring, 0xFF2EC4F0, listOf(0xFF2EC4F0, 0xFFFF4D6D, 0xFFA05BFF)),
        Entry("spark_trail", R.string.effect_spark_trail, 0xFFFFA83D, listOf(0xFFFFE066, 0xFFFF7B00, 0xFFFFB700)),
        Entry("glow_hands", R.string.effect_glow_hands, 0xFF5CFFD0, listOf(0xFF5CFFD0, 0xFF00A6FF, 0xFF2BF0FF)),
        Entry("aurora", R.string.effect_aurora, 0xFF4ADE80, listOf(0xFF4ADE80, 0xFF8B5CF6, 0xFF38E8C6)),
        Entry("pulse_wave", R.string.effect_pulse_wave, 0xFF38BDF8, listOf(0xFF38BDF8, 0xFF1D4ED8, 0xFF60A5FA)),
        Entry("halo", R.string.effect_halo, 0xFFFF9BF5, listOf(0xFFFFB3F7, 0xFFFFF0A8, 0xFFFF7AD9)),
        Entry("comet", R.string.effect_comet, 0xFFB9E3FF, listOf(0xFFB9E3FF, 0xFFFF9E5E, 0xFFE8F6FF)),
        Entry("prism", R.string.effect_prism, 0xFFD18BFF, listOf(0xFFFF5EA8, 0xFF5EE7FF, 0xFFD18BFF)),
    )

    private val byFeature: Map<Feature, List<EffectSpec>> =
        listOf(Feature.HAND_TRACKING, Feature.REVERSE, Feature.COSMIC_VORTEX).associateWith { feature ->
            entries.mapIndexed { index, entry ->
                val colors = if (feature == Feature.COSMIC_VORTEX) entry.cosmic else listOf(entry.outline)
                EffectSpec(entry.id, feature, entry.title, index, colors.map { it.toInt() })
            }
        }

    /** Finger Character has no entries here: its sets come from the sticker catalogue. */
    fun effects(feature: Feature): List<EffectSpec> = byFeature[feature].orEmpty()

    fun find(feature: Feature, id: String?): EffectSpec? = effects(feature).firstOrNull { it.id == id }

    /** The effect after [current], wrapping around at the end. */
    fun next(current: EffectSpec): EffectSpec {
        val list = effects(current.feature)
        return list[(list.indexOf(current) + 1).mod(list.size)]
    }
}
