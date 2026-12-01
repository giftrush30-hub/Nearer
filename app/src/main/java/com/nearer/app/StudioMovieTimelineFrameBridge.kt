package com.nearer.app

/**
 * Stable identity for a clip occurrence on the movie timeline.
 *
 * A source URI is not a clip identity: the same file can be inserted more than once.
 * Including the timeline occurrence prevents duplicate IDs when a user reuses a source.
 */
internal object StudioVideoClipItemIdentity {
    fun id(index: Int, sourceUri: String): String {
        require(index >= 0) { "Clip index cannot be negative." }
        require(sourceUri.isNotBlank()) { "Clip source URI cannot be blank." }
        return "clip-$index-${sourceUri.hashCode()}"
    }
}

/**
 * Resolves a saved timeline clip into the same visual draw command consumed by the
 * Media3 effect compiler. This is a planning bridge, not a pixel renderer.
 */
internal object StudioMovieTimelineFrameBridge {
    fun commandForClip(
        project: StudioMultiTrackProject,
        clipIndex: Int,
        sourceUri: String
    ): StudioVisualDrawCommand? {
        val itemId = StudioVideoClipItemIdentity.id(clipIndex, sourceUri)
        val track = project.tracks.firstOrNull { it.id == "video-main" } ?: return null
        val item = track.items.firstOrNull { it.id == itemId } ?: return null
        val timestampUs = Math.multiplyExact(item.timelineStartMs, 1_000L)
        val result = StudioMultiTrackVisualFramePlanner.build(project, timestampUs)
        check(result.isValid) {
            "The saved movie timeline cannot be rendered: ${result.errors.joinToString(" ")}"
        }
        return result.visualPlan.drawCommands.firstOrNull {
            it.trackId == track.id && it.itemId == itemId
        }
    }
}
