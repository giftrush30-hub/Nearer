package com.nearer.app

/**
 * Pure contract for the shared-scene actor compositor.
 *
 * Each character gets one of Filament's eight visibility bits and one light channel. Movie export
 * renders each visible actor into one reusable transparent Filament target, then composites it
 * immediately over the current Media3 output before the target is reused. This planner defines
 * deterministic pass order and validates the estimated render-target memory ceiling. Native
 * pixel-level GPU validation is still required for final visual correctness.
 */
internal data class StudioFilamentActorAppearance(
    val actorId: String,
    val zIndex: Int,
    val opacity: Float = 1f,
    val blendMode: StudioVisualBlendMode = StudioVisualBlendMode.NORMAL,
    val maskCount: Int = 0
)

internal data class StudioFilamentActorCompositePass(
    val actorId: String,
    val zIndex: Int,
    val visibilityBit: Int,
    val lightChannel: Int,
    val opacity: Float,
    val blendMode: StudioVisualBlendMode,
    val maskCount: Int
)

internal data class StudioFilamentActorCompositingPlan(
    val width: Int,
    val height: Int,
    val passes: List<StudioFilamentActorCompositePass>,
    val estimatedTargetBytes: Long,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

internal object StudioFilamentActorCompositingPlanner {
    const val MAX_ACTORS = 7
    const val MAX_MASKS_PER_ACTOR = 8
    // One RGBA8+depth Filament actor target, one reusable RGBA8 backdrop copy, and
    // one RGBA8 Media3 output target. This is a planning estimate, not driver allocation.
    const val BYTES_PER_PIXEL = 16
    const val MAX_TARGET_BYTES = 120L * 1024L * 1024L

    fun passesFor(actors: List<StudioFilamentActorAppearance>): List<StudioFilamentActorCompositePass> {
        val errors = mutableListOf<String>()
        if (actors.isEmpty()) errors += "Add at least one 3D character before compositing."
        if (actors.size > MAX_ACTORS) errors += "Actor compositing supports at most $MAX_ACTORS characters."
        if (actors.map { it.actorId }.distinct().size != actors.size || actors.any { it.actorId.isBlank() }) {
            errors += "Every composited character must have a unique non-empty ID."
        }
        actors.forEach { actor ->
            if (!actor.opacity.isFinite() || actor.opacity !in 0f..1f) errors += "${actor.actorId}: opacity must be between 0 and 1."
            if (actor.maskCount !in 0..MAX_MASKS_PER_ACTOR) errors += "${actor.actorId}: at most $MAX_MASKS_PER_ACTOR masks are supported per character."
        }
        require(errors.isEmpty()) { errors.distinct().joinToString(" ") }
        return actors.sortedWith(compareBy<StudioFilamentActorAppearance> { it.zIndex }.thenBy { it.actorId })
            .mapIndexed { index, actor ->
                StudioFilamentActorCompositePass(
                    actorId = actor.actorId,
                    zIndex = actor.zIndex,
                    visibilityBit = 1 shl (index + 1),
                    lightChannel = index,
                    opacity = actor.opacity,
                    blendMode = actor.blendMode,
                    maskCount = actor.maskCount
                )
            }
    }

    fun plan(width: Int, height: Int, actors: List<StudioFilamentActorAppearance>): StudioFilamentActorCompositingPlan {
        val errors = mutableListOf<String>()
        if (width <= 0 || height <= 0 || width.toLong() * height.toLong() > StudioGpuBlendPlanner.MAX_PIXELS) {
            errors += "Actor compositing dimensions must be positive and no larger than 16 megapixels."
        }
        if (actors.isEmpty()) errors += "Add at least one 3D character before compositing."
        if (actors.size > MAX_ACTORS) errors += "Actor compositing supports at most $MAX_ACTORS characters."
        if (actors.map { it.actorId }.distinct().size != actors.size || actors.any { it.actorId.isBlank() }) {
            errors += "Every composited character must have a unique non-empty ID."
        }
        actors.forEach { actor ->
            if (!actor.opacity.isFinite() || actor.opacity !in 0f..1f) {
                errors += "${actor.actorId}: opacity must be between 0 and 1."
            }
            if (actor.maskCount !in 0..MAX_MASKS_PER_ACTOR) {
                errors += "${actor.actorId}: at most $MAX_MASKS_PER_ACTOR masks are supported per character."
            }
        }
        val estimated = if (width > 0 && height > 0) width.toLong() * height.toLong() * BYTES_PER_PIXEL else 0L
        if (estimated > MAX_TARGET_BYTES) {
            errors += "The reusable actor and blend targets exceed Studio's 120 MiB GPU target budget."
        }
        val passes = if (errors.isEmpty()) passesFor(actors) else emptyList()
        return StudioFilamentActorCompositingPlan(width, height, passes, estimated, errors.distinct())
    }
}

/** Pixel oracle for actor appearance; GPU output must match this straight-alpha reference. */
internal object StudioFilamentActorCompositeReference {
    fun composite(
        backdrop: StudioRgba,
        actor: StudioRgba,
        opacity: Float,
        maskAlpha: Float,
        blendMode: StudioVisualBlendMode
    ): StudioRgba {
        require(maskAlpha.isFinite() && maskAlpha in 0f..1f) { "Mask alpha must be between 0 and 1." }
        return StudioGpuBlendReference.composite(
            backdrop = backdrop,
            source = actor.copy(alpha = actor.alpha * maskAlpha),
            opacity = opacity,
            mode = blendMode
        )
    }
}
