package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScannerColorAnalyzerTest {
    @Test fun returnsMostCommonColoursFirst() {
        val red = 0xffff0000.toInt()
        val blue = 0xff0000ff.toInt()
        val palette = ScannerColorAnalyzer.extractPalette(IntArray(20) { if (it < 15) red else blue })
        assertEquals(2, palette.colors.size)
        assertTrue((palette.colors.first() and 0xff0000) > 0xff0000 / 2)
    }
    @Test fun transparentPixelsAreIgnored() {
        val palette = ScannerColorAnalyzer.extractPalette(intArrayOf(0x00ff0000, 0xff00ff00.toInt()))
        assertEquals(1, palette.colors.size)
        assertTrue((palette.colors[0] and 0x00ff00) > 0)
    }
    @Test fun emptyPhotoProducesEmptyPalette() {
        assertTrue(ScannerColorAnalyzer.extractPalette(intArrayOf()).colors.isEmpty())
    }
}
