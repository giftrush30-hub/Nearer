package com.nearer.app

internal data class ScannerReferenceMeasurement(
    val estimatedLength: Double,
    val unit: String,
    val scaleRatio: Double
)

/** Relative photo measurement. Accuracy depends on a flat plane, camera angle and a known reference. */
internal object ScannerReferenceMeasure {
    fun estimate(referenceLength: Double, referencePixels: Double, targetPixels: Double, unit: String): ScannerReferenceMeasurement? {
        if (!referenceLength.isFinite() || !referencePixels.isFinite() || !targetPixels.isFinite()) return null
        if (referenceLength <= 0.0 || referencePixels <= 0.0 || targetPixels <= 0.0) return null
        if (unit !in setOf("mm", "cm", "m", "in")) return null
        val ratio = referenceLength / referencePixels
        val result = ratio * targetPixels
        if (!result.isFinite() || result <= 0.0) return null
        return ScannerReferenceMeasurement(result, unit, ratio)
    }
}
