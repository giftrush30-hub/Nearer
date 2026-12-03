package com.nearer.app

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.Size
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * A locally loaded, AI-free 3D scene composited over the final Media3 composition.
 *
 * The effect is deliberately an SDR RGBA8 path. HDR input is rejected rather than silently
 * tone-mapped or clipped. Models are supplied as local GLB bytes and never leave the device.
 */
internal data class StudioFilamentMovieScene(
    val durationMs: Long,
    val frameRate: Int,
    val actors: List<StudioFilamentMovieActor>,
    val animationTracks: List<Studio3DAnimationExportTrack> = emptyList()
) {
    init {
        require(actors.size in 1..MAX_COMPOSITED_ACTORS) {
            "A movie scene supports 1..$MAX_COMPOSITED_ACTORS 3D actors plus the base video layer."
        }
        val actorErrors = StudioFilamentMultiActorFramePolicy.validate(1, 1, actors)
        require(actorErrors.isEmpty()) { actorErrors.joinToString(" ") }
        val invalidActorWindows = actors.filter { actor ->
            actor.timelineStartMs < 0L || actor.timelineEndMs <= actor.timelineStartMs ||
                (actor.timelineEndMs != Long.MAX_VALUE && actor.timelineEndMs > durationMs)
        }
        require(invalidActorWindows.isEmpty()) {
            "Every 3D actor timeline window must be positive and fit inside the movie."
        }
        val unknownTrackActors = animationTracks.map { it.actorId }.toSet() - actors.map { it.actorId }.toSet()
        require(unknownTrackActors.isEmpty()) {
            "Animation tracks reference actors that are not loaded: ${unknownTrackActors.sorted().joinToString()}"
        }
        val compilation = Studio3DAnimationExportPlan.compile(durationMs, frameRate, animationTracks)
        require(compilation.isValid) { compilation.errors.joinToString(" ") }
    }

    internal fun compilePlan(): Studio3DAnimationExportPlan =
        requireNotNull(Studio3DAnimationExportPlan.compile(durationMs, frameRate, animationTracks).plan)

    companion object {
        // The GLES compositor accepts at most eight layers; one is reserved for the video frame.
        const val MAX_COMPOSITED_ACTORS = 7
    }
}

/** Maps composition presentation timestamps to the deterministic 3D animation clock. */
internal object StudioFilamentMovieFrameClock {
    fun frameIndexFor(presentationTimeUs: Long, durationMs: Long, frameRate: Int): Int {
        require(presentationTimeUs >= 0L)
        require(durationMs in 1L..Studio3DAnimationExportPlan.MAX_DURATION_MS)
        require(frameRate in Studio3DAnimationExportPlan.MIN_FRAME_RATE..Studio3DAnimationExportPlan.MAX_FRAME_RATE)
        val frameCount = ((durationMs * frameRate + 999L) / 1_000L).toInt()
        val boundedPtsUs = presentationTimeUs.coerceAtMost(durationMs * 1_000L)
        val requested = ((boundedPtsUs * frameRate.toLong() + 500_000L) / 1_000_000L).coerceAtLeast(0L)
        return requested.coerceAtMost((frameCount - 1).toLong()).toInt()
    }
}

/**
 * Media3 GlEffect that renders the 3D actors at each input frame's exact composition timestamp.
 * Apply this at Composition level so it runs after all clip/background layers have been composed.
 */
@androidx.media3.common.util.UnstableApi
internal class StudioFilamentMovieGlEffect(
    private val scene: StudioFilamentMovieScene
) : GlEffect {
    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        if (useHdr) {
            throw VideoFrameProcessingException(
                "NeaRer 3D movie overlays currently require SDR input. HDR is rejected to avoid silent colour loss."
            )
        }
        return StudioFilamentMovieGlShaderProgram(scene)
    }
}

/**
 * One-frame-at-a-time GPU compositor. BaseGlShaderProgram owns Media3's bounded output texture
 * pool; Filament owns only the per-actor RGBA/depth targets. No Bitmap or CPU pixel readback.
 */
@androidx.media3.common.util.UnstableApi
private class StudioFilamentMovieGlShaderProgram(
    private val scene: StudioFilamentMovieScene
) : BaseGlShaderProgram(
    /* useHighPrecisionColorComponents= */ false,
    /* texturePoolCapacity= */ 1
) {
    private var inputWidth = 0
    private var inputHeight = 0
    private var actorRenderer: StudioFilamentMultiActorFrameRenderer? = null
    private var animationPlan: Studio3DAnimationExportPlan? = null
    private var glProgram = 0
    private var positionLocation = -1
    private var texCoordLocation = -1
    private var samplerLocation = -1
    private var opacityLocation = -1
    private var maskEnabledLocation = -1
    private var maskCenterLocation = -1
    private var maskRadiusLocation = -1
    private var maskFeatherLocation = -1

    private val vertices = floatBuffer(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
    private val textureCoordinates = floatBuffer(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        check(inputWidth > 0 && inputHeight > 0)
        // Media3 may reconfigure the same effect for a new output size after a stream change.
        actorRenderer?.close()
        actorRenderer = null
        deleteProgram()
        this.inputWidth = inputWidth
        this.inputHeight = inputHeight
        try {
            animationPlan = scene.compilePlan()
            glProgram = createCopyProgram()
            actorRenderer = StudioFilamentMultiActorFrameRenderer(
                width = inputWidth,
                height = inputHeight,
                actors = scene.actors
            )
        } catch (failure: Throwable) {
            runCatching { actorRenderer?.close() }
                .exceptionOrNull()?.let(failure::addSuppressed)
            actorRenderer = null
            deleteProgram()
            throw VideoFrameProcessingException("Could not initialize the offline 3D movie renderer.", failure)
        }
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val renderer = checkNotNull(actorRenderer) { "3D movie renderer was not configured." }
        val plan = checkNotNull(animationPlan)
        val frameIndex = StudioFilamentMovieFrameClock.frameIndexFor(
            presentationTimeUs, scene.durationMs, scene.frameRate
        )
        val scheduled = plan.frameAt(frameIndex)
        val request = Studio3DOffscreenFrameRequest(
            frameIndex = frameIndex,
            presentationTimeUs = presentationTimeUs,
            width = inputWidth,
            height = inputHeight,
            rowStrideBytes = inputWidth * Studio3DOffscreenFramePlan.BYTES_PER_PIXEL,
            rgbaByteCount = inputWidth * inputHeight * Studio3DOffscreenFramePlan.BYTES_PER_PIXEL,
            animations = scheduled.activeAnimations
        )

        var lease: StudioFilamentMultiActorFrameLease? = null
        var drawFailure: Throwable? = null
        try {
            lease = renderer.renderFrame(request)
            drawBaseVideo(inputTexId)
            lease.actors.forEach { actorFrame ->
                val actor = scene.actors.first { it.actorId == actorFrame.actorId }
                drawActor(actorFrame.textureId, actor.opacity, actor.mask, actor.blendMode)
            }
            checkGl("compositing the 3D movie frame")
        } catch (failure: Throwable) {
            drawFailure = failure
        } finally {
            if (lease != null) {
                try {
                    // The shared EGL context orders these reads after Filament's completed render.
                    // Finish before releasing the single-slot actor textures; this is conservative
                    // back-pressure, not an unbounded frame queue or a claim of maximum throughput.
                    GLES20.glFinish()
                    renderer.releaseFrame(lease)
                } catch (releaseFailure: Throwable) {
                    // Multi-actor leases retain only frames whose release failed. Retry once so
                    // a transient native cleanup error does not strand the renderer's one slot.
                    val retryFailure = runCatching { renderer.releaseFrame(lease) }.exceptionOrNull()
                    if (retryFailure != null) releaseFailure.addSuppressed(retryFailure)
                    if (drawFailure == null) drawFailure = releaseFailure
                    else drawFailure?.addSuppressed(releaseFailure)
                }
            }
        }
        drawFailure?.let { failure ->
            throw VideoFrameProcessingException(
                "The offline 3D overlay failed at ${presentationTimeUs}us.",
                failure,
                presentationTimeUs
            )
        }
    }

    private fun drawBaseVideo(textureId: Int) {
        GLES20.glDisable(GLES20.GL_BLEND)
        drawTexture(textureId)
    }

    private fun drawActor(textureId: Int, opacity: Float, mask: StudioFilamentActorMask, blendMode: StudioFilamentActorBlendMode) {
        GLES20.glEnable(GLES20.GL_BLEND)
        // All modes retain premultiplied source alpha. The base video is opaque, so multiply
        // computes src*dst + dst*(1-srcAlpha) without a framebuffer readback.
        val (sourceRgb, destinationRgb) = when (blendMode) {
            StudioFilamentActorBlendMode.NORMAL -> GLES20.GL_ONE to GLES20.GL_ONE_MINUS_SRC_ALPHA
            StudioFilamentActorBlendMode.ADDITIVE -> GLES20.GL_ONE to GLES20.GL_ONE
            StudioFilamentActorBlendMode.MULTIPLY -> GLES20.GL_DST_COLOR to GLES20.GL_ONE_MINUS_SRC_ALPHA
        }
        GLES20.glBlendFuncSeparate(sourceRgb, destinationRgb, GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        drawTexture(textureId, opacity, mask)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawTexture(textureId: Int, opacity: Float = 1f, mask: StudioFilamentActorMask = StudioFilamentActorMask()) {
        GLES20.glUseProgram(glProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(samplerLocation, 0)
        GLES20.glUniform1f(opacityLocation, opacity.coerceIn(0f, 1f))
        GLES20.glUniform1f(maskEnabledLocation, if (mask.enabled) 1f else 0f)
        GLES20.glUniform2f(maskCenterLocation, mask.centerX, mask.centerY)
        GLES20.glUniform2f(maskRadiusLocation, mask.radiusX, mask.radiusY)
        GLES20.glUniform1f(maskFeatherLocation, mask.feather)
        vertices.position(0)
        textureCoordinates.position(0)
        GLES20.glEnableVertexAttribArray(positionLocation)
        GLES20.glEnableVertexAttribArray(texCoordLocation)
        GLES20.glVertexAttribPointer(positionLocation, 2, GLES20.GL_FLOAT, false, 0, vertices)
        GLES20.glVertexAttribPointer(texCoordLocation, 2, GLES20.GL_FLOAT, false, 0, textureCoordinates)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(positionLocation)
        GLES20.glDisableVertexAttribArray(texCoordLocation)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glUseProgram(0)
    }

    override fun flush() {
        super.flush()
    }

    override fun release() {
        var failure: Throwable? = null
        try {
            actorRenderer?.close()
        } catch (caught: Throwable) {
            failure = caught
        } finally {
            actorRenderer = null
        }
        try {
            deleteProgram()
        } catch (caught: Throwable) {
            if (failure == null) failure = caught else failure?.addSuppressed(caught)
        }
        try {
            super.release()
        } catch (caught: Throwable) {
            if (failure == null) failure = caught else failure?.addSuppressed(caught)
        }
        failure?.let { throw VideoFrameProcessingException("Could not release the offline 3D movie renderer.", it) }
    }

    private fun createCopyProgram() : Int {
        val vertex = """
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = aTexCoord;
            }
        """.trimIndent()
        val fragment = """
            precision mediump float;
            uniform sampler2D uTexture;
            uniform float uOpacity;
            uniform float uMaskEnabled;
            uniform vec2 uMaskCenter;
            uniform vec2 uMaskRadius;
            uniform float uMaskFeather;
            varying vec2 vTexCoord;
            void main() {
                vec4 color = texture2D(uTexture, vTexCoord);
                if (uMaskEnabled > 0.5) {
                    vec2 normalizedPosition = (vTexCoord - uMaskCenter) / max(uMaskRadius, vec2(0.001));
                    float distanceFromCenter = length(normalizedPosition);
                    float coverage = 1.0;
                    if (uMaskFeather > 0.0001) {
                        coverage = 1.0 - smoothstep(1.0 - uMaskFeather, 1.0, distanceFromCenter);
                    } else {
                        coverage = distanceFromCenter <= 1.0 ? 1.0 : 0.0;
                    }
                    color *= coverage;
                }
                gl_FragColor = color * uOpacity;
            }
        """.trimIndent()
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, vertex)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragment)
        val program = GLES20.glCreateProgram()
        check(program != 0) { "Unable to allocate the 3D movie compositor shader." }
        GLES20.glAttachShader(program, vertexShader)
        GLES20.glAttachShader(program, fragmentShader)
        GLES20.glLinkProgram(program)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)
        check(status[0] == GLES20.GL_TRUE) {
            "Unable to link the 3D movie compositor shader: " + GLES20.glGetProgramInfoLog(program)
        }
        glProgram = program
        positionLocation = GLES20.glGetAttribLocation(program, "aPosition")
        texCoordLocation = GLES20.glGetAttribLocation(program, "aTexCoord")
        samplerLocation = GLES20.glGetUniformLocation(program, "uTexture")
        opacityLocation = GLES20.glGetUniformLocation(program, "uOpacity")
        maskEnabledLocation = GLES20.glGetUniformLocation(program, "uMaskEnabled")
        maskCenterLocation = GLES20.glGetUniformLocation(program, "uMaskCenter")
        maskRadiusLocation = GLES20.glGetUniformLocation(program, "uMaskRadius")
        maskFeatherLocation = GLES20.glGetUniformLocation(program, "uMaskFeather")
        check(positionLocation >= 0 && texCoordLocation >= 0 && samplerLocation >= 0 &&
            opacityLocation >= 0 && maskEnabledLocation >= 0 && maskCenterLocation >= 0 &&
            maskRadiusLocation >= 0 && maskFeatherLocation >= 0) {
            "The 3D movie compositor shader is missing a required input."
        }
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        check(shader != 0) { "Unable to allocate a 3D movie compositor shader stage." }
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] != GLES20.GL_TRUE) {
            val message = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error("Unable to compile the 3D movie compositor shader: $message")
        }
        return shader
    }

    private fun deleteProgram() {
        if (glProgram != 0) {
            GLES20.glDeleteProgram(glProgram)
            glProgram = 0
        }
    }

    private fun checkGl(operation: String) {
        val error = GLES20.glGetError()
        check(error == GLES20.GL_NO_ERROR) {
            "GLES error while $operation: 0x${error.toString(16)}"
        }
    }

    private fun floatBuffer(vararg values: Float): FloatBuffer =
        ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(values)
            position(0)
        }
}

/** Preserves the original composition while adding the Filament pass after all video layers. */
@androidx.media3.common.util.UnstableApi
@OptIn(androidx.media3.common.util.ExperimentalApi::class)
internal object StudioFilamentMovieCompositionEffectApplier {
    fun apply(
        composition: androidx.media3.transformer.Composition,
        scene: StudioFilamentMovieScene
    ): androidx.media3.transformer.Composition {
        val updatedEffects = appendEffects(composition.effects, scene)
        return androidx.media3.transformer.Composition.Builder(composition.sequences)
            .setVideoCompositorSettings(composition.videoCompositorSettings)
            .setEffects(updatedEffects)
            .setTransmuxAudio(composition.transmuxAudio)
            .setTransmuxVideo(false)
            .setHdrMode(composition.hdrMode)
            .experimentalSetForceAudioTrack(composition.forceAudioTrack)
            .experimentalSetRetainHdrFromUltraHdrImage(composition.retainHdrFromUltraHdrImage)
            .build()
    }

    fun appendEffects(
        originalEffects: androidx.media3.transformer.Effects,
        scene: StudioFilamentMovieScene
    ): androidx.media3.transformer.Effects =
        androidx.media3.transformer.Effects(
            originalEffects.audioProcessors,
            originalEffects.videoEffects + StudioFilamentMovieGlEffect(scene)
        )
}
