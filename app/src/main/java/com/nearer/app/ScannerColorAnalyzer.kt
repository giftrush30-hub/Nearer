package com.nearer.app

internal data class ScannerColorPalette(val colors: List<Int>)

internal object ScannerColorAnalyzer {
    fun extractPalette(pixels: IntArray, limit: Int = 5): ScannerColorPalette {
        require(limit > 0) { "Palette size must be positive." }
        if (pixels.isEmpty()) return ScannerColorPalette(emptyList())
        data class Bucket(var count: Int = 0, var red: Long = 0, var green: Long = 0, var blue: Long = 0)
        val buckets = HashMap<Int, Bucket>()
        pixels.forEach { pixel ->
            val alpha = pixel ushr 24 and 0xff
            if (alpha >= 32) {
                val red = pixel ushr 16 and 0xff
                val green = pixel ushr 8 and 0xff
                val blue = pixel and 0xff
                val key = ((red shr 3) shl 10) or ((green shr 3) shl 5) or (blue shr 3)
                val bucket = buckets.getOrPut(key) { Bucket() }
                bucket.count++
                bucket.red += red
                bucket.green += green
                bucket.blue += blue
            }
        }
        val colors = buckets.values.sortedByDescending { it.count }.take(limit).map { bucket ->
            val red = (bucket.red / bucket.count).toInt()
            val green = (bucket.green / bucket.count).toInt()
            val blue = (bucket.blue / bucket.count).toInt()
            (0xff shl 24) or (red shl 16) or (green shl 8) or blue
        }
        return ScannerColorPalette(colors)
    }
}
