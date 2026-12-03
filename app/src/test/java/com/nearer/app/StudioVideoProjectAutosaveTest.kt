package com.nearer.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StudioVideoProjectAutosaveTest {
    private fun context(): Context = ApplicationProvider.getApplicationContext()

    @Test fun savesTimelineAndRefreshesItsMovieListSnapshot() {
        val context = context()
        val store = StudioProjectLibraryStore(context)
        val original = StudioProjectRecord("movie-1", "My movie", "VIDEO", 10L, """{"version":3,"clips":[]}""")
        assertTrue(store.upsert(original))
        val updated = """{"version":3,"clips":[{"uri":"content://video/1"}]}"""

        val result = StudioVideoProjectAutosave.save(context, "movie-1", updated, 25L)

        assertEquals(StudioVideoProjectAutosaveResult.SAVED, result)
        assertEquals(updated, context.getSharedPreferences(
            "nearer_studio_video_timeline_movie-1", Context.MODE_PRIVATE
        ).getString("project_v1", null))
        val savedRecord = store.read().projects.single()
        assertEquals(updated, savedRecord.payloadJson)
        assertEquals(25L, savedRecord.updatedAtMs)
    }

    @Test fun keepsDurableTimelineSaveWhenMovieListCatalogueIsCorrupt() {
        val context = context()
        val catalogue = File(File(context.filesDir, "studio-projects").apply { mkdirs() }, "library.json")
        catalogue.writeText("{broken catalogue")
        val updated = """{"version":3,"clips":[]}"""

        val result = StudioVideoProjectAutosave.save(context, "movie-2", updated, 30L)

        assertEquals(StudioVideoProjectAutosaveResult.SAVED_LIBRARY_NOT_UPDATED, result)
        assertEquals(updated, context.getSharedPreferences(
            "nearer_studio_video_timeline_movie-2", Context.MODE_PRIVATE
        ).getString("project_v1", null))
        assertEquals("{broken catalogue", catalogue.readText())
    }

    @Test fun doesNotWriteAnEmptyProjectPayload() {
        val context = context()
        val result = runCatching {
            StudioVideoProjectAutosave.save(context, "movie-3", " ", 40L)
        }
        assertTrue(result.isFailure)
        assertTrue(context.getSharedPreferences(
            "nearer_studio_video_timeline_movie-3", Context.MODE_PRIVATE
        ).all.isEmpty())
    }
}
