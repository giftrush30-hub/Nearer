package com.nearer.app

/**
 * Deterministic per-PTS scene plan shared by the Filament preview and export renderers.
 *
 * The planner owns no native resources and performs no GL work. Actors are ordered back-to-front
 * by z-index with actor ID as a stable tie-breaker. A missing animation sample means that actor
 * remains in its default/rest pose for this frame.
 */
internal data class StudioFilamentSharedSceneFrame(
    val presentationTimeUs: Long,
    val actorsBackToFront: List<StudioFilamentMovieActor>,
    val animationByActorId: Map<String, Studio3DAnimationExportSample>
)

internal data class StudioFilamentSharedSceneFrameCompilation(
    val frame: StudioFilamentSharedSceneFrame?,
    val errors: List<String>
) {
    val isValid: Boolean get() = frame != null && errors.isEmpty()
}

internal object StudioFilamentSharedSceneFramePlanner {
    fun compile(
        actors: List<StudioFilamentMovieActor>,
        presentationTimeUs: Long,
        animationSamples: List<Studio3DAnimationExportSample>
    ): StudioFilamentSharedSceneFrameCompilation {
        val errors = mutableListOf<String>()
        if (presentationTimeUs < 0L) errors += "Scene presentation time cannot be negative."
        if (actors.isEmpty()) errors += "A shared 3D scene must contain at least one actor."
        if (actors.size > StudioFilamentMultiActorFramePolicy.MAX_ACTORS) {
            errors += "A shared 3D scene can contain at most ${StudioFilamentMultiActorFramePolicy.MAX_ACTORS} actors."
        }
        if (actors.any { it.actorId.isBlank() || it.actorId.length > 128 }) {
            errors += "Every shared-scene actor must have a valid 1–128 character ID."
        }
        if (actors.map { it.actorId }.distinct().size != actors.size) {
            errors += "Shared-scene actor IDs must be unique."
        }
        if (actors.any { it.timelineStartMs < 0L || it.timelineEndMs <= it.timelineStartMs }) {
            errors += "Every shared-scene actor needs a valid positive visibility window."
        }
        val maxSafeTimelineMs = Long.MAX_VALUE / 1_000L
        if (actors.any {
                it.timelineStartMs > maxSafeTimelineMs ||
                    (it.timelineEndMs != Long.MAX_VALUE && it.timelineEndMs > maxSafeTimelineMs)
            }) {
            errors += "Shared-scene visibility timestamps exceed the supported microsecond range."
        }

        val actorIds = actors.map { it.actorId }.toSet()
        val unknownSamples = animationSamples.map { it.actorId }.toSet() - actorIds
        if (unknownSamples.isNotEmpty()) {
            errors += "Animation samples reference unloaded actors: ${unknownSamples.sorted().joinToString()}."
        }
        val duplicateSamples = animationSamples.groupingBy { it.actorId }.eachCount()
            .filterValues { it > 1 }.keys
        if (duplicateSamples.isNotEmpty()) {
            errors += "An actor can have only one animation sample per frame: ${duplicateSamples.sorted().joinToString()}."
        }
        if (animationSamples.any { it.animationName.isBlank() || it.animationName.length > 80 || it.animationTimeUs < 0L }) {
            errors += "Animation samples need a valid name and non-negative animation time."
        }

        if (errors.isNotEmpty()) return StudioFilamentSharedSceneFrameCompilation(null, errors.distinct())

        val visible = actors.asSequence()
            .filter { actor ->
                val startUs = Math.multiplyExact(actor.timelineStartMs, 1_000L)
                val endUs = if (actor.timelineEndMs == Long.MAX_VALUE) Long.MAX_VALUE
                    else Math.multiplyExact(actor.timelineEndMs, 1_000L)
                presentationTimeUs >= startUs && presentationTimeUs < endUs
            }
            .sortedWith(compareBy<StudioFilamentMovieActor> { it.zIndex }.thenBy { it.actorId })
            .toList()
        val samplesByActor = animationSamples.associateBy { it.actorId }
            .filterKeys { actorId -> visible.any { it.actorId == actorId } }

        return StudioFilamentSharedSceneFrameCompilation(
            StudioFilamentSharedSceneFrame(
                presentationTimeUs = presentationTimeUs,
                actorsBackToFront = visible,
                animationByActorId = samplesByActor
            ),
            emptyList()
        )
    }
}
