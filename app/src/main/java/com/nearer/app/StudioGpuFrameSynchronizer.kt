package com.nearer.app

/**
 * A bounded, graphics-independent input queue for the Studio multi-input compositor.
 *
 * The first input ID is the primary clock. A batch is emitted only when every registered
 * input has a head frame within [toleranceUs] of that primary timestamp. Frames that can
 * no longer match are returned to the caller for texture release; accepted batch tokens
 * transfer to the compositor. Rejected offers remain owned by the caller.
 *
 * This class deliberately does not call GLES or Media3. All texture release and GL work
 * must happen on the compositor's GL executor after ownership has been transferred.
 */
internal data class StudioGpuQueuedFrame(
    val inputId: Int,
    val presentationTimeUs: Long,
    val textureToken: Long
)

internal data class StudioGpuFrameBatch(
    val presentationTimeUs: Long,
    val framesByInput: Map<Int, StudioGpuQueuedFrame>
)

internal enum class StudioGpuFrameOfferResult {
    ACCEPTED,
    UNKNOWN_INPUT,
    INPUT_ENDED,
    NON_MONOTONIC_TIMESTAMP,
    BACK_PRESSURE
}

internal data class StudioGpuFramePollResult(
    val batch: StudioGpuFrameBatch?,
    /** Tokens discarded while finding the next synchronized batch; caller must release them. */
    val discardedTextureTokens: List<Long>
)

/**
 * Bounded timestamp synchronizer. Thread-safe because Media3 may call compositor methods
 * from arbitrary threads. It never blocks producers: a full queue returns BACK_PRESSURE.
 */
internal class StudioGpuFrameSynchronizer(
    inputIds: List<Int>,
    private val maxQueuedFramesPerInput: Int = 3,
    private val toleranceUs: Long = 1_000L
) {
    private val orderedInputIds = inputIds.toList()
    private val queues = orderedInputIds.associateWith { ArrayDeque<StudioGpuQueuedFrame>() }
    private val endedInputs = mutableSetOf<Int>()
    private val lastAcceptedTimestampUs = mutableMapOf<Int, Long>()
    private var released = false

    init {
        require(orderedInputIds.size in 1..8) { "A synchronized GPU composition requires 1..8 inputs." }
        require(orderedInputIds.distinct().size == orderedInputIds.size) { "Input IDs must be unique." }
        require(maxQueuedFramesPerInput in 1..8) { "Per-input queue capacity must be within 1..8." }
        require(toleranceUs >= 0L) { "Timestamp tolerance cannot be negative." }
    }

    val primaryInputId: Int get() = orderedInputIds.first()

    @Synchronized
    fun offer(frame: StudioGpuQueuedFrame): StudioGpuFrameOfferResult {
        if (released || frame.inputId !in queues) return StudioGpuFrameOfferResult.UNKNOWN_INPUT
        if (frame.presentationTimeUs < 0L) return StudioGpuFrameOfferResult.NON_MONOTONIC_TIMESTAMP
        if (frame.inputId in endedInputs) return StudioGpuFrameOfferResult.INPUT_ENDED
        val previous = lastAcceptedTimestampUs[frame.inputId]
        if (previous != null && frame.presentationTimeUs <= previous) {
            return StudioGpuFrameOfferResult.NON_MONOTONIC_TIMESTAMP
        }
        val queue = queues.getValue(frame.inputId)
        if (queue.size >= maxQueuedFramesPerInput) return StudioGpuFrameOfferResult.BACK_PRESSURE
        queue.addLast(frame)
        lastAcceptedTimestampUs[frame.inputId] = frame.presentationTimeUs
        return StudioGpuFrameOfferResult.ACCEPTED
    }

    /** Marks an input complete. No more frames from it will be accepted. */
    @Synchronized
    fun signalEndOfInput(inputId: Int): Boolean {
        if (released || inputId !in queues) return false
        endedInputs += inputId
        return true
    }

    /**
     * Returns at most one synchronized batch. The primary input defines output cadence.
     * Old secondary frames are discarded; if a secondary is ahead, the stale primary frame
     * is discarded. An ended-and-empty secondary makes further batches impossible, so
     * queued primary frames are safely returned for release rather than waiting forever.
     */
    @Synchronized
    fun poll(): StudioGpuFramePollResult {
        val discarded = mutableListOf<Long>()
        if (released) return StudioGpuFramePollResult(null, discarded)
        val primaryQueue = queues.getValue(primaryInputId)

        while (primaryQueue.isNotEmpty()) {
            val primary = primaryQueue.first()
            var waitForInput = false
            var primaryCannotMatch = false

            for (inputId in orderedInputIds.drop(1)) {
                val queue = queues.getValue(inputId)
                while (queue.isNotEmpty() && isEarlierThanTolerance(queue.first().presentationTimeUs, primary.presentationTimeUs)) {
                    discarded += queue.removeFirst().textureToken
                }
                if (queue.isEmpty()) {
                    if (inputId in endedInputs) primaryCannotMatch = true else waitForInput = true
                    continue
                }
                if (isLaterThanTolerance(queue.first().presentationTimeUs, primary.presentationTimeUs)) {
                    primaryCannotMatch = true
                }
            }

            if (primaryCannotMatch) {
                discarded += primaryQueue.removeFirst().textureToken
                continue
            }
            if (waitForInput) return StudioGpuFramePollResult(null, discarded)

            val batchFrames = linkedMapOf<Int, StudioGpuQueuedFrame>()
            batchFrames[primaryInputId] = primaryQueue.removeFirst()
            orderedInputIds.drop(1).forEach { inputId ->
                batchFrames[inputId] = queues.getValue(inputId).removeFirst()
            }
            return StudioGpuFramePollResult(
                StudioGpuFrameBatch(primary.presentationTimeUs, batchFrames),
                discarded
            )
        }
        return StudioGpuFramePollResult(null, discarded)
    }

    /** Clears queued frames and end-of-input state while keeping this synchronizer reusable after seek/flush. */
    @Synchronized
    fun reset(): List<Long> {
        if (released) return emptyList()
        val tokens = queues.values.flatMap { queue ->
            buildList {
                while (queue.isNotEmpty()) add(queue.removeFirst().textureToken)
            }
        }
        endedInputs.clear()
        lastAcceptedTimestampUs.clear()
        return tokens
    }

    /** Drains all still-queued texture tokens. Call after stopping producers and before GL teardown. */
    @Synchronized
    fun release(): List<Long> {
        if (released) return emptyList()
        released = true
        return queues.values.flatMap { queue ->
            buildList {
                while (queue.isNotEmpty()) add(queue.removeFirst().textureToken)
            }
        }
    }

    @Synchronized
    fun queuedFrameCount(inputId: Int): Int = queues[inputId]?.size ?: 0

    private fun isEarlierThanTolerance(candidateUs: Long, targetUs: Long): Boolean =
        candidateUs < targetUs && targetUs - candidateUs > toleranceUs

    private fun isLaterThanTolerance(candidateUs: Long, targetUs: Long): Boolean =
        candidateUs > targetUs && candidateUs - targetUs > toleranceUs
}
