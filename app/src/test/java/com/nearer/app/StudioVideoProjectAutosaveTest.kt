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

        val result = StudioVideoProjectAutosave.save(context, "movie-1", updated, 25L, StudioVideoProjectAutosave.beginSave("movie-1"))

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

        val result = StudioVideoProjectAutosave.save(context, "movie-2", updated, 30L, StudioVideoProjectAutosave.beginSave("movie-2"))

        assertEquals(StudioVideoProjectAutosaveResult.SAVED_LIBRARY_NOT_UPDATED, result)
        assertEquals(updated, context.getSharedPreferences(
            "nearer_studio_video_timeline_movie-2", Context.MODE_PRIVATE
        ).getString("project_v1", null))
        assertEquals("{broken catalogue", catalogue.readText())
    }

    @Test fun doesNotWriteAnEmptyProjectPayload() {
        val context = context()
        val result = runCatching {
            StudioVideoProjectAutosave.save(context, "movie-3", " ", 40L, StudioVideoProjectAutosave.beginSave("movie-3"))
        }
        assertTrue(result.isFailure)
        assertTrue(context.getSharedPreferences(
            "nearer_studio_video_timeline_movie-3", Context.MODE_PRIVATE
        ).all.isEmpty())
    }
    @Test fun olderQueuedSaveCannotOverwriteANewerEdit() {
        val context = context()
        val oldGeneration = StudioVideoProjectAutosave.beginSave("movie-4")
        val newGeneration = StudioVideoProjectAutosave.beginSave("movie-4")
        val newer = """{"version":3,"clips":[{"uri":"content://video/new"}]}"""
        val older = """{"version":3,"clips":[{"uri":"content://video/old"}]}"""

        assertEquals(
            StudioVideoProjectAutosaveResult.SUPERSEDED,
            StudioVideoProjectAutosave.save(context, "movie-4", older, 50L, oldGeneration)
        )
        assertEquals(
            StudioVideoProjectAutosaveResult.SAVED,
            StudioVideoProjectAutosave.save(context, "movie-4", newer, 60L, newGeneration)
        )
        assertEquals(newer, context.getSharedPreferences(
            "nearer_studio_video_timeline_movie-4", Context.MODE_PRIVATE
        ).getString("project_v1", null))
    }

    @Test fun newerGenerationDoesNotBlockAnOlderProjectSave() {
        val context = context()
        val oldGeneration = StudioVideoProjectAutosave.beginSave("movie-5")
        val otherProjectGeneration = StudioVideoProjectAutosave.beginSave("movie-6")
        val olderProjectPayload = """{"version":3,"clips":[{"uri":"content://video/5"}]}"""

        assertEquals(
            StudioVideoProjectAutosaveResult.SAVED,
            StudioVideoProjectAutosave.save(context, "movie-5", olderProjectPayload, 70L, oldGeneration)
        )
        assertTrue(otherProjectGeneration > oldGeneration)
    }

}
