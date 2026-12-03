package com.nearer.app

/**
 * Maps the saved per-character movie visibility fractions onto the 30-minute preview guide.
 * Export resolves the same fractions against the real movie duration.
 */
internal object StudioFilamentPreviewVisibilityPolicy {
    const val TIMELINE_DURATION_MS = 1_800_000L

    fun isVisibleAt(actor: StudioFilamentStoredActor, elapsedMs: Long): Boolean {
        if (elapsedMs < 0L) return false
        if (!actor.visibilityStartFraction.isFinite() || !actor.visibilityEndFraction.isFinite()) return false
        val start = actor.visibilityStartFraction.coerceIn(0f, 1f)
        val end = actor.visibilityEndFraction.coerceIn(0f, 1f)
        if (end <= start) return false
        val startMs = (start * TIMELINE_DURATION_MS).toLong()
        val endMs = (end * TIMELINE_DURATION_MS).toLong()
        return elapsedMs >= startMs && elapsedMs < endMs
    }
}
