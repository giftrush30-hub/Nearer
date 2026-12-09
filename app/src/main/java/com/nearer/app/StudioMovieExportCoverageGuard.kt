package com.nearer.app

/**
 * Fails closed only for timeline content the offline movie renderer cannot represent.
 * Secondary video rows are now assembled into Media3 visual sequences and composited
 * during both preview and export. Independent audio lanes are mixed by the PCM adapter.
 */
internal object StudioMovieExportCoverageGuard {
    fun validate(project: StudioMultiTrackProject): List<String> {
        val errors = mutableListOf<String>()
        val populatedVideoTracks = project.tracks.filter {
            it.kind == StudioTrackKind.VIDEO && it.items.isNotEmpty()
        }

        // Multi-row video is supported by StudioMultiTrackVideoSequenceAssembler.
        // Keep validating the main row's sequential-only constraint separately.
        errors += StudioMultiTrackAudioCueAdapter.build(project.tracks).errors

        val musicTrack = project.tracks.firstOrNull { it.id == "audio-music" }
        if (musicTrack != null && !musicTrack.muted && musicTrack.items.size > 1) {
            errors += "You have more than one background-music item. For now, combine them into one music file or remove the extra item before exporting."
        }
        populatedVideoTracks.firstOrNull { it.id == "video-main" }?.items
            ?.sortedWith(compareBy<StudioTimelineItem> { it.timelineStartMs }.thenBy { it.id })
            ?.zipWithNext()
            ?.forEach { (left, right) ->
                if (right.timelineStartMs < left.timelineEndMs) {
                    errors += "Two clips on your main video row overlap. Move one so it starts after the previous clip ends before exporting."
                }
            }
        return errors.distinct()
    }
}
