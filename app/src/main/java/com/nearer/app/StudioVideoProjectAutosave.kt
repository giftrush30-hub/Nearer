package com.nearer.app

import android.content.Context

/**
 * Persists the editable timeline before updating its optional movie-list snapshot.
 * SharedPreferences.apply() only schedules a write; commit() here runs on the caller's IO
 * dispatcher so leaving the editor after this operation means the primary edit was flushed.
 */
internal enum class StudioVideoProjectAutosaveResult {
    SAVED,
    SAVED_LIBRARY_NOT_UPDATED,
    PREFERENCES_WRITE_FAILED
}

internal object StudioVideoProjectAutosave {
    fun save(
        context: Context,
        projectId: String,
        encodedProject: String,
        updatedAtMs: Long
    ): StudioVideoProjectAutosaveResult {
        require(projectId.isNotBlank()) { "Project ID cannot be blank." }
        require(encodedProject.isNotBlank()) { "Saved project data cannot be blank." }

        val preferences = context.getSharedPreferences(
            "nearer_studio_video_timeline_$projectId",
            Context.MODE_PRIVATE
        )
        if (!preferences.edit().putString("project_v1", encodedProject).commit()) {
            return StudioVideoProjectAutosaveResult.PREFERENCES_WRITE_FAILED
        }

        val store = StudioProjectLibraryStore(context)
        val existing = store.readResult()
        if (!existing.canWrite) {
            return StudioVideoProjectAutosaveResult.SAVED_LIBRARY_NOT_UPDATED
        }
        val record = existing.library.projects.firstOrNull { it.id == projectId }
            ?: return StudioVideoProjectAutosaveResult.SAVED
        return if (store.upsert(record.copy(
                payloadJson = encodedProject,
                updatedAtMs = updatedAtMs.coerceAtLeast(0L)
            ))) {
            StudioVideoProjectAutosaveResult.SAVED
        } else {
            StudioVideoProjectAutosaveResult.SAVED_LIBRARY_NOT_UPDATED
        }
    }
}
