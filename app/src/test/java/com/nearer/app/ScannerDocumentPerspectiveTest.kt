package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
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
        val bitmap = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(35, 38, 43))
        val path = Path().apply {
            moveTo(45f, 20f)
            lineTo(270f, 38f)
            lineTo(292f, 212f)
            lineTo(25f, 198f)
            close()
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        assertNotNull("The synthetic page should have four detectable edges", ScannerDocumentPerspective.detect(bitmap.width, bitmap.height, pixels))
        val file = File.createTempFile("nearer-perspective", ".jpg")
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 98, it)) }
            val result = runCatching { ScannerDocumentPerspective.straighten(file) }
            assertTrue("Perspective correction failed: ${result.exceptionOrNull()?.javaClass?.simpleName}: ${result.exceptionOrNull()?.message}", result.isSuccess)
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
