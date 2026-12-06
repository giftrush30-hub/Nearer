package com.nearer.app

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real GLES2 pixel fixtures for the actor appearance shader.
 *
 * These tests run on an Android device/emulator with an EGL implementation. JVM reference tests
 * remain useful, but they cannot prove that the native shader compiles or produces matching pixels.
 */
@RunWith(AndroidJUnit4::class)
class StudioFilamentActorAppearanceGlesInstrumentedTest {

    @Test
    fun allSevenBlendModesMatchTheStraightAlphaReference() = withGlContext {
        val compositor = StudioFilamentActorAppearanceGlCompositor(1, 1)
        val actorTexture = texture(1, 1, byteArrayOf(64, 32, 96, 128.toByte()))
        try {
            val backdropBytes = byteArrayOf(64, 128.toByte(), 192.toByte(), 255.toByte())
            val backdrop = StudioRgba(64f / 255f, 128f / 255f, 192f / 255f, 1f)
            // The texture stores premultiplied RGB; the CPU oracle receives straight RGB.
            val actorStraight = StudioRgba(0.5f, 0.25f, 0.75f, 128f / 255f)
            StudioVisualBlendMode.values().forEach { mode ->
                clear(backdropBytes)
                val actor = movieActor(opacity = 0.75f, blendMode = mode)
                compositor.composite(actorTexture, actor)
                val actual = readPixel()
                val expected = StudioFilamentActorCompositeReference.composite(
                    backdrop = backdrop,
                    actor = actorStraight,
                    opacity = 0.75f,
                    maskAlpha = 1f,
                    blendMode = mode
                )
                assertPixelNear("blend mode $mode", expected, actual, tolerance = 3)
            }
        } finally {
            compositor.close()
            GLES20.glDeleteTextures(1, intArrayOf(actorTexture), 0)
        }
    }

    @Test
    fun transparentBackdropRetainsStraightActorColourAndSourceOverAlpha() = withGlContext {
        val compositor = StudioFilamentActorAppearanceGlCompositor(1, 1)
        // Straight colour (0.5, 0.25, 0.75), alpha 0.5, stored premultiplied.
        val actorTexture = texture(1, 1, byteArrayOf(64, 32, 96, 128.toByte()))
        try {
            clear(byteArrayOf(0, 0, 0, 0))
            compositor.composite(
                actorTexture,
                movieActor(opacity = 0.5f, blendMode = StudioVisualBlendMode.NORMAL)
            )
            val actual = readPixel()
            val expected = StudioRgba(0.5f, 0.25f, 0.75f, 0.25f)
            assertPixelNear("transparent backdrop", expected, actual, tolerance = 3)
        } finally {
            compositor.close()
            GLES20.glDeleteTextures(1, intArrayOf(actorTexture), 0)
        }
    }

    @Test
    fun featheredMaskProducesSoftEdgeAndFullCoverageAtItsCentre() = withGlContext {
        val compositor = StudioFilamentActorAppearanceGlCompositor(3, 1)
        val actorTexture = texture(
            3, 1,
            byteArrayOf(
                255.toByte(), 0, 0, 255.toByte(),
                255.toByte(), 0, 0, 255.toByte(),
                255.toByte(), 0, 0, 255.toByte()
            )
        )
        try {
            clear(byteArrayOf(0, 0, 0, 255.toByte()))
            val actor = movieActor(1f, StudioVisualBlendMode.NORMAL).copy(
                mask = StudioFilamentActorMask(
                    enabled = true,
                    centerX = 0.5f,
                    centerY = 0.5f,
                    radiusX = 0.5f,
                    radiusY = 1f,
                    feather = 0.5f
                )
            )
            compositor.composite(actorTexture, actor)
            val edge = readPixel(0)
            val centre = readPixel(1)
            assertTrue("The mask centre should retain full actor coverage.", centre[0] >= 245)
            assertTrue("The feathered edge should be partially covered.", edge[0] in 80..240)
            assertEquals(255, edge[3])
        } finally {
            compositor.close()
            GLES20.glDeleteTextures(1, intArrayOf(actorTexture), 0)
        }
    }

    @Test
    fun zeroMaskCoverageLeavesTheBackdropUnchanged() = withGlContext {
        val compositor = StudioFilamentActorAppearanceGlCompositor(1, 1)
        val actorTexture = texture(1, 1, byteArrayOf(255.toByte(), 0, 0, 255.toByte()))
        try {
            val backdropBytes = byteArrayOf(40, 90, 140.toByte(), 255.toByte())
            clear(backdropBytes)
            val actor = movieActor(opacity = 1f, blendMode = StudioVisualBlendMode.NORMAL).copy(
                mask = StudioFilamentActorMask(
                    enabled = true,
                    centerX = 0f,
                    centerY = 0f,
                    radiusX = 0.05f,
                    radiusY = 0.05f,
                    feather = 0.02f
                )
            )
            compositor.composite(actorTexture, actor)
            val actual = readPixel()
            assertEquals(40, actual[0])
            assertEquals(90, actual[1])
            assertEquals(140, actual[2])
            assertEquals(255, actual[3])
        } finally {
            compositor.close()
            GLES20.glDeleteTextures(1, intArrayOf(actorTexture), 0)
        }
    }

    private fun movieActor(
        opacity: Float,
        blendMode: StudioVisualBlendMode
    ) = StudioFilamentMovieActor(
        actorId = "gles-fixture",
        glbBytes = byteArrayOf(0),
        zIndex = 0,
        opacity = opacity,
        mask = StudioFilamentActorMask(),
        blendMode = blendMode
    )

    private fun texture(width: Int, height: Int, rgba: ByteArray): Int {
        require(rgba.size == width * height * 4)
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        check(ids[0] != 0) { "Could not allocate the GLES fixture texture." }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        val pixels = ByteBuffer.allocateDirect(rgba.size).order(ByteOrder.nativeOrder()).apply {
            put(rgba)
            position(0)
        }
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels
        )
        check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "Could not upload the GLES fixture texture." }
        return ids[0]
    }

    private fun clear(rgba: ByteArray) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glClearColor(
            (rgba[0].toInt() and 0xFF) / 255f,
            (rgba[1].toInt() and 0xFF) / 255f,
            (rgba[2].toInt() and 0xFF) / 255f,
            (rgba[3].toInt() and 0xFF) / 255f
        )
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
    }

    private fun readPixel(x: Int = 0): IntArray {
        GLES20.glFinish()
        val pixel = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder())
        GLES20.glReadPixels(x, 0, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixel)
        check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "Could not read the GLES fixture pixel." }
        return IntArray(4) { pixel.get(it).toInt() and 0xFF }
    }

    private fun assertPixelNear(
        label: String,
        expected: StudioRgba,
        actual: IntArray,
        tolerance: Int
    ) {
        val expectedChannels = intArrayOf(
            (expected.red.coerceIn(0f, 1f) * 255f).toInt(),
            (expected.green.coerceIn(0f, 1f) * 255f).toInt(),
            (expected.blue.coerceIn(0f, 1f) * 255f).toInt(),
            (expected.alpha.coerceIn(0f, 1f) * 255f).toInt()
        )
        expectedChannels.forEachIndexed { index, value ->
            assertTrue(
                "$label channel $index expected $value but was ${actual[index]}",
                kotlin.math.abs(value - actual[index]) <= tolerance
            )
        }
    }

    private inline fun withGlContext(block: () -> Unit) {
        val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(display != EGL14.EGL_NO_DISPLAY) { "Could not get an EGL display." }
        val major = IntArray(1)
        val minor = IntArray(1)
        check(EGL14.eglInitialize(display, major, 0, minor, 0)) { "Could not initialize EGL." }
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        try {
            val configAttributes = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            check(EGL14.eglChooseConfig(display, configAttributes, 0, configs, 0, 1, count, 0) && count[0] > 0) {
                "No RGBA8 EGL ES2 pbuffer config is available."
            }
            val config = checkNotNull(configs[0])
            context = EGL14.eglCreateContext(
                display, config, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
            )
            check(context != EGL14.EGL_NO_CONTEXT) { "Could not create the GLES2 fixture context." }
            surface = EGL14.eglCreatePbufferSurface(
                display, config,
                intArrayOf(EGL14.EGL_WIDTH, 3, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0
            )
            check(surface != EGL14.EGL_NO_SURFACE) { "Could not create the EGL fixture surface." }
            check(EGL14.eglMakeCurrent(display, surface, surface, context)) {
                "Could not make the GLES2 fixture context current."
            }
            block()
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
        }
    }
}
