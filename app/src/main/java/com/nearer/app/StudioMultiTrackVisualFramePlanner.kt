package com.nearer.app

/**
 * Connects the saved multi-track edit-decision model to the deterministic visual frame graph.
 *
 * This is the common planning entry point for a future preview/export renderer: it preserves
 * concurrent video lanes, item timing, source trims, playback speed and track ordering. It does
 * not decode media, allocate GPU resources or claim to export pixels.
 */
internal data class StudioMultiTrackVisualFrameResult(
    val renderPlan: StudioRenderPlan,
    val timelinePlan: StudioCompositionTimelinePlan,
    val framePlan: StudioCompositionFramePlan,
    val visualPlan: StudioVisualFramePlan,
    val warnings: List<String>,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
    /** False when procedural text/effect lanes still need their own renderer assets. */
    val isComplete: Boolean get() = isValid && warnings.isEmpty()
}

/**
 * Builds one visual frame directly from the project's saved lanes.
 *
 * The order of VIDEO tracks in StudioMultiTrackProject is the default back-to-front z-order.
 * A renderer may later supply persisted per-layer blend/effect/transform metadata, but this
 * adapter deliberately does not invent those settings.
 */
internal object StudioMultiTrackVisualFramePlanner {
    fun build(
        project: StudioMultiTrackProject,
        timestampUs: Long
    ): StudioMultiTrackVisualFrameResult {
        require(timestampUs >= 0L) { "Frame timestamp cannot be negative." }

        val renderPlan = StudioRenderPlanBuilder.build(project)
        val timelinePlan = StudioCompositionTimelinePlanBuilder.build(renderPlan)
        val framePlan = StudioCompositionFramePlanner.build(timelinePlan)
        val frame = framePlan.frameAt(timestampUs)

        val videoTrackOrder = project.tracks
            .filter { it.kind == StudioTrackKind.VIDEO }
            .mapIndexed { index, track -> track.id to index }
            .toMap()

        val specs = renderPlan.videoTracks.flatMap { track ->
            val zIndex = videoTrackOrder[track.id] ?: 0
            track.clips.map { clip ->
                StudioVisualLayerSpec(
                    trackId = clip.trackId,
                    itemId = clip.itemId,
                    zIndex = zIndex
                )
            }
        }
        val visualPlan = StudioVisualLayerGraph.build(frame, specs)
        val errors = (renderPlan.errors + timelinePlan.errors + framePlan.errors + visualPlan.errors).distinct()

        return StudioMultiTrackVisualFrameResult(
            renderPlan = renderPlan,
            timelinePlan = timelinePlan,
            framePlan = framePlan,
            visualPlan = visualPlan,
            warnings = renderPlan.warnings,
            errors = errors
        )
    }
}
