package com.ag.sampleadsfirstflow.effect.gl

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import android.util.LruCache
import com.ag.sampleadsfirstflow.effect.model.EffectChoice
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/** Renders effect thumbnails on demand and keeps them in memory. */
class EffectThumbnails(private val context: Context) {
    private val dispatcher = Executors.newSingleThreadExecutor { Thread(it, "effect-thumbnails") }.asCoroutineDispatcher()
    private val cache = LruCache<EffectChoice, Bitmap>(64)
    private var scene: DemoScene? = null

    fun cached(choice: EffectChoice): Bitmap? = cache.get(choice)

    suspend fun load(choice: EffectChoice): Bitmap? = cache.get(choice) ?: withContext(dispatcher) {
        cache.get(choice) ?: try {
            render(choice).also { cache.put(choice, it) }
        } catch (e: RuntimeException) {
            Log.w("EffectThumbnails", "Cannot render ${choice.id}", e)
            null
        }
    }

    private fun render(choice: EffectChoice): Bitmap {
        val demo = scene ?: run {
            // The context lives as long as the app: opening one per thumbnail costs more than keeping it.
            val egl = EglCore()
            egl.makeCurrent(egl.createOffscreenSurface())
            DemoScene(context, SIZE, SIZE).also { scene = it }
        }
        demo.setChoice(choice)
        demo.draw(DemoScene.THUMBNAIL_SECONDS)
        return demo.readBitmap()
    }

    private companion object {
        const val SIZE = 320
    }
}
