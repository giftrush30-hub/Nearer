package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.abs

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
        assertTrue(abs(corners.topLeft.first - 24f) < 12f)
        assertTrue(abs(corners.topLeft.second - 18f) < 12f)
        assertTrue(abs(corners.topRight.first - 215f) < 12f)
        assertTrue(abs(corners.bottomRight.second - 161f) < 12f)
        assertTrue(abs(corners.bottomLeft.first - 24f) < 12f)
    }

    @Test fun straightenCorrectsAPerspectivePageAndKeepsAnImageFile() {
        val width = 320
        val height = 240
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val background = Color.rgb(35, 38, 43)
        val pixels = IntArray(width * height) { background }
        // Fill the synthetic perspective page directly so the fixture does not
        // depend on Robolectric Canvas path rasterisation behaviour.
        val corners = listOf(45f to 20f, 270f to 38f, 292f to 212f, 25f to 198f)
        for (y in 0 until height) for (x in 0 until width) {
            var inside = false
            var previous = corners.lastIndex
            for (current in corners.indices) {
                val a = corners[current]
                val b = corners[previous]
                if ((a.second > y) != (b.second > y) &&
                    x < (b.first - a.first) * (y - a.second) / (b.second - a.second) + a.first
                ) inside = !inside
                previous = current
            }
            if (inside) pixels[y * width + x] = Color.WHITE
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        assertNotNull("The synthetic page should have four detectable edges", ScannerDocumentPerspective.detect(bitmap.width, bitmap.height, pixels))
        val file = File.createTempFile("nearer-perspective", ".jpg")
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 98, it)) }
            // Let JUnit report the original platform/IO exception and its stack trace.
            // An assertTrue around runCatching hides the useful cause in Gradle's CI summary.
            ScannerDocumentPerspective.straighten(file)
            val corrected = BitmapFactory.decodeFile(file.absolutePath)
            assertNotNull(corrected)
            corrected!!
            val ratio = corrected.width.toFloat() / corrected.height
            assertTrue(ratio in 1.0f..1.7f)
            corrected.recycle()
        } finally {
            bitmap.recycle()
            file.delete()
        }
    }

    @Test fun rejectsFlatImageWithoutPageEdges() {
        val pixels = IntArray(200 * 160) { Color.WHITE }
        assertEquals(null, ScannerDocumentPerspective.detect(200, 160, pixels))
    }

    @Test fun rejectsInvalidPixelBuffer() {
        assertEquals(null, ScannerDocumentPerspective.detect(200, 160, IntArray(20)))
    }
}
