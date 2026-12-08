package com.nearer.app

import kotlin.math.roundToLong

/** Converts the movie playhead into a safe source-media split point for one selected clip. */
internal object StudioPlayheadSplitPlanner {
    fun sourceSplitTimeMs(
        clipStartTimelineMs: Long,
        playheadTimelineMs: Long,
        sourceInMs: Long,
        sourceOutMs: Long,
        playbackSpeed: Float,
        minimumSegmentMs: Long = 500L
    ): Long? {
        if (clipStartTimelineMs < 0L || sourceInMs < 0L || sourceOutMs <= sourceInMs) return null
        if (minimumSegmentMs <= 0L || !playbackSpeed.isFinite() || playbackSpeed <= 0f) return null
        if (playheadTimelineMs <= clipStartTimelineMs) return null
        val timelineOffsetMs = playheadTimelineMs - clipStartTimelineMs
        val splitAsDouble = sourceInMs.toDouble() + timelineOffsetMs.toDouble() * playbackSpeed.toDouble()
        if (!splitAsDouble.isFinite() || splitAsDouble > Long.MAX_VALUE.toDouble()) return null
        val splitTimeMs = splitAsDouble.roundToLong()
        return splitTimeMs.takeIf {
            it - sourceInMs >= minimumSegmentMs && sourceOutMs - it >= minimumSegmentMs
        }
    }
}
