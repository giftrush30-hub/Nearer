package com.nearer.app

/**
 * Maps the saved per-character movie visibility fractions onto the 30-minute preview guide.
 * Export resolves the same fractions against the real movie duration.
 */
internal object StudioFilamentPreviewVisibilityPolicy {
    const val TIMELINE_DURATION_MS = 1_800_000L

    fun isVisibleAt(actor: StudioFilamentStoredActor, elapsedMs: Long): Boolean {
        if (elapsedMs < 0L) return false
        val start = safeFraction(actor.visibilityStartFraction, 0f)
        val end = safeFraction(actor.visibilityEndFraction, 1f)
        if (end <= start) return false
        val startMs = (start * TIMELINE_DURATION_MS).toLong()
        val endMs = (end * TIMELINE_DURATION_MS).toLong()
        return elapsedMs >= startMs && elapsedMs < endMs
    }

    private fun safeFraction(value: Float, fallback: Float): Float =
        if (value.isFinite()) value.coerceIn(0f, 1f) else fallback
}
