package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScannerHealthTimelineTest {
    @Test fun comparesOnlyTheTwoMostRecentManualBreathingCounts() {
        val summary = ScannerHealthTimeline.summarize(listOf(
            ScannerHealthRecord(createdAtMillis = 300, examination = "Manual breathing count", notes = "18 breaths per minute"),
            ScannerHealthRecord(createdAtMillis = 200, examination = "Personal health note", notes = "Feeling better"),
            ScannerHealthRecord(createdAtMillis = 100, examination = "Manual breathing count", notes = "15 breaths per minute")
        ))
        assertEquals(3, summary.totalRecords)
        assertEquals(18, summary.latestBreathingPerMinute)
        assertEquals(15, summary.previousBreathingPerMinute)
        assertEquals(3, summary.breathingChange)
    }

    @Test fun ignoresMalformedAndOutOfRangeMeasurements() {
        val summary = ScannerHealthTimeline.summarize(listOf(
            ScannerHealthRecord(examination = "Manual breathing count", notes = "999 breaths per minute"),
            ScannerHealthRecord(examination = "Manual breathing count", notes = "not a measurement")
        ))
        assertNull(summary.latestBreathingPerMinute)
        assertNull(summary.breathingChange)
    }
}
