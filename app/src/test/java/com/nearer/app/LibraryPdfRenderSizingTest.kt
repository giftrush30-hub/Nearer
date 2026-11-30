package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryPdfRenderSizingTest {
    @Test
    fun keepsNormalLandscapePageWithinWidthAndPixelBudgets() {
        val size = libraryPdfRenderSize(pageWidth = 2400, pageHeight = 1600)

        assertEquals(1600, size.width)
        assertTrue(size.height > 0)
        assertTrue(size.width.toLong() * size.height <= 4_000_000L)
    }

    @Test
    fun limitsVeryTallPortraitPageByPixelBudget() {
        val size = libraryPdfRenderSize(pageWidth = 1000, pageHeight = 20_000)

        assertTrue(size.width <= 1600)
        assertTrue(size.height > size.width)
        assertTrue(size.width.toLong() * size.height <= 4_000_000L)
    }

    @Test
    fun permitsSmallPagesToScaleUpWithoutExceedingTwoTimes() {
        assertEquals(
            LibraryPdfRenderSize(200, 300),
            libraryPdfRenderSize(pageWidth = 100, pageHeight = 150)
        )
    }

    @Test
    fun honoursCustomWidthAndSmallerPixelBudgetTogether() {
        val size = libraryPdfRenderSize(
            pageWidth = 4000,
            pageHeight = 3000,
            maxWidth = 800,
            maxPixels = 500_000L
        )

        assertEquals(800, size.width)
        assertTrue(size.width.toLong() * size.height <= 500_000L)
    }

    @Test
    fun extremeOnePixelWidePageStillRespectsPixelBudget() {
        val size = libraryPdfRenderSize(pageWidth = 1, pageHeight = Int.MAX_VALUE)

        assertEquals(1, size.width)
        assertTrue(size.height.toLong() <= 4_000_000L)
        assertTrue(size.width.toLong() * size.height <= 4_000_000L)
    }

    @Test
    fun extremeOnePixelTallPageStillRespectsPixelBudget() {
        val size = libraryPdfRenderSize(pageWidth = Int.MAX_VALUE, pageHeight = 1)

        assertEquals(1, size.height)
        assertTrue(size.width.toLong() <= 4_000_000L)
        assertTrue(size.width.toLong() * size.height <= 4_000_000L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroWidth() {
        libraryPdfRenderSize(pageWidth = 0, pageHeight = 100)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidPixelBudget() {
        libraryPdfRenderSize(pageWidth = 100, pageHeight = 100, maxPixels = 0)
    }
}
