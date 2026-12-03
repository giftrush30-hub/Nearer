package com.nearer.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StudioVideoProjectPreferencesTest {
    @Test fun registryIncludesEveryProjectScopedMovieEditorSetting() {
        val names = StudioVideoProjectPreferences.groups.map { it.first }.toSet()
        assertTrue(names.containsAll(setOf(
            "nearer_studio_video_timeline",
            "nearer_studio_video_grade",
            "nearer_studio_video_text",
            "nearer_studio_video_captions",
            "nearer_studio_video_transitions",
            "nearer_studio_chroma",
            "nearer_studio_particles",
            "nearer_studio_multitrack",
            "nearer_studio_export_quality",
            "nearer_studio_manual_subject_mask",
            "nearer_studio_photo_motion",
            "nearer_studio_mesh_warp",
            "nearer_studio_movie_vocal_style"
        )))
    }

    @Test fun duplicateCopiesExportQualityManualMaskAndMeshWarpSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceId = "source-project"
        val targetId = "duplicate-project"
        context.getSharedPreferences("nearer_studio_export_quality_${sourceId}", Context.MODE_PRIVATE)
            .edit().putString("quality", "HD_1080").apply()
        context.getSharedPreferences("nearer_studio_manual_subject_mask_${sourceId}", Context.MODE_PRIVATE)
            .edit().putBoolean("enabled", true).putFloat("feather", 0.12f).apply()
        context.getSharedPreferences("nearer_studio_mesh_warp_${sourceId}", Context.MODE_PRIVATE)
            .edit().putInt("pin_count", 2).putFloat("pin_1_offset_x", 0.25f).apply()
        context.getSharedPreferences("nearer_studio_movie_vocal_style_${sourceId}", Context.MODE_PRIVATE)
            .edit().putString("profile", StudioVocalProfile.WARM_CONDENSER.name).apply()

        StudioVideoProjectPreferences.copy(context, sourceId, targetId)

        assertEquals("HD_1080", context.getSharedPreferences("nearer_studio_export_quality_${targetId}", Context.MODE_PRIVATE).getString("quality", null))
        assertTrue(context.getSharedPreferences("nearer_studio_manual_subject_mask_${targetId}", Context.MODE_PRIVATE).getBoolean("enabled", false))
        assertEquals(0.12f, context.getSharedPreferences("nearer_studio_manual_subject_mask_${targetId}", Context.MODE_PRIVATE).getFloat("feather", 0f), 0.0001f)
        assertEquals(2, context.getSharedPreferences("nearer_studio_mesh_warp_${targetId}", Context.MODE_PRIVATE).getInt("pin_count", 0))
        assertEquals(0.25f, context.getSharedPreferences("nearer_studio_mesh_warp_${targetId}", Context.MODE_PRIVATE).getFloat("pin_1_offset_x", 0f), 0.0001f)
        assertEquals(StudioVocalProfile.WARM_CONDENSER.name, context.getSharedPreferences("nearer_studio_movie_vocal_style_${targetId}", Context.MODE_PRIVATE).getString("profile", null))
    }

    @Test fun duplicateCopiesPhotoMotionSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceId = "photo-motion-source"
        val targetId = "photo-motion-copy"
        context.getSharedPreferences("nearer_studio_photo_motion_$sourceId", Context.MODE_PRIVATE)
            .edit().putBoolean("enabled", true).apply()

        StudioVideoProjectPreferences.copy(context, sourceId, targetId)

        assertTrue(context.getSharedPreferences("nearer_studio_photo_motion_$targetId", Context.MODE_PRIVATE)
            .getBoolean("enabled", false))
    }

    @Test fun deletingProjectClearsEveryRegisteredPreferenceGroup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val id = "deleted-project"
        StudioVideoProjectPreferences.groups.forEachIndexed { index, (base, _) ->
            context.getSharedPreferences("${base}_${id}", Context.MODE_PRIVATE)
                .edit().putInt("test_value", index + 1).apply()
        }

        StudioVideoProjectPreferences.clear(context, id)

        StudioVideoProjectPreferences.groups.forEach { (base, _) ->
            assertTrue(context.getSharedPreferences("${base}_${id}", Context.MODE_PRIVATE).all.isEmpty())
        }
    }
}
