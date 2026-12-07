package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFastExportPlannerTest {
    private fun eligible() = StudioFastExportConditions(
        clipCount = 1,
        isFullLength = true,
        sourceMimeType = "video/mp4",
        hasVisualEdits = false,
        hasCaptions = false,
        hasParticleEffects = false,
        hasMusic = false,
        hasReplacementBackground = false,
        hasTransition = false
    )

    @Test fun untouchedSingleFullLengthMp4CanBeCopiedWithoutEncoding() {
        assertTrue(StudioFastExportPlanner.canCopyOriginal(eligible()))
    }

    @Test fun rejectsTrimmedOrMultiClipMovies() {
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(isFullLength = false)))
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(clipCount = 2)))
    }

    @Test fun rejectsAnyEffectOrAdditionalTrack() {
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(hasVisualEdits = true)))
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(hasCaptions = true)))
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(hasParticleEffects = true)))
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(hasMusic = true)))
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(hasReplacementBackground = true)))
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(hasTransition = true)))
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(hasAdditionalAudio = true)))
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(hasClipAudioProcessing = true)))
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(has3DScene = true)))
    }

    @Test fun rejectsNonMp4AndUnknownMimeTypes() {
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(sourceMimeType = "video/3gpp")))
        assertFalse(StudioFastExportPlanner.canCopyOriginal(eligible().copy(sourceMimeType = null)))
    }
}
