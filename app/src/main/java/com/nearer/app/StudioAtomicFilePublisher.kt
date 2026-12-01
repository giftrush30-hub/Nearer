package com.nearer.app

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Publishes completed exports only after writing and validation succeed.
 * The temporary file is created beside the destination so the final rename stays on one volume.
 */
internal object StudioAtomicFilePublisher {
    fun <T> publish(
        outputFile: File,
        prefix: String = "studio-export-",
        suffix: String = ".tmp",
        writeAndValidate: (File) -> T
    ): T {
        val destination = outputFile.absoluteFile
        val parent = destination.parentFile ?: error("Export destination has no parent folder.")
        require(parent.isDirectory || parent.mkdirs()) { "Could not create the export destination folder." }
        val temporary = File.createTempFile(prefix, suffix, parent)
        try {
            val result = writeAndValidate(temporary)
            try {
                Files.move(
                    temporary.toPath(),
                    destination.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: AtomicMoveNotSupportedException) {
                // Same-directory rename is the best available fallback on unusual file systems.
                Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            return result
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }
}
