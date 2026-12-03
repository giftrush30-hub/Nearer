package com.nearer.app

/** Safe source trim window after a user reconnects a missing video to another file. */
internal data class StudioRecoveredTrimWindow(
    val inMs: Long,
    val outMs: Long
)

internal object StudioMediaRelinkPolicy {
    private const val MINIMUM_CLIP_DURATION_MS = 500L

    /**
     * Keep the old edit range when possible. If the replacement is shorter, clamp the
     * range without creating a zero-length clip. A null result means the replacement
     * cannot be used as a timeline source.
     */
    fun trimWindow(
        previousInMs: Long,
        previousOutMs: Long,
        replacementDurationMs: Long
    ): StudioRecoveredTrimWindow? {
        if (replacementDurationMs <= MINIMUM_CLIP_DURATION_MS) return null
        val inMs = previousInMs.coerceAtLeast(0L)
            .coerceAtMost(replacementDurationMs - MINIMUM_CLIP_DURATION_MS)
        val outMs = previousOutMs.coerceAtLeast(inMs + MINIMUM_CLIP_DURATION_MS)
            .coerceAtMost(replacementDurationMs)
        return StudioRecoveredTrimWindow(inMs, outMs)
    }
}
