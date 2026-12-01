package com.nearer.app

import android.opengl.GLES20

/**
 * GLES 2.0 two-texture blend pass used by the Studio ping-pong compositor.
 *
 * Inputs must be normalized RGBA GL_TEXTURE_2D textures in the same output coordinate
 * space. The caller owns the GL context, framebuffer, texture units, viewport, draw call,
 * synchronization and texture lifetime. This class only compiles/links the shared shader.
 *
 * Color channels are treated as straight-alpha, matching StudioGpuBlendReference.
 */
internal object StudioGpuBlendShaderProgram {
    const val MODE_NORMAL = 0
    const val MODE_ADD = 1
    const val MODE_MULTIPLY = 2
    const val MODE_SCREEN = 3
    const val MODE_OVERLAY = 4
    const val MODE_DARKEN = 5
    const val MODE_LIGHTEN = 6

    const val VERTEX_SHADER = """
        attribute vec4 aPosition;
        attribute vec2 aTexCoord;
        varying vec2 vTexCoord;
        uniform mat4 uTransformationMatrix;
        void main() {
            gl_Position = uTransformationMatrix * aPosition;
            vTexCoord = aTexCoord;
        }
    """

    const val FRAGMENT_SHADER = """
        precision mediump float;
        precision mediump int;
        varying vec2 vTexCoord;
        uniform sampler2D uBackdrop;
        uniform sampler2D uSource;
        uniform float uOpacity;
        uniform int uBlendMode;

        float blendChannel(float backdrop, float source, int mode) {
            if (mode == 1) return min(backdrop + source, 1.0);
            if (mode == 2) return backdrop * source;
            if (mode == 3) return 1.0 - (1.0 - backdrop) * (1.0 - source);
            if (mode == 4) {
                if (backdrop <= 0.5) return 2.0 * backdrop * source;
                return 1.0 - 2.0 * (1.0 - backdrop) * (1.0 - source);
            }
            if (mode == 5) return min(backdrop, source);
            if (mode == 6) return max(backdrop, source);
            return source;
        }

        void main() {
            vec4 backdrop = texture2D(uBackdrop, vTexCoord);
            vec4 source = texture2D(uSource, vTexCoord);
            float sourceAlpha = source.a * clamp(uOpacity, 0.0, 1.0);
            float backdropAlpha = backdrop.a;
            float outputAlpha = sourceAlpha + backdropAlpha * (1.0 - sourceAlpha);

            if (outputAlpha <= 0.00001) {
                gl_FragColor = vec4(0.0);
                return;
            }

            vec3 blended = vec3(
                blendChannel(backdrop.r, source.r, uBlendMode),
                blendChannel(backdrop.g, source.g, uBlendMode),
                blendChannel(backdrop.b, source.b, uBlendMode)
            );
            vec3 premultiplied =
                (1.0 - sourceAlpha) * backdropAlpha * backdrop.rgb +
                (1.0 - backdropAlpha) * sourceAlpha * source.rgb +
                sourceAlpha * backdropAlpha * blended;
            gl_FragColor = vec4(clamp(premultiplied / outputAlpha, 0.0, 1.0),
                                clamp(outputAlpha, 0.0, 1.0));
        }
    """

    data class Locations(
        val program: Int,
        val position: Int,
        val texCoord: Int,
        val backdropSampler: Int,
        val sourceSampler: Int,
        val opacity: Int,
        val blendMode: Int,
        val transformationMatrix: Int
    )

    /** Must be called with the compositor's GLES context current. */
    fun create(): Locations {
        val vertex = compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fragment = try {
            compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        } catch (failure: Throwable) {
            GLES20.glDeleteShader(vertex)
            throw failure
        }

        val program = GLES20.glCreateProgram()
        if (program == 0) {
            GLES20.glDeleteShader(vertex)
            GLES20.glDeleteShader(fragment)
            error("Unable to allocate Studio blend shader program.")
        }
        GLES20.glAttachShader(program, vertex)
        GLES20.glAttachShader(program, fragment)
        GLES20.glLinkProgram(program)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        val log = GLES20.glGetProgramInfoLog(program)
        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragment)
        if (status[0] != GLES20.GL_TRUE) {
            GLES20.glDeleteProgram(program)
            error("Studio blend shader link failed: $log")
        }

        val locations = Locations(
            program = program,
            position = GLES20.glGetAttribLocation(program, "aPosition"),
            texCoord = GLES20.glGetAttribLocation(program, "aTexCoord"),
            backdropSampler = GLES20.glGetUniformLocation(program, "uBackdrop"),
            sourceSampler = GLES20.glGetUniformLocation(program, "uSource"),
            opacity = GLES20.glGetUniformLocation(program, "uOpacity"),
            blendMode = GLES20.glGetUniformLocation(program, "uBlendMode"),
            transformationMatrix = GLES20.glGetUniformLocation(program, "uTransformationMatrix")
        )
        require(locations.position >= 0 && locations.texCoord >= 0 &&
            locations.backdropSampler >= 0 && locations.sourceSampler >= 0 &&
            locations.opacity >= 0 && locations.blendMode >= 0 &&
            locations.transformationMatrix >= 0) {
            GLES20.glDeleteProgram(program)
            "Studio blend shader is missing a required attribute or uniform."
        }
        return locations
    }

    /** Must be called with the same GLES context current that created [locations]. */
    fun delete(locations: Locations) {
        if (locations.program != 0) GLES20.glDeleteProgram(locations.program)
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        if (shader == 0) error("Unable to allocate Studio blend shader.")
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] != GLES20.GL_TRUE) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error("Studio blend shader compilation failed: $log")
        }
        return shader
    }
}
