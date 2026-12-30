package com.ag.sampleadsfirstflow.effect.audio

import android.content.Context
import org.json.JSONObject

data class Song(val id: String, val title: String, val asset: String, val durationSeconds: Int)

/** Reads `assets/music/catalog.json`. Replace the files and that list to change the songs. */
class MusicCatalog(private val context: Context) {
    val songs: List<Song> by lazy {
        val json = context.assets.open("$FOLDER/catalog.json").bufferedReader().use { it.readText() }
        val array = JSONObject(json).getJSONArray("songs")
        List(array.length()) { i ->
            val item = array.getJSONObject(i)
            Song(
                item.getString("id"), item.getString("title"),
                "$FOLDER/${item.getString("file")}", item.getInt("durationSec"),
            )
        }
    }

    private companion object {
        const val FOLDER = "music"
    }
}
