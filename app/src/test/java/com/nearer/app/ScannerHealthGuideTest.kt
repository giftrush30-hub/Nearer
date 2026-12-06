package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotNull
import org.junit.Test

class ScannerHealthGuideTest {
    @Test fun allOriginalVisibleObservationGuidesArePresent() {
        listOf("face-skin", "eyes", "mouth", "wound", "movement", "symptoms").forEach {
            assertNotNull(ScannerHealthGuides.find(it))
        }
    }

    @Test fun guidesExplainTheirLimits() {
        ScannerHealthGuides.guides.forEach { guide ->
            assertTrue(guide.boundary.isNotBlank())
            assertTrue(guide.steps.isNotEmpty())
        }
    }

    @Test fun thirtySecondBreathCountConvertsToPerMinute() {
        assertEquals(24, ScannerBreathingRate.breathsPerMinute(12))
        assertNull(ScannerBreathingRate.breathsPerMinute(0))
        assertEquals(120, ScannerBreathingRate.breathsPerMinute(60))
    }

    @Test fun invalidBreathCountsAreRejected() {
        assertNull(ScannerBreathingRate.breathsPerMinute(-1))
        assertNull(ScannerBreathingRate.breathsPerMinute(61))
    }
}
