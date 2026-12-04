package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFilmSchoolSearchTest {
    @Test
    fun blankSearchReturnsEveryLessonInOriginalOrder() {
        assertEquals(StudioFilmSchoolLessons.all, StudioFilmSchoolLessons.search("  "))
    }

    @Test
    fun searchFindsLessonTitlesAndInstructionsWithoutCaseSensitivity() {
        assertTrue(StudioFilmSchoolLessons.search("BACKGROUND").any { it.id == "replace-background" })
        assertTrue(StudioFilmSchoolLessons.search("chroma key").any { it.id == "replace-background" })
        assertTrue(StudioFilmSchoolLessons.search("music").any { it.id == "add-sound" })
    }

    @Test
    fun searchDoesNotReturnUnrelatedLessons() {
        val results = StudioFilmSchoolLessons.search("green-screen")
        assertEquals(listOf("replace-background"), results.map { it.id })
    }

    @Test
    fun searchCoversNewRecordingMixingPhotoAndThreeDLessons() {
        assertTrue(StudioFilmSchoolLessons.search("USB microphone").any { it.id == "record-voice" })
        assertTrue(StudioFilmSchoolLessons.search("ROOM REVERB").any { it.id == "mix-audio" })
        assertTrue(StudioFilmSchoolLessons.search("Rotate 90°").any { it.id == "edit-photo" })
        assertTrue(StudioFilmSchoolLessons.search("GLB").any { it.id == "3d-character" })
    }

    @Test
    fun searchFindsNewAppearanceSceneAndRecoveryLessons() {
        assertTrue(StudioFilmSchoolLessons.search("Oval Mask").any { it.id == "3d-character-appearance" })
        assertTrue(StudioFilmSchoolLessons.search("seven characters").any { it.id == "3d-multiple-characters" })
        assertTrue(StudioFilmSchoolLessons.search("Reconnect").any { it.id == "recover-missing-media" })
        assertTrue(StudioFilmSchoolLessons.search("shorter").any { it.id == "recover-missing-media" })
    }

    @Test
    fun unknownSearchReturnsNoResults() {
        assertTrue(StudioFilmSchoolLessons.search("spaceship unicorn").isEmpty())
    }
}
