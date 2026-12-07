package com.nearer.app

/**
 * Fails closed only for timeline content the current offline movie renderer cannot represent.
 * The main picture lane is still the only supported video lane; independent audio lanes are
 * mixed by StudioMultiTrackAudioCueAdapter and must not be rejected here.
 */
internal object StudioMovieExportCoverageGuard {
    fun validate(project: StudioMultiTrackProject): List<String> {
        val errors = mutableListOf<String>()
        val populatedVideoTracks = project.tracks.filter {
            it.kind == StudioTrackKind.VIDEO && it.items.isNotEmpty()
        }
        if (populatedVideoTracks.any { it.id != "video-main" } || populatedVideoTracks.size > 1) {
            errors += "This export path currently renders one main video lane. Additional video lanes are saved but must be rendered before export."
        }

        // The offline PCM adapter now supports multiple independent audio lanes and clips,
        // including per-clip trim, gain, fades and stereo pan. Reuse its exact validation
        // rather than maintaining a stale one-lane restriction in the export preflight.
        errors += StudioMultiTrackAudioCueAdapter.build(project.tracks).errors

        val musicTrack = project.tracks.firstOrNull { it.id == "audio-music" }
        if (musicTrack != null && !musicTrack.muted && musicTrack.items.size > 1) {
            errors += "The current export path supports one background-music item. Combine or render multiple music items before export."
        }
        populatedVideoTracks.firstOrNull { it.id == "video-main" }?.items
            ?.sortedWith(compareBy<StudioTimelineItem> { it.timelineStartMs }.thenBy { it.id })
            ?.zipWithNext()
            ?.forEach { (left, right) ->
                if (right.timelineStartMs < left.timelineEndMs) {
                    errors += "Overlapping clips on the main video lane require the multi-track compositor before export."
                }
            }
        return errors.distinct()
    }
}
