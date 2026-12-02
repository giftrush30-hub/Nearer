package com.nearer.app

import android.opengl.GLES30
import org.junit.Assert.*
import org.junit.Test

class StudioGpuMedia3FencePolicyTest {
    @Test fun rejectsMissingGles3Context() {
        val errors = StudioGpuMedia3FencePolicy.validateProducerFence(123L, supportsGles3 = false)
        assertEquals(1, errors.size)
    }

    @Test fun rejectsZeroAndNegativeFenceHandles() {
        assertTrue(StudioGpuMedia3FencePolicy.validateProducerFence(0L, true).isNotEmpty())
        assertTrue(StudioGpuMedia3FencePolicy.validateProducerFence(-1L, true).isNotEmpty())
        assertTrue(StudioGpuMedia3FencePolicy.validateProducerFence(123L, true).isEmpty())
    }

    @Test fun classifiesSignaledFenceStates() {
        assertEquals(
            StudioGpuFencePollState.SIGNALED,
            StudioGpuMedia3FencePolicy.classifyConsumerFenceStatus(GLES30.GL_ALREADY_SIGNALED)
        )
        assertEquals(
            StudioGpuFencePollState.SIGNALED,
            StudioGpuMedia3FencePolicy.classifyConsumerFenceStatus(GLES30.GL_CONDITION_SATISFIED)
        )
    }

    @Test fun classifiesPendingAndFailedFenceStates() {
        assertEquals(
            StudioGpuFencePollState.PENDING,
            StudioGpuMedia3FencePolicy.classifyConsumerFenceStatus(GLES30.GL_TIMEOUT_EXPIRED)
        )
        assertEquals(
            StudioGpuFencePollState.FAILED,
            StudioGpuMedia3FencePolicy.classifyConsumerFenceStatus(GLES30.GL_WAIT_FAILED)
        )
    }

    @Test fun classifiesUnknownStatusWithoutTreatingItAsComplete() {
        assertEquals(
            StudioGpuFencePollState.UNKNOWN,
            StudioGpuMedia3FencePolicy.classifyConsumerFenceStatus(-123)
        )
    }
}
