package com.nearer.app

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

internal data class StudioGpuBlendPassLayer(
    val textureId: Int,
    val opacity: Float = 1f,
    val blendModeCode: Int = StudioGpuBlendModeCode.NORMAL,
    val transformationMatrix: FloatArray = IDENTITY_TRANSFORM.copyOf()
) {
    companion object {
        private val IDENTITY_TRANSFORM = FloatArray(16).apply {
            this[0] = 1f
            this[5] = 1f
            this[10] = 1f
            this[15] = 1f
        }
    }
}

/**
 * Executes the Studio two-texture blend shader as real GLES2 draw passes.
 *
 * All methods must run on one dedicated thread with this renderer's EGL context current.
 * The renderer owns two RGBA output textures and framebuffers. Input textures remain owned
 * by their producer and must be GL_TEXTURE_2D textures in the same GL context.
 *
 * This class deliberately does not adapt Media3 texture formats, wait on Media3 fences,
 * schedule callbacks, or encode output. Those responsibilities belong to the graph adapter.
 * GL state is treated as renderer-owned; use a dedicated compositor context/executor.
 */
internal class StudioGpuBlendPassRenderer : AutoCloseable {
    private data class Target(val textureId: Int, val framebufferId: Int)

    private var ownerThreadId: Long? = null
    private var width = 0
    private var height = 0
    private var program: StudioGpuBlendShaderProgram.Locations? = null
    private var targets: List<Target> = emptyList()
    private var closed = false

    val configuredWidth: Int get() = width
    val configuredHeight: Int get() = height

    private val vertices = floatBuffer(
        -1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f
    )
    private val textureCoordinates = floatBuffer(
        0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f
    )

    /** Allocate shader and ping-pong targets. Must be called with the GL context current. */
    fun initialize(outputWidth: Int, outputHeight: Int) {
        check(!closed) { "Renderer is closed." }
        check(ownerThreadId == null) { "Renderer is already initialized." }
        require(validateDimensions(outputWidth, outputHeight).isEmpty()) {
            validateDimensions(outputWidth, outputHeight).joinToString()
        }
        ownerThreadId = Thread.currentThread().id
        width = outputWidth
        height = outputHeight

        try {
            program = StudioGpuBlendShaderProgram.create()
            targets = createTargets()
            checkGl("initializing blend renderer")
        } catch (failure: Throwable) {
            releaseGlResources()
            ownerThreadId = null
            width = 0
            height = 0
            throw failure
        }
    }

    /**
     * Blend layers in caller-supplied back-to-front order.
     * Returns a renderer-owned texture ID valid until the next render or close().
     */
    fun render(layers: List<StudioGpuBlendPassLayer>): Int {
        checkThread()
        check(!closed) { "Renderer is closed." }
        val errors = validateLayers(layers, targets.map { it.textureId }.toSet())
        require(errors.isEmpty()) { errors.joinToString() }

        val shader = checkNotNull(program)
        val firstTarget = targets[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, firstTarget.framebufferId)
        GLES20.glViewport(0, 0, width, height)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        GLES20.glUseProgram(shader.program)
        GLES20.glUniform1i(shader.backdropSampler, 0)
        GLES20.glUniform1i(shader.sourceSampler, 1)

        var backdrop = firstTarget
        var output = targets[1]
        layers.forEach { layer ->
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, output.framebufferId)
            GLES20.glViewport(0, 0, width, height)

            // First preserve the complete backdrop in the destination. The second draw only
            // touches the transformed overlay quad, leaving pixels outside it unchanged.
            drawPass(
                shader, backdrop.textureId, layer.textureId,
                opacity = 0f,
                blendModeCode = StudioGpuBlendModeCode.NORMAL,
                transformationMatrix = IDENTITY_TRANSFORM
            )
            if (layer.opacity > 0f) {
                drawPass(
                    shader, backdrop.textureId, layer.textureId,
                    opacity = layer.opacity,
                    blendModeCode = layer.blendModeCode,
                    transformationMatrix = layer.transformationMatrix
                )
            }

            val previousBackdrop = backdrop
            backdrop = output
            output = if (output === targets[0]) targets[1] else targets[0]
            check(output !== previousBackdrop) { "Ping-pong target selection failed." }
        }

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glUseProgram(0)
        checkGl("finishing blend frame")
        return backdrop.textureId
    }

    /** Deletes renderer-owned GL objects. Must run on the initializing GL thread. */
    override fun close() {
        if (closed) return
        if (ownerThreadId != null) checkThread()
        releaseGlResources()
        ownerThreadId = null
        width = 0
        height = 0
        closed = true
    }

    private fun createTargets(): List<Target> {
        val maxTextureSize = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxTextureSize, 0)
        check(width <= maxTextureSize[0] && height <= maxTextureSize[0]) {
            "Requested output ${width}x${height} exceeds this device's GLES texture limit of ${maxTextureSize[0]} pixels per side."
        }
        val textureIds = IntArray(2)
        val framebufferIds = IntArray(2)
        GLES20.glGenTextures(2, textureIds, 0)
        GLES20.glGenFramebuffers(2, framebufferIds, 0)
        if (textureIds.any { it == 0 } || framebufferIds.any { it == 0 }) {
            GLES20.glDeleteFramebuffers(2, framebufferIds, 0)
            GLES20.glDeleteTextures(2, textureIds, 0)
            error("Unable to allocate Studio blend framebuffer targets.")
        }

        val created = mutableListOf<Target>()
        try {
            for (index in 0..1) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureIds[index])
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexImage2D(
                    GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
                    GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
                )
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebufferIds[index])
                GLES20.glFramebufferTexture2D(
                    GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                    GLES20.GL_TEXTURE_2D, textureIds[index], 0
                )
                val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
                check(status == GLES20.GL_FRAMEBUFFER_COMPLETE) {
                    "Studio blend framebuffer $index is incomplete: 0x${status.toString(16)}"
                }
                created += Target(textureIds[index], framebufferIds[index])
            }
            return created
        } catch (failure: Throwable) {
            GLES20.glDeleteFramebuffers(2, framebufferIds, 0)
            GLES20.glDeleteTextures(2, textureIds, 0)
            throw failure
        } finally {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        }
    }

    private fun drawPass(
        shader: StudioGpuBlendShaderProgram.Locations,
        backdropTextureId: Int,
        sourceTextureId: Int,
        opacity: Float,
        blendModeCode: Int,
        transformationMatrix: FloatArray
    ) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, backdropTextureId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sourceTextureId)
        GLES20.glUniform1f(shader.opacity, opacity)
        GLES20.glUniform1i(shader.blendMode, blendModeCode)
        GLES20.glUniformMatrix4fv(shader.transformationMatrix, 1, false, transformationMatrix, 0)

        vertices.position(0)
        textureCoordinates.position(0)
        GLES20.glEnableVertexAttribArray(shader.position)
        GLES20.glEnableVertexAttribArray(shader.texCoord)
        GLES20.glVertexAttribPointer(shader.position, 2, GLES20.GL_FLOAT, false, 0, vertices)
        GLES20.glVertexAttribPointer(shader.texCoord, 2, GLES20.GL_FLOAT, false, 0, textureCoordinates)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(shader.position)
        GLES20.glDisableVertexAttribArray(shader.texCoord)
        checkGl("drawing blend pass")
    }

    private fun validateLayers(
        layers: List<StudioGpuBlendPassLayer>,
        internalTextureIds: Set<Int>
    ): List<String> {
        val errors = mutableListOf<String>()
        if (layers.isEmpty()) errors += "At least one source layer is required."
        if (layers.size > StudioGpuBlendPlanner.MAX_SIMULTANEOUS_LAYERS) {
            errors += "At most 8 source layers can be rendered in one blend batch."
        }
        layers.forEachIndexed { index, layer ->
            if (layer.textureId <= 0) errors += "Layer $index has an invalid GL texture ID."
            if (layer.textureId in internalTextureIds) errors += "Layer $index aliases a renderer-owned output texture (feedback loop)."
            if (!layer.opacity.isFinite() || layer.opacity < 0f) errors += "Layer $index opacity must be finite and non-negative."
            if (layer.blendModeCode !in StudioGpuBlendShaderProgram.MODE_NORMAL..StudioGpuBlendShaderProgram.MODE_LIGHTEN) {
                errors += "Layer $index has an unsupported blend mode code."
            }
            if (layer.transformationMatrix.size != 16 || layer.transformationMatrix.any { !it.isFinite() }) {
                errors += "Layer $index has an invalid 4x4 transformation matrix."
            }
        }
        return errors
    }

    private fun checkThread() {
        check(ownerThreadId == Thread.currentThread().id) {
            "Studio GPU renderer must only be accessed from its initializing GL thread."
        }
    }

    private fun releaseGlResources() {
        targets.forEach { target ->
            GLES20.glDeleteFramebuffers(1, intArrayOf(target.framebufferId), 0)
            GLES20.glDeleteTextures(1, intArrayOf(target.textureId), 0)
        }
        targets = emptyList()
        program?.let(StudioGpuBlendShaderProgram::delete)
        program = null
    }

    private fun checkGl(operation: String) {
        val errors = mutableListOf<Int>()
        var remainingChecks = 16
        while (remainingChecks-- > 0) {
            val error = GLES20.glGetError()
            if (error == GLES20.GL_NO_ERROR) break
            errors += error
        }
        check(errors.isEmpty()) {
            "GLES error while $operation: ${errors.joinToString { "0x${it.toString(16)}" }}"
        }
    }

    companion object {
        private val IDENTITY_TRANSFORM = FloatArray(16).apply {
            this[0] = 1f
            this[5] = 1f
            this[10] = 1f
            this[15] = 1f
        }

        const val MAX_PING_PONG_TARGET_BYTES: Long = 96L * 1024L * 1024L

        fun validateDimensions(width: Int, height: Int): List<String> = buildList {
            if (width <= 0 || height <= 0) add("Output dimensions must be positive.")
            else {
                val pixels = width.toLong() * height.toLong()
                if (pixels > StudioGpuBlendPlanner.MAX_PIXELS) {
                    add("Output exceeds the 16-megapixel GPU blend safety limit.")
                }
                val targetBytes = pixels * 8L // Two RGBA8888 ping-pong targets.
                if (targetBytes > MAX_PING_PONG_TARGET_BYTES) {
                    add("Two ping-pong targets would exceed the 96 MiB GPU allocation budget.")
                }
            }
        }

        fun validateLayerInputs(layers: List<StudioGpuBlendPassLayer>): List<String> {
            val errors = mutableListOf<String>()
            if (layers.isEmpty()) errors += "At least one source layer is required."
            if (layers.size > StudioGpuBlendPlanner.MAX_SIMULTANEOUS_LAYERS) {
                errors += "At most 8 source layers can be rendered in one blend batch."
            }
            layers.forEachIndexed { index, layer ->
                if (layer.textureId <= 0) errors += "Layer $index has an invalid GL texture ID."
                if (!layer.opacity.isFinite() || layer.opacity < 0f) errors += "Layer $index opacity must be finite and non-negative."
                if (layer.blendModeCode !in StudioGpuBlendShaderProgram.MODE_NORMAL..StudioGpuBlendShaderProgram.MODE_LIGHTEN) {
                    errors += "Layer $index has an unsupported blend mode code."
                }
                if (layer.transformationMatrix.size != 16 || layer.transformationMatrix.any { !it.isFinite() }) {
                    errors += "Layer $index has an invalid 4x4 transformation matrix."
                }
            }
            return errors
        }

        private fun floatBuffer(vararg values: Float): FloatBuffer =
            ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(values)
                position(0)
            }
    }
}
