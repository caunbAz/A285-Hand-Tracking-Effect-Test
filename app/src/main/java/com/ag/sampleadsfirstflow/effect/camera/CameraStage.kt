package com.ag.sampleadsfirstflow.effect.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.Surface
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import com.ag.sampleadsfirstflow.effect.gl.EffectRenderer
import com.ag.sampleadsfirstflow.effect.gl.EglCore
import com.ag.sampleadsfirstflow.effect.gl.GlTextures
import com.ag.sampleadsfirstflow.effect.model.EffectChoice
import com.ag.sampleadsfirstflow.effect.record.ClipRecorder
import com.ag.sampleadsfirstflow.effect.tracking.HandPose
import com.ag.sampleadsfirstflow.effect.tracking.HandTracker
import com.ag.sampleadsfirstflow.effect.tracking.LandmarkMapper
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the camera screen shows on top of the picture. */
data class StageState(val handVisible: Boolean = false, val completedSteps: Int = 0)

/**
 * Owns the GL thread of the camera screen: camera frames come in, the effect is drawn once, and the
 * same picture goes to the screen, the recorder and photos.
 *
 * Public methods may be called from the main thread; callbacks come back on the main thread.
 */
class CameraStage(context: Context, private val onNextEffect: () -> Unit) {
    private val assets = context.applicationContext.assets
    private val main = Handler(Looper.getMainLooper())
    private val glThread = HandlerThread("camera-stage").apply { start() }
    private val gl = Handler(glThread.looper)
    private val tracker = HandTracker()
    val detector = HandDetector(context, ::onHands)

    private val _state = MutableStateFlow(StageState())
    val state: StateFlow<StageState> = _state.asStateFlow()

    // Everything below belongs to the GL thread.
    private val egl: EglCore by lazy { EglCore() }
    private val offscreen: EGLSurface by lazy { egl.createOffscreenSurface() }
    private val animator = SceneAnimator()
    private var screen: EGLSurface? = null
    private var screenWidth = 0
    private var screenHeight = 0
    private var renderer: EffectRenderer? = null
    private var cameraTexture: SurfaceTexture? = null
    private var cameraTextureId = 0
    private var cameraAspect = 9f / 16f
    private val matrix = FloatArray(16)
    private var recorder: ClipRecorder? = null
    private var recorderSurface: EGLSurface? = null
    private var hasFrame = false
    private var released = false

    @Volatile private var sceneAspect = 9f / 16f
    @Volatile private var mirrored = false
    @Volatile private var lastDetectionNs = 0L

    /** Give this to the CameraX preview, after [setMirrored] for the same camera. */
    val surfaceProvider = Preview.SurfaceProvider { request -> onGl(onDropped = { request.willNotProvideSurface() }) { openCamera(request) } }

    fun setMirrored(front: Boolean) {
        mirrored = front
        tracker.reset()
    }

    fun setChoice(choice: EffectChoice) = onGl {
        egl.makeCurrent(offscreen)
        animator.choice = choice
        uploadSprites()
    }

    fun attachScreen(surface: Surface, width: Int, height: Int) = onGl {
        detachScreenOnGl()
        if (!surface.isValid) return@onGl
        val window = try {
            egl.createWindowSurface(surface)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Screen surface vanished", e)
            return@onGl
        }
        screen = window
        screenWidth = width
        screenHeight = height
        egl.makeCurrent(window)
        // The encoder needs the size it started with, so a recording keeps its renderer.
        if (recorder == null) prepareRenderer(width.toFloat() / height)
        drawFrame()
    }

    /** Returns once nothing draws into the surface any more, as SurfaceHolder.Callback requires. */
    fun detachScreen() {
        val done = CountDownLatch(1)
        onGl(onDropped = done::countDown) {
            detachScreenOnGl()
            done.countDown()
        }
        done.await(1, TimeUnit.SECONDS)
    }

    fun startRecording(file: File, useMic: Boolean, onStarted: (Boolean) -> Unit) = onGl(onDropped = { onStarted(false) }) {
        val scene = renderer
        if (scene == null || recorder != null || !hasFrame) {
            main.post { onStarted(false) }
            return@onGl
        }
        val started = try {
            val clip = ClipRecorder.create(file, scene.width, scene.height, useMic)
            recorderSurface = egl.createWindowSurface(clip.inputSurface)
            clip.start()
            recorder = clip
            true
        } catch (e: Exception) {
            Log.e(TAG, "Recording could not start", e)
            recorderSurface?.let(egl::destroySurface)
            recorderSurface = null
            false
        }
        main.post { onStarted(started) }
    }

    fun setPaused(paused: Boolean) = onGl { recorder?.let { if (paused) it.pause() else it.resume() } }

    /** Elapsed time of the running clip, delivered on the main thread; null when nothing records. */
    fun queryElapsed(onElapsed: (Long?) -> Unit) = onGl(onDropped = { onElapsed(null) }) {
        val elapsed = recorder?.takeUnless { it.hasFailed }?.elapsedMs
        main.post { onElapsed(elapsed) }
    }

    fun stopRecording(onFinished: (File?) -> Unit) = onGl(onDropped = { onFinished(null) }) {
        val clip = takeRecorder()
        if (clip == null) {
            main.post { onFinished(null) }
            return@onGl
        }
        // Finishing the file waits for both encoders; do not freeze the preview for that.
        thread(name = "clip-finish") {
            val file = clip.stop()
            main.post { onFinished(file) }
        }
    }

    fun takePhoto(onPhoto: (Bitmap?) -> Unit) = onGl(onDropped = { onPhoto(null) }) {
        egl.makeCurrent(screen ?: offscreen)
        val bitmap = if (hasFrame) runCatching { renderer?.readBitmap() }.getOrNull() else null
        main.post { onPhoto(bitmap) }
    }

    fun release() {
        detector.close()
        gl.post {
            released = true
            takeRecorder()?.let { clip -> thread(name = "clip-discard") { clip.stop()?.delete() } }
            detachScreenOnGl()
            egl.makeCurrent(offscreen)
            renderer?.release()
            renderer = null
            closeCameraTexture()
            egl.destroySurface(offscreen)
            egl.release()
            glThread.quitSafely()
        }
    }

    private fun onGl(onDropped: () -> Unit = {}, block: () -> Unit) {
        val posted = gl.post { if (released) main.post(onDropped) else block() }
        if (!posted) onDropped()
    }

    private fun openCamera(request: SurfaceRequest) {
        egl.makeCurrent(screen ?: offscreen)
        val id = GlTextures.createExternal()
        val size = request.resolution
        val texture = SurfaceTexture(id).apply { setDefaultBufferSize(size.width, size.height) }
        val surface = Surface(texture)
        cameraTexture?.setOnFrameAvailableListener(null)
        cameraTexture = texture
        cameraTextureId = id
        hasFrame = false
        // The sensor is landscape while the app is locked to portrait.
        cameraAspect = minOf(size.width, size.height).toFloat() / maxOf(size.width, size.height)
        texture.setOnFrameAvailableListener({ if (cameraTexture === texture && !released) onCameraFrame(texture) }, gl)
        request.provideSurface(surface, { task -> if (!gl.post(task)) task.run() }) {
            surface.release()
            if (cameraTexture === texture) closeCameraTexture() else texture.release()
        }
    }

    private fun closeCameraTexture() {
        cameraTexture?.let {
            it.setOnFrameAvailableListener(null)
            it.release()
        }
        cameraTexture = null
        hasFrame = false
    }

    private fun onCameraFrame(texture: SurfaceTexture) {
        egl.makeCurrent(screen ?: offscreen)
        texture.updateTexImage()
        texture.getTransformMatrix(matrix)
        hasFrame = true
        drawFrame()
    }

    private fun drawFrame() {
        val scene = renderer ?: return
        val texture = cameraTexture ?: return
        if (!hasFrame) return
        scene.drawCamera(cameraTextureId, matrix, cameraAspect)
        val hands = tracker.sample(frameTimeMs(texture.timestamp))
        val wantsNext = animator.draw(scene, hands, System.nanoTime() / 1_000_000)
        screen?.let {
            scene.present(screenWidth, screenHeight)
            egl.swap(it)
        }
        feedRecorder(scene)
        _state.value = StageState(hands.isNotEmpty(), animator.completedSteps)
        if (wantsNext) main.post(onNextEffect)
    }

    private fun feedRecorder(scene: EffectRenderer) {
        val clip = recorder ?: return
        val target = recorderSurface ?: return
        val timeNs = clip.nextFrameTimeNs() ?: return
        egl.makeCurrent(target)
        scene.present(clip.width, clip.height)
        egl.setPresentationTime(target, timeNs)
        egl.swap(target)
        egl.makeCurrent(screen ?: offscreen)
    }

    /** Preview and analysis normally share a clock; if a camera breaks that, skip the prediction. */
    private fun frameTimeMs(previewNs: Long): Long {
        val detection = lastDetectionNs
        val time = if (detection != 0L && abs(previewNs - detection) > CLOCK_MISMATCH_NS) detection else previewNs
        return time / 1_000_000
    }

    private fun onHands(hands: List<RawHand>, timestampNs: Long, imageAspect: Float) {
        val mapper = LandmarkMapper(imageAspect, sceneAspect, mirrored)
        val poses = hands.filter { it.coordinates.size == HandPose.LANDMARK_COUNT * 2 }.map { hand ->
            HandPose(List(HandPose.LANDMARK_COUNT) { mapper.map(hand.coordinates[it * 2], hand.coordinates[it * 2 + 1]) })
        }
        lastDetectionNs = timestampNs
        tracker.update(poses, timestampNs / 1_000_000)
    }

    private fun prepareRenderer(aspect: Float) {
        val height = (SCENE_WIDTH / aspect / 16).roundToInt() * 16
        if (renderer?.height == height) return
        renderer?.release()
        renderer = EffectRenderer(SCENE_WIDTH, height).also { sceneAspect = it.aspect }
        tracker.reset()
        uploadSprites()
    }

    private fun uploadSprites() {
        val scene = renderer ?: return
        val files = animator.choice?.characters.orEmpty()
        val bitmaps = files.mapNotNull { file ->
            runCatching { assets.open(file).use(BitmapFactory::decodeStream) }.getOrNull()
        }
        scene.setSprites(bitmaps)
        bitmaps.forEach(Bitmap::recycle)
    }

    private fun detachScreenOnGl() {
        val old = screen ?: return
        screen = null
        egl.makeCurrent(offscreen)
        egl.destroySurface(old)
    }

    private fun takeRecorder(): ClipRecorder? {
        val clip = recorder
        recorder = null
        recorderSurface?.let {
            egl.makeCurrent(screen ?: offscreen)
            egl.destroySurface(it)
        }
        recorderSurface = null
        return clip
    }

    private companion object {
        const val TAG = "CameraStage"
        const val SCENE_WIDTH = 720
        const val CLOCK_MISMATCH_NS = 1_000_000_000L
    }
}
