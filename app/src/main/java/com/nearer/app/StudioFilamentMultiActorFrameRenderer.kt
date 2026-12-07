package com.nearer.app

/**
 * One locally imported actor in a multi-character Studio scene.
 * Movie export isolates each actor with Filament visibility layers, then applies its saved
 * opacity, mask, and blend mode before the shared render target is reused.
 */
internal data class StudioFilamentMovieActor(
    val actorId: String,
    val glbBytes: ByteArray,
    val zIndex: Int,
    val transform: StudioFilamentTransformSettings = StudioFilamentTransformSettings(),
    val timelineStartMs: Long = 0L,
    val timelineEndMs: Long = Long.MAX_VALUE,
    val opacity: Float = 1f,
    val mask: StudioFilamentActorMask = StudioFilamentActorMask(),
    val blendMode: StudioVisualBlendMode = StudioVisualBlendMode.NORMAL
)

/**
 * Pure validation for the multi-actor off-screen target allocation.
 * Kept separate from Filament so limits can be regression-tested without native GPU setup.
 */
internal object StudioFilamentMultiActorFramePolicy {
    const val MAX_ACTORS = StudioFilamentMovieActorStore.MAX_ACTORS
    const val MAX_TOTAL_GLB_BYTES = 96L * 1024L * 1024L

    fun isActorVisibleAt(actor: StudioFilamentMovieActor, presentationTimeUs: Long): Boolean {
        val startUs = actor.timelineStartMs * 1_000L
        val endUs = if (actor.timelineEndMs == Long.MAX_VALUE) Long.MAX_VALUE else actor.timelineEndMs * 1_000L
        return presentationTimeUs >= startUs && presentationTimeUs < endUs
    }

    fun validateTotalGlbBytes(totalBytes: Long): String? = when {
        totalBytes < 0L -> "Total GLB source-data size cannot be negative."
        totalBytes > MAX_TOTAL_GLB_BYTES ->
            "The combined GLB source files exceed Studio's 96 MiB import-data limit. Remove a model or use smaller GLB assets."
        else -> null
    }

    /** Validate actual embedded image dimensions before Filament decodes native textures. */
    fun validateDecodedTextureMemory(actors: List<StudioFilamentMovieActor>): List<String> {
        val errors = mutableListOf<String>()
        var aggregateBytes = 0L
        actors.forEach { actor ->
            val estimate = StudioGlbTextureMemoryEstimator.estimate(actor.glbBytes)
            estimate.errors.forEach { errors += "${actor.actorId}: $it" }
            if (estimate.decodedBytes > Long.MAX_VALUE - aggregateBytes) {
                errors += "The combined 3D decoded-texture memory estimate overflowed."
                aggregateBytes = Long.MAX_VALUE
            } else {
                aggregateBytes += estimate.decodedBytes
            }
        }
        StudioGlbTextureMemoryEstimator.validateAggregate(aggregateBytes)?.let(errors::add)
        return errors.distinct()
    }

    const val BYTES_PER_PIXEL_WITH_DEPTH = 8
    const val MAX_TOTAL_TARGET_BYTES = 128L * 1024L * 1024L

    fun validate(width: Int, height: Int, actors: List<StudioFilamentMovieActor>): List<String> {
        val errors = mutableListOf<String>()
        if (width !in 1..Studio3DOffscreenFramePlan.MAX_WIDTH ||
            height !in 1..Studio3DOffscreenFramePlan.MAX_HEIGHT ||
            width.toLong() * height.toLong() > Studio3DOffscreenFramePlan.MAX_PIXELS) {
            errors += "Multi-actor output dimensions exceed the supported off-screen frame limits."
        }
        if (actors.isEmpty()) errors += "Add at least one 3D actor to the scene."
        if (actors.size > MAX_ACTORS) {
            errors += "A scene can contain at most $MAX_ACTORS simultaneously loaded 3D actors."
        }
        if (actors.map { it.actorId }.distinct().size != actors.size) {
            errors += "Every 3D actor must have a unique ID."
        }
        if (actors.any { it.actorId.isBlank() || it.actorId.length > 128 }) {
            errors += "3D actor IDs must contain 1–128 characters."
        }
        if (actors.any { it.timelineStartMs < 0L || it.timelineEndMs <= it.timelineStartMs }) {
            errors += "Every character needs a valid positive movie visibility window."
        }
        if (actors.any { it.glbBytes.isEmpty() }) {
            errors += "Every 3D actor needs a locally available GLB model."
        }
        val totalSourceBytes = actors.sumOf { it.glbBytes.size.toLong() }
        val sourceBudgetError = validateTotalGlbBytes(totalSourceBytes)
        sourceBudgetError?.let(errors::add)
        // Do not parse/decode embedded image payloads when the source-data cap is already
        // exceeded; validation itself must not amplify an oversized import's memory pressure.
        if (sourceBudgetError == null) errors += validateDecodedTextureMemory(actors)
        if (width > 0 && height > 0 && actors.isNotEmpty()) {
            val estimatedTargetBytes = width.toLong() * height.toLong() *
                BYTES_PER_PIXEL_WITH_DEPTH.toLong() * actors.size.toLong()
            if (estimatedTargetBytes > MAX_TOTAL_TARGET_BYTES) {
                errors += "This multi-character scene exceeds Studio's bounded GPU target budget. Reduce output resolution or the number of simultaneous actors."
            }
        }
        return errors
    }
}

/** Same-PTS actor textures awaiting the compositor's final GPU read and release. */
internal data class StudioFilamentMultiActorFrameLease(
    val token: Long,
    val frameIndex: Int,
    val presentationTimeUs: Long,
    val actors: List<Studio3DOffscreenGpuFrame>
)

/**
 * Bounded multi-actor orchestration for Filament's existing one-actor renderer.
 *
 * Every active actor is sampled at the same timeline PTS. The returned textures are ordered by
 * zIndex and actorId. The caller must composite all of them and release the lease only after the
 * final GPU read completes. The conservative budget includes colour and depth targets.
 */
internal class StudioFilamentMultiActorFrameRenderer(
    private val width: Int,
    private val height: Int,
    actors: List<StudioFilamentMovieActor>
) : AutoCloseable {
    private val ownerThreadId = Thread.currentThread().id
    private val renderers = linkedMapOf<String, StudioFilamentOffscreenFrameRenderer>()
    private val zOrder = actors.sortedWith(compareBy<StudioFilamentMovieActor> { it.zIndex }.thenBy { it.actorId })
    private var nextLeaseToken = 1L
    private var activeLeaseToken: Long? = null
    private var outstanding: MutableMap<String, Studio3DOffscreenGpuFrame>? = null
    private var originalLeaseFrames: Map<String, Studio3DOffscreenGpuFrame> = emptyMap()
    private var outstandingFrameIndex: Int? = null
    private var outstandingPtsUs: Long? = null
    private var closed = false

    init {
        val validationErrors = StudioFilamentMultiActorFramePolicy.validate(width, height, actors)
        require(validationErrors.isEmpty()) { validationErrors.joinToString(" ") }

        try {
            zOrder.forEach { actor ->
                val renderer = StudioFilamentOffscreenFrameRenderer(
                    actorId = actor.actorId,
                    width = width,
                    height = height,
                    transformSettings = actor.transform
                )
                renderers[actor.actorId] = renderer
                renderer.loadGlb(actor.glbBytes)
            }
        } catch (failure: Throwable) {
            renderers.values.toList().asReversed().forEach { renderer ->
                runCatching { renderer.close() }.exceptionOrNull()?.let(failure::addSuppressed)
            }
            renderers.clear()
            closed = true
            throw failure
        }
    }

    /** Render every scene actor at this timestamp; actors without a sample hold their default pose. */
    fun renderFrame(request: Studio3DOffscreenFrameRequest): StudioFilamentMultiActorFrameLease {
        checkThread()
        checkUsable()
        require(request.width == width && request.height == height)
        require(request.presentationTimeUs >= 0L && request.frameIndex >= 0)
        check(outstanding == null) {
            "Release the previous multi-actor frame after GPU composition before rendering another."
        }

        val framePlan = StudioFilamentSharedSceneFramePlanner.compile(
            actors = zOrder,
            presentationTimeUs = request.presentationTimeUs,
            animationSamples = request.animations
        )
        require(framePlan.isValid) { framePlan.errors.joinToString(" ") }
        val plannedFrame = checkNotNull(framePlan.frame)

        val rendered = linkedMapOf<String, Studio3DOffscreenGpuFrame>()
        try {
            plannedFrame.actorsBackToFront.forEach { actor ->
                val actorRequest = request.copy(
                    animations = listOfNotNull(plannedFrame.animationByActorId[actor.actorId])
                )
                val frame = renderers.getValue(actor.actorId).renderFrame(actorRequest)
                // Record ownership immediately. Even a failed metadata assertion must release
                // this texture rather than leaking the renderer's single outstanding slot.
                rendered[actor.actorId] = frame
                check(frame.actorId == actor.actorId &&
                    frame.width == width && frame.height == height &&
                    frame.presentationTimeUs == request.presentationTimeUs) {
                    "Filament returned a frame with mismatched actor, dimensions, or presentation timestamp."
                }
            }
        } catch (failure: Throwable) {
            rendered.forEach { (actorId, frame) ->
                runCatching { renderers.getValue(actorId).releaseFrame(frame) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
            }
            throw failure
        }

        val token = nextLeaseToken++
        check(token > 0L) { "Multi-actor frame lease token space exhausted." }
        originalLeaseFrames = rendered.toMap()
        outstanding = rendered.toMutableMap()
        outstandingFrameIndex = request.frameIndex
        outstandingPtsUs = request.presentationTimeUs
        activeLeaseToken = token
        return StudioFilamentMultiActorFrameLease(
            token = token,
            frameIndex = request.frameIndex,
            presentationTimeUs = request.presentationTimeUs,
            actors = rendered.values.toList()
        )
    }

    /**
     * Release actor textures after the compositor's final GPU read. Successfully released actors
     * are removed from the pending set, allowing a failed release to be retried without double-free.
     */
    fun releaseFrame(lease: StudioFilamentMultiActorFrameLease) {
        checkThread()
        checkUsable()
        check(activeLeaseToken == lease.token &&
            outstandingFrameIndex == lease.frameIndex &&
            outstandingPtsUs == lease.presentationTimeUs) {
            "Stale or duplicate multi-actor frame lease release."
        }
        check(lease.actors.size == originalLeaseFrames.size &&
            lease.actors.map { it.actorId }.distinct().size == lease.actors.size &&
            lease.actors.all { originalLeaseFrames[it.actorId] == it } &&
            lease.actors.map { it.actorId }.toSet() == originalLeaseFrames.keys) {
            "The frame lease must contain every original actor texture exactly once, unchanged."
        }
        val pending = checkNotNull(outstanding)
        var failure: Throwable? = null
        lease.actors.forEach { frame ->
            if (pending[frame.actorId] == frame) {
                try {
                    renderers.getValue(frame.actorId).releaseFrame(frame)
                    pending.remove(frame.actorId)
                } catch (caught: Throwable) {
                    if (failure == null) failure = caught else failure?.addSuppressed(caught)
                }
            }
        }
        if (pending.isEmpty()) {
            outstanding = null
            originalLeaseFrames = emptyMap()
            outstandingFrameIndex = null
            outstandingPtsUs = null
            activeLeaseToken = null
        }
        failure?.let { throw it }
    }

    override fun close() {
        if (closed) return
        checkThread()
        check(outstanding == null) {
            "Release the outstanding multi-actor GPU frame before closing the Filament scene."
        }
        var failure: Throwable? = null
        renderers.values.toList().asReversed().forEach { renderer ->
            try {
                renderer.close()
            } catch (caught: Throwable) {
                if (failure == null) failure = caught else failure?.addSuppressed(caught)
            }
        }
        renderers.clear()
        closed = true
        failure?.let { throw it }
    }

    private fun checkUsable() {
        check(!closed) { "Filament multi-actor renderer is closed." }
    }

    private fun checkThread() {
        check(ownerThreadId == Thread.currentThread().id) {
            "All multi-actor Filament operations must run on the initializing GL thread."
        }
    }

    companion object {
    }
}
