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
    /** Formats media time from the container/player, not the recording timer. */
    fun formatDuration(durationMillis: Long): String {
        val seconds = durationMillis.coerceAtLeast(0L) / 1_000L
        return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
    }
}
