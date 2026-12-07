package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ScannerAtomicFileTest {
    @Test fun completedWriteReplacesDestinationAndLeavesNoTemporaryFile() {
        val folder = Files.createTempDirectory("nearer-atomic-success").toFile()
        val destination = File(folder, "record.health")
        destination.writeText("old")
        try {
            ScannerAtomicFile.write(destination, ".health.part") { output ->
                output.write("complete encrypted envelope".toByteArray(Charsets.UTF_8))
            }
            assertEquals("complete encrypted envelope", destination.readText())
            assertTrue(folder.listFiles().orEmpty().none { it.name.endsWith(".part") })
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test fun failedWriteKeepsPreviousDestinationAndCleansTemporaryFile() {
        val folder = Files.createTempDirectory("nearer-atomic-failure").toFile()
        val destination = File(folder, "record.health")
        destination.writeText("previous valid record")
        try {
            var failed = false
            try {
                ScannerAtomicFile.write(destination, ".health.part") { output ->
                    output.write("partial replacement".toByteArray(Charsets.UTF_8))
                    throw IllegalStateException("simulated interrupted write")
                }
            } catch (_: IllegalStateException) {
                failed = true
            }
            assertTrue(failed)
            assertEquals("previous valid record", destination.readText())
            assertTrue(folder.listFiles().orEmpty().none { it.name.endsWith(".part") })
        } finally {
            folder.deleteRecursively()
        }
    }
}
