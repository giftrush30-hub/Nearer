package com.nearer.app

/**
 * One authoritative interpretation of a clip's source trim and timeline duration.
 * Media3 item duration is expressed in source time; timeline duration accounts for playback speed.
 */
internal data class StudioEditedClipTiming(
    val sourceDurationMs: Long,
    val sourceDurationUs: Long,
    val timelineDurationMs: Long
)

internal object StudioEditedClipTimingPlanner {
    const val MAX_CLIP_DURATION_MS = 86_400_000L

    fun plan(
        sourceInMs: Long,
        sourceOutMs: Long,
        playbackSpeed: Float
    ): StudioEditedClipTiming? {
        if (sourceInMs < 0L || sourceOutMs <= sourceInMs ||
            sourceOutMs > MAX_CLIP_DURATION_MS ||
            !playbackSpeed.isFinite() || playbackSpeed !in 0.25f..4f) {
            return null
        }
        val sourceDurationMs = sourceOutMs - sourceInMs
        // The 24-hour bound above makes this conversion safe in a signed Long.
        val sourceDurationUs = sourceDurationMs * 1_000L
        val timelineDurationMs = (sourceDurationMs.toDouble() / playbackSpeed.toDouble())
            .toLong().coerceAtLeast(1L)
        if (timelineDurationMs > MAX_CLIP_DURATION_MS) return null
        return StudioEditedClipTiming(sourceDurationMs, sourceDurationUs, timelineDurationMs)
    }
}
