package com.nearer.app

/**
 * The current offline MP4 export pipeline renders the main video sequence and one optional
 * background-music bed. Reject additional saved media lanes until a multi-input renderer and
 * multi-track audio mixer are connected; never silently export a flattened/incomplete movie.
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
        val populatedAudioTracks = project.tracks.filter {
            it.kind == StudioTrackKind.AUDIO && !it.muted && it.items.isNotEmpty()
        }
        if (populatedAudioTracks.any { it.id != "audio-music" }) {
            errors += "This export path currently mixes original clip audio and one background-music lane. Additional audio lanes must be mixed before export."
        }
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
