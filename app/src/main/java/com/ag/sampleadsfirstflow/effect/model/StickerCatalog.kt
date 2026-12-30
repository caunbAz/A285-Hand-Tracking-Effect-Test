package com.ag.sampleadsfirstflow.effect.model

import android.content.Context
import org.json.JSONObject

data class StickerCategory(val id: String, val stickers: List<String>)

/** Reads `assets/stickers/catalog.json`. Replace the images and that file to change the characters. */
class StickerCatalog(private val context: Context) {
    val categories: List<StickerCategory> by lazy {
        val json = context.assets.open("$FOLDER/catalog.json").bufferedReader().use { it.readText() }
        val array = JSONObject(json).getJSONArray("categories")
        List(array.length()) { i ->
            val item = array.getJSONObject(i)
            val files = item.getJSONArray("stickers")
            StickerCategory(item.getString("id"), List(files.length()) { "$FOLDER/${files.getString(it)}" })
        }
    }

    val sets: List<EffectChoice> by lazy { buildSets(categories, SET_COUNT) }

    companion object {
        private const val FOLDER = "stickers"
        const val SET_COUNT = 20

        /** Takes five characters at a time, moving to another category for each set. */
        fun buildSets(categories: List<StickerCategory>, limit: Int): List<EffectChoice> {
            val chunks = categories.map { category ->
                // Files come in pairs of poses of one character; take first poses, then second ones.
                val ordered = category.stickers.filterIndexed { i, _ -> i % 2 == 0 } +
                    category.stickers.filterIndexed { i, _ -> i % 2 == 1 }
                ordered.chunked(EffectChoice.MAX_CHARACTERS).filter { it.size == EffectChoice.MAX_CHARACTERS }
            }
            val rounds = chunks.maxOfOrNull { it.size } ?: 0
            return (0 until rounds)
                .flatMap { round -> chunks.mapNotNull { it.getOrNull(round) } }
                .take(limit)
                .mapIndexed { i, characters ->
                    EffectChoice(Feature.FINGER_CHARACTER, "${EffectChoice.SET_PREFIX}${i + 1}", characters = characters)
                }
        }
    }
}
