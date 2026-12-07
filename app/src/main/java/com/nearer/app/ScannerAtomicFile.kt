package com.nearer.app

import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Replaces a local file only after its complete contents have been written and synced. */
internal object ScannerAtomicFile {
    fun write(destination: File, suffix: String = ".part", writer: (FileOutputStream) -> Unit) {
        val parent = destination.absoluteFile.parentFile
        if (parent != null) check(parent.mkdirs() || parent.isDirectory) {
            "The destination folder could not be created."
        }
        val temporary = File.createTempFile("nearer-", suffix, parent)
        try {
            FileOutputStream(temporary).use { output ->
                writer(output)
                output.fd.sync()
            }
            try {
                Files.move(temporary.toPath(), destination.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }
}
