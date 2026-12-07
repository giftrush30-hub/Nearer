package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ScannerPdfWriterTest {
    @Test
    fun sampledDecodeFactorBoundsLargeCameraImages() {
        assertEquals(1, ScannerPdfWriter.sampleSizeFor(2400, 1800))
        assertEquals(2, ScannerPdfWriter.sampleSizeFor(4800, 3600))
        assertEquals(8, ScannerPdfWriter.sampleSizeFor(12000, 8000))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidImageDimensionsForSampling() {
        ScannerPdfWriter.sampleSizeFor(0, 1200)
    }

    @Test
    fun writesPdfIntoRequestedLocalFile() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val output = File(context.cacheDir, "scanner-test/page.pdf")
        val bitmap = Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888)
        try {
            ScannerPdfWriter.writeSinglePage(bitmap, output)
            assertTrue(output.isFile)
            assertTrue(output.length() > 100)
            val header = output.inputStream().use { input -> ByteArray(5).also { input.read(it) } }
            assertTrue(String(header, Charsets.US_ASCII).startsWith("%PDF-"))
        } finally {
            bitmap.recycle()
            output.delete()
        }
    }

    @Test
    fun writesMultiplePagesIntoOnePdf() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val output = File(context.cacheDir, "scanner-test/multi-page.pdf")
        val first = Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888)
        val second = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        try {
            ScannerPdfWriter.writePages(listOf(first, second), output)
            assertTrue(output.isFile)
            assertTrue(output.length() > 200)
            val bytes = output.readBytes().toString(Charsets.ISO_8859_1)
            assertTrue(bytes.startsWith("%PDF-"))
            assertTrue(bytes.contains("/Count 2"))
        } finally {
            first.recycle()
            second.recycle()
            output.delete()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesToCreateAnEmptyDocument() {
        ScannerPdfWriter.writePages(emptyList(), File("empty.pdf"))
    }

    @Test
    fun rotatesCapturedPageImageLocally() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val image = File(context.cacheDir, "scanner-test/rotate.jpg")
        image.parentFile?.mkdirs()
        val bitmap = Bitmap.createBitmap(40, 90, Bitmap.Config.ARGB_8888)
        try {
            image.outputStream().use { output ->
                assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output))
            }
            ScannerPdfWriter.rotateImageFile(image)
            val rotated = BitmapFactory.decodeFile(image.absolutePath)
            try {
                assertTrue(rotated.width > rotated.height)
            } finally {
                rotated.recycle()
            }
        } finally {
            bitmap.recycle()
            image.delete()
        }
    }

    @Test
    fun streamedPdfReplacesAnExistingDestinationAndLeavesNoTemporaryFiles() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val folder = File(context.cacheDir, "scanner-test/streamed")
        folder.mkdirs()
        val output = File(folder, "document.pdf")
        output.writeText("old file")
        val first = Bitmap.createBitmap(48, 72, Bitmap.Config.ARGB_8888)
        val second = Bitmap.createBitmap(72, 48, Bitmap.Config.ARGB_8888)
        try {
            ScannerPdfWriter.writePages(listOf(first, second), output)
            val pdf = output.readBytes().toString(Charsets.ISO_8859_1)
            assertTrue(pdf.startsWith("%PDF-1.4"))
            assertTrue(pdf.contains("/Count 2"))
            assertTrue(pdf.contains("startxref"))
            assertTrue(folder.listFiles().orEmpty().none { it.name.endsWith(".part") })
        } finally {
            first.recycle()
            second.recycle()
            output.delete()
        }
    }

    @Test
    fun failedFinalReplacementPreservesExistingDestinationAndRemovesTemporaryFile() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val parent = File(context.cacheDir, "scanner-test/failed-stream")
        parent.mkdirs()
        val destination = File(parent, "document.pdf")
        assertTrue(destination.mkdir())
        val sentinel = File(destination, "keep.txt")
        sentinel.writeText("keep this document")
        val bitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        try {
            var failed = false
            try {
                ScannerPdfWriter.writePages(listOf(bitmap), destination)
            } catch (_: Exception) {
                failed = true
            }
            assertTrue("Replacing a non-empty directory must fail", failed)
            assertEquals("keep this document", sentinel.readText())
            assertTrue(parent.listFiles().orEmpty().none { it.name.endsWith(".part") })
        } finally {
            bitmap.recycle()
            sentinel.delete()
            destination.delete()
        }
    }
}
