package com.nearer.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StudioProjectLibraryStoreTest {
    private fun catalogueFile(context: Context): File =
        File(File(context.filesDir, "studio-projects").apply { mkdirs() }, "library.json")

    @Test fun upsertDoesNotReplaceCorruptCatalogue() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = catalogueFile(context)
        file.writeText("{broken catalogue")
        val store = StudioProjectLibraryStore(context)

        assertEquals(StudioProjectLibraryLoadStatus.CORRUPT, store.readResult().status)
        try {
            store.upsert(StudioProjectRecord("new", "New movie", "VIDEO", 1L, "{}"))
            fail("A corrupt catalogue must reject writes.")
        } catch (_: IllegalStateException) {
            // Expected: the source file must remain available for recovery.
        }
        assertEquals("{broken catalogue", file.readText())
    }

    @Test fun upsertDoesNotReplaceCatalogueFromANewerVersion() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = catalogueFile(context)
        val futureCatalogue = """{"version":42,"projects":[{"id":"future","title":"Future","kind":"VIDEO","updatedAtMs":1,"payloadJson":"{}"}]}"""
        file.writeText(futureCatalogue)
        val store = StudioProjectLibraryStore(context)

        assertEquals(StudioProjectLibraryLoadStatus.UNSUPPORTED_VERSION, store.readResult().status)
        try {
            store.remove("future")
            fail("A newer catalogue must reject destructive writes.")
        } catch (_: IllegalStateException) {
            // Expected: preserve data written by a newer app version.
        }
        assertEquals(futureCatalogue, file.readText())
    }

    @Test fun aNewEmptyCatalogueCanAcceptItsFirstProject() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        catalogueFile(context).delete()
        val store = StudioProjectLibraryStore(context)
        val movie = StudioProjectRecord("first", "First movie", "VIDEO", 1L, "{}")

        store.upsert(movie)

        assertEquals(StudioProjectLibraryLoadStatus.READY, store.readResult().status)
        assertEquals(listOf(movie), store.read().projects)
    }

    @Test fun anExistingBlankCatalogueIsProtectedAsCorrupt() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = catalogueFile(context)
        file.writeText("")
        val store = StudioProjectLibraryStore(context)

        assertEquals(StudioProjectLibraryLoadStatus.CORRUPT, store.readResult().status)
        assertEquals("", file.readText())
    }
}
