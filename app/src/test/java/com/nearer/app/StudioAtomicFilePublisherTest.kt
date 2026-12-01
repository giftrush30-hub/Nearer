package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StudioAtomicFilePublisherTest {
    @Test fun replacesDestinationOnlyAfterValidatedTemporaryFileIsReady() {
        val directory = kotlin.io.path.createTempDirectory(prefix = "nearer-atomic-publish-").toFile()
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
        val directory = kotlin.io.path.createTempDirectory(prefix = "nearer-atomic-failure-").toFile()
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
        val directory = kotlin.io.path.createTempDirectory(prefix = "nearer-atomic-write-").toFile()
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

    @Test fun publishesPreparedRenderOnlyAfterValidationAndReplacesDestination() {
        val directory = kotlin.io.path.createTempDirectory(prefix = "nearer-prepared-publish-").toFile()
        try {
            val destination = File(directory, "movie.mp4").apply { writeText("previous movie") }
            val prepared = File(directory, "movie-staged.mp4").apply { writeText("validated rendered movie") }

            StudioAtomicFilePublisher.publishPrepared(prepared, destination)

            assertEquals("validated rendered movie", destination.readText())
            assertFalse(prepared.exists())
            assertEquals(listOf("movie.mp4"), directory.list()?.toList())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun refusesPreparedFileFromAnotherDirectoryWithoutTouchingDestination() {
        val parent = kotlin.io.path.createTempDirectory(prefix = "nearer-prepared-parent-").toFile()
        val other = kotlin.io.path.createTempDirectory(prefix = "nearer-prepared-other-").toFile()
        try {
            val destination = File(parent, "movie.mp4").apply { writeText("previous good movie") }
            val prepared = File(other, "staged.mp4").apply { writeText("new movie") }
            val failure = runCatching { StudioAtomicFilePublisher.publishPrepared(prepared, destination) }

            assertTrue(failure.isFailure)
            assertEquals("previous good movie", destination.readText())
            assertEquals("new movie", prepared.readText())
        } finally {
            parent.deleteRecursively()
            other.deleteRecursively()
        }
    }

}
