package com.nearer.app

/** Maps the movie playhead to the source timestamp used to capture a still frame. */
internal object StudioFreezeFramePlanner {
    private const val MAX_DECODED_FRAME_BYTES = 64L * 1024L * 1024L

    fun isSafeDimensions(width: Int?, height: Int?): Boolean {
        if (width == null || height == null) return true
        if (width <= 0 || height <= 0) return false
        return width.toLong() * height.toLong() <= MAX_DECODED_FRAME_BYTES / 4L
    }

    fun isSafeAllocation(allocationByteCount: Int): Boolean =
        allocationByteCount > 0 && allocationByteCount.toLong() <= MAX_DECODED_FRAME_BYTES

    fun sourcePositionMs(
        clips: List<StudioVideoClipState>,
        clipIndex: Int,
        moviePositionMs: Long,
        crossfadeOverlapMs: Int = 0
    ): Long? {
        val clip = clips.getOrNull(clipIndex) ?: return null
        if (clip.isImage) return null
        val clipTiming = StudioEditedClipTimingPlanner.plan(clip.inMs, clip.outMs, clip.playbackSpeed)
            ?: return null
        val timelineStartMs: Long
        if (crossfadeOverlapMs > 0 && clips.size > 1) {
            val durations = ArrayList<Long>(clips.size)
            clips.forEach { previous ->
                val timing = StudioEditedClipTimingPlanner.plan(previous.inMs, previous.outMs, previous.playbackSpeed)
                    ?: return null
                durations += timing.timelineDurationMs
            }
            val crossfade = StudioCrossfadeCompositionPlanner.plan(durations, crossfadeOverlapMs)
            if (!crossfade.isValid) return null
            timelineStartMs = crossfade.clips.getOrNull(clipIndex)?.startUs?.div(1_000L) ?: return null
        } else {
            var accumulated = 0L
            clips.take(clipIndex).forEach { previous ->
                val timing = StudioEditedClipTimingPlanner.plan(previous.inMs, previous.outMs, previous.playbackSpeed)
                    ?: return null
                accumulated += timing.timelineDurationMs
            }
            timelineStartMs = accumulated
        }
        val localPositionMs = if (
            moviePositionMs >= timelineStartMs &&
            moviePositionMs <= timelineStartMs + clipTiming.timelineDurationMs
        ) {
            (moviePositionMs - timelineStartMs).coerceIn(0L, (clipTiming.timelineDurationMs - 1L).coerceAtLeast(0L))
        } else {
            clipTiming.timelineDurationMs / 2L
        }
        val sourcePosition = clip.inMs + (localPositionMs.toDouble() * clip.playbackSpeed.toDouble()).toLong()
        return sourcePosition.coerceIn(clip.inMs, (clip.outMs - 1L).coerceAtLeast(clip.inMs))
    }
}
