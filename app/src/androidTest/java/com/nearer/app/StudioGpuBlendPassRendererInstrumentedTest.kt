package com.nearer.app

import android.app.ActivityManager
import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLES30
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assume.assumeTrue

/**
 * Real-GPU pixel smoke test. Run on a physical GLES 3 device; this is deliberately not
 * part of emulator smoke testing because emulator GL drivers are not the target acceptance.
 */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class StudioGpuBlendPassRendererInstrumentedTest {
    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var surface: EGLSurface = EGL14.EGL_NO_SURFACE

    @Before
    fun createGles3Context() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        assumeTrue(
            "A physical GLES 3.0 device is required for the custom compositor test.",
            activityManager.deviceConfigurationInfo.reqGlEsVersion >= 0x00030000
        )

        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        assertTrue(display != EGL14.EGL_NO_DISPLAY)
        val versions = IntArray(2)
        assertTrue(EGL14.eglInitialize(display, versions, 0, versions, 1))

        val configAttributes = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val configCount = IntArray(1)
        assertTrue(EGL14.eglChooseConfig(display, configAttributes, 0, configs, 0, 1, configCount, 0))
        assertTrue(configCount[0] > 0)
        val config = checkNotNull(configs[0])

        context = EGL14.eglCreateContext(
            display,
            config,
            EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE),
            0
        )
        assertTrue(context != EGL14.EGL_NO_CONTEXT)

        surface = EGL14.eglCreatePbufferSurface(
            display,
            config,
            intArrayOf(EGL14.EGL_WIDTH, 16, EGL14.EGL_HEIGHT, 16, EGL14.EGL_NONE),
            0
        )
        assertTrue(surface != EGL14.EGL_NO_SURFACE)
        assertTrue(EGL14.eglMakeCurrent(display, surface, surface, context))
    }

    @Test
    fun sourceOverBlendProducesExpectedHalfRedHalfBluePixel() {
        val backgroundTexture = createSolidTexture(0, 0, 255, 255)
        val foregroundTexture = createSolidTexture(255, 0, 0, 255)
        val framebuffer = IntArray(1)
        val renderer = StudioGpuBlendPassRenderer()
        try {
            renderer.initialize(16, 16)
            val outputTexture = renderer.render(
                listOf(
                    StudioGpuBlendPassLayer(textureId = backgroundTexture),
                    StudioGpuBlendPassLayer(textureId = foregroundTexture, opacity = 0.5f)
                )
            )

            GLES20.glGenFramebuffers(1, framebuffer, 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer[0])
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER,
                GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D,
                outputTexture,
                0
            )
            assertEquals(
                GLES20.GL_FRAMEBUFFER_COMPLETE,
                GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            )

            val pixel = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder())
            GLES30.glFinish()
            GLES20.glReadPixels(8, 8, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixel)
            val red = pixel.get(0).toInt() and 0xff
            val green = pixel.get(1).toInt() and 0xff
            val blue = pixel.get(2).toInt() and 0xff
            val alpha = pixel.get(3).toInt() and 0xff

            assertTrue("red channel should be blended near 50%, was $red", red in 110..145)
            assertTrue("green channel should remain near zero, was $green", green <= 12)
            assertTrue("blue channel should be blended near 50%, was $blue", blue in 110..145)
            assertTrue("output should remain opaque, was $alpha", alpha >= 240)
        } finally {
            renderer.close()
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            if (framebuffer[0] != 0) GLES20.glDeleteFramebuffers(1, framebuffer, 0)
            GLES20.glDeleteTextures(2, intArrayOf(backgroundTexture, foregroundTexture), 0)
        }
    }

    @After
    fun destroyGles3Context() {
        if (display != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(
                display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT
            )
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
        }
        display = EGL14.EGL_NO_DISPLAY
        context = EGL14.EGL_NO_CONTEXT
        surface = EGL14.EGL_NO_SURFACE
    }

    private fun createSolidTexture(red: Int, green: Int, blue: Int, alpha: Int): Int {
        val pixels = ByteBuffer.allocateDirect(16 * 16 * 4).order(ByteOrder.nativeOrder())
        repeat(16 * 16) {
            pixels.put(red.toByte())
            pixels.put(green.toByte())
            pixels.put(blue.toByte())
            pixels.put(alpha.toByte())
        }
        pixels.position(0)

        val texture = IntArray(1)
        GLES20.glGenTextures(1, texture, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 16, 16, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels
        )
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        return texture[0]
    }

    private companion object {
        const val EGL_OPENGL_ES3_BIT_KHR = 0x0040
    }
}
