package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal object ScannerDocumentCleanup {
    private const val MAX_EDGE = 2400

    fun adjustTextContrast(color: Int, contrast: Float = 1.45f): Int {
        val red = color shr 16 and 0xff
        val green = color shr 8 and 0xff
        val blue = color and 0xff
        val gray = (0.299f * red + 0.587f * green + 0.114f * blue)
        val adjusted = (((gray - 128f) * contrast) + 128f).toInt().coerceIn(0, 255)
        return (color and -0x1000000) or (adjusted shl 16) or (adjusted shl 8) or adjusted
    }

    fun improveTextContrast(file: File) {
        require(file.isFile) { "The selected page is missing." }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The page could not be opened." }
        var sample = 1
        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_EDGE) sample *= 2
        val source = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: throw IllegalArgumentException("The page could not be opened.")
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        try {
            val row = IntArray(source.width)
            for (y in 0 until source.height) {
                source.getPixels(row, 0, source.width, 0, y, source.width, 1)
                for (x in row.indices) row[x] = adjustTextContrast(row[x])
                output.setPixels(row, 0, source.width, 0, y, source.width, 1)
            }
            val temp = File(file.parentFile, file.nameWithoutExtension + ".clean.part")
            try {
                FileOutputStream(temp).use { stream ->
                    check(output.compress(Bitmap.CompressFormat.JPEG, 92, stream)) { "The improved page could not be saved." }
                    stream.fd.sync()
                }
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } finally {
                if (temp.exists()) temp.delete()
            }
        } finally {
            source.recycle()
            output.recycle()
        }
    }
}
