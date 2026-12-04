package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceivedFileCatalogPolicyTest {
    @Test fun roundTripsNamesPathsSizesAndBundleFlag() {
        val entries = listOf(
            ReceivedFileCatalogEntry("旅行影片.mp4", "1712345678-My_video.mp4", 987654321L, 1712345678000L, false),
            ReceivedFileCatalogEntry("NeaRer app.nearerapp", "1712345680-app.nearerapp", 1234L, 1712345680000L, true)
        )
        assertEquals(entries, ReceivedFileCatalogPolicy.decode(ReceivedFileCatalogPolicy.encode(entries)))
    }

    @Test fun v1CatalogMigratesWithoutInventingConversationIdentity() {
        val legacy = "nearer-received-v1\n" +
            "bW92aWUubXA0|" + "c2FmZS5tcDQ|" + "12|" + "34|" + "0"
        val decoded = ReceivedFileCatalogPolicy.decode(legacy)
        assertEquals(1, decoded.size)
        assertNull(decoded.single().conversationId)
    }

    @Test fun v3CatalogPersistsConversationAndVoiceDuration() {
        val entry = ReceivedFileCatalogPolicy.create("NeaRer_Voice_test.m4a", "voice.m4a", 10L, 20L, false, "PEER123", 12_345L)!!
        val restored = ReceivedFileCatalogPolicy.decode(ReceivedFileCatalogPolicy.encode(listOf(entry))).single()
        assertEquals("PEER123", restored.conversationId)
        assertEquals(12_345L, restored.voiceNoteDurationMillis)
    }

    @Test fun v2CatalogMigratesConversationWithoutDuration() {
        val legacy = "nearer-received-v2\n" + "bW92aWUubXA0|c2FmZS5tcDQ|12|34|0|UEVFUkVS"
        val decoded = ReceivedFileCatalogPolicy.decode(legacy)
        assertEquals(1, decoded.size)
        assertEquals("PEERER", decoded.single().conversationId)
        assertNull(decoded.single().voiceNoteDurationMillis)
    }

    @Test fun v3CatalogMigratesDurationWithoutWaveform() {
        val legacy = "nearer-received-v3\n" + "bW92aWUubXA0|c2FmZS5tcDQ|12|34|0|UEVFUkVS|12345"
        val decoded = ReceivedFileCatalogPolicy.decode(legacy)
        assertEquals(1, decoded.size)
        assertEquals(12_345L, decoded.single().voiceNoteDurationMillis)
        assertNull(decoded.single().voiceNoteWaveform)
    }

    @Test fun waveformSamplesRoundTripWithinTheBoundedRange() {
        val waveform = listOf(0.04f, 0.25f, 0.5f, 1f)
        val entry = ReceivedFileCatalogPolicy.create("NeaRer_Voice_test.m4a", "voice.m4a", 10L, 20L, false, "PEER123", 12_345L, waveform)!!
        val restored = ReceivedFileCatalogPolicy.decode(ReceivedFileCatalogPolicy.encode(listOf(entry))).single()
        assertEquals(waveform.size, restored.voiceNoteWaveform?.size)
        assertEquals(0.04f, restored.voiceNoteWaveform!!.first(), 0.01f)
        assertEquals(1f, restored.voiceNoteWaveform!!.last(), 0.01f)
    }

    @Test fun v2CatalogPersistsConversationIdentity() {
        val entry = ReceivedFileCatalogPolicy.create("voice.m4a", "voice.m4a", 10L, 20L, false, "PEER123")!!
        assertEquals("PEER123", ReceivedFileCatalogPolicy.decode(ReceivedFileCatalogPolicy.encode(listOf(entry))).single().conversationId)
    }

    @Test fun catalogBoundsWaveformAndRejectsOutOfRangeDuration() {
        val samples = (0 until 60).map { if (it == 0) Float.NaN else (it / 10f) }
        val entry = ReceivedFileCatalogPolicy.create(
            "NeaRer_Voice_test.m4a", "voice.m4a", 10L, 20L, false,
            "PEER123", 700_000L, samples
        )!!
        assertNull(entry.voiceNoteDurationMillis)
        assertEquals(VoiceNoteWaveformPolicy.MAX_SAMPLES, entry.voiceNoteWaveform?.size)
        assertEquals(0.04f, entry.voiceNoteWaveform!!.first(), 0.0001f)
        assertEquals(1f, entry.voiceNoteWaveform!!.last(), 0.0001f)
    }

    @Test fun catalogSanitizesInvalidConversationIdentity() {
        val entry = ReceivedFileCatalogPolicy.create("file.txt", "file.txt", 1L, 1L, false, "  ")!!
        assertNull(entry.conversationId)
    }
    @Test fun restoresLegacyNamesWithAndWithoutUuidPrefixes() {
        assertEquals("movie.mp4", ReceivedFileCatalogPolicy.legacyDisplayName("1712345678-movie.mp4"))
        assertEquals("movie.mp4", ReceivedFileCatalogPolicy.legacyDisplayName("1712345678-a1b2c3d4-movie.mp4"))
    }

    @Test fun preservesUnicodeDisplayNames() {
        val entry = ReceivedFileCatalogEntry("日本語の動画.mp4", "safe-file.mp4", 12L, 34L, false)
        assertEquals(entry, ReceivedFileCatalogPolicy.decode(ReceivedFileCatalogPolicy.encode(listOf(entry))).single())
    }

    @Test fun encodeKeepsOnlyLatestEntryForEachPath() {
        val first = ReceivedFileCatalogEntry("Old name.txt", "same.txt", 4L, 10L, false)
        val second = ReceivedFileCatalogEntry("New name.txt", "same.txt", 8L, 20L, true)
        assertEquals(listOf(second), ReceivedFileCatalogPolicy.decode(ReceivedFileCatalogPolicy.encode(listOf(first, second))))
    }

    @Test fun rejectsTraversalAndInvalidMetadata() {
        assertNull(ReceivedFileCatalogPolicy.create("file.txt", "../outside.txt", 1L, 1L, false))
        assertNull(ReceivedFileCatalogPolicy.create("file.txt", "folder/file.txt", 1L, 1L, false))
        assertNull(ReceivedFileCatalogPolicy.create("file.txt", "file.txt", -1L, 1L, false))
        assertNull(ReceivedFileCatalogPolicy.create("file.txt", "file.txt", 1L, -1L, false))
    }

    @Test fun ignoresCorruptAndOversizedCatalogs() {
        assertTrue(ReceivedFileCatalogPolicy.decode("not-a-catalog").isEmpty())
        assertTrue(ReceivedFileCatalogPolicy.decode("x".repeat(300 * 1024)).isEmpty())
    }

    @Test fun boundsCatalogToTwoHundredEntries() {
        val entries = (0 until 250).map {
            ReceivedFileCatalogEntry("file-$it.txt", "path-$it", it.toLong(), it.toLong(), false)
        }
        assertEquals(200, ReceivedFileCatalogPolicy.decode(ReceivedFileCatalogPolicy.encode(entries)).size)
    }

    @Test fun storagePreflightAcceptsExactFitAndRejectsShortfallOrInvalidValues() {
        assertTrue(ReceivedFileStoragePolicy.hasEnoughSpace(100L, 100L))
        assertFalse(ReceivedFileStoragePolicy.hasEnoughSpace(101L, 100L))
        assertFalse(ReceivedFileStoragePolicy.hasEnoughSpace(-1L, 100L))
        assertFalse(ReceivedFileStoragePolicy.hasEnoughSpace(1L, -1L))
    }

    @Test fun restoreReconciliationKeepsNewArrivalsAndLatestMatchingMetadata() {
        val newArrival = ReceivedFileCatalogEntry("Incoming video.mp4", "new.mp4", 50L, 500L, false)
        val scanned = ReceivedFileCatalogEntry("Old display name.mp4", "new.mp4", 50L, 400L, false)
        val latest = ReceivedFileCatalogEntry("User-renamed video.mp4", "new.mp4", 50L, 600L, true)
        val restored = ReceivedFileCatalogPolicy.reconcileRestoreEntries(
            listOf(newArrival), listOf(scanned), listOf(latest)
        )
        assertEquals(listOf(latest), restored)
    }

    @Test fun restoreReconciliationFallsBackWhenSavedMetadataSizeIsStale() {
        val current = ReceivedFileCatalogEntry("Current name.txt", "same.txt", 20L, 30L, false)
        val staleLatest = ReceivedFileCatalogEntry("Stale name.txt", "same.txt", 10L, 40L, true)
        val scanned = ReceivedFileCatalogEntry("Scanned name.txt", "same.txt", 20L, 50L, false)
        assertEquals(
            listOf(scanned),
            ReceivedFileCatalogPolicy.reconcileRestoreEntries(listOf(current), listOf(scanned), listOf(staleLatest))
        )
    }

    @Test fun restoreReconciliationDeduplicatesPathsAndCapsTheCatalog() {
        val entries = (0 until 205).map {
            ReceivedFileCatalogEntry("file-$it.txt", "path-$it", it.toLong(), it.toLong(), false)
        }
        val duplicate = entries.first().copy(displayName = "newest name.txt", modifiedAt = 999L)
        val restored = ReceivedFileCatalogPolicy.reconcileRestoreEntries(
            entries + duplicate, emptyList(), emptyList()
        )
        assertEquals(200, restored.size)
        assertEquals("newest name.txt", restored.first().displayName)
        assertEquals(1, restored.count { it.relativePath == "path-0" })
    }
}
