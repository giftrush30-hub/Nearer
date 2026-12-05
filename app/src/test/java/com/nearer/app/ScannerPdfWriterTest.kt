package com.nearer.app

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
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
}
