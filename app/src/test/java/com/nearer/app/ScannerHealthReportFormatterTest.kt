package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScannerHealthReportFormatterTest {
    @Test fun reportContainsUserNotesAndClearNonDiagnosisBoundary() {
        val report = ScannerHealthReportFormatter.format(
            listOf(ScannerHealthRecord(
                createdAtMillis = 1_700_000_000_000L,
                examination = "Manual breathing count",
                notes = "18 breaths per minute",
                observations = "Counted while resting"
            )),
            generatedAtMillis = 1_700_000_100_000L
        )
        assertTrue(report.contains("18 breaths per minute"))
        assertTrue(report.contains("Counted while resting"))
        assertTrue(report.contains("not a diagnosis"))
        assertTrue(report.contains("Keep this file private"))
    }

    @Test fun reportLimitsExportToNewestTwoHundredRecords() {
        val records = (1..205).map {
            ScannerHealthRecord(
                id = "record-$it",
                createdAtMillis = it.toLong(),
                examination = "Personal note",
                notes = "Entry $it"
            )
        }
        val report = ScannerHealthReportFormatter.format(records, 300L)
        assertTrue(report.contains("The newest 200 records are included"))
        assertTrue(report.contains("Entry 205"))
        assertFalse(report.contains("Notes: Entry 5\n"))
    }
}
