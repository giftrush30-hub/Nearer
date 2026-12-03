package com.nearer.app

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Full-screen, straight-alpha actor compositor for the Media3 output framebuffer.
 *
 * The backdrop is copied into one reusable texture before each actor pass; no per-actor render
 * textures are retained. The actor target is reused by Filament and sampled before it is reused.
 * Mask, opacity and all seven Studio blend modes are evaluated in one fragment pass.
 */
@androidx.media3.common.util.UnstableApi
internal class StudioFilamentActorAppearanceGlCompositor(
    private val width: Int,
    private val height: Int
) : AutoCloseable {
    private var program = 0
    private var backdropTexture = 0
    private var position = -1
    private var texCoord = -1
    private var actorSampler = -1
    private var backdropSampler = -1
    private var opacityLocation = -1
    private var modeLocation = -1
    private var maskEnabledLocation = -1
    private var maskCenterLocation = -1
    private var maskRadiusLocation = -1
    private var maskFeatherLocation = -1
    private var initialized = false

    private val vertices = buffer(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
    private val coordinates = buffer(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)

    init {
        require(width > 0 && height > 0)
        createResources()
    }

    fun composite(actorTextureId: Int, appearance: StudioFilamentMovieActor) {
        check(initialized) { "Actor compositor is closed." }
        require(actorTextureId != 0 && actorTextureId != backdropTexture)
        val mask = appearance.mask
        val mode = when (appearance.blendMode) {
            StudioVisualBlendMode.NORMAL -> 0
            StudioVisualBlendMode.ADD -> 1
            StudioVisualBlendMode.MULTIPLY -> 2
            StudioVisualBlendMode.SCREEN -> 3
            StudioVisualBlendMode.OVERLAY -> 4
            StudioVisualBlendMode.DARKEN -> 5
            StudioVisualBlendMode.LIGHTEN -> 6
        }

        // Media3 owns the GL context. Preserve its program, viewport, texture bindings and
        // enable flags: leaking state here can corrupt the next effect in the export chain.
        val previousProgram = IntArray(1).also { GLES20.glGetIntegerv(GLES20.GL_CURRENT_PROGRAM, it, 0) }[0]
        val previousActiveTexture = IntArray(1).also { GLES20.glGetIntegerv(GLES20.GL_ACTIVE_TEXTURE, it, 0) }[0]
        val previousViewport = IntArray(4).also { GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, it, 0) }
        val previousBlend = GLES20.glIsEnabled(GLES20.GL_BLEND)
        val previousDepth = GLES20.glIsEnabled(GLES20.GL_DEPTH_TEST)
        val previousCull = GLES20.glIsEnabled(GLES20.GL_CULL_FACE)
        val previousScissor = GLES20.glIsEnabled(GLES20.GL_SCISSOR_TEST)
        val previousPositionArray = IntArray(1).also {
            GLES20.glGetVertexAttribiv(position, GLES20.GL_VERTEX_ATTRIB_ARRAY_ENABLED, it, 0)
        }[0] != 0
        val previousTexCoordArray = IntArray(1).also {
            GLES20.glGetVertexAttribiv(texCoord, GLES20.GL_VERTEX_ATTRIB_ARRAY_ENABLED, it, 0)
        }[0] != 0
        val previousTexture0 = IntArray(1)
        val previousTexture1 = IntArray(1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glGetIntegerv(GLES20.GL_TEXTURE_BINDING_2D, previousTexture0, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glGetIntegerv(GLES20.GL_TEXTURE_BINDING_2D, previousTexture1, 0)
        try {
            // BaseGlShaderProgram has already bound its output framebuffer for this frame.
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, backdropTexture)
            GLES20.glCopyTexSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height)
            checkGl("copying the current composition backdrop")

            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
            GLES20.glViewport(0, 0, width, height)
            GLES20.glUseProgram(program)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, actorTextureId)
            GLES20.glUniform1i(actorSampler, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, backdropTexture)
            GLES20.glUniform1i(backdropSampler, 1)
            GLES20.glUniform1f(opacityLocation, appearance.opacity.coerceIn(0f, 1f))
            GLES20.glUniform1i(modeLocation, mode)
            GLES20.glUniform1i(maskEnabledLocation, if (mask.enabled) 1 else 0)
            GLES20.glUniform2f(maskCenterLocation, mask.centerX, mask.centerY)
            GLES20.glUniform2f(maskRadiusLocation, mask.radiusX, mask.radiusY)
            GLES20.glUniform1f(maskFeatherLocation, mask.feather.coerceIn(0f, 0.25f))

            vertices.position(0)
            coordinates.position(0)
            GLES20.glEnableVertexAttribArray(position)
            GLES20.glEnableVertexAttribArray(texCoord)
            GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, vertices)
            GLES20.glVertexAttribPointer(texCoord, 2, GLES20.GL_FLOAT, false, 0, coordinates)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            checkGl("compositing actor ${appearance.actorId}")
        } finally {
            if (previousPositionArray) GLES20.glEnableVertexAttribArray(position)
            else GLES20.glDisableVertexAttribArray(position)
            if (previousTexCoordArray) GLES20.glEnableVertexAttribArray(texCoord)
            else GLES20.glDisableVertexAttribArray(texCoord)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, previousTexture0[0])
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, previousTexture1[0])
            GLES20.glUseProgram(previousProgram)
            GLES20.glViewport(previousViewport[0], previousViewport[1], previousViewport[2], previousViewport[3])
            if (previousBlend) GLES20.glEnable(GLES20.GL_BLEND) else GLES20.glDisable(GLES20.GL_BLEND)
            if (previousDepth) GLES20.glEnable(GLES20.GL_DEPTH_TEST) else GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            if (previousCull) GLES20.glEnable(GLES20.GL_CULL_FACE) else GLES20.glDisable(GLES20.GL_CULL_FACE)
            if (previousScissor) GLES20.glEnable(GLES20.GL_SCISSOR_TEST) else GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
            GLES20.glActiveTexture(previousActiveTexture)
        }
    }

    override fun close() {
        if (!initialized) return
        if (program != 0) GLES20.glDeleteProgram(program)
        if (backdropTexture != 0) GLES20.glDeleteTextures(1, intArrayOf(backdropTexture), 0)
        program = 0
        backdropTexture = 0
        initialized = false
    }

    private fun createResources() {
        try {
        // Resource creation can happen while Media3 has another effect's texture bound.
        // Restore that binding and active unit instead of leaking initialization state upstream.
        val previousActiveTexture = IntArray(1).also {
            GLES20.glGetIntegerv(GLES20.GL_ACTIVE_TEXTURE, it, 0)
        }[0]
        val previousTextureBinding = IntArray(1)
        try {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glGetIntegerv(GLES20.GL_TEXTURE_BINDING_2D, previousTextureBinding, 0)
            val textures = IntArray(1)
            GLES20.glGenTextures(1, textures, 0)
            backdropTexture = textures[0]
            check(backdropTexture != 0) { "Unable to allocate actor compositor backdrop texture." }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, backdropTexture)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            checkGl("allocating actor compositor backdrop")
        } finally {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, previousTextureBinding[0])
            GLES20.glActiveTexture(previousActiveTexture)
        }

        val vertexSource = """
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() { gl_Position = aPosition; vTexCoord = aTexCoord; }
        """.trimIndent()
        val fragmentSource = """
            precision mediump float;
            uniform sampler2D uActor;
            uniform sampler2D uBackdrop;
            uniform float uOpacity;
            uniform int uMode;
            uniform int uMaskEnabled;
            uniform vec2 uMaskCenter;
            uniform vec2 uMaskRadius;
            uniform float uMaskFeather;
            varying vec2 vTexCoord;

            vec3 blendRgb(vec3 b, vec3 s) {
                if (uMode == 1) return min(vec3(1.0), b + s);
                if (uMode == 2) return b * s;
                if (uMode == 3) return vec3(1.0) - (vec3(1.0) - b) * (vec3(1.0) - s);
                if (uMode == 4) return mix(2.0 * b * s, vec3(1.0) - 2.0 * (vec3(1.0) - b) * (vec3(1.0) - s), step(vec3(0.5), b));
                if (uMode == 5) return min(b, s);
                if (uMode == 6) return max(b, s);
                return s;
            }

            void main() {
                vec4 source = texture2D(uActor, vTexCoord);
                vec4 backdrop = texture2D(uBackdrop, vTexCoord);
                float maskCoverage = 1.0;
                if (uMaskEnabled == 1) {
                    vec2 normalized = (vTexCoord - uMaskCenter) / max(uMaskRadius, vec2(0.0001));
                    float distanceFromCenter = length(normalized);
                    float feather = max(uMaskFeather, 0.0001);
                    maskCoverage = 1.0 - smoothstep(1.0 - feather, 1.0, distanceFromCenter);
                }
                // Filament transparent materials use premultiplied RGB. Convert the
                // isolated actor target back to straight RGB before applying Studio's
                // blend-mode equations, otherwise translucent edges can develop dark halos.
                vec3 sourceStraight = source.a > 0.00001
                    ? source.rgb / source.a
                    : vec3(0.0);
                float sa = clamp(source.a * uOpacity * maskCoverage, 0.0, 1.0);
                float ba = clamp(backdrop.a, 0.0, 1.0);
                float oa = sa + ba * (1.0 - sa);
                vec3 blended = blendRgb(backdrop.rgb, sourceStraight);
                vec3 premultiplied =
                    (1.0 - sa) * ba * backdrop.rgb +
                    (1.0 - ba) * sa * sourceStraight +
                    sa * ba * blended;
                vec3 rgb = oa > 0.00001 ? premultiplied / oa : vec3(0.0);
                gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), oa);
            }
        """.trimIndent()
        val vs = compile(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fs = try {
            compile(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        } catch (failure: Throwable) {
            GLES20.glDeleteShader(vs)
            throw failure
        }
        try {
            program = GLES20.glCreateProgram()
            check(program != 0) { "Unable to allocate actor compositor program." }
            GLES20.glAttachShader(program, vs)
            GLES20.glAttachShader(program, fs)
            GLES20.glLinkProgram(program)
        } finally {
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)
        }
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        check(status[0] == GLES20.GL_TRUE) {
            "Unable to link actor compositor: ${GLES20.glGetProgramInfoLog(program)}"
        }
        position = GLES20.glGetAttribLocation(program, "aPosition")
        texCoord = GLES20.glGetAttribLocation(program, "aTexCoord")
        actorSampler = GLES20.glGetUniformLocation(program, "uActor")
        backdropSampler = GLES20.glGetUniformLocation(program, "uBackdrop")
        opacityLocation = GLES20.glGetUniformLocation(program, "uOpacity")
        modeLocation = GLES20.glGetUniformLocation(program, "uMode")
        maskEnabledLocation = GLES20.glGetUniformLocation(program, "uMaskEnabled")
        maskCenterLocation = GLES20.glGetUniformLocation(program, "uMaskCenter")
        maskRadiusLocation = GLES20.glGetUniformLocation(program, "uMaskRadius")
        maskFeatherLocation = GLES20.glGetUniformLocation(program, "uMaskFeather")
        check(position >= 0 && texCoord >= 0 && actorSampler >= 0 && backdropSampler >= 0 &&
            opacityLocation >= 0 && modeLocation >= 0 && maskEnabledLocation >= 0 &&
            maskCenterLocation >= 0 && maskRadiusLocation >= 0 && maskFeatherLocation >= 0) {
            "Actor compositor shader is missing a required input."
        }
        initialized = true
        checkGl("initializing actor compositor")
        } catch (failure: Throwable) {
            // configure() cannot call close() when this constructor fails. Release every
            // partially-created GL object here so repeated export attempts do not leak GPU memory.
            if (program != 0) GLES20.glDeleteProgram(program)
            if (backdropTexture != 0) GLES20.glDeleteTextures(1, intArrayOf(backdropTexture), 0)
            program = 0
            backdropTexture = 0
            initialized = false
            throw failure
        }
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        check(shader != 0) { "Unable to allocate actor compositor shader stage." }
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] != GLES20.GL_TRUE) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error("Unable to compile actor compositor shader: $log")
        }
        return shader
    }

    private fun checkGl(operation: String) {
        val error = GLES20.glGetError()
        check(error == GLES20.GL_NO_ERROR) { "GLES error while $operation: 0x${error.toString(16)}" }
    }

    private fun buffer(vararg values: Float): FloatBuffer =
        ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(values)
            position(0)
        }
}
