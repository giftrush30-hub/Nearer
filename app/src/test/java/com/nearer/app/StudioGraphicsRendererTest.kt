package com.nearer.app

import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StudioGraphicsRendererTest {
    @Test fun rendersTheRequestedCanvasSizeAndBackground() {
        val palette = StudioGraphicsPalettes.all.first()
        val bitmap = StudioGraphicsRenderer.render(
            480,
            600,
            StudioGraphicsDesign("Community day", "COME TOGETHER", "Music, food and friends.", "Saturday · 2 PM", palette)
        )
        try {
            assertEquals(480, bitmap.width)
            assertEquals(600, bitmap.height)
            assertColorNear(palette.background, bitmap.getPixel(0, 0))
            assertTrue(bitmap.getPixel(240, 300) != Color.TRANSPARENT)
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun rendersAllFourReadyMadePalettes() {
        StudioGraphicsPalettes.all.forEach { palette ->
            val bitmap = StudioGraphicsRenderer.render(
                360, 450,
                StudioGraphicsDesign("A new beginning", "WELCOME", "Your message goes here.", "NEARER", palette)
            )
            try {
                assertColorNear(palette.background, bitmap.getPixel(0, 0))
                assertTrue(bitmap.width * bitmap.height <= 162_000)
            } finally {
                bitmap.recycle()
            }
        }
    }

    @Test fun rejectsUnsafeCanvasDimensions() {
        val palette = StudioGraphicsPalettes.all.first()
        val result = runCatching {
            StudioGraphicsRenderer.render(
                10_000, 10_000,
                StudioGraphicsDesign("Title", "", "", "", palette)
            )
        }
        assertTrue(result.isFailure)
    }

    private fun assertColorNear(expected: Int, actual: Int) {
        assertEquals("Background alpha", Color.alpha(expected), Color.alpha(actual))
        assertTrue("Background red channel", kotlin.math.abs(Color.red(expected) - Color.red(actual)) <= 2)
        assertTrue("Background green channel", kotlin.math.abs(Color.green(expected) - Color.green(actual)) <= 2)
        assertTrue("Background blue channel", kotlin.math.abs(Color.blue(expected) - Color.blue(actual)) <= 2)
    }
}
