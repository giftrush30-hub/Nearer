package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StudioExportQualityTest {
    @Test fun originalKeepsSourceDimensionsAndDoesNotRequestReencodingBitrate() {
        assertNull(StudioExportQuality.ORIGINAL.targetHeight)
        assertNull(StudioExportQuality.ORIGINAL.targetBitrate)
    }

    @Test fun exportPresetsUseBoundedIncreasingResolutionAndBitrate() {
        assertEquals(480, StudioExportQuality.SD_480.targetHeight)
        assertEquals(720, StudioExportQuality.HD_720.targetHeight)
        assertEquals(1080, StudioExportQuality.FULL_HD_1080.targetHeight)
        assertEquals(1_800_000, StudioExportQuality.SD_480.targetBitrate)
        assertEquals(4_000_000, StudioExportQuality.HD_720.targetBitrate)
        assertEquals(8_000_000, StudioExportQuality.FULL_HD_1080.targetBitrate)
    }
}
