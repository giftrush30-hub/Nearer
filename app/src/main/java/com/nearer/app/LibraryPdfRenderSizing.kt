package com.nearer.app

import kotlin.math.sqrt

/**
 * Calculates a bounded PDF page bitmap size.
 *
 * The width ceiling keeps pages usable on small screens; the pixel budget also
 * protects portrait/landscape extremes from allocating unexpectedly huge bitmaps.
 */
internal data class LibraryPdfRenderSize(val width: Int, val height: Int)

internal fun libraryPdfRenderSize(
    pageWidth: Int,
    pageHeight: Int,
    maxWidth: Int = 1600,
    maxPixels: Long = 4_000_000L
): LibraryPdfRenderSize {
    require(pageWidth > 0) { "PDF page width must be positive." }
    require(pageHeight > 0) { "PDF page height must be positive." }
    require(maxWidth > 0) { "Maximum render width must be positive." }
    require(maxPixels > 0L) { "Maximum pixel budget must be positive." }

    val sourcePixels = pageWidth.toDouble() * pageHeight.toDouble()
    val pixelScale = sqrt(maxPixels.toDouble() / sourcePixels)
    val scale = minOf(2.0, maxWidth.toDouble() / pageWidth.toDouble(), pixelScale)

    var width = (pageWidth * scale).toInt().coerceAtLeast(1)
    var height = (pageHeight * scale).toInt().coerceAtLeast(1)

    // Keep the guarantee even for pathological one-pixel-wide/tall pages where
    // rounding either dimension up to one could otherwise exceed the pixel budget.
    val pixelCount = width.toLong() * height.toLong()
    if (pixelCount > maxPixels) {
        val singleDimensionLimit = maxPixels.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        if (width >= height) width = singleDimensionLimit else height = singleDimensionLimit
    }

    return LibraryPdfRenderSize(width = width, height = height)
}
