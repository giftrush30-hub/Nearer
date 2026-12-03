package com.nearer.app

/**
 * Preview visibility uses the same normalized movie window saved for export.
 * The interactive editor timeline is bounded to the same 30-minute maximum as actor animation.
 */
internal object StudioFilamentPreviewVisibilityPolicy {
    const val TIMELINE_DURATION_MS = 1_800_000L

    fun windowFor(actor: StudioFilamentStoredActor): Pair<Long, Long> {
        val startFraction = actor.visibilityStartFraction.takeIf { it.isFinite() }?.coerceIn(0f, 0.99f) ?: 0f
        val endFraction = actor.visibilityEndFraction.takeIf { it.isFinite() }?.coerceIn(startFraction + 0.01f, 1f) ?: 1f
        val startMs = (TIMELINE_DURATION_MS * startFraction.toDouble()).toLong()
            .coerceIn(0L, TIMELINE_DURATION_MS - 1L)
        val endMs = (TIMELINE_DURATION_MS * endFraction.toDouble()).toLong()
            .coerceIn(startMs + 1L, TIMELINE_DURATION_MS)
        return startMs to endMs
    }

    /** Inclusive start, exclusive end, matching the movie export renderer. */
    fun isVisibleAt(actor: StudioFilamentStoredActor, elapsedMs: Long): Boolean {
        val (startMs, endMs) = windowFor(actor)
        return elapsedMs >= startMs && elapsedMs < endMs
    }
}
