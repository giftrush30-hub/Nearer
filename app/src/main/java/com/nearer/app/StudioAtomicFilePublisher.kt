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
    /**
     * Atomically publishes a completed file that was staged and validated by another pipeline.
     * Both files must be on the same filesystem; the destination is never touched before this call.
     */
    fun publishPrepared(preparedFile: File, outputFile: File) {
        val prepared = preparedFile.absoluteFile
        val destination = outputFile.absoluteFile
        require(prepared != destination) { "Prepared export and destination must be different files." }
        require(prepared.isFile && prepared.length() > 0L) { "Prepared export is missing or empty." }
        val parent = destination.parentFile ?: error("Export destination has no parent folder.")
        require(parent.isDirectory || parent.mkdirs()) { "Could not create the export destination folder." }
        require(prepared.parentFile?.canonicalFile == parent.canonicalFile) {
            "Prepared export must be staged beside its destination for safe publication."
        }
        try {
            Files.move(
                prepared.toPath(),
                destination.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (_: AtomicMoveNotSupportedException) {
            // Same-directory rename is the best available fallback on unusual file systems.
            Files.move(prepared.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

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
            publishPrepared(temporary, destination)
            return result
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }
}
