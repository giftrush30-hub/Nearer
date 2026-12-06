package com.nearer.app

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StudioGraphicsRendererTest {
    @Test fun rendersTheRequestedCanvasSizeAndOpaqueBackground() {
        val palette = StudioGraphicsPalettes.all.first()
        val bitmap = StudioGraphicsRenderer.render(
            480,
            600,
            StudioGraphicsDesign("Community day", "COME TOGETHER", "Music, food and friends.", "Saturday · 2 PM", palette)
        )
        try {
            assertEquals(480, bitmap.width)
            assertEquals(600, bitmap.height)
            assertTrue("Canvas background should be opaque", Color.alpha(bitmap.getPixel(0, 0)) == 255)
            assertTrue(bitmap.getPixel(240, 300) != Color.TRANSPARENT)
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun rendersAllFourReadyMadePalettes() {
        assertEquals(4, StudioGraphicsPalettes.all.map { it.background }.distinct().size)
        StudioGraphicsPalettes.all.forEach { palette ->
            val bitmap = StudioGraphicsRenderer.render(
                360, 450,
                StudioGraphicsDesign("A new beginning", "WELCOME", "Your message goes here.", "NEARER", palette)
            )
            try {
                assertTrue("Each palette should render an opaque canvas", Color.alpha(bitmap.getPixel(0, 0)) == 255)
                assertTrue(bitmap.width * bitmap.height <= 162_000)
            } finally {
                bitmap.recycle()
            }
        }
    }

    @Test fun wrapsLongUnbrokenTextInsteadOfDrawingPastCanvasEdge() {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 18f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL) }
        val text = "BusinessNameThatHasNoSpacesAndMustStayInsideThePoster"
        val lines = StudioGraphicsRenderer.wrapLines(text, paint, 90f)
        assertTrue("Expected a long business name to wrap, got $lines", lines.size > 1)
        assertEquals("Wrapped text lost characters: $lines", text, lines.joinToString(""))
        assertTrue("A wrapped line exceeds the width: $lines", lines.all { paint.measureText(it) <= 90f })
    }

    @Test fun wrapsOrdinaryWordsWithoutLosingTheirContent() {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 18f }
        val text = "A simple event for everyone"
        val lines = StudioGraphicsRenderer.wrapLines(text, paint, 100f)
        assertEquals(text.replace(" ", ""), lines.joinToString("").replace(" ", ""))
        assertTrue(lines.all { paint.measureText(it) <= 100f })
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
}
