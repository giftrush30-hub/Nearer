package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFilmSchoolLessonsTest {
    @Test fun everyFilmSchoolLessonHasAUniqueId() {
        val ids = StudioFilmSchoolLessons.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun lessonsHaveUniqueIdsAndUsefulSteps() {
        val lessons = StudioFilmSchoolLessons.all
        assertTrue(lessons.isNotEmpty())
        assertEquals(lessons.size, lessons.map { it.id }.toSet().size)
        lessons.forEach { lesson ->
            assertTrue(lesson.id.isNotBlank())
            assertTrue(lesson.title.isNotBlank())
            assertTrue(lesson.summary.isNotBlank())
            assertTrue(lesson.steps.isNotEmpty())
            assertFalse(lesson.steps.any { it.isBlank() })
            assertTrue(lesson.practice.isNotBlank())
        }
    }

    @Test fun newVisualEffectsAndExportFeaturesHaveOfflineBeginnerLessons() {
        val lessons = StudioFilmSchoolLessons.all.associateBy { it.id }
        listOf("transitions", "replace-background", "shape-warp", "looks-and-effects", "export-quality")
            .forEach { assertTrue("Missing lesson: $it", it in lessons) }
        assertTrue(lessons.getValue("shape-warp").steps.any { it.contains("not automatic", ignoreCase = true) })
        assertTrue(lessons.getValue("looks-and-effects").steps.any { it.contains("offline", ignoreCase = true) })
        assertTrue(lessons.getValue("export-quality").steps.any { it.contains("silently", ignoreCase = true) })
    }

    @Test fun firstMovieLessonUsesPlainLanguageAndStartsWithAnAction() {
        val lesson = StudioFilmSchoolLessons.all.first { it.id == "first-movie" }
        assertTrue(lesson.title.contains("first movie", ignoreCase = true))
        assertTrue(lesson.steps.first().contains("Open"))
        assertTrue(lesson.practice.contains("two or three videos"))
        assertTrue(lesson.steps.any { it.contains("saved on this phone", ignoreCase = true) })
        assertTrue(lesson.steps.any { it.contains("separate finished video", ignoreCase = true) })
        assertTrue(lesson.steps.any { it.contains("does not make a full extra copy", ignoreCase = true) })
        assertTrue(lesson.steps.any { it.contains("play the whole movie", ignoreCase = true) })
    }
    @Test fun beginnerLessonExplainsWhatIsSavedAndHowToContinueLater() {
        val lesson = StudioFilmSchoolLessons.all.first { it.id == "continue-later" }
        assertTrue(lesson.summary.contains("finished video"))
        assertTrue(lesson.steps.any { it.contains("automatically saves the main movie project", ignoreCase = true) })
        assertTrue(lesson.steps.any { it.contains("Your Movies") })
        assertTrue(lesson.steps.any { it.contains("clip order, trim points and background sound", ignoreCase = true) })
        assertTrue(lesson.steps.any { it.contains("settings separately", ignoreCase = true) })
        assertTrue(lesson.steps.any { it.contains("delete or move an original file", ignoreCase = true) })
        assertTrue(lesson.steps.any { it.contains("separate finished video", ignoreCase = true) })
        assertTrue(lesson.practice.contains("open it again"))
    }

    @Test fun greenScreenLessonUsesTheActualAdvancedToolsPathAndExplainsChromaKey() {
        val lesson = StudioFilmSchoolLessons.all.first { it.id == "replace-background" }
        assertTrue(lesson.steps.any { it.contains("Show Advanced Tools") })
        assertTrue(lesson.steps.any { it.contains("removing one chosen colour", ignoreCase = true) })
        assertTrue(lesson.steps.any { it.contains("replacement background") })
    }

    @Test fun threeDAppearanceLessonClearlyDisclosesPreviewAndExportDifference() {
        val lesson = StudioFilmSchoolLessons.all.first { it.id == "3d-character-appearance" }
        assertTrue(lesson.steps.any { it.contains("Opacity") })
        assertTrue(lesson.steps.any { it.contains("Oval Mask") })
        assertTrue(lesson.steps.any { it.contains("Edge Softness") })
        assertTrue(lesson.steps.any { it.contains("live 3D preview does not yet show", ignoreCase = true) })
        assertTrue(lesson.practice.contains("short test"))
    }

    @Test fun multiCharacterLessonCoversSelectionTimingAndMemorySafety() {
        val lesson = StudioFilmSchoolLessons.all.first { it.id == "3d-multiple-characters" }
        assertTrue(lesson.steps.any { it.contains("up to seven") })
        assertTrue(lesson.steps.any { it.contains("Select each character") })
        assertTrue(lesson.steps.any { it.contains("time windows") })
        assertTrue(lesson.steps.any { it.contains("memory") })
    }

    @Test fun missingMediaLessonProtectsSavedEditsAndWarnsAboutReplacement() {
        val lesson = StudioFilmSchoolLessons.all.first { it.id == "recover-missing-media" }
        assertTrue(lesson.steps.any { it.contains("edit settings are still saved") })
        assertTrue(lesson.steps.any { it.contains("shorter") })
        assertTrue(lesson.steps.any { it.contains("happy to replace") })
    }

}
