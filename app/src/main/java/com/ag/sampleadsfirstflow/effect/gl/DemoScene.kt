package com.ag.sampleadsfirstflow.effect.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import com.ag.sampleadsfirstflow.R
import com.ag.sampleadsfirstflow.effect.model.EffectChoice
import com.ag.sampleadsfirstflow.effect.model.Feature
import com.ag.sampleadsfirstflow.effect.tracking.CosmicSpell
import com.ag.sampleadsfirstflow.effect.tracking.SpritePlacement
import com.ag.sampleadsfirstflow.effect.tracking.Vec2
import kotlin.math.sin

/**
 * Plays an effect on a sample picture, using the same shaders as the camera. Thumbnails and the
 * preview screen therefore always look like the real effect and need no extra files.
 */
class DemoScene(private val context: Context, private val width: Int, private val height: Int) {
    private val renderer = EffectRenderer(width, height)
    private var image = 0
    private var imageAspect = 1f
    private var choice: EffectChoice? = null

    fun setChoice(next: EffectChoice) {
        if (next == choice) return
        choice = next
        if (image != 0) GlTextures.delete(image)
        val options = BitmapFactory.Options().apply { inScaled = false }
        val picture = BitmapFactory.decodeResource(context.resources, sampleImage(next.feature), options)
        image = GlTextures.fromBitmap(picture)
        imageAspect = picture.width.toFloat() / picture.height
        picture.recycle()
        val sprites = next.characters.mapNotNull { file ->
            runCatching { context.assets.open(file).use(BitmapFactory::decodeStream) }.getOrNull()
        }
        renderer.setSprites(sprites)
        sprites.forEach(Bitmap::recycle)
    }

    fun draw(seconds: Float) {
        val current = choice ?: return
        renderer.drawImage(image, imageAspect)
        val spec = current.spec
        when (current.feature) {
            Feature.HAND_TRACKING, Feature.REVERSE ->
                if (spec != null) renderer.drawFrameEffect(spec, frame(seconds), 1f, seconds)

            Feature.COSMIC_VORTEX -> if (spec != null) renderer.drawCosmic(spec, cosmic(seconds), seconds)

            Feature.FINGER_CHARACTER -> renderer.drawSprites(
                FINGERTIPS.mapIndexed { i, tip ->
                    SpritePlacement(place(tip.x, tip.y), 0.25f * scale(), sin(seconds * 3f + i) * 0.1f)
                },
            )
        }
    }

    fun present() = renderer.present(width, height)
    fun readBitmap(): Bitmap = renderer.readBitmap()

    fun release() {
        if (image != 0) GlTextures.delete(image)
        renderer.release()
    }

    /** Picture coordinates (0..1) to scene space, following the centre-crop of the renderer. */
    private fun place(u: Float, v: Float): Vec2 {
        val aspect = renderer.aspect
        val visibleX = (aspect / imageAspect).coerceAtMost(1f)
        val visibleY = (imageAspect / aspect).coerceAtMost(1f)
        return Vec2(((u - 0.5f) / visibleX + 0.5f) * aspect, (v - 0.5f) / visibleY + 0.5f)
    }

    private fun scale() = 1f / (imageAspect / renderer.aspect).coerceAtMost(1f)

    private fun frame(t: Float): List<Vec2> = listOf(
        place(0.2f + 0.03f * sin(t * 1.3f), 0.24f + 0.02f * sin(t * 1.7f)),
        place(0.8f + 0.02f * sin(t * 1.1f + 1f), 0.18f + 0.03f * sin(t * 1.5f + 2f)),
        place(0.84f + 0.02f * sin(t * 1.4f + 3f), 0.7f + 0.02f * sin(t * 1.2f)),
        place(0.16f + 0.02f * sin(t * 1.6f + 4f), 0.76f + 0.03f * sin(t * 1.3f + 1f)),
    )

    /** One full cast every six seconds: first orb, second orb, vortex, launch. */
    private fun cosmic(t: Float): CosmicSpell.Visual {
        val phase = t % 6f
        val hand = place(0.3f, 0.66f)
        val spread = 0.13f * scale()
        fun ramp(from: Float, length: Float) = ((phase - from) / length).coerceIn(0f, 1f)
        val merge = ramp(2.4f, 0.4f)
        val launch = ramp(4.3f, 0.6f)
        val burst = ramp(4.9f, 0.8f)
        return CosmicSpell.Visual(
            first = hand + Vec2(-spread * (1f - merge), 0f),
            firstAlpha = ramp(0f, 0.3f) * (1f - merge),
            second = hand + Vec2(spread * (1f - merge), -0.02f),
            secondAlpha = ramp(1f, 0.3f) * (1f - merge),
            vortex = hand.lerp(place(0.72f, 0.2f), launch),
            vortexAlpha = if (phase < 4.9f) merge else 0f,
            vortexScale = 0.6f + 0.6f * ramp(2.8f, 0.9f),
            burst = place(0.72f, 0.2f),
            burstProgress = if (burst < 1f) burst else 0f,
            orbRadius = 0.085f * scale(),
        )
    }

    companion object {
        /** A moment that shows every kind of effect well. */
        const val THUMBNAIL_SECONDS = 4.1f

        private val FINGERTIPS =
            listOf(Vec2(0.09f, 0.52f), Vec2(0.29f, 0.21f), Vec2(0.5f, 0.12f), Vec2(0.725f, 0.18f), Vec2(0.93f, 0.37f))

        private fun sampleImage(feature: Feature) = when (feature) {
            Feature.HAND_TRACKING, Feature.COSMIC_VORTEX -> R.drawable.img_sample_hand
            Feature.REVERSE -> R.drawable.img_sample_reverse
            Feature.FINGER_CHARACTER -> R.drawable.img_custom_character
        }
    }
}

/** Runs a [DemoScene] on its own thread and draws it into a TextureView. */
class DemoPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val thread = HandlerThread("effect-demo").apply { start() }
    private val handler = Handler(thread.looper)
    private var egl: EglCore? = null
    private var window: EGLSurface? = null
    private var scene: DemoScene? = null
    private var choice: EffectChoice? = null
    private var startNs = 0L

    private val frame = object : Runnable {
        override fun run() {
            val target = window ?: return
            val current = scene ?: return
            current.draw((System.nanoTime() - startNs) / 1e9f)
            current.present()
            if (egl?.swap(target) == true) handler.postDelayed(this, FRAME_MS)
        }
    }

    fun setChoice(next: EffectChoice) {
        handler.post {
            choice = next
            startNs = System.nanoTime()
            scene?.setChoice(next)
        }
    }

    fun attach(texture: SurfaceTexture, width: Int, height: Int) {
        handler.post {
            close()
            try {
                val core = EglCore().also { egl = it }
                val surface = Surface(texture)
                window = core.createWindowSurface(surface).also(core::makeCurrent)
                surface.release()
                scene = DemoScene(appContext, width, height).also { scene -> choice?.let(scene::setChoice) }
                handler.post(frame)
            } catch (e: RuntimeException) {
                Log.w("DemoPlayer", "Preview unavailable", e)
                close()
            }
        }
    }

    /** [onClosed] runs once the texture is no longer used. */
    fun detach(onClosed: () -> Unit) {
        val posted = handler.post {
            close()
            onClosed()
        }
        if (!posted) onClosed()
    }

    fun release() {
        handler.post { close() }
        thread.quitSafely()
    }

    private fun close() {
        handler.removeCallbacks(frame)
        scene?.let { runCatching { it.release() } }
        scene = null
        window?.let { egl?.destroySurface(it) }
        window = null
        egl?.release()
        egl = null
    }

    private companion object {
        const val FRAME_MS = 33L
    }
}
