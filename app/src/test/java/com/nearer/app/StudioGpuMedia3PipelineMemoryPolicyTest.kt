package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class StudioGpuMedia3PipelineMemoryPolicyTest {
    @Test fun acceptsFullHdWithFourOutputSlots() {
        assertTrue(StudioGpuMedia3PipelineMemoryPolicy.validate(1920, 1080, 4).isEmpty())
    }

    @Test fun accepts4kWithOneOutputSlotWithinCombinedBudget() {
        assertTrue(StudioGpuMedia3PipelineMemoryPolicy.validate(3840, 2160, 1).isEmpty())
    }

    @Test fun rejectsCombinedHighResolutionAndThreeSlotPoolMemoryOverBudget() {
        assertTrue(StudioGpuMedia3PipelineMemoryPolicy.validate(3840, 2160, 3).isNotEmpty())
        assertTrue(StudioGpuMedia3PipelineMemoryPolicy.validate(6000, 4000, 1).isNotEmpty())
    }

    @Test fun rejectsInvalidDimensionsAndPoolCapacity() {
        assertTrue(StudioGpuMedia3PipelineMemoryPolicy.validate(0, 1080, 1).isNotEmpty())
        assertTrue(StudioGpuMedia3PipelineMemoryPolicy.validate(1920, -1, 1).isNotEmpty())
        assertTrue(StudioGpuMedia3PipelineMemoryPolicy.validate(1920, 1080, 0).isNotEmpty())
        assertTrue(StudioGpuMedia3PipelineMemoryPolicy.validate(1920, 1080, 5).isNotEmpty())
    }

    @Test fun rejectsOverflowSizedIntegerDimensions() {
        assertTrue(
            StudioGpuMedia3PipelineMemoryPolicy.validate(Int.MAX_VALUE, Int.MAX_VALUE, 1).isNotEmpty()
        )
    }
}
