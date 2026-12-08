package com.nearer.app

/**
 * Validates the saved secondary picture lanes before preview or export turns them into
 * parallel Media3 video sequences. This is deliberately a planning boundary: it never
 * silently drops a lane or guesses how overlapping clips should be composited.
 */
internal data class StudioVideoLaneWindow(
    val trackId: String,
    val itemId: String,
    val sourceUri: String,
    val startMs: Long,
    val sourceInMs: Long,
    val sourceOutMs: Long,
    val playbackSpeed: Float,
    val opacity: Float,
    val zIndex: Int
) {
    val durationMs: Long
        get() = ((sourceOutMs - sourceInMs).toDouble() / playbackSpeed.toDouble()).toLong()
    val endMs: Long get() = startMs + durationMs
}

internal data class StudioMultiTrackVideoLanePlan(
    val windows: List<StudioVideoLaneWindow>,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
    val isEmpty: Boolean get() = windows.isEmpty()
    val durationMs: Long get() = windows.maxOfOrNull { it.endMs } ?: 0L
}

internal object StudioMultiTrackVideoLanePlanner {
    const val MAX_SECONDARY_LANES = 8
    const val MAX_ITEMS = 32
    private const val MAX_DURATION_MS = 86_400_000L

    /** Retains independent user-created lanes when the editor regenerates its main lanes. */
    fun preserveSecondaryLanes(
        generated: StudioMultiTrackProject,
        previous: StudioMultiTrackProject
    ): StudioMultiTrackProject {
        val preserved = previous.tracks.filter { track ->
            (track.kind == StudioTrackKind.VIDEO && track.id != "video-main") ||
                (track.kind == StudioTrackKind.AUDIO && track.id != "audio-music")
        }
        val preservedEndMs = preserved.flatMap { it.items }.maxOfOrNull { it.timelineEndMs } ?: 0L
        return generated.copy(
            tracks = generated.tracks + preserved,
            durationMs = maxOf(generated.durationMs, preservedEndMs)
        )
    }

    fun build(
        project: StudioMultiTrackProject,
        mainTrackId: String = "video-main",
        maximumDurationMs: Long = MAX_DURATION_MS
    ): StudioMultiTrackVideoLanePlan {
        val errors = mutableListOf<String>()
        if (maximumDurationMs !in 1L..MAX_DURATION_MS) {
            errors += "Movie duration is outside the supported 24-hour limit."
        }
        val lanes = project.tracks.filter {
            it.kind == StudioTrackKind.VIDEO && it.id != mainTrackId && it.items.isNotEmpty()
        }
        if (lanes.size > MAX_SECONDARY_LANES) {
            errors += "A movie can contain at most $MAX_SECONDARY_LANES extra video rows."
        }
        val itemCount = lanes.sumOf { it.items.size }
        if (itemCount > MAX_ITEMS) errors += "Extra video rows contain more than $MAX_ITEMS clips."

        val trackIds = mutableSetOf<String>()
        val itemIds = mutableSetOf<String>()
        val windows = mutableListOf<StudioVideoLaneWindow>()
        lanes.forEachIndexed { laneIndex, lane ->
            if (lane.id.isBlank() || !trackIds.add(lane.id)) {
                errors += "Extra video row IDs must be present and unique."
            }
            val sorted = lane.items.sortedWith(compareBy<StudioTimelineItem> { it.timelineStartMs }.thenBy { it.id })
            sorted.forEachIndexed { index, item ->
                if (item.id.isBlank() || !itemIds.add(lane.id + "/" + item.id)) {
                    errors += "Every extra video clip must have a unique ID in its row."
                }
                val uri = item.sourceUri?.takeIf { it.isNotBlank() }
                if (uri == null) errors += "An extra video clip is missing its saved media file."
                if (item.timelineStartMs !in 0L until MAX_DURATION_MS ||
                    item.sourceInMs < 0L || item.sourceOutMs <= item.sourceInMs ||
                    !item.playbackSpeed.isFinite() || item.playbackSpeed !in 0.25f..4f ||
                    !item.opacity.isFinite() || item.opacity !in 0f..1f
                ) {
                    errors += "An extra video clip has invalid timing or transparency settings."
                    return@forEachIndexed
                }
                val duration = item.durationMs
                if (duration <= 0L || item.timelineStartMs > Long.MAX_VALUE - duration) {
                    errors += "An extra video clip has an invalid duration."
                    return@forEachIndexed
                }
                val end = item.timelineStartMs + duration
                if (end > maximumDurationMs) {
                    errors += "An extra video clip extends beyond the movie's supported duration."
                    return@forEachIndexed
                }
                val previous = sorted.getOrNull(index - 1)
                if (previous != null && item.timelineStartMs < previous.timelineEndMs) {
                    errors += "Clips in the same extra video row overlap. Move one so it starts after the previous clip ends."
                }
                if (uri != null) {
                    windows += StudioVideoLaneWindow(
                        trackId = lane.id,
                        itemId = item.id,
                        sourceUri = uri,
                        startMs = item.timelineStartMs,
                        sourceInMs = item.sourceInMs,
                        sourceOutMs = item.sourceOutMs,
                        playbackSpeed = item.playbackSpeed,
                        opacity = item.opacity,
                        zIndex = laneIndex + 1
                    )
                }
            }
        }
        return StudioMultiTrackVideoLanePlan(windows, errors.distinct())
    }
}
