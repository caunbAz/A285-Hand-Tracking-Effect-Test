package com.ag.sampleadsfirstflow.effect.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.core.content.edit
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Landmarks of one hand, normalised to the upright analysis image: u, v, u, v... */
class RawHand(val coordinates: FloatArray)

/**
 * Finds hands in camera frames. One frame is analysed at a time and frames that arrive meanwhile are
 * dropped, so the result is always as fresh as the phone allows.
 */
class HandDetector(
    context: Context,
    private val onResult: (hands: List<RawHand>, timestampNs: Long, imageAspect: Float) -> Unit,
) : ImageAnalysis.Analyzer {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("hand_detector", Context.MODE_PRIVATE)
    val executor: ExecutorService = Executors.newSingleThreadExecutor { Thread(it, "hand-detector") }

    private var landmarker: HandLandmarker? = null
    private var usesGpu = false
    private var closed = false
    private var lastTimestampMs = 0L
    @Volatile private var busySinceMs = 0L
    @Volatile private var gpuFailed = false
    @Volatile private var pendingTimestampNs = 0L

    override fun analyze(image: ImageProxy) = image.use {
        val now = SystemClock.elapsedRealtime()
        if (closed || busySinceMs != 0L && now - busySinceMs < WATCHDOG_MS) return@use
        if (gpuFailed && usesGpu) {
            closeLandmarker()
        }
        val detector = landmarker ?: create().also { landmarker = it } ?: return@use
        val upright = image.toBitmap().rotated(image.imageInfo.rotationDegrees)
        // The detector refuses timestamps that do not increase.
        lastTimestampMs = maxOf(lastTimestampMs + 1, image.imageInfo.timestamp / 1_000_000)
        pendingTimestampNs = image.imageInfo.timestamp
        busySinceMs = now
        try {
            detector.detectAsync(BitmapImageBuilder(upright).build(), lastTimestampMs)
        } catch (e: RuntimeException) {
            onError(e)
        }
    }

    fun close() {
        executor.execute {
            closed = true
            closeLandmarker()
        }
        executor.shutdown()
    }

    private fun create(): HandLandmarker? {
        // A broken GPU driver can kill the process, which no catch block survives. The counter is raised
        // before the GPU is touched and cleared by the first result.
        val attempts = prefs.getInt(KEY_GPU_ATTEMPTS, 0)
        if (!gpuFailed && attempts < MAX_GPU_ATTEMPTS) {
            prefs.edit(commit = true) { putInt(KEY_GPU_ATTEMPTS, attempts + 1) }
            try {
                return build(Delegate.GPU).also { usesGpu = true }
            } catch (e: RuntimeException) {
                Log.w(TAG, "GPU delegate unavailable, using CPU", e)
            }
        }
        usesGpu = false
        return try {
            build(Delegate.CPU)
        } catch (e: RuntimeException) {
            Log.e(TAG, "Hand landmarker unavailable", e)
            closed = true
            null
        }
    }

    private fun build(delegate: Delegate): HandLandmarker = HandLandmarker.createFromOptions(
        appContext,
        HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL).setDelegate(delegate).build())
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setNumHands(2)
            .setMinHandDetectionConfidence(CONFIDENCE)
            .setMinHandPresenceConfidence(CONFIDENCE)
            .setMinTrackingConfidence(CONFIDENCE)
            .setResultListener(::onDetected)
            .setErrorListener(::onError)
            .build(),
    )

    private fun onDetected(result: HandLandmarkerResult, input: MPImage) {
        if (usesGpu && prefs.getInt(KEY_GPU_ATTEMPTS, 0) != 0) prefs.edit { putInt(KEY_GPU_ATTEMPTS, 0) }
        val timestampNs = pendingTimestampNs
        busySinceMs = 0L
        onResult(result.toRawHands(), timestampNs, input.width.toFloat() / input.height)
    }

    private fun onError(error: RuntimeException) {
        Log.w(TAG, "Hand detection failed", error)
        if (usesGpu) gpuFailed = true
        busySinceMs = 0L
    }

    private fun closeLandmarker() {
        runCatching { landmarker?.close() }
        landmarker = null
        busySinceMs = 0L
    }

    private fun Bitmap.rotated(degrees: Int): Bitmap {
        if (degrees == 0) return this
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(this, 0, 0, width, height, matrix, false)
    }

    companion object {
        const val MODEL = "models/hand_landmarker.task"
        private const val TAG = "HandDetector"
        private const val CONFIDENCE = 0.5f
        private const val WATCHDOG_MS = 1_500L
        private const val MAX_GPU_ATTEMPTS = 2
        private const val KEY_GPU_ATTEMPTS = "gpu_attempts"

        fun HandLandmarkerResult.toRawHands(): List<RawHand> = landmarks().map { points ->
            RawHand(FloatArray(points.size * 2) { i -> if (i % 2 == 0) points[i / 2].x() else points[i / 2].y() })
        }
    }
}
