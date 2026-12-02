package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class StudioGpuMedia3OutputPoolPolicyTest {
    @Test fun acceptsTypicalFullHdTwoSlotPool() {
        assertTrue(StudioGpuMedia3OutputPoolPolicy.validate(1920, 1080, 2).isEmpty())
    }

    @Test fun acceptsSingleSlot4kPoolWithinMemoryBudget() {
        assertTrue(StudioGpuMedia3OutputPoolPolicy.validate(3840, 2160, 1).isEmpty())
    }

    @Test fun rejectsThreeSlot4kPoolAboveMemoryBudget() {
        assertTrue(StudioGpuMedia3OutputPoolPolicy.validate(3840, 2160, 3).isNotEmpty())
    }

    @Test fun rejectsInvalidDimensionsAndCapacity() {
        assertTrue(StudioGpuMedia3OutputPoolPolicy.validate(0, 1080, 2).isNotEmpty())
        assertTrue(StudioGpuMedia3OutputPoolPolicy.validate(1920, -1, 2).isNotEmpty())
        assertTrue(StudioGpuMedia3OutputPoolPolicy.validate(1920, 1080, 0).isNotEmpty())
        assertTrue(StudioGpuMedia3OutputPoolPolicy.validate(1920, 1080, 5).isNotEmpty())
        assertTrue(StudioGpuMedia3OutputPoolPolicy.validate(Int.MAX_VALUE, Int.MAX_VALUE, 1).isNotEmpty())
    }
}
