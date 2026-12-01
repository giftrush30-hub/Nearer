package com.nearer.app

internal data class StudioCrossfadeFrame(
    val progress: Float,
    val outgoingOpacity: Float,
    val incomingOpacity: Float
)

internal data class StudioCrossfadePlan(
    val overlapMs: Long,
    val frames: List<StudioCrossfadeFrame>,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * Plans a genuine two-picture overlap for the future multi-input compositor.
 * This is deliberately separate from fade-through-black: a renderer must composite
 * both clips in the same frame before this plan can be exposed as an export feature.
 */
internal object StudioCrossfadePlanner {
    fun plan(
        outgoingDurationMs: Long,
        incomingDurationMs: Long,
        requestedOverlapMs: Long,
        frameRate: Int = 30
    ): StudioCrossfadePlan {
        val errors = mutableListOf<String>()
        if (outgoingDurationMs <= 0L || incomingDurationMs <= 0L) errors += "Both clips need a positive duration."
        if (requestedOverlapMs < 0L) errors += "Crossfade overlap cannot be negative."
        if (frameRate !in 1..60) errors += "Crossfade frame rate must be within 1..60 fps."
        if (errors.isNotEmpty()) return StudioCrossfadePlan(0L, emptyList(), errors)
        val overlap = minOf(requestedOverlapMs, outgoingDurationMs / 2L, incomingDurationMs / 2L)
        if (overlap == 0L) return StudioCrossfadePlan(0L, emptyList(), emptyList())
        val frameCount = ((overlap * frameRate + 999L) / 1_000L).toInt().coerceIn(1, 600)
        val frames = (0 until frameCount).map { index ->
            val progress = (index + 1f) / (frameCount + 1f)
            StudioCrossfadeFrame(progress, 1f - progress, progress)
        }
        return StudioCrossfadePlan(overlap, frames, emptyList())
    }
}
