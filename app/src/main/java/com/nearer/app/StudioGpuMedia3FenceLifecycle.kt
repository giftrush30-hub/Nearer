package com.nearer.app

import android.opengl.GLES20
import android.opengl.GLES30
import androidx.media3.common.util.UnstableApi
import java.util.ArrayDeque

/**
 * GLES3 cross-context fence lifecycle for Media3 texture inputs and Studio blend draws.
 *
 * All calls must run on the compositor's GL thread with a GLES 3.0 context current and
 * sharing objects with the producer contexts. A producer fence is waited on before sampling.
 * Input producer slots are NOT released until a consumer fence after the blend draw signals.
 */
@UnstableApi
internal class StudioGpuMedia3FenceLifecycle(
    private val leases: StudioGpuMedia3LeaseRegistry
) : AutoCloseable, StudioGpuMedia3SessionFenceController {
    private data class PendingConsumerFence(
        val sync: Long,
        val textureTokens: List<Long>,
        val onCompleted: (() -> Unit)?
    )

    private val ownerThreadId = Thread.currentThread().id
    private val pendingConsumerFences = ArrayDeque<PendingConsumerFence>()
    private val retryReleaseTokens = LinkedHashSet<Long>()
    private val leaseUseLedger = StudioGpuMedia3FenceLeaseLedger()
    private var closed = false

    init {
        val version = GLES20.glGetString(GLES20.GL_VERSION).orEmpty()
        check(version.contains("OpenGL ES 3")) {
            "Studio multi-input GPU synchronization requires an OpenGL ES 3.0 shared context; found '$version'."
        }
    }

    /**
     * Queue a server-side wait for the producer's last-write fence before sampling its texture.
     * A zero/invalid fence is a hard error: proceeding would risk sampling incomplete pixels.
     */
    fun awaitProducerWrite(syncObject: Long) {
        checkThread()
        check(!closed) { "Fence lifecycle is closed." }
        val validationErrors = StudioGpuMedia3FencePolicy.validateProducerFence(syncObject, supportsGles3 = true)
        require(validationErrors.isEmpty()) { validationErrors.joinToString() }
        check(GLES30.glIsSync(syncObject)) { "Media3 producer supplied an invalid or non-shared GL sync object." }
        try {
            GLES30.glWaitSync(syncObject, 0, GLES30.GL_TIMEOUT_IGNORED)
            checkGl("waiting for producer texture")
        } finally {
            GLES30.glDeleteSync(syncObject)
        }
        checkGl("releasing producer fence")
    }

    /**
     * Insert a fence after the current blend commands and associate all sampled input leases.
     * The producer slots remain retained until [pollCompletedReads] observes this fence signaled.
     */
    fun fenceConsumedInputs(
        textureTokens: List<Long>,
        onCompleted: (() -> Unit)? = null
    ): Boolean {
        checkThread()
        check(!closed) { "Fence lifecycle is closed." }
        require(textureTokens.isNotEmpty()) { "At least one consumed input token is required." }
        require(textureTokens.distinct().size == textureTokens.size) { "Input texture tokens must be unique per draw." }
        require(textureTokens.all { it > 0L }) { "Input texture tokens must be positive." }
        require(textureTokens.all { leases.contains(it) }) { "Every consumed input must have a retained Media3 lease." }

        val sync = GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE, 0)
        check(sync != 0L) { "Unable to create a consumer GL fence; input textures remain leased." }
        try {
            leaseUseLedger.retain(textureTokens)
        } catch (failure: Throwable) {
            GLES30.glDeleteSync(sync)
            throw failure
        }
        pendingConsumerFences.addLast(PendingConsumerFence(sync, textureTokens.toList(), onCompleted))
        GLES20.glFlush()
        checkGl("submitting consumer fence")
        return true
    }

    /**
     * Non-blocking completion poll. Only signaled consumer fences release producer slots.
     * Returns the number of leases successfully released during this poll.
     */
    override fun pollCompletedReads(): Int {
        checkThread()
        check(!closed) { "Fence lifecycle is closed." }
        var releasedCount = retryReleases()
        val callbackFailures = mutableListOf<Throwable>()
        val iterator = pendingConsumerFences.iterator()
        while (iterator.hasNext()) {
            val pending = iterator.next()
            when (StudioGpuMedia3FencePolicy.classifyConsumerFenceStatus(
                GLES30.glClientWaitSync(pending.sync, 0, 0L)
            )) {
                StudioGpuFencePollState.SIGNALED -> {
                    GLES30.glDeleteSync(pending.sync)
                    iterator.remove()
                    retryReleaseTokens.addAll(leaseUseLedger.complete(pending.textureTokens))
                    notifyCompletionSafely(pending, callbackFailures)
                    checkGl("deleting completed consumer fence")
                }
                StudioGpuFencePollState.PENDING -> Unit
                StudioGpuFencePollState.FAILED -> error("GPU reported GL_WAIT_FAILED while checking a Studio consumer fence.")
                StudioGpuFencePollState.UNKNOWN -> error("GPU returned an unknown consumer fence status.")
            }
        }
        releasedCount += retryReleases()
        throwCallbackFailures(callbackFailures)
        return releasedCount
    }

    /**
     * Blocking failure-recovery path for one batch. glFinish proves its submitted reads are
     * complete; any consumer fence containing one of these tokens is then safe to retire.
     * Other batches remain tracked and retained.
     */
    override fun finishAndReleaseTokens(textureTokens: List<Long>): Int {
        checkThread()
        check(!closed) { "Fence lifecycle is closed." }
        require(textureTokens.distinct().size == textureTokens.size) { "Texture tokens must be unique." }
        val requested = textureTokens.toSet()
        GLES20.glFinish()
        checkGl("finishing failed Studio batch")
        val releaseTokens = LinkedHashSet<Long>()
        val callbackFailures = mutableListOf<Throwable>()
        val iterator = pendingConsumerFences.iterator()
        while (iterator.hasNext()) {
            val pending = iterator.next()
            if (pending.textureTokens.any { it in requested }) {
                GLES30.glDeleteSync(pending.sync)
                iterator.remove()
                releaseTokens.addAll(leaseUseLedger.complete(pending.textureTokens))
                notifyCompletionSafely(pending, callbackFailures)
            }
        }
        requested.filterTo(releaseTokens) { leaseUseLedger.outstandingUseCount(it) == 0 }
        retryReleaseTokens.removeAll(releaseTokens)
        var released = 0
        releaseTokens.forEach { token ->
            try {
                if (leases.releaseOnGlThread(token)) released++
            } catch (_: Throwable) {
                retryReleaseTokens.add(token)
            }
        }
        checkGl("releasing failed Studio batch")
        throwCallbackFailures(callbackFailures)
        return released
    }

    /**
     * Blocking shutdown path. glFinish proves all queued reads are complete before leases
     * are released. Use only when stopping/tearing down, never per preview frame.
     */
    override fun finishAndReleaseAll(): Int {
        checkThread()
        if (closed) return 0
        GLES20.glFinish()
        checkGl("finishing GPU reads during shutdown")
        val callbackFailures = mutableListOf<Throwable>()
        while (pendingConsumerFences.isNotEmpty()) {
            val pending = pendingConsumerFences.removeFirst()
            GLES30.glDeleteSync(pending.sync)
            notifyCompletionSafely(pending, callbackFailures)
        }
        retryReleaseTokens.addAll(leaseUseLedger.drainAll())
        var released = retryReleases()
        released += leases.releaseAllOnGlThread()
        retryReleaseTokens.clear()
        check(leases.size() == 0) {
            "Some Media3 input textures could not be released during GPU shutdown."
        }
        throwCallbackFailures(callbackFailures)
        return released
    }

    override fun close() {
        if (closed) return
        checkThread()
        finishAndReleaseAll()
        closed = true
    }

    /**
     * Completion callbacks update the frame selector, but must never interrupt GL-resource
     * retirement. Callers aggregate failures and rethrow only after all fences and leases
     * in the current cleanup pass have been handled.
     */
    private fun notifyCompletionSafely(
        pending: PendingConsumerFence,
        failures: MutableList<Throwable>
    ) {
        try {
            pending.onCompleted?.invoke()
        } catch (failure: Throwable) {
            failures += failure
        }
    }

    private fun throwCallbackFailures(failures: List<Throwable>) {
        val first = failures.firstOrNull() ?: return
        failures.drop(1).forEach(first::addSuppressed)
        throw first
    }

    private fun retryReleases(): Int {
        var count = 0
        val iterator = retryReleaseTokens.iterator()
        while (iterator.hasNext()) {
            val token = iterator.next()
            try {
                if (leases.releaseOnGlThread(token)) count++
                iterator.remove()
            } catch (_: Throwable) {
                // Retain the token for a later poll/shutdown attempt.
            }
        }
        return count
    }

    private fun checkThread() {
        check(ownerThreadId == Thread.currentThread().id) {
            "Media3 GPU fence lifecycle must only be used on its initializing GL thread."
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
