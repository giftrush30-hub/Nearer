package com.nearer.app

import androidx.media3.common.ColorInfo
import androidx.media3.common.GlTextureInfo
import android.opengl.GLES30
import androidx.media3.effect.GlTextureProducer
import androidx.media3.common.util.UnstableApi
import java.util.concurrent.atomic.AtomicLong

@UnstableApi
internal interface StudioGpuMedia3SessionLeaseStore {
    fun retain(token: Long, lease: StudioGpuMedia3InputLease): Boolean
    fun releaseOnGlThread(token: Long): Boolean
    fun get(token: Long): StudioGpuMedia3InputLease?
    fun contains(token: Long): Boolean
    fun size(): Int
}

@UnstableApi
internal interface StudioGpuMedia3SessionFenceController {
    fun pollCompletedReads(): Int
    fun finishAndReleaseTokens(textureTokens: List<Long>): Int
    fun finishAndReleaseAll(): Int
}

@UnstableApi
internal fun interface StudioGpuMedia3BatchPublisher {
    fun renderAndPublish(
        batch: StudioGpuFrameBatch,
        layerConfigs: List<StudioGpuMedia3BlendLayerConfig>
    ): StudioGpuMedia3PublishResult
}

internal enum class StudioGpuMedia3OfferResult {
    ACCEPTED,
    UNKNOWN_INPUT,
    INPUT_ENDED,
    NON_MONOTONIC_TIMESTAMP,
    BACK_PRESSURE,
    INVALID_PRODUCER_FENCE
}

internal data class StudioGpuMedia3DrainResult(
    val publishedBatches: Int,
    val releasedDiscardedInputs: Int,
    val releasedCompletedInputs: Int,
    val outputBackPressure: Boolean
)

/**
 * GL-thread-owned orchestration boundary for the multi-input GPU compositor.
 *
 * Media3 callbacks are expected to be marshalled onto the graph's serialized GL executor
 * before calling this class. It owns the synchronizer's accepted input leases and keeps a
 * completed batch intact when the bounded Media3 output pool is full.
 *
 * This is the runtime session used by a future VideoCompositor/VideoGraph adapter; it does
 * not itself implement Media3 VideoCompositor or VideoGraph.
 */
@UnstableApi
internal class StudioGpuMedia3CompositorSession(
    inputIds: List<Int>,
    private val leases: StudioGpuMedia3SessionLeaseStore,
    private val fences: StudioGpuMedia3SessionFenceController,
    private val publisher: StudioGpuMedia3BatchPublisher,
    private val layerConfigsAt: (presentationTimeUs: Long) -> List<StudioGpuMedia3BlendLayerConfig>,
    private val deleteProducerFence: (Long) -> Unit = { GLES30.glDeleteSync(it) },
    private val maxQueuedFramesPerInput: Int = 3,
    private val timestampToleranceUs: Long = StudioGpuBlendPlanner.TIMESTAMP_TOLERANCE_US
) : AutoCloseable {
    private val ownerThreadId = Thread.currentThread().id
    private val inputIds = inputIds.toList()
    private var synchronizer = StudioGpuFrameSynchronizer(
        inputIds = this.inputIds,
        maxQueuedFramesPerInput = maxQueuedFramesPerInput,
        toleranceUs = timestampToleranceUs
    )
    private val nextToken = AtomicLong(1L)
    private var pendingBatch: StudioGpuFrameBatch? = null
    private var closed = false

    init {
        require(inputIds.size in 1..StudioGpuBlendPlanner.MAX_SIMULTANEOUS_LAYERS)
    }

    /**
     * Retains the producer slot before offering its token to the bounded synchronizer.
     * Rejected frames are released immediately on this GL thread and never enter the queue.
     */
    fun offerInputTexture(
        inputId: Int,
        producer: GlTextureProducer,
        textureInfo: GlTextureInfo,
        colorInfo: ColorInfo,
        presentationTimeUs: Long,
        producerSyncObject: Long? = null
    ): StudioGpuMedia3OfferResult {
        checkThread()
        check(!closed) { "Studio Media3 compositor session is closed." }
        if (producerSyncObject != null && producerSyncObject <= 0L) {
            // A supplied zero/negative handle is a failed or invalid fence, not "no fence".
            // Reject the frame without sampling it, but still return the producer's output slot.
            producer.releaseOutputTexture(presentationTimeUs)
            return StudioGpuMedia3OfferResult.INVALID_PRODUCER_FENCE
        }
        val token = nextToken.getAndIncrement()
        check(token > 0L) { "Studio texture lease token space is exhausted." }
        val lease = StudioGpuMedia3InputLease(
            inputId = inputId,
            producer = producer,
            textureInfo = textureInfo,
            colorInfo = colorInfo,
            presentationTimeUs = presentationTimeUs,
            producerSyncObject = producerSyncObject,
            deleteProducerFence = deleteProducerFence
        )
        check(leases.retain(token, lease)) { "Studio texture lease token collision: $token." }

        val offer = synchronizer.offer(StudioGpuQueuedFrame(inputId, presentationTimeUs, token))
        return when (offer) {
            StudioGpuFrameOfferResult.ACCEPTED -> {
                drain()
                return StudioGpuMedia3OfferResult.ACCEPTED
            }
            StudioGpuFrameOfferResult.UNKNOWN_INPUT -> {
                leases.releaseOnGlThread(token)
                StudioGpuMedia3OfferResult.UNKNOWN_INPUT
            }
            StudioGpuFrameOfferResult.INPUT_ENDED -> {
                leases.releaseOnGlThread(token)
                StudioGpuMedia3OfferResult.INPUT_ENDED
            }
            StudioGpuFrameOfferResult.NON_MONOTONIC_TIMESTAMP -> {
                leases.releaseOnGlThread(token)
                StudioGpuMedia3OfferResult.NON_MONOTONIC_TIMESTAMP
            }
            StudioGpuFrameOfferResult.BACK_PRESSURE -> {
                leases.releaseOnGlThread(token)
                StudioGpuMedia3OfferResult.BACK_PRESSURE
            }
        }
    }

    /** Signal end-of-stream for one input, then release any now-impossible unmatched frames. */
    fun signalEndOfInput(inputId: Int): StudioGpuMedia3DrainResult {
        checkThread()
        check(!closed) { "Studio Media3 compositor session is closed." }
        check(synchronizer.signalEndOfInput(inputId)) { "Unknown input $inputId or session already released." }
        return drain()
    }

    /**
     * Drain ready synchronized batches. Safe to call after a downstream output slot is released
     * to resume a batch previously held under output back-pressure.
     */
    fun drain(): StudioGpuMedia3DrainResult {
        checkThread()
        check(!closed) { "Studio Media3 compositor session is closed." }
        val completedReleaseCount = fences.pollCompletedReads()
        var published = 0
        var discardedReleased = 0

        while (true) {
            val currentPending = pendingBatch
            if (currentPending != null) {
                val publishResult = try {
                    publisher.renderAndPublish(currentPending, layerConfigsAt(currentPending.presentationTimeUs))
                } catch (failure: Throwable) {
                    // A failed render/publication must never leave a retryable batch whose
                    // producer leases may already have been consumed or released.
                    pendingBatch = null
                    try {
                        fences.finishAndReleaseTokens(
                            currentPending.framesByInput.values.map { it.textureToken }
                        )
                    } catch (cleanupFailure: Throwable) {
                        failure.addSuppressed(cleanupFailure)
                    }
                    throw failure
                }
                when (publishResult) {
                    StudioGpuMedia3PublishResult.PUBLISHED -> {
                        pendingBatch = null
                        published++
                    }
                    StudioGpuMedia3PublishResult.OUTPUT_BACK_PRESSURE -> {
                        return StudioGpuMedia3DrainResult(
                            published, discardedReleased, completedReleaseCount, outputBackPressure = true
                        )
                    }
                }
            }

            val polled = synchronizer.poll()
            polled.discardedTextureTokens.forEach { token ->
                leases.releaseOnGlThread(token)
                discardedReleased++
            }
            val batch = polled.batch ?: break
            pendingBatch = batch
        }

        return StudioGpuMedia3DrainResult(
            published, discardedReleased, completedReleaseCount, outputBackPressure = false
        )
    }

    /**
     * Flushes queued and in-flight input textures after upstream processors have stopped
     * producing. GPU reads are finished before producer slots are returned, and the session
     * remains reusable for the next seek/stream.
     */
    fun flush(): Int {
        checkThread()
        check(!closed) { "Studio Media3 compositor session is closed." }
        val unsubmittedTokens = synchronizer.reset() +
            (pendingBatch?.framesByInput?.values?.map { it.textureToken } ?: emptyList())
        pendingBatch = null
        // Queued and back-pressured batches have not been submitted to the GPU fence tracker.
        // Return those producer slots directly before finishing any genuinely in-flight reads.
        val releasedUnsubmitted = unsubmittedTokens.distinct().count(leases::releaseOnGlThread)
        val releasedInFlight = fences.finishAndReleaseAll()
        val released = releasedUnsubmitted + releasedInFlight
        synchronizer = StudioGpuFrameSynchronizer(
            inputIds = inputIds,
            maxQueuedFramesPerInput = maxQueuedFramesPerInput,
            toleranceUs = timestampToleranceUs
        )
        return released
    }

    /** Blocks only during teardown, after stopping acceptance of new frames. */
    override fun close() {
        if (closed) return
        checkThread()
        val unsubmittedTokens = synchronizer.release() +
            (pendingBatch?.framesByInput?.values?.map { it.textureToken } ?: emptyList())
        pendingBatch = null
        // release() drains queued frames; pending batches may be held on output back-pressure.
        // Neither category has been submitted to the GPU read-fence tracker.
        unsubmittedTokens.distinct().forEach(leases::releaseOnGlThread)
        fences.finishAndReleaseAll()
        check(leases.size() == 0) { "Studio Media3 compositor session closed with retained input leases." }
        closed = true
    }

    private fun checkThread() {
        check(ownerThreadId == Thread.currentThread().id) {
            "Studio Media3 compositor session must only be accessed from its serialized GL thread."
        }
    }
}
