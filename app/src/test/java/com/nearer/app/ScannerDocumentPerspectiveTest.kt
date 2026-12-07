package com.nearer.app

import android.graphics.Color
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ScannerDocumentPerspectiveTest {
    @Test fun detectsFourEdgesOfHighContrastPage() {
        val width = 240
        val height = 180
        val pixels = IntArray(width * height) { Color.rgb(35, 38, 43) }
        for (y in 18 until 162) for (x in 24 until 216) {
            pixels[y * width + x] = Color.WHITE
        }
        val corners = ScannerDocumentPerspective.detect(width, height, pixels)
        assertNotNull(corners)
        corners!!
        assertTrue(kotlin.math.abs(corners.topLeft.first - 24f) < 12f)
        assertTrue(kotlin.math.abs(corners.topLeft.second - 18f) < 12f)
        assertTrue(kotlin.math.abs(corners.topRight.first - 215f) < 12f)
        assertTrue(kotlin.math.abs(corners.bottomRight.second - 161f) < 12f)
        assertTrue(kotlin.math.abs(corners.bottomLeft.first - 24f) < 12f)
    }

    @Test fun rejectsFlatImageWithoutPageEdges() {
        val pixels = IntArray(200 * 160) { Color.WHITE }
        assertEquals(null, ScannerDocumentPerspective.detect(200, 160, pixels))
    }

    @Test fun rejectsInvalidPixelBuffer() {
        assertEquals(null, ScannerDocumentPerspective.detect(200, 160, IntArray(20)))
    }
}
