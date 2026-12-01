package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StudioAtomicFilePublisherTest {
    @Test fun replacesDestinationOnlyAfterValidatedTemporaryFileIsReady() {
        val directory = createTempDir(prefix = "nearer-atomic-publish-")
        try {
            val destination = File(directory, "movie.mp4").apply { writeText("old movie") }
            val result = StudioAtomicFilePublisher.publish(destination, ".studio-test-", ".tmp") { temporary ->
                temporary.writeText("new validated movie")
                "validated"
            }

            assertEquals("validated", result)
            assertEquals("new validated movie", destination.readText())
            assertEquals(listOf("movie.mp4"), directory.list()?.toList())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun failedValidationLeavesPreviousExportUntouchedAndCleansTemporaryFile() {
        val directory = createTempDir(prefix = "nearer-atomic-failure-")
        try {
            val destination = File(directory, "movie.mp4").apply { writeText("previous good movie") }
            val failure = runCatching {
                StudioAtomicFilePublisher.publish(destination, ".studio-test-", ".tmp") { temporary ->
                    temporary.writeText("partial invalid movie")
                    error("MP4 validation failed")
                }
            }

            assertTrue(failure.isFailure)
            assertEquals("previous good movie", destination.readText())
            assertEquals(listOf("movie.mp4"), directory.list()?.toList())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun failedWriteDoesNotCreateDestination() {
        val directory = createTempDir(prefix = "nearer-atomic-write-")
        try {
            val destination = File(directory, "movie.mp4")
            runCatching {
                StudioAtomicFilePublisher.publish(destination) { temporary ->
                    temporary.writeText("partial")
                    error("copy cancelled")
                }
            }
            assertFalse(destination.exists())
            assertEquals(0, directory.list()?.size ?: 0)
        } finally {
            directory.deleteRecursively()
        }
    }
}
