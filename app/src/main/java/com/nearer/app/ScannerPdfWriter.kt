package com.nearer.app

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream

/** Writes one or more captured pages to a local PDF without network services. */
internal object ScannerPdfWriter {
    fun writeSinglePage(bitmap: Bitmap, destination: File) =
        writePages(listOf(bitmap), destination)

    fun writePages(bitmaps: List<Bitmap>, destination: File) {
        require(bitmaps.isNotEmpty()) { "Add at least one page first." }
        require(bitmaps.all { it.width > 0 && it.height > 0 }) { "A page image is empty." }
        destination.parentFile?.mkdirs()
        val document = PdfDocument()
        try {
            bitmaps.forEachIndexed { index, bitmap ->
                val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, index + 1).create()
                val page = document.startPage(pageInfo)
                page.canvas.drawBitmap(bitmap, 0f, 0f, null)
                document.finishPage(page)
            }
            FileOutputStream(destination).use { document.writeTo(it) }
        } finally {
            document.close()
        }
    }


    /** Rotates one temporary page image in place using local bitmap processing. */
    fun rotateImageFile(imageFile: File, degrees: Float = 90f) {
        require(degrees % 90f == 0f) { "Rotation must be a quarter turn." }
        val source = android.graphics.BitmapFactory.decodeFile(imageFile.absolutePath)
            ?: throw IllegalArgumentException("The page image could not be opened.")
        val rotated = try {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, Matrix().apply { postRotate(degrees) }, true)
        } finally {
            source.recycle()
        }
        try {
            FileOutputStream(imageFile).use { output ->
                check(rotated.compress(Bitmap.CompressFormat.JPEG, 94, output)) { "The page could not be saved." }
            }
        } finally {
            rotated.recycle()
        }
    }
\n    /** Loads each source separately and releases it immediately after drawing. */
    fun writeImageFiles(imageFiles: List<File>, destination: File) {
        require(imageFiles.isNotEmpty()) { "Add at least one page first." }
        val document = PdfDocument()
        try {
            imageFiles.forEachIndexed { index, file ->
                val bitmap = android.graphics.BitmapFactory.decodeFile(file.absolutePath)
                    ?: throw IllegalArgumentException("A page image could not be opened.")
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, index + 1).create()
                    val page = document.startPage(pageInfo)
                    page.canvas.drawBitmap(bitmap, 0f, 0f, null)
                    document.finishPage(page)
                } finally {
                    bitmap.recycle()
                }
            }
            destination.parentFile?.mkdirs()
            FileOutputStream(destination).use { document.writeTo(it) }
        } finally {
            document.close()
        }
    }
}
