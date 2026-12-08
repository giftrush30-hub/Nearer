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
            errors += "Your movie has a second video row. NeaRer saves those clips, but cannot combine a second row into the finished movie yet. Move the extra clips onto the main row before exporting."
        }

        // The offline PCM adapter now supports multiple independent audio lanes and clips,
        // including per-clip trim, gain, fades and stereo pan. Reuse its exact validation
        // rather than maintaining a stale one-lane restriction in the export preflight.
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
