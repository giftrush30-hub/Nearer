package com.nearer.app

internal data class StudioCrossfadeClipWindow(
    val inputId: Int,
    val startUs: Long,
    val durationUs: Long
) {
    val endUs: Long get() = startUs + durationUs
}

internal data class StudioCrossfadeTransitionWindow(
    val outgoingInputId: Int,
    val incomingInputId: Int,
    val startUs: Long,
    val endUs: Long
) {
    val durationUs: Long get() = endUs - startUs
}

internal data class StudioCrossfadeCompositionPlan(
    val clips: List<StudioCrossfadeClipWindow>,
    val transitions: List<StudioCrossfadeTransitionWindow>,
    val durationUs: Long,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * Places each clip on its own video sequence so adjacent sequences can overlap.
 * Overlaps are frame-aligned and capped at half of either neighbouring clip to
 * prevent a third clip entering the same transition window.
 */
internal object StudioCrossfadeCompositionPlanner {
    const val MAX_CLIPS = 32
    private const val MICROS_PER_MILLI = 1_000L

    fun plan(
        clipDurationsMs: List<Long>,
        requestedOverlapMs: Int,
        frameRate: Int = 30,
        enabled: Boolean = true
    ): StudioCrossfadeCompositionPlan {
        val errors = mutableListOf<String>()
        if (clipDurationsMs.isEmpty()) errors += "At least one clip is required."
        if (clipDurationsMs.size > MAX_CLIPS) errors += "Crossfade composition exceeds the 32-clip limit."
        if (clipDurationsMs.any { it <= 0L }) errors += "Every clip must have a positive duration."
        if (requestedOverlapMs !in 0..2_000) errors += "Crossfade duration must be within 0..2000 ms."
        if (frameRate !in 1..60) errors += "Crossfade frame rate must be within 1..60 fps."

        // Validate before converting milliseconds to microseconds or accumulating
        // the timeline. Overflow here could otherwise create negative timestamps
        // that look like a valid render plan.
        var totalDurationUs = 0L
        for (durationMs in clipDurationsMs) {
            if (durationMs <= 0L) continue
            if (durationMs > Long.MAX_VALUE / MICROS_PER_MILLI) {
                errors += "A clip duration is too large for the composition timebase."
                break
            }
            val durationUs = durationMs * MICROS_PER_MILLI
            if (durationUs > Long.MAX_VALUE - totalDurationUs) {
                errors += "The combined movie duration is too large for the composition timebase."
                break
            }
            totalDurationUs += durationUs
        }
        if (errors.isNotEmpty()) return StudioCrossfadeCompositionPlan(emptyList(), emptyList(), 0L, errors.distinct())

        val frameDurationUs = 1_000_000L / frameRate
        val durationsUs = clipDurationsMs.map { it * MICROS_PER_MILLI }
        val windows = ArrayList<StudioCrossfadeClipWindow>(durationsUs.size)
        val transitions = ArrayList<StudioCrossfadeTransitionWindow>((durationsUs.size - 1).coerceAtLeast(0))
        var cursorUs = 0L

        durationsUs.forEachIndexed { index, durationUs ->
            if (index > 0) {
                val previousDurationUs = durationsUs[index - 1]
                val requestedUs = if (enabled) requestedOverlapMs * MICROS_PER_MILLI else 0L
                val cappedUs = minOf(requestedUs, previousDurationUs / 2L, durationUs / 2L)
                val overlapUs = (cappedUs / frameDurationUs) * frameDurationUs
                val startUs = cursorUs - overlapUs
                if (overlapUs > 0L) {
                    transitions += StudioCrossfadeTransitionWindow(
                        outgoingInputId = index - 1,
                        incomingInputId = index,
                        startUs = startUs,
                        endUs = startUs + overlapUs
                    )
                }
                cursorUs = startUs
            }
            windows += StudioCrossfadeClipWindow(index, cursorUs, durationUs)
            cursorUs += durationUs
        }
        return StudioCrossfadeCompositionPlan(windows, transitions, windows.maxOf { it.endUs }, emptyList())
    }

    /** Returns a linear source-over alpha for one input at composition presentation time. */
    fun alphaAt(
        inputId: Int,
        presentationTimeUs: Long,
        transitions: List<StudioCrossfadeTransitionWindow>
    ): Float {
        val active = transitions.firstOrNull {
            presentationTimeUs >= it.startUs && presentationTimeUs < it.endUs &&
                (inputId == it.outgoingInputId || inputId == it.incomingInputId)
        } ?: return 1f
        val progress = ((presentationTimeUs - active.startUs).toFloat() / active.durationUs.toFloat())
            .coerceIn(0f, 1f)
        // Media3 overlays the first registered input on top. Keep the incoming
        // lower layer opaque and fade only the outgoing upper layer to avoid
        // multiplying two alpha values and darkening the transition.
        return if (inputId == active.outgoingInputId) 1f - progress else 1f
    }
}
