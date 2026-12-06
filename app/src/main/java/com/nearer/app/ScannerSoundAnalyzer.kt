package com.nearer.app

internal data class ScannerSoundReading(val levelDbfs: Float, val peak: Float, val estimatedFrequencyHz: Float?)

internal object ScannerSoundAnalyzer {
    fun analyze(samples: ShortArray, sampleRateHz: Int): ScannerSoundReading {
        require(sampleRateHz > 0) { "Sample rate must be positive." }
        if (samples.isEmpty()) return ScannerSoundReading(-120f, 0f, null)
        var sumSquares = 0.0
        var peak = 0
        var crossings = 0
        var previous = samples[0].toInt()
        samples.forEachIndexed { index, sample ->
            val value = sample.toInt()
            sumSquares += value.toDouble() * value
            peak = maxOf(peak, kotlin.math.abs(value))
            if (index > 0 && ((previous < 0 && value >= 0) || (previous >= 0 && value < 0))) crossings++
            previous = value
        }
        val rms = kotlin.math.sqrt(sumSquares / samples.size) / Short.MAX_VALUE
        val db = if (rms <= 0.000001) -120f else (20.0 * kotlin.math.log10(rms)).toFloat()
        val frequency = if (crossings >= 4 && samples.size >= sampleRateHz / 10) {
            (crossings * sampleRateHz.toFloat() / (2f * samples.size)).takeIf { it in 40f..4000f }
        } else null
        return ScannerSoundReading(db.coerceIn(-120f, 0f), (peak.toFloat() / Short.MAX_VALUE).coerceIn(0f, 1f), frequency)
    }
}
