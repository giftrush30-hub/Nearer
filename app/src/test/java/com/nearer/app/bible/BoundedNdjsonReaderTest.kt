package com.nearer.app.bible

import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Test

class BoundedNdjsonReaderTest {
    @Test
    fun streamsMultipleLinesAndHandlesWindowsLineEndings() {
        val lines = mutableListOf<String>()
        StringReader("{\"a\":1}\r\n{\"b\":2}\n").forEachBoundedLine {
            lines += it
        }

        assertEquals(listOf("{\"a\":1}", "{\"b\":2}"), lines)
    }

    @Test
    fun acceptsFinalRecordWithoutTrailingNewline() {
        val lines = mutableListOf<String>()
        StringReader("first\nlast").forEachBoundedLine { lines += it }

        assertEquals(listOf("first", "last"), lines)
    }

    @Test
    fun acceptsRecordsExactlyAtConfiguredLimit() {
        val lines = mutableListOf<String>()
        StringReader("12345\n").forEachBoundedLine(maxLineChars = 5) { lines += it }

        assertEquals(listOf("12345"), lines)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOversizedRecordBeforeBuildingTheWholeLine() {
        StringReader("123456789").forEachBoundedLine(maxLineChars = 8) { }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPositiveLimit() {
        StringReader("x").forEachBoundedLine(maxLineChars = 0) { }
    }
}
