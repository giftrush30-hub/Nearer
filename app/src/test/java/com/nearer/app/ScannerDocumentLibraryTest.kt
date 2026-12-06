package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ScannerDocumentLibraryTest {
    @Test
    fun listsOnlyPdfFilesNewestFirst() {
        val directory = Files.createTempDirectory("scanner-library-").toFile()
        try {
            val older = File(directory, "older.pdf").apply { writeText("pdf"); setLastModified(1_000L) }
            val newer = File(directory, "newer.PDF").apply { writeText("pdf"); setLastModified(2_000L) }
            File(directory, "temporary-page.jpg").writeText("photo")
            File(directory, "notes.txt").writeText("not a pdf")
            assertEquals(listOf(newer, older), ScannerDocumentLibrary.listDocuments(directory))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun deleteRemovesOnlyPdfDocuments() {
        val directory = Files.createTempDirectory("scanner-library-delete-").toFile()
        try {
            val pdf = File(directory, "scan.pdf").apply { writeText("pdf") }
            val photo = File(directory, "page.jpg").apply { writeText("photo") }
            assertTrue(ScannerDocumentLibrary.deleteDocument(pdf))
            assertFalse(pdf.exists())
            assertFalse(ScannerDocumentLibrary.deleteDocument(photo))
            assertTrue(photo.exists())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun formatsSizesForPeople() {
        assertEquals("512 bytes", ScannerDocumentLibrary.describeSize(512))
        assertEquals("2.0 KB", ScannerDocumentLibrary.describeSize(2048))
        assertEquals("1.5 MB", ScannerDocumentLibrary.describeSize(1572864))
    }
}
