package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.charset.Charset
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Writes image-backed PDF pages locally.
 *
 * File-based operations use bounds-first sampling. Pages are compressed and written
 * one at a time, rather than retaining every page's JPEG bytes in memory together.
 */
internal object ScannerPdfWriter {
    private const val MAX_PAGE_EDGE = 2400
    private val latin1: Charset = Charsets.ISO_8859_1

    private data class PageImage(val width: Int, val height: Int, val jpeg: ByteArray)

    fun writeSinglePage(bitmap: Bitmap, destination: File) = writePages(listOf(bitmap), destination)

    fun writePages(bitmaps: List<Bitmap>, destination: File) {
        require(bitmaps.isNotEmpty()) { "Add at least one page first." }
        writePdf(bitmaps.size, destination) { index ->
            val bitmap = bitmaps[index]
            require(bitmap.width > 0 && bitmap.height > 0) { "A page image is empty." }
            PageImage(bitmap.width, bitmap.height, bitmap.toJpeg())
        }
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
            ScannerAtomicFile.write(imageFile, ".rotate.part") { output ->
                check(rotated.compress(Bitmap.CompressFormat.JPEG, 94, output)) { "The page could not be saved." }
            }
        } finally {
            rotated.recycle()
        }
    }

    /** Loads, samples, compresses and releases one source page before processing the next. */
    fun writeImageFiles(imageFiles: List<File>, destination: File) {
        require(imageFiles.isNotEmpty()) { "Add at least one page first." }
        writePdf(imageFiles.size, destination) { index ->
            val bitmap = decodePageSampled(imageFiles[index])
            try {
                PageImage(bitmap.width, bitmap.height, bitmap.toJpeg())
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun Bitmap.toJpeg(): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        check(compress(Bitmap.CompressFormat.JPEG, 92, output)) { "A page image could not be prepared." }
        return output.toByteArray()
    }

    /**
     * Writes PDF objects directly to a temporary file. Only one page's compressed
     * image is resident at a time; the completed file replaces the destination.
     */
    private fun writePdf(pageCount: Int, destination: File, pageProvider: (Int) -> PageImage) {
        require(pageCount > 0) { "Add at least one page first." }
        val parent = destination.absoluteFile.parentFile
        if (parent != null && !parent.exists()) {
            check(parent.mkdirs() || parent.isDirectory) { "The PDF folder could not be created." }
        }
        val temporary = File.createTempFile("nearer-pdf-", ".part", parent)
        try {
            RandomAccessFile(temporary, "rw").use { output ->
                output.setLength(0L)
                output.write("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n".toByteArray(latin1))
                val objectCount = 2 + pageCount * 3
                val offsets = LongArray(objectCount + 1)
                fun writeObject(number: Int, body: ByteArray) {
                    offsets[number] = output.filePointer
                    output.write("$number 0 obj\n".toByteArray(latin1))
                    output.write(body)
                    output.write("\nendobj\n".toByteArray(latin1))
                }

                val pageIds = (0 until pageCount).map { 3 + it * 3 }
                val kids = pageIds.joinToString(" ") { "$it 0 R" }
                writeObject(1, "<< /Type /Catalog /Pages 2 0 R >>".toByteArray(latin1))
                writeObject(2, "<< /Type /Pages /Count $pageCount /Kids [ $kids ] >>".toByteArray(latin1))

                for (index in 0 until pageCount) {
                    val page = pageProvider(index)
                    require(page.width > 0 && page.height > 0 && page.jpeg.isNotEmpty()) {
                        "Page ${index + 1} could not be prepared."
                    }
                    val pageId = pageIds[index]
                    val imageId = pageId + 1
                    val contentId = pageId + 2
                    val pageBody = "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${page.width} ${page.height}] " +
                        "/Resources << /XObject << /Im0 $imageId 0 R >> >> /Contents $contentId 0 R >>"
                    writeObject(pageId, pageBody.toByteArray(latin1))

                    offsets[imageId] = output.filePointer
                    output.write("$imageId 0 obj\n".toByteArray(latin1))
                    output.write((
                        "<< /Type /XObject /Subtype /Image /Width ${page.width} /Height ${page.height} " +
                            "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${page.jpeg.size} >>\nstream\n"
                        ).toByteArray(latin1))
                    output.write(page.jpeg)
                    output.write("\nendstream\nendobj\n".toByteArray(latin1))

                    val content = "q\n${page.width} 0 0 ${page.height} 0 0 cm\n/Im0 Do\nQ\n".toByteArray(latin1)
                    writeObject(contentId, "<< /Length ${content.size} >>\nstream\n".toByteArray(latin1) + content + "endstream".toByteArray(latin1))
                }

                val xrefOffset = output.filePointer
                output.write("xref\n0 ${objectCount + 1}\n".toByteArray(latin1))
                output.write("0000000000 65535 f \n".toByteArray(latin1))
                for (number in 1..objectCount) {
                    output.write(String.format(java.util.Locale.US, "%010d 00000 n \n", offsets[number]).toByteArray(latin1))
                }
                output.write((
                    "trailer\n<< /Size ${objectCount + 1} /Root 1 0 R >>\n" +
                        "startxref\n$xrefOffset\n%%EOF\n"
                    ).toByteArray(latin1))
                output.fd.sync()
            }
            try {
                Files.move(
                    temporary.toPath(),
                    destination.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }
}
