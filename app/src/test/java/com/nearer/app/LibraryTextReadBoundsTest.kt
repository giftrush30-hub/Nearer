package com.nearer.app

import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTextReadBoundsTest {
    @Test
    fun readsCompleteShortText() {
        val result = readLibraryTextBounded(StringReader("NeaRer offline Library"))

        assertEquals("NeaRer offline Library", result.text)
        assertFalse(result.truncated)
    }

    @Test
    fun capsPreviewAndReportsRemainingContent() {
        val result = readLibraryTextBounded(StringReader("abcdefghij"), maxChars = 5)

        assertEquals("abcde", result.text)
        assertTrue(result.truncated)
    }

    @Test
    fun exactLimitIsNotReportedAsTruncated() {
        val result = readLibraryTextBounded(StringReader("abcde"), maxChars = 5)

        assertEquals("abcde", result.text)
        assertFalse(result.truncated)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPositiveLimit() {
        readLibraryTextBounded(StringReader("text"), maxChars = 0)
    }
}
