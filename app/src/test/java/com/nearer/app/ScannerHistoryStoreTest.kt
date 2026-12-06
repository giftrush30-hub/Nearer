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
}
