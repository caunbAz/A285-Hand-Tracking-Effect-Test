package com.ag.sampleadsfirstflow.effect

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ag.sampleadsfirstflow.R
import com.ag.sampleadsfirstflow.effect.audio.MusicCatalog
import com.ag.sampleadsfirstflow.effect.audio.MusicMuxer
import com.ag.sampleadsfirstflow.effect.camera.HandDetector
import com.ag.sampleadsfirstflow.effect.camera.HandDetector.Companion.toRawHands
import com.ag.sampleadsfirstflow.effect.gl.DemoScene
import com.ag.sampleadsfirstflow.effect.gl.EglCore
import com.ag.sampleadsfirstflow.effect.model.EffectCatalog
import com.ag.sampleadsfirstflow.effect.model.EffectChoice
import com.ag.sampleadsfirstflow.effect.model.Feature
import com.ag.sampleadsfirstflow.effect.model.StickerCatalog
import com.ag.sampleadsfirstflow.effect.record.ClipRecorder
import com.ag.sampleadsfirstflow.effect.tracking.Finger
import com.ag.sampleadsfirstflow.effect.tracking.HandFrame
import com.ag.sampleadsfirstflow.effect.tracking.HandGeometry
import com.ag.sampleadsfirstflow.effect.tracking.HandPose
import com.ag.sampleadsfirstflow.effect.tracking.LandmarkMapper
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the parts that need a real GPU, codec and the hand model. */
@RunWith(AndroidJUnit4::class)
class EffectPipelineTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun modelFindsBothHandsAndTheyFormAFrame() {
        val picture = BitmapFactory.decodeResource(context.resources, R.drawable.img_hands)
        val opaque = Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
        Canvas(opaque).apply { drawColor(Color.rgb(40, 60, 90)); drawBitmap(picture, 0f, 0f, null) }
        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(HandDetector.MODEL).build()).setNumHands(2).build()
        val hands = HandLandmarker.createFromOptions(context, options).use { it.detect(BitmapImageBuilder(opaque).build()).toRawHands() }
        assertEquals(2, hands.size)

        val aspect = opaque.width.toFloat() / opaque.height
        val mapper = LandmarkMapper(aspect, aspect, mirrored = false)
        val poses = hands.map { hand -> HandPose(List(HandPose.LANDMARK_COUNT) { mapper.map(hand.coordinates[it * 2], hand.coordinates[it * 2 + 1]) }) }
        poses.forEach { assertEquals(Finger.entries.toSet(), HandGeometry.extendedFingers(it)) }
        assertEquals(4, HandFrame.polygon(poses)?.size)
    }

    @Test
    fun everyEffectChangesThePicture() = withGl { _, _ ->
        val scene = DemoScene(context, 160, 160)
        val choices = Feature.entries.flatMap(EffectCatalog::effects).map(EffectChoice::of) + StickerCatalog(context).sets.first()
        val seen = HashMap<Feature, MutableSet<Int>>()
        for (choice in choices) {
            scene.setChoice(choice)
            scene.draw(DemoScene.THUMBNAIL_SECONDS)
            val bitmap = scene.readBitmap()
            val pixels = IntArray(160 * 160).also { bitmap.getPixels(it, 0, 160, 0, 0, 160, 160) }
            assertTrue("${choice.id} is blank", pixels.toSet().size > 100)
            assertTrue("${choice.feature}/${choice.id} looks like another effect", seen.getOrPut(choice.feature) { mutableSetOf() }.add(pixels.contentHashCode()))
        }
        scene.release()
    }

    @Test
    fun recordedClipHasPictureAndSoundAndTakesMusic() {
        val clip = File(context.cacheDir, "pipeline_test.mp4")
        val mixed = File(context.cacheDir, "pipeline_test_music.mp4")
        try {
            record(clip)
            assertClip(clip, 2_000)
            val progress = mutableListOf<Float>()
            MusicMuxer(context).addMusic(clip, MusicCatalog(context).songs.first().asset, mixed) { progress += it }
            assertClip(mixed, 2_000)
            assertTrue(progress.zipWithNext().all { (a, b) -> a <= b })
            assertEquals(1f, progress.last(), 0.01f)
            assertTrue("clip without microphone is not silent", loudness(clip) < 5)
            assertTrue("mixed clip has no music", loudness(mixed) > 200)
        } finally {
            clip.delete()
            mixed.delete()
        }
    }

    /** About 2 s of picture with a 1 s pause in between, which must not be part of the result. */
    private fun record(file: File) = withGl { egl, offscreen ->
        val scene = DemoScene(context, 720, 1280)
        scene.setChoice(EffectChoice.of(EffectCatalog.effects(Feature.HAND_TRACKING).first()))
        val recorder = ClipRecorder.create(file, 720, 1280, useMic = false)
        val surface = egl.createWindowSurface(recorder.inputSurface)
        recorder.start()
        fun film(untilMs: Long) {
            while (recorder.elapsedMs < untilMs) {
                val time = recorder.nextFrameTimeNs() ?: continue
                scene.draw(time / 1e9f)
                egl.makeCurrent(surface)
                scene.present()
                egl.setPresentationTime(surface, time)
                egl.swap(surface)
                Thread.sleep(15)
            }
        }
        film(1_000)
        recorder.pause()
        Thread.sleep(1_000)
        recorder.resume()
        film(2_000)
        egl.makeCurrent(offscreen)
        egl.destroySurface(surface)
        assertNotNull(recorder.stop())
        scene.release()
    }

    private fun assertClip(file: File, expectedMs: Long) {
        val extractor = MediaExtractor().apply { setDataSource(file.path) }
        val types = List(extractor.trackCount) { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.substringBefore('/') }
        extractor.release()
        assertEquals(setOf("video", "audio"), types.toSet())
        val retriever = MediaMetadataRetriever().apply { setDataSource(file.path) }
        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong()
        assertNotNull(retriever.getFrameAtTime(500_000))
        retriever.release()
        assertTrue("duration $duration", abs(duration - expectedMs) < 350)
    }

    /** Mean absolute sample value of the decoded sound. */
    private fun loudness(file: File): Double = MusicMuxer(context).readSound(file)!!.map { abs(it.toInt()) }.average()

    private fun withGl(block: (EglCore, android.opengl.EGLSurface) -> Unit) {
        val egl = EglCore()
        val surface = egl.createOffscreenSurface()
        egl.makeCurrent(surface)
        try {
            block(egl, surface)
        } finally {
            egl.destroySurface(surface)
            egl.release()
        }
    }
}
