package com.nearer.app

/** Small, bounded waveform samples derived from the live microphone level. */
internal object VoiceNoteWaveformPolicy {
    const val MAX_SAMPLES = 48

    fun normalizeAmplitude(amplitude: Int): Float {
        val bounded = amplitude.coerceIn(0, 32_767)
        return kotlin.math.sqrt((bounded / 32_767f).toDouble()).toFloat().coerceIn(0.04f, 1f)
    }

    fun append(samples: List<Float>, next: Float): List<Float> =
        (samples + next.coerceIn(0.04f, 1f)).takeLast(MAX_SAMPLES)
}
