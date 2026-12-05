package com.nearer.app

import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream

/** Writes a single captured page to a local PDF without network services. */
internal object ScannerPdfWriter {
    fun writeSinglePage(bitmap: Bitmap, destination: File) {
        require(bitmap.width > 0 && bitmap.height > 0) { "Page image must not be empty." }
        destination.parentFile?.mkdirs()
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
            val page = document.startPage(pageInfo)
            page.canvas.drawBitmap(bitmap, 0f, 0f, null)
            document.finishPage(page)
            FileOutputStream(destination).use { document.writeTo(it) }
        } finally {
            document.close()
        }
    }
}
