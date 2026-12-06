package com.nearer.app

/** Maps the single movie playhead to the selected source clip without losing timeline offsets. */
internal data class StudioMovieTimelineLocation(
    val clipIndex: Int,
    val clipPositionMs: Long,
    val moviePositionMs: Long
)

internal object StudioMovieTimelineNavigation {
    fun durationMs(clipDurationsMs: List<Long>): Long =
        clipDurationsMs.fold(0L) { total, duration -> Math.addExact(total, duration.coerceAtLeast(0L)) }

    fun locate(positionMs: Long, clipDurationsMs: List<Long>): StudioMovieTimelineLocation? {
        if (clipDurationsMs.isEmpty() || clipDurationsMs.any { it <= 0L }) return null
        val total = durationMs(clipDurationsMs)
        val bounded = positionMs.coerceIn(0L, (total - 1L).coerceAtLeast(0L))
        var cursor = 0L
        clipDurationsMs.forEachIndexed { index, duration ->
            val end = Math.addExact(cursor, duration)
            if (bounded < end) return StudioMovieTimelineLocation(index, bounded - cursor, bounded)
            cursor = end
        }
        return null
    }

    fun stepFrame(positionMs: Long, frameRate: Int, direction: Int, durationMs: Long): Long {
        require(frameRate in 1..240)
        require(direction == -1 || direction == 1)
        require(durationMs >= 0L)
        val currentFrame = kotlin.math.round(positionMs.coerceAtLeast(0L) * frameRate / 1_000.0).toLong()
        val finalFrame = kotlin.math.floor(durationMs * frameRate / 1_000.0).toLong().coerceAtLeast(0L)
        val nextFrame = (currentFrame + direction).coerceIn(0L, finalFrame)
        return kotlin.math.round(nextFrame * 1_000.0 / frameRate).toLong().coerceIn(0L, durationMs)
    }

    /** Snap to the nearest frame, preferring a nearby clip boundary within half a frame. */
    fun snapToFrame(positionMs: Long, frameRate: Int, clipDurationsMs: List<Long>): Long {
        require(frameRate in 1..240)
        if (clipDurationsMs.isEmpty() || clipDurationsMs.any { it <= 0L }) return 0L
        val total = durationMs(clipDurationsMs)
        val bounded = positionMs.coerceIn(0L, total)
        val frameMs = 1_000.0 / frameRate
        val nearestFrame = kotlin.math.round(bounded / frameMs).let { kotlin.math.round(it * frameMs).toLong() }
            .coerceIn(0L, total)
        val halfFrame = kotlin.math.ceil(frameMs / 2.0).toLong()
        var boundary = 0L
        val boundaries = buildList {
            add(0L)
            clipDurationsMs.forEach { duration -> boundary = Math.addExact(boundary, duration); add(boundary) }
        }
        val nearestBoundary = boundaries.minByOrNull { kotlin.math.abs(it - bounded) }
        return if (nearestBoundary != null && kotlin.math.abs(nearestBoundary - bounded) <= halfFrame) {
            nearestBoundary
        } else nearestFrame
    }
}

/** Small, explicit preview budget: no more than eight simultaneous extra audio decoders. */
internal data class StudioMoviePreviewAudioCue(
    val trackId: String,
    val itemId: String,
    val sourceUri: String,
    val timelineStartMs: Long,
    val sourceInMs: Long,
    val sourceOutMs: Long,
    val playbackSpeed: Float,
    val volume: Float,
    val muted: Boolean,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L
) {
    val timelineDurationMs: Long
        get() = ((sourceOutMs - sourceInMs) / playbackSpeed).toLong().coerceAtLeast(0L)
}

internal object StudioMoviePreviewAudioPolicy {
    const val MAX_SIMULTANEOUS_PREVIEW_DECODERS = 8

    fun cues(tracks: List<StudioTimelineTrack>): List<StudioMoviePreviewAudioCue> =
        tracks.asSequence()
            .filter { it.kind == StudioTrackKind.AUDIO && it.id != "audio-music" && !it.muted }
            .flatMap { track ->
                track.items.asSequence().mapNotNull { item ->
                    val uri = item.sourceUri?.takeIf { it.startsWith("content:") || it.startsWith("file:") }
                        ?: return@mapNotNull null
                    if (item.timelineStartMs < 0L || item.sourceInMs < 0L ||
                        item.sourceOutMs <= item.sourceInMs ||
                        !item.playbackSpeed.isFinite() || item.playbackSpeed !in 0.25f..4f ||
                        !item.volume.isFinite() || item.volume !in 0f..1f ||
                        item.fadeInMs !in 0L..item.durationMs || item.fadeOutMs !in 0L..item.durationMs) return@mapNotNull null
                    StudioMoviePreviewAudioCue(
                        track.id, item.id, uri, item.timelineStartMs, item.sourceInMs,
                        item.sourceOutMs, item.playbackSpeed, item.volume, track.muted,
                        item.fadeInMs, item.fadeOutMs
                    )
                }
            }
            .take(MAX_SIMULTANEOUS_PREVIEW_DECODERS)
            .toList()

    fun sourcePositionMs(cue: StudioMoviePreviewAudioCue, moviePositionMs: Long): Long? {
        val elapsed = moviePositionMs - cue.timelineStartMs
        if (elapsed < 0L || elapsed >= cue.timelineDurationMs) return null
        return (cue.sourceInMs + elapsed * cue.playbackSpeed)
            .toLong().coerceIn(cue.sourceInMs, cue.sourceOutMs - 1L)
    }
}

/** Track-level A/V timing gate applied to the finished MP4 after remux. */
internal object StudioMp4AvSyncPolicy {
    fun validate(
        videoFirstPtsUs: Long,
        videoLastPtsUs: Long,
        audioFirstPtsUs: Long,
        audioLastPtsUs: Long,
        videoFrameRate: Int
    ): List<String> {
        if (videoFrameRate !in 1..240) return listOf("The finished movie has an invalid video frame rate.")
        if (listOf(videoFirstPtsUs, videoLastPtsUs, audioFirstPtsUs, audioLastPtsUs).any { it < 0L }) {
            return listOf("The finished movie has invalid audio/video timestamps.")
        }
        val toleranceUs = maxOf(150_000L, 1_000_000L / videoFrameRate + 21_334L)
        return buildList {
            if (kotlin.math.abs(videoFirstPtsUs - audioFirstPtsUs) > toleranceUs) {
                add("The finished audio and video start too far apart.")
            }
            if (kotlin.math.abs(videoLastPtsUs - audioLastPtsUs) > toleranceUs) {
                add("The finished audio and video end too far apart.")
            }
        }
    }
}

/** Pure thresholds used by device diagnostics; this is not a substitute for real-device profiling. */
internal object StudioMovieExportPerformancePolicy {
    fun warnings(thermalStatus: Int?, availableMemoryBytes: Long, outputDurationMs: Long): List<String> =
        buildList {
            if (availableMemoryBytes < 128L * 1024L * 1024L) {
                add("This phone has very little free memory. Close other apps before exporting.")
            }
            if (thermalStatus != null && thermalStatus >= 3) {
                add("This phone is hot. Let it cool before a long movie export.")
            }
            if (outputDurationMs <= 0L) add("The movie duration could not be measured for export diagnostics.")
        }

    fun slowExportWarnings(elapsedMs: Long, outputDurationMs: Long): List<String> =
        if (elapsedMs > 0L && outputDurationMs > 0L && elapsedMs > outputDurationMs * 2L) {
            listOf("This export took more than twice the finished movie's running time on this phone.")
        } else emptyList()
}
