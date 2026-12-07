package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScannerHistoryStoreTest {
    @Test
    fun roundTripsRecentActivityWithoutHealthOrRawPayloads() {
        val entries = listOf(
            ScannerHistoryEntry("a", "documents", "PDF created", "3 pages", 20L),
            ScannerHistoryEntry("b", "objects", "QR code scanned", "QR_CODE", 10L),
            ScannerHistoryEntry("c", "health", "Health photo", "private", 5L)
        )
        val decoded = ScannerHistoryStore.decode(ScannerHistoryStore.encode(entries))
        assertEquals(listOf("a", "b"), decoded.map { it.id })
        assertFalse(decoded.any { it.departmentId == "health" })
        assertTrue(decoded.none { it.detail.contains("private") })
    }

    @Test
    fun decodeDropsDuplicateIdsAndBoundsEntryCount() {
        val many = (0 until ScannerHistoryStore.MAX_ENTRIES + 5).map {
            ScannerHistoryEntry("id-$it", "sound", "Sound reading", "estimate", it.toLong())
        }
        val decoded = ScannerHistoryStore.decode(ScannerHistoryStore.encode(many))
        assertEquals(ScannerHistoryStore.MAX_ENTRIES, decoded.size)
        assertEquals(decoded.size, decoded.map { it.id }.toSet().size)
    }

    @Test
    fun rejectsUnknownVersionsAndMalformedInput() {
        assertTrue(ScannerHistoryStore.decode("""{"version":9,"entries":[]}""").isEmpty())
        assertTrue(ScannerHistoryStore.decode("not json").isEmpty())
    }
    @Test
    fun roundTripsStructuredMeasurementAndItsLimitations() {
        val entry = ScannerHistoryEntry("measure-1", "space", "Size estimate", "12.5 cm", 40L, 12.5, "cm", "Reference-based", "Perspective may cause error")
        val decoded = ScannerHistoryStore.decode(ScannerHistoryStore.encode(listOf(entry))).single()
        assertEquals(12.5, decoded.measurementValue!!, 0.0001)
        assertEquals("cm", decoded.measurementUnit)
        assertEquals("Reference-based", decoded.quality)
        assertTrue(decoded.limitation!!.contains("Perspective"))
    }

    @Test
    fun migratesVersionOneHistoryWithoutStructuredFields() {
        val legacy = """{"version":1,"entries":[{"id":"old","departmentId":"sound","title":"Sound reading","detail":"-20 dBFS","createdAtMs":10}]}"""
        val decoded = ScannerHistoryStore.decode(legacy).single()
        assertEquals("old", decoded.id)
        assertEquals(null, decoded.measurementValue)
        assertEquals(null, decoded.quality)
    }


    @Test
    fun migratesMainlineVersionOneSummaryField() {
        val legacy = """{"version":1,"entries":[{"id":"legacy-summary","departmentId":"sound","title":"Sound reading","summary":"rough level","createdAtMs":12}]}"""
        val decoded = ScannerHistoryStore.decode(legacy).single()
        assertEquals("legacy-summary", decoded.id)
        assertEquals("rough level", decoded.detail)
        assertEquals("rough level", decoded.summary)
        assertEquals(null, decoded.measurementValue)
    }

}
