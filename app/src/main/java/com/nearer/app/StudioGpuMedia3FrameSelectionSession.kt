package com.nearer.app

import android.opengl.GLES30
import androidx.media3.common.ColorInfo
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlTextureProducer
import java.util.concurrent.atomic.AtomicLong

@UnstableApi
internal enum class StudioGpuMedia3SelectionPublishResult {
    PUBLISHED,
    OUTPUT_BACK_PRESSURE
}

/**
 * Fence contract for the nearest-frame compositor.
 *
 * Implementations run on the graph's serialized GL thread. A submitted batch fence must be
 * inserted after the publisher's final read of every input texture in that batch. A texture
 * token may appear in several simultaneously in-flight batches (secondary-frame reuse).
 */
@UnstableApi
internal interface StudioGpuMedia3SelectionFenceTracker {
    fun awaitProducerWrite(syncObject: Long)
    fun submitBatch(batchId: Long, textureTokens: List<Long>)
    fun pollCompletedBatchIds(): List<Long>
    fun finishBatch(batchId: Long)
    fun finishAll(): List<Long>
}

@UnstableApi
internal interface StudioGpuMedia3SelectionBatchPublisher {
    /** Must be a side-effect-free capacity check. */
    fun hasOutputCapacity(): Boolean

    /**
     * Render and publish one complete frame. On OUTPUT_BACK_PRESSURE, it must not have sampled
     * any input texture; the batch remains retryable. On PUBLISHED, all input reads must precede
     * the fence inserted by the session.
     */
    fun renderAndPublish(
        batch: StudioGpuMedia3FrameSelectionBatch,
        layerConfigs: List<StudioGpuMedia3BlendLayerConfig>,
        leasesByToken: Map<Long, StudioGpuMedia3InputLease>
    ): StudioGpuMedia3SelectionPublishResult
}

internal enum class StudioGpuMedia3SelectionOfferResult {
    ACCEPTED,
    UNKNOWN_INPUT,
    INPUT_ENDED,
    NON_MONOTONIC_TIMESTAMP,
    BACK_PRESSURE,
    DUPLICATE_TEXTURE_TOKEN,
    INVALID_PRODUCER_FENCE
}

internal data class StudioGpuMedia3SelectionDrainResult(
    val publishedBatches: Int,
    val releasedTextures: Int,
    val outputBackPressure: Boolean
)

/**
 * Runtime owner for Media3's nearest-frame selection policy.
 *
 * The primary input defines output cadence. Secondary frames can be reused for multiple output
 * frames; the planner reference-counts those reads and this session releases producer slots only
 * after every associated GPU fence has completed. All methods must be called on one serialized
 * GL thread with the graph's shared EGL context current.
 */
@UnstableApi
internal class StudioGpuMedia3FrameSelectionSession(
    inputIds: List<Int>,
    private val leases: StudioGpuMedia3SessionLeaseStore,
    private val fences: StudioGpuMedia3SelectionFenceTracker,
    private val publisher: StudioGpuMedia3SelectionBatchPublisher,
    private val layerConfigsAt: (presentationTimeUs: Long) -> List<StudioGpuMedia3BlendLayerConfig>,
    private val deleteProducerFence: (Long) -> Unit = { GLES30.glDeleteSync(it) },
    private val maxQueuedFramesPerInput: Int = 8
) : AutoCloseable {
    private val ownerThreadId = Thread.currentThread().id
    private val planner = StudioGpuMedia3FrameSelectionPlanner(inputIds, maxQueuedFramesPerInput)
    private val nextToken = AtomicLong(1L)
    private val inFlightBatches = linkedMapOf<Long, StudioGpuMedia3FrameSelectionBatch>()
    private var pendingBatch: StudioGpuMedia3FrameSelectionBatch? = null
    private var pendingBatchNeedsFinish = false
    private var closed = false

    init {
        require(inputIds.distinct().size == inputIds.size)
        require(inputIds.size in 1..StudioGpuBlendPlanner.MAX_SIMULTANEOUS_LAYERS)
    }

    fun offerInputTexture(
        inputId: Int,
        producer: GlTextureProducer,
        textureInfo: GlTextureInfo,
        colorInfo: ColorInfo,
        presentationTimeUs: Long,
        producerSyncObject: Long? = null
    ): StudioGpuMedia3SelectionOfferResult {
        checkThread()
        check(!closed) { "Studio Media3 frame-selection session is closed." }
        if (producerSyncObject != null && producerSyncObject <= 0L) {
            producer.releaseOutputTexture(presentationTimeUs)
            return StudioGpuMedia3SelectionOfferResult.INVALID_PRODUCER_FENCE
        }
        val token = nextToken.getAndIncrement()
        check(token > 0L) { "Studio texture lease token space is exhausted." }
        val lease = StudioGpuMedia3InputLease(
            inputId, producer, textureInfo, colorInfo, presentationTimeUs,
            producerSyncObject, deleteProducerFence
        )
        check(leases.retain(token, lease)) { "Studio texture lease token collision: $token." }
        return when (planner.offer(StudioGpuQueuedFrame(inputId, presentationTimeUs, token))) {
            StudioGpuMedia3FrameOfferResult.ACCEPTED -> {
                drain()
                StudioGpuMedia3SelectionOfferResult.ACCEPTED
            }
            StudioGpuMedia3FrameOfferResult.UNKNOWN_INPUT -> {
                leases.releaseOnGlThread(token)
                StudioGpuMedia3SelectionOfferResult.UNKNOWN_INPUT
            }
            StudioGpuMedia3FrameOfferResult.INPUT_ENDED -> {
                leases.releaseOnGlThread(token)
                StudioGpuMedia3SelectionOfferResult.INPUT_ENDED
            }
            StudioGpuMedia3FrameOfferResult.NON_MONOTONIC_TIMESTAMP -> {
                leases.releaseOnGlThread(token)
                StudioGpuMedia3SelectionOfferResult.NON_MONOTONIC_TIMESTAMP
            }
            StudioGpuMedia3FrameOfferResult.BACK_PRESSURE -> {
                leases.releaseOnGlThread(token)
                StudioGpuMedia3SelectionOfferResult.BACK_PRESSURE
            }
            StudioGpuMedia3FrameOfferResult.DUPLICATE_TEXTURE_TOKEN -> {
                leases.releaseOnGlThread(token)
                StudioGpuMedia3SelectionOfferResult.DUPLICATE_TEXTURE_TOKEN
            }
        }
    }

    fun signalEndOfInput(inputId: Int): StudioGpuMedia3SelectionDrainResult {
        checkThread()
        check(!closed) { "Studio Media3 frame-selection session is closed." }
        val released = planner.signalEndOfInput(inputId).count(leases::releaseOnGlThread)
        val drained = drain()
        return drained.copy(releasedTextures = drained.releasedTextures + released)
    }

    /** Retry after an output slot is returned, and poll GPU completion without blocking. */
    fun drain(): StudioGpuMedia3SelectionDrainResult {
        checkThread()
        check(!closed) { "Studio Media3 frame-selection session is closed." }
        var released = completeSignaledBatches()
        var published = 0

        if (pendingBatchNeedsFinish) {
            val failedBatch = checkNotNull(pendingBatch)
            fences.finishBatch(failedBatch.batchId)
            released += planner.completeBatch(failedBatch).count(leases::releaseOnGlThread)
            pendingBatch = null
            pendingBatchNeedsFinish = false
        }

        while (true) {
            val pending = pendingBatch
            if (pending != null) {
                if (!publisher.hasOutputCapacity()) {
                    return StudioGpuMedia3SelectionDrainResult(published, released, true)
                }
                val batchLeases = leasesFor(pending)
                try {
                    // Producer fences are consumed once. A retry after output back-pressure is
                    // still safe because the wait has already completed on this GL context.
                    batchLeases.values.forEach { lease ->
                        lease.takeProducerSyncObject()?.let(fences::awaitProducerWrite)
                    }
                    // A source that has ended without ever producing a frame is omitted
                    // from the selected batch. Keep the layer configuration set exactly aligned
                    // with the selected inputs; the batch planner intentionally rejects extras.
                    val selectedInputIds = pending.framesByInput.keys
                    val selectedLayerConfigs = layerConfigsAt(pending.presentationTimeUs)
                        .filter { it.inputId in selectedInputIds }
                    when (publisher.renderAndPublish(pending, selectedLayerConfigs, batchLeases)) {
                        StudioGpuMedia3SelectionPublishResult.OUTPUT_BACK_PRESSURE ->
                            return StudioGpuMedia3SelectionDrainResult(published, released, true)
                        StudioGpuMedia3SelectionPublishResult.PUBLISHED -> {
                            fences.submitBatch(pending.batchId, pending.framesByInput.values.map { it.textureToken })
                            inFlightBatches[pending.batchId] = pending
                            pendingBatch = null
                            published++
                        }
                    }
                } catch (failure: Throwable) {
                    // A renderer can fail after submitting some GL reads. Do not return any
                    // producer slot until the fence tracker has synchronously finished that
                    // batch. If cleanup itself fails, retain the batch so flush/close can retry.
                    try {
                        fences.finishBatch(pending.batchId)
                        released += planner.completeBatch(pending).count(leases::releaseOnGlThread)
                        pendingBatch = null
                    } catch (cleanupFailure: Throwable) {
                        failure.addSuppressed(cleanupFailure)
                        pendingBatch = pending
                        pendingBatchNeedsFinish = true
                    }
                    throw failure
                }
            }

            if (pendingBatch == null) {
                val polled = planner.poll(publisher.hasOutputCapacity())
                released += polled.releasedTextureTokens.count(leases::releaseOnGlThread)
                val next = polled.batch ?: break
                pendingBatch = next
            }
        }
        return StudioGpuMedia3SelectionDrainResult(published, released, false)
    }

    /** Flush after upstream processors have stopped submitting frames. */
    fun flush(): Int {
        checkThread()
        check(!closed) { "Studio Media3 frame-selection session is closed." }
        var released = 0
        pendingBatch?.let { batch ->
            fences.finishBatch(batch.batchId)
            released += planner.completeBatch(batch).count(leases::releaseOnGlThread)
            pendingBatch = null
            pendingBatchNeedsFinish = false
        }
        fences.finishAll().forEach { batchId ->
            val batch = inFlightBatches.remove(batchId)
                ?: error("Fence tracker completed unknown Studio batch $batchId.")
            released += planner.completeBatch(batch).count(leases::releaseOnGlThread)
        }
        released += planner.reset().count(leases::releaseOnGlThread)
        check(inFlightBatches.isEmpty()) { "Studio flush left GPU batches in flight." }
        return released
    }

    override fun close() {
        if (closed) return
        checkThread()
        pendingBatch?.let { batch ->
            // finishBatch is intentionally called even for an output-back-pressured batch:
            // it is harmless when no reads were submitted and protects the partial-failure path.
            fences.finishBatch(batch.batchId)
            planner.completeBatch(batch).forEach(leases::releaseOnGlThread)
            pendingBatch = null
            pendingBatchNeedsFinish = false
        }
        fences.finishAll().forEach { batchId ->
            val batch = inFlightBatches.remove(batchId)
                ?: error("Fence tracker completed unknown Studio batch $batchId.")
            planner.completeBatch(batch).forEach(leases::releaseOnGlThread)
        }
        planner.release().forEach(leases::releaseOnGlThread)
        check(inFlightBatches.isEmpty()) { "Studio close left GPU batches in flight." }
        check(leases.size() == 0) { "Studio frame-selection session closed with retained producer leases." }
        closed = true
    }

    private fun completeSignaledBatches(): Int {
        var released = 0
        fences.pollCompletedBatchIds().forEach { batchId ->
            val batch = inFlightBatches.remove(batchId)
                ?: error("Fence tracker completed unknown Studio batch $batchId.")
            released += planner.completeBatch(batch).count(leases::releaseOnGlThread)
        }
        return released
    }

    private fun leasesFor(batch: StudioGpuMedia3FrameSelectionBatch): Map<Long, StudioGpuMedia3InputLease> =
        batch.framesByInput.values.associate { frame ->
            frame.textureToken to (leases.get(frame.textureToken)
                ?: error("Studio input lease ${frame.textureToken} disappeared before rendering."))
        }

    private fun checkThread() {
        check(ownerThreadId == Thread.currentThread().id) {
            "Studio Media3 frame-selection session must only be accessed on its serialized GL thread."
        }
    }
}
