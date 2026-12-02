package com.nearer.app

/**
 * Pure frame-selection and producer-lease policy modelled on Media3 1.11.1
 * DefaultVideoCompositor. This is deliberately not wired into the live graph yet.
 *
 * The first registered input is the primary clock. Primary frames are consumed one
 * at a time. For each primary timestamp, a secondary chooses the closest queued frame,
 * with the earlier frame winning ties. Secondary frames remain queued and may be
 * selected again for later primary frames. Queue pruning retains the last secondary
 * frame at/before the next primary timestamp plus any later frames.
 *
 * The caller must call [completeBatch] only after GPU reads of that batch have
 * completed. This reference-counts reused secondary frames so producer slots cannot
 * be released while a previous output still samples them.
 */
internal data class StudioGpuMedia3FrameSelectionBatch(
    val batchId: Long,
    val presentationTimeUs: Long,
    val framesByInput: Map<Int, StudioGpuQueuedFrame>
)

internal data class StudioGpuMedia3FrameSelectionPoll(
    val batch: StudioGpuMedia3FrameSelectionBatch?,
    val releasedTextureTokens: List<Long>
)

internal enum class StudioGpuMedia3FrameOfferResult {
    ACCEPTED,
    UNKNOWN_INPUT,
    INPUT_ENDED,
    NON_MONOTONIC_TIMESTAMP,
    BACK_PRESSURE,
    DUPLICATE_TEXTURE_TOKEN
}

internal class StudioGpuMedia3FrameSelectionPlanner(
    inputIds: List<Int>,
    private val maxQueuedFramesPerInput: Int = 8
) {
    private val orderedInputIds = inputIds.toList()
    private val queues = orderedInputIds.associateWith { ArrayDeque<StudioGpuQueuedFrame>() }
    private val endedInputs = mutableSetOf<Int>()
    private val lastAcceptedTimestampUs = mutableMapOf<Int, Long>()
    private val inFlightUses = mutableMapOf<Long, Int>()
    private val pendingRelease = linkedSetOf<Long>()
    private val ownedTokens = mutableSetOf<Long>()
    // Keep an immutable token snapshot per batch. A caller must not be able to forge
    // or mutate a batch payload and release a different set of producer textures.
    private val inFlightBatchTokens = mutableMapOf<Long, Map<Int, Long>>()
    private var nextBatchId = 1L
    private var released = false

    init {
        require(orderedInputIds.size in 1..8) { "A Media3 composition requires 1..8 inputs." }
        require(orderedInputIds.distinct().size == orderedInputIds.size) { "Input IDs must be unique." }
        require(maxQueuedFramesPerInput in 2..16) { "Each input queue capacity must be within 2..16." }
    }

    val primaryInputId: Int get() = orderedInputIds.first()

    @Synchronized
    fun offer(frame: StudioGpuQueuedFrame): StudioGpuMedia3FrameOfferResult {
        if (released || frame.inputId !in queues) return StudioGpuMedia3FrameOfferResult.UNKNOWN_INPUT
        if (frame.inputId in endedInputs) return StudioGpuMedia3FrameOfferResult.INPUT_ENDED
        if (frame.presentationTimeUs < 0L) return StudioGpuMedia3FrameOfferResult.NON_MONOTONIC_TIMESTAMP
        if (frame.textureToken <= 0L || frame.textureToken in ownedTokens) {
            return StudioGpuMedia3FrameOfferResult.DUPLICATE_TEXTURE_TOKEN
        }
        val previous = lastAcceptedTimestampUs[frame.inputId]
        if (previous != null && frame.presentationTimeUs <= previous) {
            return StudioGpuMedia3FrameOfferResult.NON_MONOTONIC_TIMESTAMP
        }
        val queue = queues.getValue(frame.inputId)
        if (queue.size >= maxQueuedFramesPerInput) return StudioGpuMedia3FrameOfferResult.BACK_PRESSURE

        queue.addLast(frame)
        ownedTokens += frame.textureToken
        lastAcceptedTimestampUs[frame.inputId] = frame.presentationTimeUs

        if (frame.inputId == primaryInputId) {
            orderedInputIds.drop(1).forEach { releaseExcessSecondaryFrames(queues.getValue(it)) }
        } else {
            releaseExcessSecondaryFrames(queue)
        }
        return StudioGpuMedia3FrameOfferResult.ACCEPTED
    }

    /** Marks EOS. Returned tokens are safe for producer release on the graph GL executor. */
    @Synchronized
    fun signalEndOfInput(inputId: Int): List<Long> {
        if (released || inputId !in queues || !endedInputs.add(inputId)) return emptyList()
        val primaryQueue = queues.getValue(primaryInputId)
        if (primaryQueue.isEmpty() && inputId == primaryInputId) {
            releaseQueuedSecondaryFrames()
        }
        return drainSafeReleases()
    }

    /**
     * Selects one output at the primary timestamp. Set [outputSlotAvailable] to false
     * when the downstream texture pool is full; no frames are consumed in that case.
     */
    @Synchronized
    fun poll(outputSlotAvailable: Boolean = true): StudioGpuMedia3FrameSelectionPoll {
        if (released || !outputSlotAvailable) return StudioGpuMedia3FrameSelectionPoll(null, emptyList())
        // If any secondary input has ended without a queued frame, no future
        // composition can be produced. Drain every queued producer lease rather than
        // leaving primary frames permanently blocked behind an impossible input.
        val endedSecondaryWithoutFrames = orderedInputIds.drop(1).any { inputId ->
            inputId in endedInputs && queues.getValue(inputId).isEmpty()
        }
        if (endedSecondaryWithoutFrames) {
            queues.values.forEach { queue ->
                queue.forEach { markForRelease(it.textureToken) }
                queue.clear()
            }
            return StudioGpuMedia3FrameSelectionPoll(null, drainSafeReleases())
        }
        if (orderedInputIds.any { queues.getValue(it).isEmpty() }) {
            return StudioGpuMedia3FrameSelectionPoll(null, emptyList())
        }

        val primaryQueue = queues.getValue(primaryInputId)
        val primary = primaryQueue.first()
        val selected = linkedMapOf<Int, StudioGpuQueuedFrame>()
        selected[primaryInputId] = primary

        for (inputId in orderedInputIds.drop(1)) {
            val secondaryQueue = queues.getValue(inputId)
            if (secondaryQueue.size == 1 && inputId !in endedInputs) {
                return StudioGpuMedia3FrameSelectionPoll(null, emptyList())
            }

            var closest: StudioGpuQueuedFrame? = null
            var closestDistance = Long.MAX_VALUE
            var hasSelectionBoundary = false
            val iterator = secondaryQueue.iterator()
            while (iterator.hasNext()) {
                val candidate = iterator.next()
                // PTS values are non-negative, but abs(a - b) can overflow for Long.MAX_VALUE.
                // Subtract the smaller from the larger so nearest-frame selection stays ordered.
                val distance = if (candidate.presentationTimeUs >= primary.presentationTimeUs) {
                    candidate.presentationTimeUs - primary.presentationTimeUs
                } else {
                    primary.presentationTimeUs - candidate.presentationTimeUs
                }
                if (closest == null || distance < closestDistance) {
                    closestDistance = distance
                    closest = candidate
                }
                if (candidate.presentationTimeUs > primary.presentationTimeUs ||
                    (!iterator.hasNext() && inputId in endedInputs)) {
                    hasSelectionBoundary = true
                    break
                }
            }
            // Without a future frame (or EOS), a later secondary frame could still be closer.
            if (!hasSelectionBoundary || closest == null) {
                return StudioGpuMedia3FrameSelectionPoll(null, emptyList())
            }
            selected[inputId] = closest
        }

        // Mark the GPU read before making the consumed primary eligible for release.
        selected.values.forEach { frame ->
            inFlightUses[frame.textureToken] = (inFlightUses[frame.textureToken] ?: 0) + 1
        }
        primaryQueue.removeFirst()
        markForRelease(primary.textureToken)

        // Re-evaluate secondary retention against the next primary frame immediately.
        // A selected old frame may be marked for release here, but its in-flight read
        // reference keeps the producer texture alive until the consumer fence completes.
        if (primaryQueue.isNotEmpty()) {
            orderedInputIds.drop(1).forEach { releaseExcessSecondaryFrames(queues.getValue(it)) }
        } else if (primaryInputId in endedInputs) {
            releaseQueuedSecondaryFrames()
        }

        val batchId = nextBatchId++
        check(batchId > 0L) { "Compositor batch ID space is exhausted." }
        val batchTokens = selected.mapValues { (_, frame) -> frame.textureToken }
        check(inFlightBatchTokens.put(batchId, batchTokens) == null) {
            "Compositor batch ID collision: $batchId."
        }
        val batch = StudioGpuMedia3FrameSelectionBatch(batchId, primary.presentationTimeUs, selected.toMap())
        return StudioGpuMedia3FrameSelectionPoll(batch, drainSafeReleases())
    }

    /** Call after the compositor's consumer fence signals for this output batch. */
    @Synchronized
    fun completeBatch(batch: StudioGpuMedia3FrameSelectionBatch): List<Long> {
        val expectedTokens = inFlightBatchTokens[batch.batchId]
            ?: error("Compositor batch ${batch.batchId} is unknown or has already completed.")
        val suppliedTokens = batch.framesByInput.mapValues { (_, frame) -> frame.textureToken }
        check(suppliedTokens == expectedTokens) {
            "Compositor batch ${batch.batchId} payload does not match its registered GPU reads."
        }
        // Validate every reference before mutating anything. If an internal invariant
        // is ever broken, fail atomically rather than partially releasing this batch.
        expectedTokens.values.forEach { token ->
            val count = inFlightUses[token]
                ?: error("Texture token $token has no in-flight compositor read.")
            check(count > 0) { "Texture token $token has an invalid in-flight count." }
        }
        inFlightBatchTokens.remove(batch.batchId)
        expectedTokens.values.forEach { token ->
            val count = inFlightUses.getValue(token)
            if (count == 1) inFlightUses.remove(token)
            else inFlightUses[token] = count - 1
        }
        return drainSafeReleases()
    }

    /** Flush queued ownership; in-flight tokens are returned by completeBatch after GPU completion. */
    @Synchronized
    fun reset(): List<Long> {
        if (released) return emptyList()
        queues.values.forEach { queue ->
            queue.forEach { markForRelease(it.textureToken) }
            queue.clear()
        }
        endedInputs.clear()
        lastAcceptedTimestampUs.clear()
        return drainSafeReleases()
    }

    /** Stop accepting frames and mark all queued tokens for release after any GPU reads finish. */
    @Synchronized
    fun release(): List<Long> {
        if (released) return emptyList()
        released = true
        queues.values.forEach { queue ->
            queue.forEach { markForRelease(it.textureToken) }
            queue.clear()
        }
        return drainSafeReleases()
    }

    @Synchronized
    fun queuedFrameCount(inputId: Int): Int = queues[inputId]?.size ?: 0

    @Synchronized
    fun inFlightUseCount(textureToken: Long): Int = inFlightUses[textureToken] ?: 0

    private fun releaseQueuedSecondaryFrames() {
        orderedInputIds.drop(1).forEach { inputId ->
            val queue = queues.getValue(inputId)
            queue.forEach { markForRelease(it.textureToken) }
            queue.clear()
        }
    }

    private fun releaseExcessSecondaryFrames(queue: ArrayDeque<StudioGpuQueuedFrame>) {
        val primaryQueue = queues.getValue(primaryInputId)
        if (primaryQueue.isEmpty() && primaryInputId in endedInputs) {
            queue.toList().forEach { markForRelease(it.textureToken) }
            queue.clear()
            return
        }
        val nextPrimaryTimestamp = primaryQueue.firstOrNull()?.presentationTimeUs ?: return
        val beforeOrAtTarget = queue.count { it.presentationTimeUs <= nextPrimaryTimestamp }
        repeat((beforeOrAtTarget - 1).coerceAtLeast(0)) {
            if (queue.isNotEmpty()) markForRelease(queue.removeFirst().textureToken)
        }
    }

    private fun markForRelease(token: Long) {
        pendingRelease += token
    }

    private fun drainSafeReleases(): List<Long> {
        val safe = pendingRelease.filter { (inFlightUses[it] ?: 0) == 0 }
        safe.forEach {
            pendingRelease.remove(it)
            ownedTokens.remove(it)
        }
        return safe
    }
}
