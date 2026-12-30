package com.ag.sampleadsfirstflow.effect.gl

import android.graphics.Bitmap
import android.opengl.GLES11Ext
import android.opengl.GLES20
import com.ag.sampleadsfirstflow.effect.model.EffectSpec
import com.ag.sampleadsfirstflow.effect.model.Feature
import com.ag.sampleadsfirstflow.effect.tracking.CosmicSpell
import com.ag.sampleadsfirstflow.effect.tracking.HandFrame
import com.ag.sampleadsfirstflow.effect.tracking.SpritePlacement
import com.ag.sampleadsfirstflow.effect.tracking.Vec2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws one scene: background (camera or still image), then an effect or sprites on top. The result
 * stays in a texture so the same frame can go to the screen, the video encoder and a photo.
 *
 * Every method must run on the thread that owns the GL context.
 */
class EffectRenderer(val width: Int, val height: Int) {
    val aspect = width.toFloat() / height

    private var background = RenderTarget(width, height)
    private var output = RenderTarget(width, height)
    private val cameraProgram by lazy { GlProgram(Shaders.VERTEX, Shaders.CAMERA) }
    private val imageProgram by lazy { GlProgram(Shaders.VERTEX, Shaders.IMAGE) }
    private val copyProgram by lazy { GlProgram(Shaders.VERTEX, Shaders.COPY) }
    private val spriteProgram by lazy { GlProgram(Shaders.SPRITE_VERTEX, Shaders.SPRITE) }
    private val cosmicProgram by lazy { GlProgram(Shaders.VERTEX, Shaders.COSMIC) }
    private val framePrograms = HashMap<Int, GlProgram>()
    private var sprites: List<Int> = emptyList()

    /** [imageAspect] is the aspect ratio of the upright camera image. */
    fun drawCamera(texture: Int, matrix: FloatArray, imageAspect: Float) {
        background.bind()
        cameraProgram.use()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texture)
        cameraProgram.set("uTexture", 0)
        GLES20.glUniformMatrix4fv(cameraProgram.uniform("uTexMatrix"), 1, false, matrix, 0)
        setVisible(cameraProgram, imageAspect)
        cameraProgram.drawQuad()
        copyToOutput()
    }

    fun drawImage(texture: Int, imageAspect: Float) {
        background.bind()
        imageProgram.use()
        bindTexture(texture)
        imageProgram.set("uTexture", 0)
        setVisible(imageProgram, imageAspect)
        imageProgram.drawQuad()
        copyToOutput()
    }

    /** [polygon] uses scene space; [intensity] fades the frame in and out. */
    fun drawFrameEffect(effect: EffectSpec, polygon: List<Vec2>, intensity: Float, timeSeconds: Float) {
        if (polygon.size < 3 || intensity <= 0f) return
        val points = polygon.take(HandFrame.MAX_POINTS)
        val center = points.reduce(Vec2::plus) * (1f / points.size)
        val index = effect.shaderIndex.mod(Shaders.effectCount)
        val program = framePrograms.getOrPut(index) { GlProgram(Shaders.VERTEX, Shaders.frameEffect(index)) }
        output.bind()
        program.use()
        bindTexture(background.texture)
        program.set("uTexture", 0)
        program.set("uTime", timeSeconds)
        program.set("uAspect", aspect)
        setPoints(program, "uPoints", points)
        // GLSL ES 2.0 cannot index by i + 1 on every device, so the end of each edge is its own array.
        setPoints(program, "uNextPoints", points.drop(1) + points.first())
        program.set("uPointCount", points.size)
        program.set("uCenterUv", center.x / aspect, center.y)
        program.set("uIntensity", intensity)
        program.set("uReverse", if (effect.feature == Feature.REVERSE) 1f else 0f)
        program.setColor("uColor", effect.colors.first())
        program.drawQuad()
    }

    fun drawCosmic(effect: EffectSpec, visual: CosmicSpell.Visual, timeSeconds: Float) {
        if (!visual.isVisible) return
        output.bind()
        cosmicProgram.use()
        bindTexture(background.texture)
        cosmicProgram.set("uTexture", 0)
        cosmicProgram.set("uTime", timeSeconds)
        cosmicProgram.set("uAspect", aspect)
        val radius = visual.orbRadius
        cosmicProgram.set("uFirst", visual.first.x, visual.first.y, radius, visual.firstAlpha)
        cosmicProgram.set("uSecond", visual.second.x, visual.second.y, radius, visual.secondAlpha)
        cosmicProgram.set("uVortex", visual.vortex.x, visual.vortex.y, radius * 1.7f * visual.vortexScale, visual.vortexAlpha)
        cosmicProgram.set("uBurst", visual.burst.x, visual.burst.y, visual.burstProgress, 0f)
        cosmicProgram.setColor("uFirstColor", effect.colors[0])
        cosmicProgram.setColor("uSecondColor", effect.colors[1])
        cosmicProgram.setColor("uVortexColor", effect.colors[2])
        cosmicProgram.drawQuad()
    }

    fun setSprites(bitmaps: List<Bitmap>) {
        sprites.forEach(GlTextures::delete)
        sprites = bitmaps.map(GlTextures::fromBitmap)
    }

    fun drawSprites(placements: List<SpritePlacement>, alpha: Float = 1f) {
        if (sprites.isEmpty() || alpha <= 0f) return
        output.bind()
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        spriteProgram.use()
        spriteProgram.set("uTexture", 0)
        spriteProgram.set("uAspect", aspect)
        spriteProgram.set("uAlpha", alpha)
        placements.forEachIndexed { i, sprite ->
            bindTexture(sprites[i % sprites.size])
            spriteProgram.set("uRect", sprite.center.x, sprite.center.y, sprite.size, sprite.size)
            spriteProgram.set("uRotation", cos(sprite.rotation), sin(sprite.rotation))
            spriteProgram.drawQuad()
        }
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    /** Copies the finished scene to the current EGL surface. */
    fun present(surfaceWidth: Int, surfaceHeight: Int) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        copy(output.texture)
    }

    fun readBitmap(): Bitmap = output.readBitmap()

    fun release() {
        setSprites(emptyList())
        background.release()
        output.release()
    }

    private fun setPoints(program: GlProgram, name: String, points: List<Vec2>) {
        val flat = FloatArray(HandFrame.MAX_POINTS * 2)
        points.forEachIndexed { i, p -> flat[i * 2] = p.x; flat[i * 2 + 1] = p.y }
        GLES20.glUniform2fv(program.uniform(name), HandFrame.MAX_POINTS, flat, 0)
    }

    private fun copyToOutput() {
        output.bind()
        copy(background.texture)
    }

    private fun copy(texture: Int) {
        copyProgram.use()
        bindTexture(texture)
        copyProgram.set("uTexture", 0)
        copyProgram.drawQuad()
    }

    private fun bindTexture(texture: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
    }

    /** Centre-crop: the part of the image that fits the scene. */
    private fun setVisible(program: GlProgram, imageAspect: Float) = program.set(
        "uVisible",
        (aspect / imageAspect).coerceAtMost(1f),
        (imageAspect / aspect).coerceAtMost(1f),
    )
}
