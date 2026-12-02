package com.nearer.app

import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicBoolean

/** GPU texture produced by Filament for one exact movie frame. */
internal data class Studio3DExportFrameToken(
    val frameIndex: Int,
    val presentationTimeUs: Long,
    val textureId: Int,
    val width: Int,
    val height: Int
)

internal enum class Studio3DFrameOfferResult {
    ACCEPTED,
    BACK_PRESSURE,
    CLOSED
}

/**
 * Non-blocking, bounded ownership hand-off from the Filament render thread to the video encoder.
 *
 * Capacity counts queued AND acquired-but-not-released frames. A rejected offer leaves ownership
 * with the caller. Once accepted, the hand-off releases the texture exactly once: either when an
 * acquired lease is closed or when close() drains a frame that was never acquired.
 *
 * This class deliberately does not call GL or Media3 APIs. The adapter must invoke offer/acquire/
 * lease.close on the correct GL/encoder executors and must supply the real texture-retirement action.
 */
internal class Studio3DExportFrameHandoff(
    private val capacity: Int,
    private val releaseTexture: (Studio3DExportFrameToken) -> Unit
) : AutoCloseable {
    private data class OwnedFrame(
        val token: Studio3DExportFrameToken,
        val released: AtomicBoolean = AtomicBoolean(false)
    )

    inner class FrameLease internal constructor(
        val token: Studio3DExportFrameToken,
        private val retire: () -> Unit
    ) : AutoCloseable {
        private val closedLease = AtomicBoolean(false)

        override fun close() {
            if (closedLease.compareAndSet(false, true)) retire()
        }
    }

    private val lock = Any()
    private val queued = ArrayDeque<OwnedFrame>()
    private var outstanding = 0
    private var lastAcceptedFrameIndex = -1
    private var lastAcceptedPresentationTimeUs = -1L
    private var closed = false

    init {
        require(capacity in 1..MAX_CAPACITY) { "3D export frame capacity must be between 1 and $MAX_CAPACITY." }
    }

    val outstandingFrameCount: Int
        get() = synchronized(lock) { outstanding }

    val queuedFrameCount: Int
        get() = synchronized(lock) { queued.size }

    fun offer(token: Studio3DExportFrameToken): Studio3DFrameOfferResult {
        require(token.frameIndex >= 0) { "Frame index cannot be negative." }
        require(token.presentationTimeUs >= 0L) { "Frame presentation time cannot be negative." }
        require(token.textureId > 0) { "A valid Filament output texture is required." }
        require(token.width > 0 && token.height > 0) { "Frame dimensions must be positive." }

        synchronized(lock) {
            if (closed) return Studio3DFrameOfferResult.CLOSED
            if (outstanding >= capacity) return Studio3DFrameOfferResult.BACK_PRESSURE
            require(token.frameIndex > lastAcceptedFrameIndex) { "Frame indices must increase strictly." }
            require(token.presentationTimeUs > lastAcceptedPresentationTimeUs) {
                "Frame presentation timestamps must increase strictly."
            }
            queued.addLast(OwnedFrame(token))
            outstanding++
            lastAcceptedFrameIndex = token.frameIndex
            lastAcceptedPresentationTimeUs = token.presentationTimeUs
            return Studio3DFrameOfferResult.ACCEPTED
        }
    }

    /** Returns the next encoder-owned frame, or null when no frame is queued. */
    fun acquireNext(): FrameLease? = synchronized(lock) {
        if (closed) null else queued.pollFirst()?.let { owned ->
            FrameLease(owned.token) { releaseOwned(owned) }
        }
    }

    private fun releaseOwned(owned: OwnedFrame) {
        if (!owned.released.compareAndSet(false, true)) return
        synchronized(lock) {
            check(outstanding > 0) { "3D export frame ownership underflow." }
            outstanding--
        }
        releaseTexture(owned.token)
    }

    /**
     * Stops new work and releases queued frames. Acquired frames remain owned by their leases and
     * are retired when those leases close, avoiding freeing a texture still being read by Media3.
     */
    override fun close() {
        val drained = synchronized(lock) {
            if (closed) return
            closed = true
            buildList {
                while (queued.isNotEmpty()) add(queued.removeFirst())
            }
        }
        var firstFailure: Throwable? = null
        drained.forEach { owned ->
            try {
                releaseOwned(owned)
            } catch (failure: Throwable) {
                if (firstFailure == null) firstFailure = failure else firstFailure!!.addSuppressed(failure)
            }
        }
        firstFailure?.let { throw it }
    }

    companion object {
        const val MAX_CAPACITY = 3
    }
}
