package com.ag.sampleadsfirstflow.ui.main

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ag.sampleadsfirstflow.creation.Creation
import com.ag.sampleadsfirstflow.creation.CreationRepository
import com.ag.sampleadsfirstflow.effect.audio.MusicCatalog
import com.ag.sampleadsfirstflow.effect.audio.Song
import com.ag.sampleadsfirstflow.effect.gl.EffectThumbnails
import com.ag.sampleadsfirstflow.effect.model.EffectCatalog
import com.ag.sampleadsfirstflow.effect.model.EffectChoice
import com.ag.sampleadsfirstflow.effect.model.Feature
import com.ag.sampleadsfirstflow.effect.model.StickerCatalog
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** A clip or photo that was captured but not saved yet. */
data class Draft(val file: File, val isVideo: Boolean)

/** State of one creation, shared by all screens from the effect list to the result. */
class CreationViewModel(
    val repository: CreationRepository,
    val stickers: StickerCatalog,
    val music: MusicCatalog,
    val thumbnails: EffectThumbnails,
) : ViewModel() {
    var choice by mutableStateOf<EffectChoice?>(null)
        private set
    var song by mutableStateOf<Song?>(null)
    var customCharacters by mutableStateOf<List<String>>(emptyList())
        private set
    var draft by mutableStateOf<Draft?>(null)
        private set
    var saved by mutableStateOf<Creation?>(null)
        private set

    /** 0..100 while saving, otherwise null. */
    var savingPercent by mutableStateOf<Int?>(null)
        private set
    var durationSeconds by mutableIntStateOf(30)

    /** Which tab the home screen shows. */
    var showCollection by mutableStateOf(false)

    init {
        viewModelScope.launch {
            repository.clearDrafts()
            repository.refresh()
        }
    }

    fun choices(feature: Feature): List<EffectChoice> =
        if (feature == Feature.FINGER_CHARACTER) stickers.sets else EffectCatalog.effects(feature).map(EffectChoice::of)

    fun select(next: EffectChoice) {
        choice = next
    }

    /** Used by the double-pinch gesture. */
    fun selectNext() {
        val current = choice ?: return
        val list = choices(current.feature)
        choice = list[(list.indexOf(current) + 1).mod(list.size)]
    }

    /** Returns false when five characters are already chosen. */
    fun toggleCharacter(file: String): Boolean {
        customCharacters = when {
            file in customCharacters -> customCharacters - file
            customCharacters.size >= EffectChoice.MAX_CHARACTERS -> return false
            else -> customCharacters + file
        }
        return true
    }

    fun useCustomCharacters() {
        choice = EffectChoice(Feature.FINGER_CHARACTER, EffectChoice.CUSTOM_ID, characters = customCharacters)
    }

    /** Selects the effect of a saved item. False when it used custom characters that must be chosen again. */
    fun selectFrom(creation: Creation): Boolean {
        choice = choices(creation.feature).firstOrNull { it.id == creation.effectId } ?: return false
        return true
    }

    fun setVideoDraft(file: File) {
        draft = Draft(file, isVideo = true)
    }

    fun setPhotoDraft(bitmap: Bitmap, onReady: (Boolean) -> Unit) = launchSafely({ onReady(false) }) {
        draft = Draft(repository.writePhoto(bitmap), isVideo = false)
        onReady(true)
    }

    fun discardDraft() {
        draft?.file?.delete()
        draft = null
    }

    fun save(onResult: (Boolean) -> Unit) {
        val current = draft ?: return
        val effect = choice ?: return
        if (savingPercent != null) return
        savingPercent = 0
        launchSafely({ savingPercent = null; onResult(false) }) {
            saved = repository.save(current.file, effect, song) { savingPercent = (it * 100).toInt().coerceIn(0, 100) }
            draft = null
            savingPercent = null
            onResult(true)
        }
    }

    /** [onResult] gets the public folder, or null on failure. */
    fun export(creation: Creation, onResult: (String?) -> Unit) =
        launchSafely({ onResult(null) }) { onResult(repository.export(creation)) }

    fun delete(creation: Creation, onDone: () -> Unit) = launchSafely(onDone) {
        repository.delete(creation)
        onDone()
    }

    private fun launchSafely(onError: () -> Unit, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("CreationViewModel", "Operation failed", e)
                onError()
            }
        }
    }
}
