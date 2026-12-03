package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMovieTransmuxEligibilityTest {
    private fun clip(id: String, start: Long, duration: Long = 1_000L) = StudioMovieExportClip(
        id = id,
        sourceUri = "content://media/$id",
        sourceDurationMs = duration,
        timelineStartMs = start,
        sourceInMs = 0L,
        sourceOutMs = duration
    )

    @Test fun acceptsOnlyContiguousFullLengthNormalSpeedVideoClips() {
        assertTrue(StudioMovieTransmuxEligibility.areFullLengthContiguous(listOf(
            clip("a", 0L), clip("b", 1_000L), clip("c", 2_000L)
        )))
        assertFalse(StudioMovieTransmuxEligibility.areFullLengthContiguous(listOf(
            clip("a", 0L), clip("b", 1_001L)
        )))
    }

    @Test fun rejectsTrimmedSpeedChangedImageFadedOrDuplicateClips() {
        assertFalse(StudioMovieTransmuxEligibility.areFullLengthContiguous(listOf(
            clip("a", 0L), clip("b", 1_000L).copy(sourceInMs = 10L)
        )))
        assertFalse(StudioMovieTransmuxEligibility.areFullLengthContiguous(listOf(
            clip("a", 0L), clip("b", 1_000L).copy(playbackSpeed = 2f)
        )))
        assertFalse(StudioMovieTransmuxEligibility.areFullLengthContiguous(listOf(
            clip("a", 0L), clip("b", 1_000L).copy(isImage = true)
        )))
        assertFalse(StudioMovieTransmuxEligibility.areFullLengthContiguous(listOf(
            clip("a", 0L), clip("b", 1_000L).copy(fadeInMs = 100L)
        )))
        assertFalse(StudioMovieTransmuxEligibility.areFullLengthContiguous(listOf(
            clip("a", 0L), clip("a", 1_000L)
        )))
    }
}
