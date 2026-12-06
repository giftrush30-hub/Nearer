package com.nearer.app

/** Maps the movie playhead to the source timestamp used to capture a still frame. */
internal object StudioFreezeFramePlanner {
    fun sourcePositionMs(
        clips: List<StudioVideoClipState>,
        clipIndex: Int,
        moviePositionMs: Long
    ): Long? {
        val clip = clips.getOrNull(clipIndex) ?: return null
        if (clip.isImage) return null
        val clipTiming = StudioEditedClipTimingPlanner.plan(clip.inMs, clip.outMs, clip.playbackSpeed)
            ?: return null
        val timelineStartMs = clips.take(clipIndex).sumOf { previous ->
            StudioEditedClipTimingPlanner.plan(previous.inMs, previous.outMs, previous.playbackSpeed)
                ?.timelineDurationMs ?: 0L
        }
        val localPositionMs = if (
            moviePositionMs >= timelineStartMs &&
            moviePositionMs <= timelineStartMs + clipTiming.timelineDurationMs
        ) {
            (moviePositionMs - timelineStartMs).coerceIn(0L, (clipTiming.timelineDurationMs - 1L).coerceAtLeast(0L))
        } else {
            clipTiming.timelineDurationMs / 2L
        }
        val sourcePosition = clip.inMs + (localPositionMs * clip.playbackSpeed).toLong()
        return sourcePosition.coerceIn(clip.inMs, (clip.outMs - 1L).coerceAtLeast(clip.inMs))
    }
}
