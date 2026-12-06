package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class StudioFreezeFramePlannerTest {
    @Test fun rejectsFreezeFrameDimensionsAndAllocationsAboveTheMemoryBudget() {
        assertTrue(StudioFreezeFramePlanner.isSafeDimensions(4_096, 4_096))
        assertFalse(StudioFreezeFramePlanner.isSafeDimensions(4_097, 4_096))
        assertFalse(StudioFreezeFramePlanner.isSafeDimensions(0, 1_080))
        assertFalse(StudioFreezeFramePlanner.isSafeDimensions(null, null))
        assertTrue(StudioFreezeFramePlanner.isSafeAllocation(64 * 1_024 * 1_024))
        assertFalse(StudioFreezeFramePlanner.isSafeAllocation(64 * 1_024 * 1_024 + 1))
        assertFalse(StudioFreezeFramePlanner.isSafeAllocation(0))
    }

    @Test fun mapsMoviePlayheadToTheSelectedClipSourceTime() {
        val clips = listOf(
            StudioVideoClipState("file:///one.mp4", "One", 10_000L, 0L, 10_000L),
            StudioVideoClipState("file:///two.mp4", "Two", 10_000L, 2_000L, 8_000L, playbackSpeed = 2f)
        )
        assertEquals(4_000L, StudioFreezeFramePlanner.sourcePositionMs(clips, 1, 11_000L))
    }

    @Test fun usesTheSelectedClipMiddleWhenThePlayheadIsOutsideIt() {
        val clips = listOf(
            StudioVideoClipState("file:///one.mp4", "One", 10_000L, 0L, 10_000L),
            StudioVideoClipState("file:///two.mp4", "Two", 10_000L, 2_000L, 8_000L, playbackSpeed = 2f)
        )
        assertEquals(5_000L, StudioFreezeFramePlanner.sourcePositionMs(clips, 1, 500L))
    }

    @Test fun neverRequestsAFrameAtOrBeyondTheTrimmedOutPoint() {
        val clips = listOf(
            StudioVideoClipState("file:///two.mp4", "Two", 10_000L, 2_000L, 8_000L, playbackSpeed = 2f)
        )
        assertEquals(7_998L, StudioFreezeFramePlanner.sourcePositionMs(clips, 0, 3_000L))
    }

    @Test fun accountsForCrossfadeOverlapWhenMappingThePlayhead() {
        val clips = listOf(
            StudioVideoClipState("file:///one.mp4", "One", 10_000L, 0L, 10_000L),
            StudioVideoClipState("file:///two.mp4", "Two", 10_000L, 0L, 10_000L)
        )
        assertEquals(500L, StudioFreezeFramePlanner.sourcePositionMs(clips, 1, 9_500L, crossfadeOverlapMs = 1_000))
    }

    @Test fun rejectsPhotosAndUnknownClipIndexes() {
        val photo = StudioVideoClipState("file:///photo.png", "Photo", 5_000L, 0L, 5_000L, isImage = true)
        assertNull(StudioFreezeFramePlanner.sourcePositionMs(listOf(photo), 0, 1_000L))
        assertNull(StudioFreezeFramePlanner.sourcePositionMs(listOf(photo), 2, 1_000L))
    }
}
