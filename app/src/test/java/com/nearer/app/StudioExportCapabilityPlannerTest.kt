package com.nearer.app

import android.os.PowerManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioExportCapabilityPlannerTest {
    private fun device(
        heights: Set<Int> = setOf(480, 720, 1080),
        memory: Long = 512L * 1024L * 1024L,
        storage: Long = 4L * 1024L * 1024L * 1024L,
        thermal: Int? = PowerManager.THERMAL_STATUS_NONE
    ) = StudioExportDeviceSnapshot(heights, true, memory, storage, thermal)

    @Test fun acceptsSupportedHdAndFullHdModes() {
        assertTrue(StudioExportCapabilityPlanner.assess(StudioExportQuality.HD_720, 60_000L, device()).canStart)
        assertTrue(StudioExportCapabilityPlanner.assess(StudioExportQuality.FULL_HD_1080, 60_000L, device()).canStart)
    }

    @Test fun recommendsLowerReportedResolutionInsteadOfSilentlyChangingQuality() {
        val result = StudioExportCapabilityPlanner.assess(
            StudioExportQuality.FULL_HD_1080, 60_000L, device(setOf(480, 720))
        )
        assertFalse(result.canStart)
        assertEquals(StudioExportQuality.HD_720, result.recommendedQuality)
        assertTrue(result.warnings.isNotEmpty())
    }

    @Test fun reportsMissingEncoderAndUnsupportedRequestedMode() {
        val result = StudioExportCapabilityPlanner.assess(
            StudioExportQuality.HD_720, 60_000L,
            StudioExportDeviceSnapshot(emptySet(), false, 512L * 1024L * 1024L, 2L * 1024L * 1024L * 1024L, null)
        )
        assertFalse(result.canStart)
        assertTrue(result.errors.isNotEmpty())
    }

    @Test fun untouchedFastCopyDoesNotRequireAnEncoder() {
        val result = StudioExportCapabilityPlanner.assess(
            StudioExportQuality.ORIGINAL, 60_000L,
            StudioExportDeviceSnapshot(emptySet(), false, 512L * 1024L * 1024L, 2L * 1024L * 1024L * 1024L, null),
            requiresVideoEncoding = false
        )
        assertTrue(result.canStart)
    }

    @Test fun warnsAboutLowMemoryStorageAndThermalPressure() {
        val result = StudioExportCapabilityPlanner.assess(
            StudioExportQuality.ORIGINAL, 600_000L,
            device(memory = 64L * 1024L * 1024L, storage = 32L * 1024L * 1024L,
                thermal = PowerManager.THERMAL_STATUS_SEVERE)
        )
        assertTrue(result.canStart)
        assertEquals(3, result.warnings.size)
    }
}
