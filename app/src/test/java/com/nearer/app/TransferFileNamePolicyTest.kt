package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferFileNamePolicyTest {
    @Test fun stripsUnixAndWindowsPathComponents() {
        assertEquals("holiday.jpg", TransferFileNamePolicy.safeName("../../private/holiday.jpg"))
        assertEquals("report.pdf", TransferFileNamePolicy.safeName("C:\\Users\\someone\\report.pdf"))
    }

    @Test fun replacesControlAndHeaderInjectionCharacters() {
        val safe = TransferFileNamePolicy.safeName("video\r\nX-Evil: yes.mp4")
        assertEquals("video__X-Evil_ yes.mp4", safe)
        assertTrue(safe.none { it == '\r' || it == '\n' || it == '\u0000' })
    }

    @Test fun fallsBackForBlankOrDotPathNames() {
        assertEquals("shared-file", TransferFileNamePolicy.safeName(""))
        assertEquals("shared-file", TransferFileNamePolicy.safeName("../"))
        assertEquals("shared-file", TransferFileNamePolicy.safeName(".."))
    }

    @Test fun limitsNameLength() {
        assertEquals(100, TransferFileNamePolicy.safeName("a".repeat(300) + ".mp4").length)
    }

    @Test fun preservesOrdinaryNamesAndExtensions() {
        assertEquals("My holiday video 01.mp4", TransferFileNamePolicy.safeName("My holiday video 01.mp4"))
        assertEquals("photo (2).jpg", TransferFileNamePolicy.safeName("photo (2).jpg"))
    }

    @Test fun makesDuplicateNamesUniqueWithoutLosingExtensions() {
        assertEquals(
            listOf("photo.jpg", "photo (2).jpg", "photo (3).jpg"),
            TransferFileNamePolicy.uniqueNames(listOf("photo.jpg", "photo.jpg", "photo.jpg"))
        )
    }

    @Test fun treatsNamesAsCaseInsensitiveForPortableDestinations() {
        assertEquals(
            listOf("Holiday.MP4", "holiday (2).mp4", "HOLIDAY (3).MP4"),
            TransferFileNamePolicy.uniqueNames(listOf("Holiday.MP4", "holiday.mp4", "HOLIDAY.MP4"))
        )
    }

    @Test fun avoidsCollidingWithAnAlreadySuffixedName() {
        val actual = TransferFileNamePolicy.uniqueNames(listOf("photo.jpg", "photo (2).jpg", "photo.jpg"))
        assertEquals(
            listOf("photo.jpg", "photo (2).jpg", "photo (3).jpg"),
            actual
        )
        assertEquals("All generated names must be unique", actual.size, actual.distinctBy { it.lowercase(java.util.Locale.ROOT) }.size)
    }

    @Test fun keepsGeneratedDuplicateNamesWithinTheLengthLimit() {
        val names = TransferFileNamePolicy.uniqueNames(listOf("a".repeat(96) + ".mp4", "a".repeat(96) + ".mp4"))
        assertTrue(names.all { it.length <= 100 })
        assertEquals(2, names.distinct().size)
    }

}
