package com.nearer.app

import android.content.Context

/**
 * Every project-scoped preference namespace used by the movie editor.
 * Keep this registry in sync with StudioVideoTimelineScreen when adding a new setting.
 */
internal object StudioVideoProjectPreferences {
    val groups = listOf(
        "nearer_studio_video_timeline" to "project_v1",
        "nearer_studio_video_grade" to "grade_v1",
        "nearer_studio_video_text" to "overlay_v1",
        "nearer_studio_video_captions" to "captions_v1",
        "nearer_studio_video_transitions" to "",
        "nearer_studio_chroma" to "",
        "nearer_studio_particles" to "",
        "nearer_studio_multitrack" to "",
        "nearer_studio_export_quality" to "quality",
        "nearer_studio_manual_subject_mask" to "",
        "nearer_studio_photo_motion" to "",
        "nearer_studio_mesh_warp" to "",
        "nearer_studio_movie_vocal_style" to "profile",
        "nearer_studio_3d_scene" to ""
    )

    fun copy(context: Context, fromId: String?, toId: String) {
        require(toId.isNotBlank())
        groups.forEach { (baseName, _) ->
            // A new movie must not inherit the standalone workspace 3D scene.
            if (baseName == "nearer_studio_3d_scene" && fromId == null) return@forEach
            val sourceName = if (fromId == null) baseName else "${baseName}_${fromId}"
            val targetName = "${baseName}_${toId}"
            val values = context.getSharedPreferences(sourceName, Context.MODE_PRIVATE).all
            if (values.isNotEmpty()) {
                val editor = context.getSharedPreferences(targetName, Context.MODE_PRIVATE).edit().clear()
                values.forEach { (key, value) ->
                    when (value) {
                        is String -> editor.putString(key, value)
                        is Int -> editor.putInt(key, value)
                        is Long -> editor.putLong(key, value)
                        is Float -> editor.putFloat(key, value)
                        is Boolean -> editor.putBoolean(key, value)
                        is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                    }
                }
                editor.apply()
            }
        }
    }

    fun clear(context: Context, projectId: String) {
        require(projectId.isNotBlank())
        groups.forEach { (baseName, _) ->
            context.getSharedPreferences("${baseName}_${projectId}", Context.MODE_PRIVATE)
                .edit().clear().apply()
        }
    }
}
