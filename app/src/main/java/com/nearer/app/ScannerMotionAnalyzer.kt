package com.nearer.app

import kotlin.math.sqrt

internal data class ScannerMotionReading(
    val durationSeconds: Int,
    val sampleCount: Int,
    val averageAcceleration: Float,
    val movementVariation: Float,
    val peakVariation: Float,
    val movementLevel: String
)

/** Describes phone movement only. It is not a gait, balance or neurological diagnosis. */
internal object ScannerMotionAnalyzer {
    fun analyze(samples: List<Float>, durationSeconds: Int): ScannerMotionReading? {
        if (durationSeconds !in 3..60 || samples.size < 20 || samples.any { !it.isFinite() }) return null
        val mean = samples.average().toFloat()
        val deviations = samples.map { it - mean }
        val rms = sqrt(deviations.map { it * it }.average()).toFloat()
        val peak = deviations.maxOf { kotlin.math.abs(it) }
        val level = when {
            rms < 0.35f -> "Very little movement"
            rms < 1.2f -> "Gentle movement"
            rms < 3.0f -> "Active movement"
            else -> "Strong movement"
        }
        return ScannerMotionReading(durationSeconds, samples.size, mean, rms, peak, level)
    }
}
