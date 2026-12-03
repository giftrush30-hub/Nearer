package com.nearer.app

/**
 * Maps the saved normalized character window onto a movie timeline.
 *
 * The standalone character editor currently has no owning movie-project duration, so its
 * interactive clock uses the supported 30-minute ceiling. Callers that know the actual project
 * duration must pass it explicitly; export always maps the same fractions to the actual movie.
 */
internal object StudioFilamentPreviewVisibilityPolicy {
    const val TIMELINE_DURATION_MS = 1_800_000L

    fun windowFor(
        actor: StudioFilamentStoredActor,
        timelineDurationMs: Long = TIMELINE_DURATION_MS
    ): Pair<Long, Long> {
        require(timelineDurationMs in 1L..Studio3DAnimationExportPlan.MAX_DURATION_MS) {
            "The preview timeline duration is outside the supported range."
        }
        val startFraction = actor.visibilityStartFraction.takeIf { it.isFinite() }?.coerceIn(0f, 0.99f) ?: 0f
        val endFraction = actor.visibilityEndFraction.takeIf { it.isFinite() }?.coerceIn(startFraction + 0.01f, 1f) ?: 1f
        val startMs = (timelineDurationMs * startFraction.toDouble()).toLong()
            .coerceIn(0L, timelineDurationMs - 1L)
        val endMs = (timelineDurationMs * endFraction.toDouble()).toLong()
            .coerceIn(startMs + 1L, timelineDurationMs)
        return startMs to endMs
    }

    /** Inclusive start, exclusive end, matching the movie export renderer. */
    fun isVisibleAt(
        actor: StudioFilamentStoredActor,
        elapsedMs: Long,
        timelineDurationMs: Long = TIMELINE_DURATION_MS
    ): Boolean {
        val (startMs, endMs) = windowFor(actor, timelineDurationMs)
        return elapsedMs >= startMs && elapsedMs < endMs
    }
}
