package com.nearer.app

/** Converts independent audio lanes in a movie edit-decision list into offline PCM cues. */
internal data class StudioMultiTrackAudioCueResult(
    val cues: List<StudioAudioMixCue>,
    val durationMs: Long,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

internal object StudioMultiTrackAudioCueAdapter {
    fun build(
        tracks: List<StudioTimelineTrack>,
        excludedTrackIds: Set<String> = setOf("audio-music"),
        maximumDurationMs: Long? = null
    ): StudioMultiTrackAudioCueResult {
        val errors = mutableListOf<String>()
        if (maximumDurationMs != null && maximumDurationMs !in 1L..StudioRenderPlanBuilder.MAX_DURATION_MS) {
            errors += "The movie duration for independent audio lanes is invalid."
        }
        val audioTracks = tracks.filter { it.kind == StudioTrackKind.AUDIO && it.id !in excludedTrackIds }
        if (audioTracks.size > StudioAudioMixPlanner.MAX_TRACKS) {
            errors += "The movie has too many independent audio lanes."
        }
        if (audioTracks.map { it.id }.toSet().size != audioTracks.size ||
            audioTracks.any { it.id.isBlank() }) {
            errors += "Audio lane IDs must be non-empty and unique."
        }

        val cues = mutableListOf<StudioAudioMixCue>()
        audioTracks.forEach trackLoop@ { track ->
            if (track.items.size > StudioMovieAudioCuePlanner.MAX_CUES) {
                errors += "${track.name}: this audio lane contains too many clips."
            }
            track.items.forEach itemLoop@ { item ->
                val uri = item.sourceUri
                if (uri.isNullOrBlank()) {
                    errors += "${track.name}: an audio clip is missing its source file."
                    return@itemLoop
                }
                val timelineEndMs = runCatching { Math.addExact(item.timelineStartMs, item.durationMs) }.getOrNull()
                if (item.timelineStartMs !in 0L..StudioRenderPlanBuilder.MAX_DURATION_MS ||
                    item.sourceInMs < 0L || item.sourceOutMs <= item.sourceInMs ||
                    item.sourceOutMs > StudioRenderPlanBuilder.MAX_DURATION_MS ||
                    timelineEndMs == null || timelineEndMs !in item.timelineStartMs..StudioRenderPlanBuilder.MAX_DURATION_MS) {
                    errors += "${track.name}: an audio clip has an invalid trim or timeline position."
                    return@itemLoop
                }
                if (!item.volume.isFinite() || item.volume !in 0f..1f) {
                    errors += "${track.name}: audio volume must be between 0% and 100% for movie export."
                    return@itemLoop
                }
                if (!item.playbackSpeed.isFinite() || item.playbackSpeed !in 0.25f..4f) {
                    errors += "${track.name}: audio speed must be between 0.25x and 4x."
                    return@itemLoop
                }
                val boundedSourceOutMs = maximumDurationMs?.let { limit ->
                    if (item.timelineStartMs >= limit) {
                        errors += "${track.name}: an audio clip starts beyond the end of the movie."
                        return@itemLoop
                    }
                    val availableTimelineMs = limit - item.timelineStartMs
                    val availableSourceMs = (availableTimelineMs * item.playbackSpeed).toLong()
                    minOf(item.sourceOutMs, item.sourceInMs + availableSourceMs)
                } ?: item.sourceOutMs
                if (boundedSourceOutMs <= item.sourceInMs) {
                    errors += "${track.name}: an audio clip has no playable time inside the movie."
                    return@itemLoop
                }
                cues += StudioAudioMixCue(
                    id = "lane:${track.id}:${item.id}",
                    sourceUri = uri,
                    timelineStartMs = item.timelineStartMs,
                    sourceInMs = item.sourceInMs,
                    sourceOutMs = boundedSourceOutMs,
                    gain = item.volume,
                    fadeInMs = item.fadeInMs.coerceAtMost(((boundedSourceOutMs - item.sourceInMs) / item.playbackSpeed).toLong()),
                    fadeOutMs = item.fadeOutMs.coerceAtMost(((boundedSourceOutMs - item.sourceInMs) / item.playbackSpeed).toLong()),
                    pan = item.pan,
                    muted = track.muted,
                    playbackSpeed = item.playbackSpeed
                )
            }
        }
        if (cues.size > StudioMovieAudioCuePlanner.MAX_CUES) {
            errors += "The independent movie audio lanes exceed the safe clip limit."
        }
        errors += StudioAudioMixPlanner.validate(cues, 48_000).errors
        return StudioMultiTrackAudioCueResult(
            cues = cues,
            durationMs = cues.maxOfOrNull { it.timelineEndMs } ?: 0L,
            errors = errors.distinct()
        )
    }
}
