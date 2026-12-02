package com.nearer.app

import android.opengl.GLES20
import android.opengl.GLES30
import androidx.media3.common.util.UnstableApi
import java.util.ArrayDeque

/**
 * GLES 3 fence tracker for batches selected by [StudioGpuMedia3FrameSelectionSession].
 *
 * Unlike the older one-token/one-fence lifecycle, this tracker deliberately permits the same
 * producer texture token in several batch fences. The selection planner owns the per-token read
 * reference counts; this class owns only GPU completion for each immutable batch ID.
 *
 * All methods must run on the graph's serialized GL executor with its shared EGL context current.
 */
@UnstableApi
internal class StudioGpuMedia3SelectionGlFenceTracker : StudioGpuMedia3SelectionFenceTracker {
    private data class PendingFence(val batchId: Long, val syncObject: Long)

    private val ownerThreadId = Thread.currentThread().id
    private val pending = ArrayDeque<PendingFence>()
    private val knownBatchIds = mutableSetOf<Long>()

    override fun awaitProducerWrite(syncObject: Long) {
        checkThread()
        require(syncObject > 0L) { "Producer fence must be a positive GL sync handle." }
        check(GLES30.glIsSync(syncObject)) { "Media3 producer supplied an invalid or non-shared GL sync object." }
        try {
            GLES30.glWaitSync(syncObject, 0, GLES30.GL_TIMEOUT_IGNORED)
            checkGl("waiting for Media3 producer texture")
        } finally {
            GLES30.glDeleteSync(syncObject)
        }
        checkGl("deleting Media3 producer fence")
    }

    override fun submitBatch(batchId: Long, textureTokens: List<Long>) {
        checkThread()
        require(batchId > 0L) { "GPU batch ID must be positive." }
        require(textureTokens.isNotEmpty()) { "A GPU batch must read at least one producer texture." }
        require(textureTokens.all { it > 0L }) { "Producer texture tokens must be positive." }
        require(textureTokens.distinct().size == textureTokens.size) { "A batch cannot read the same producer lease twice." }
        require(batchId !in knownBatchIds) { "GPU batch $batchId is already tracked." }

        val syncObject = GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE, 0)
        check(syncObject != 0L) { "Unable to create a GPU completion fence for Studio batch $batchId." }
        try {
            GLES20.glFlush()
            checkGl("submitting Studio batch fence")
        } catch (failure: Throwable) {
            GLES30.glDeleteSync(syncObject)
            throw failure
        }
        knownBatchIds += batchId
        pending.addLast(PendingFence(batchId, syncObject))
    }

    override fun pollCompletedBatchIds(): List<Long> {
        checkThread()
        val completed = mutableListOf<Long>()
        val iterator = pending.iterator()
        while (iterator.hasNext()) {
            val fence = iterator.next()
            when (GLES30.glClientWaitSync(fence.syncObject, 0, 0L)) {
                GLES30.GL_ALREADY_SIGNALED, GLES30.GL_CONDITION_SATISFIED -> {
                    GLES30.glDeleteSync(fence.syncObject)
                    iterator.remove()
                    knownBatchIds.remove(fence.batchId)
                    completed += fence.batchId
                }
                GLES30.GL_TIMEOUT_EXPIRED -> Unit
                GLES30.GL_WAIT_FAILED -> error("GPU returned GL_WAIT_FAILED for Studio batch ${fence.batchId}.")
                else -> error("GPU returned an unknown sync status for Studio batch ${fence.batchId}.")
            }
        }
        checkGl("polling Studio GPU batch fences")
        return completed
    }

    /** Blocking recovery for a batch whose rendering/publication failed partway through. */
    override fun finishBatch(batchId: Long) {
        checkThread()
        require(batchId > 0L) { "GPU batch ID must be positive." }
        // Also finish when no fence was registered: the publisher may have thrown after
        // issuing some GL reads but before submitBatch() could insert the completion fence.
        GLES20.glFinish()
        if (batchId !in knownBatchIds) {
            checkGl("finishing partially submitted Studio GPU batch")
            return
        }
        val iterator = pending.iterator()
        while (iterator.hasNext()) {
            val fence = iterator.next()
            if (fence.batchId == batchId) {
                GLES30.glDeleteSync(fence.syncObject)
                iterator.remove()
                knownBatchIds.remove(batchId)
                break
            }
        }
        checkGl("finishing failed Studio GPU batch")
    }

    /** Blocking teardown only; returns every submitted batch not yet acknowledged by the session. */
    override fun finishAll(): List<Long> {
        checkThread()
        if (pending.isEmpty()) return emptyList()
        GLES20.glFinish()
        val completed = pending.map { it.batchId }
        pending.forEach { GLES30.glDeleteSync(it.syncObject) }
        pending.clear()
        knownBatchIds.clear()
        checkGl("finishing all Studio GPU batches")
        return completed
    }

    private fun checkThread() {
        check(ownerThreadId == Thread.currentThread().id) {
            "Studio GPU batch fences must only be accessed from their initializing GL thread."
        }
    }

    private fun checkGl(operation: String) {
        val errors = mutableListOf<Int>()
        var remaining = 16
        while (remaining-- > 0) {
            val error = GLES20.glGetError()
            if (error == GLES20.GL_NO_ERROR) break
            errors += error
        }
        check(errors.isEmpty()) {
            "GLES error while $operation: ${errors.joinToString { "0x${it.toString(16)}" }}"
        }
    }
}
