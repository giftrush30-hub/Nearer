package com.nearer.app

import java.io.ByteArrayInputStream
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioGlbBoundedReaderTest {
    @Test fun readsCompleteGlbBytesWithoutChangingContents() {
        val expected = ByteArray(32) { it.toByte() }
        assertArrayEquals(expected, StudioGlbBoundedReader.read(ByteArrayInputStream(expected), maxBytes = 32))
    }

    @Test fun acceptsFileExactlyAtConfiguredLimit() {
        val expected = byteArrayOf(1, 2, 3, 4)
        assertArrayEquals(expected, StudioGlbBoundedReader.read(ByteArrayInputStream(expected), maxBytes = 4))
    }

    @Test fun rejectsFileOneByteAboveConfiguredLimit() {
        val failure = runCatching {
            StudioGlbBoundedReader.read(ByteArrayInputStream(byteArrayOf(1, 2, 3, 4, 5)), maxBytes = 4)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure?.message?.contains("4 bytes") == true)
    }

    @Test fun rejectsEmptyInput() {
        val failure = runCatching {
            StudioGlbBoundedReader.read(ByteArrayInputStream(byteArrayOf()), maxBytes = 4)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure?.message?.contains("empty") == true)
    }

    @Test fun handlesStreamsThatTemporarilyReturnZeroBytes() {
        val expected = byteArrayOf(7, 8, 9)
        val unusualStream = object : InputStream() {
            private val source = ByteArrayInputStream(expected)
            private var returnZero = true
            override fun read(): Int = source.read()
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                if (returnZero) {
                    returnZero = false
                    return 0
                }
                return source.read(bytes, offset, length)
            }
        }
        assertArrayEquals(expected, StudioGlbBoundedReader.read(unusualStream, maxBytes = 3))
    }

    @Test fun rejectsNonPositiveLimits() {
        val failure = runCatching {
            StudioGlbBoundedReader.read(ByteArrayInputStream(byteArrayOf(1)), maxBytes = 0)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertEquals("GLB import byte limit must be positive.", failure?.message)
    }
    @Test fun rejectsKnownOversizedProviderFileBeforeReading() {
        val failure = runCatching {
            StudioGlbBoundedReader.rejectKnownSize(5L, maxBytes = 4)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure?.message?.contains("mobile import limit") == true)
    }

    @Test fun acceptsUnknownOrExactProviderSize() {
        StudioGlbBoundedReader.rejectKnownSize(-1L, maxBytes = 4)
        StudioGlbBoundedReader.rejectKnownSize(4L, maxBytes = 4)
    }

    @Test fun rejectsNonPositiveMetadataLimit() {
        val failure = runCatching {
            StudioGlbBoundedReader.rejectKnownSize(1L, maxBytes = 0)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertEquals("GLB import byte limit must be positive.", failure?.message)
    }

    @Test fun readsKnownSizeIntoExactResult() {
        val expected = byteArrayOf(3, 4, 5, 6)
        assertArrayEquals(expected, StudioGlbBoundedReader.read(ByteArrayInputStream(expected), maxBytes = 8, expectedBytes = 4L))
    }

    @Test fun rejectsKnownSizeStreamThatEndsEarly() {
        val failure = runCatching { StudioGlbBoundedReader.read(ByteArrayInputStream(byteArrayOf(1, 2)), maxBytes = 8, expectedBytes = 3L) }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure?.message?.contains("ended before its reported size") == true)
    }

    @Test fun rejectsKnownSizeStreamThatGrowsAfterMetadataCheck() {
        val failure = runCatching { StudioGlbBoundedReader.read(ByteArrayInputStream(byteArrayOf(1, 2, 3)), maxBytes = 8, expectedBytes = 2L) }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure?.message?.contains("mobile import limit") == true)
    }

    @Test fun invokesChunkCallbackDuringUnknownSizeReads() {
        val callbacks = intArrayOf(0)
        val bytes = ByteArray(StudioGlbBoundedReader.DEFAULT_MAX_BYTES.coerceAtMost(150_000)) { it.toByte() }
        val read = StudioGlbBoundedReader.read(
            ByteArrayInputStream(bytes),
            maxBytes = bytes.size,
            onChunkRead = { callbacks[0]++ }
        )
        assertArrayEquals(bytes, read)
        assertTrue("Large streams should yield between chunks", callbacks[0] >= 2)
    }

    @Test fun chunkCallbackCanCancelKnownSizeReads() {
        val bytes = ByteArray(150_000) { it.toByte() }
        val failure = runCatching {
            StudioGlbBoundedReader.read(
                ByteArrayInputStream(bytes),
                maxBytes = bytes.size,
                expectedBytes = bytes.size.toLong(),
                onChunkRead = { throw java.util.concurrent.CancellationException("cancelled import") }
            )
        }.exceptionOrNull()
        assertTrue(failure is java.util.concurrent.CancellationException)
    }

}
