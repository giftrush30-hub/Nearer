package com.nearer.app

import java.io.File
import java.util.Locale

/** Local-only index helpers for PDFs created by the Scanner. */
internal object ScannerDocumentLibrary {
    fun listDocuments(directory: File): List<File> {
        if (!directory.exists() && !directory.mkdirs()) return emptyList()
        return directory.listFiles()
            .orEmpty()
            .filter { it.isFile && it.extension.equals("pdf", ignoreCase = true) }
            .sortedWith(compareByDescending<File> { it.lastModified() }.thenBy { it.name.lowercase(Locale.ROOT) })
    }

    fun deleteDocument(file: File): Boolean {
        if (!file.isFile || !file.extension.equals("pdf", ignoreCase = true)) return false
        return file.delete()
    }

    fun describeSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes bytes"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
