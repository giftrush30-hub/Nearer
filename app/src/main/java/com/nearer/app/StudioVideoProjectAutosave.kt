package com.nearer.app

import android.content.Context
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Persists the editable timeline before updating its optional movie-list snapshot.
 *
 * Each editor change registers a generation before dispatching disk work. A cancelled
 * coroutine may still be inside SharedPreferences.commit(); the generation check and
 * per-project lock ensure an older save cannot overwrite a newer edit after it resumes.
 */
internal enum class StudioVideoProjectAutosaveResult {
    SAVED,
    SAVED_LIBRARY_NOT_UPDATED,
    PREFERENCES_WRITE_FAILED,
    SUPERSEDED
}

internal object StudioVideoProjectAutosave {
    private val nextGeneration = AtomicLong(0L)
    private val latestGenerationByProject = ConcurrentHashMap<String, Long>()
    private val projectLocks = ConcurrentHashMap<String, Any>()

    /** Register on the editor coroutine before switching to Dispatchers.IO. */
    fun beginSave(projectId: String): Long {
        require(projectId.isNotBlank()) { "Project ID cannot be blank." }
        // compute() makes generation assignment atomic for simultaneous edits to one project.
        return latestGenerationByProject.compute(projectId) { _, _ ->
            nextGeneration.incrementAndGet()
        }!!
    }

    fun save(
        context: Context,
        projectId: String,
        encodedProject: String,
        updatedAtMs: Long,
        generation: Long
    ): StudioVideoProjectAutosaveResult {
        require(projectId.isNotBlank()) { "Project ID cannot be blank." }
        require(encodedProject.isNotBlank()) { "Saved project data cannot be blank." }
        require(generation > 0L) { "Autosave generation must be registered before saving." }

        val lock = projectLocks.getOrPut(projectId) { Any() }
        return synchronized(lock) {
            if (latestGenerationByProject[projectId] != generation) {
                return@synchronized StudioVideoProjectAutosaveResult.SUPERSEDED
            }

            val preferences = context.getSharedPreferences(
                "nearer_studio_video_timeline_$projectId",
                Context.MODE_PRIVATE
            )
            if (!preferences.edit().putString("project_v1", encodedProject).commit()) {
                return@synchronized StudioVideoProjectAutosaveResult.PREFERENCES_WRITE_FAILED
            }

            // A newer edit may have registered while commit() was blocking. Do not let this
            // older generation refresh the catalogue after that newer edit has taken priority.
            if (latestGenerationByProject[projectId] != generation) {
                return@synchronized StudioVideoProjectAutosaveResult.SUPERSEDED
            }

            val store = StudioProjectLibraryStore(context)
            val existing = store.readResult()
            if (!existing.canWrite) {
                return@synchronized StudioVideoProjectAutosaveResult.SAVED_LIBRARY_NOT_UPDATED
            }
            val record = existing.library.projects.firstOrNull { it.id == projectId }
                ?: return@synchronized StudioVideoProjectAutosaveResult.SAVED
            if (store.upsert(record.copy(
                    payloadJson = encodedProject,
                    updatedAtMs = updatedAtMs.coerceAtLeast(0L)
                ))) {
                StudioVideoProjectAutosaveResult.SAVED
            } else {
                StudioVideoProjectAutosaveResult.SAVED_LIBRARY_NOT_UPDATED
            }
        }
    }
}
