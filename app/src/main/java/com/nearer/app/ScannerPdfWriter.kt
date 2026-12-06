package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.Charset

/**
 * Writes image-backed PDF pages locally.
 *
 * Camera photos can be very large on modern phones. File-based operations use
 * bounds-first, power-of-two sampling so PDF creation and rotation do not decode
 * a full-resolution camera image into memory on older devices.
 */
internal object ScannerPdfWriter {
    private const val MAX_PAGE_EDGE = 2400
    private val latin1: Charset = Charsets.ISO_8859_1

    private data class PageImage(val width: Int, val height: Int, val jpeg: ByteArray)

    fun writeSinglePage(bitmap: Bitmap, destination: File) = writePages(listOf(bitmap), destination)

    fun writePages(bitmaps: List<Bitmap>, destination: File) {
        require(bitmaps.isNotEmpty()) { "Add at least one page first." }
        val pages = bitmaps.map { bitmap ->
            require(bitmap.width > 0 && bitmap.height > 0) { "A page image is empty." }
            PageImage(bitmap.width, bitmap.height, bitmap.toJpeg())
        }
        writePdf(pages, destination)
    }

    /** Power-of-two sample factor that keeps the longest decoded edge bounded. */
    internal fun sampleSizeFor(width: Int, height: Int, maxEdge: Int = MAX_PAGE_EDGE): Int {
        require(width > 0 && height > 0 && maxEdge > 0)
        var sample = 1
        while (maxOf(width / sample, height / sample) > maxEdge && sample <= (1 shl 29)) {
            sample *= 2
        }
        return sample
    }

    private fun decodePageSampled(file: File): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "A page image could not be opened." }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeFile(file.absolutePath, options)
            ?: throw IllegalArgumentException("A page image could not be opened.")
    }

    /** Rotates one temporary page image in place using bounded local bitmap processing. */
    fun rotateImageFile(imageFile: File, degrees: Float = 90f) {
        require(degrees % 90f == 0f) { "Rotation must be a quarter turn." }
        val source = decodePageSampled(imageFile)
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

    /** Loads each source image locally, samples it, compresses it, then releases its bitmap. */
    fun writeImageFiles(imageFiles: List<File>, destination: File) {
        require(imageFiles.isNotEmpty()) { "Add at least one page first." }
        val pages = imageFiles.map { file ->
            val bitmap = decodePageSampled(file)
            try {
                PageImage(bitmap.width, bitmap.height, bitmap.toJpeg())
            } finally {
                bitmap.recycle()
            }
        }
        writePdf(pages, destination)
    }

    private fun Bitmap.toJpeg(): ByteArray {
        val output = ByteArrayOutputStream()
        check(compress(Bitmap.CompressFormat.JPEG, 92, output)) { "A page image could not be prepared." }
        return output.toByteArray()
    }

    private fun writePdf(pages: List<PageImage>, destination: File) {
        require(pages.isNotEmpty()) { "Add at least one page first." }
        destination.parentFile?.mkdirs()
        val output = ByteArrayOutputStream()
        output.write("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n".toByteArray(latin1))
        val objectCount = 2 + pages.size * 3
        val offsets = LongArray(objectCount + 1)
        fun writeObject(number: Int, body: ByteArray) {
            offsets[number] = output.size().toLong()
            output.write("$number 0 obj\n".toByteArray(latin1))
            output.write(body)
            output.write("\nendobj\n".toByteArray(latin1))
        }
        val pageIds = pages.indices.map { 3 + it * 3 }
        val kids = pageIds.joinToString(" ") { "$it 0 R" }
        writeObject(1, "<< /Type /Catalog /Pages 2 0 R >>".toByteArray(latin1))
        writeObject(2, "<< /Type /Pages /Count ${pages.size} /Kids [ $kids ] >>".toByteArray(latin1))
        pages.forEachIndexed { index, page ->
            val pageId = pageIds[index]
            val imageId = pageId + 1
            val contentId = pageId + 2
            val width = page.width
            val height = page.height
            val pageBody = "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $width $height] " +
                "/Resources << /XObject << /Im0 $imageId 0 R >> >> /Contents $contentId 0 R >>"
            writeObject(pageId, pageBody.toByteArray(latin1))
            offsets[imageId] = output.size().toLong()
            output.write("$imageId 0 obj\n".toByteArray(latin1))
            output.write(("<< /Type /XObject /Subtype /Image /Width $width /Height $height " +
                "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${page.jpeg.size} >>\nstream\n").toByteArray(latin1))
            output.write(page.jpeg)
            output.write("\nendstream\nendobj\n".toByteArray(latin1))
            val content = "q\n$width 0 0 $height 0 0 cm\n/Im0 Do\nQ\n".toByteArray(latin1)
            offsets[contentId] = output.size().toLong()
            output.write("$contentId 0 obj\n".toByteArray(latin1))
            output.write("<< /Length ${content.size} >>\nstream\n".toByteArray(latin1))
            output.write(content)
            output.write("endstream\nendobj\n".toByteArray(latin1))
        }
        val xrefOffset = output.size()
        output.write("xref\n0 ${objectCount + 1}\n".toByteArray(latin1))
        output.write("0000000000 65535 f \n".toByteArray(latin1))
        for (number in 1..objectCount) {
            output.write(String.format(java.util.Locale.US, "%010d 00000 n \n", offsets[number]).toByteArray(latin1))
        }
        output.write(("trailer\n<< /Size ${objectCount + 1} /Root 1 0 R >>\n" +
            "startxref\n$xrefOffset\n%%EOF\n").toByteArray(latin1))
        FileOutputStream(destination).use { it.write(output.toByteArray()) }
    }
}
