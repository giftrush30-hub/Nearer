package com.nearer.app

import android.opengl.GLES30

internal enum class StudioGpuFencePollState { SIGNALED, PENDING, FAILED, UNKNOWN }

/** Pure fence preflight/status mapping so failure paths are testable without a live EGL context. */
internal object StudioGpuMedia3FencePolicy {
    fun validateProducerFence(syncObject: Long, supportsGles3: Boolean): List<String> = buildList {
        if (!supportsGles3) add("A shared OpenGL ES 3.0 context is required for Media3 fence synchronization.")
        if (syncObject == 0L) add("Producer fence is zero; the producer glFenceSync operation failed.")
        else if (syncObject < 0L) add("Producer fence handle is invalid.")
    }

    fun classifyConsumerFenceStatus(status: Int): StudioGpuFencePollState = when (status) {
        GLES30.GL_ALREADY_SIGNALED, GLES30.GL_CONDITION_SATISFIED -> StudioGpuFencePollState.SIGNALED
        GLES30.GL_TIMEOUT_EXPIRED -> StudioGpuFencePollState.PENDING
        GLES30.GL_WAIT_FAILED -> StudioGpuFencePollState.FAILED
        else -> StudioGpuFencePollState.UNKNOWN
    }
}
