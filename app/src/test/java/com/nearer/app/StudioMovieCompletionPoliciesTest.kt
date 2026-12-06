package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMovieTimelineNavigationTest {
    @Test fun globalPlayheadMapsAcrossClipBoundaries() {
        assertEquals(StudioMovieTimelineLocation(1, 250L, 1_250L),
            StudioMovieTimelineNavigation.locate(1_250L, listOf(1_000L, 2_000L)))
    }
    @Test fun playheadClampsToLastFrameNotPastEnd() {
        assertEquals(StudioMovieTimelineLocation(1, 999L, 1_999L),
            StudioMovieTimelineNavigation.locate(8_000L, listOf(1_000L, 1_000L)))
    }
    @Test fun frameSteppingUsesDeclaredRateAndBounds() {
        assertEquals(33L, StudioMovieTimelineNavigation.stepFrame(0L, 30, 1, 2_000L))
        assertEquals(0L, StudioMovieTimelineNavigation.stepFrame(0L, 30, -1, 2_000L))
    }
    @Test fun sixtyFpsFrameSteppingDoesNotAccumulateMillisecondDrift() {
        val first = StudioMovieTimelineNavigation.stepFrame(0L, 60, 1, 1_000L)
        val second = StudioMovieTimelineNavigation.stepFrame(first, 60, 1, 1_000L)
        val third = StudioMovieTimelineNavigation.stepFrame(second, 60, 1, 1_000L)
        assertEquals(17L, first)
        assertEquals(33L, second)
        assertEquals(50L, third)
    }
    @Test fun playheadSnapsToFrameAndNearbyClipBoundary() {
        assertEquals(33L, StudioMovieTimelineNavigation.snapToFrame(45L, 30, listOf(1_000L, 1_000L)))
        assertEquals(1_000L, StudioMovieTimelineNavigation.snapToFrame(990L, 30, listOf(1_000L, 1_000L)))
    }
    @Test fun emptyTimelineHasNoLocation() {
        assertNull(StudioMovieTimelineNavigation.locate(0L, emptyList()))
    }
}

class StudioMoviePreviewAudioPolicyTest {
    private fun track(start: Long = 500L, muted: Boolean = false) = StudioTimelineTrack(
        id = "audio-extra", name = "Effects", kind = StudioTrackKind.AUDIO, muted = muted,
        items = listOf(StudioTimelineItem("cue", "content://local/sfx", start, 1_000L, 3_000L, playbackSpeed = 2f))
    )
    @Test fun sourceTimeFollowsMoviePlayheadAndSpeed() {
        val cue = StudioMoviePreviewAudioPolicy.cues(listOf(track())).single()
        assertEquals(2_000L, StudioMoviePreviewAudioPolicy.sourcePositionMs(cue, 1_000L))
        assertNull(StudioMoviePreviewAudioPolicy.sourcePositionMs(cue, 1_500L))
        assertNull(StudioMoviePreviewAudioPolicy.sourcePositionMs(cue, 400L))
    }
    @Test fun previewCuesRetainFadeInAndFadeOutSettings() {
        val source = track().copy(items = listOf(
            StudioTimelineItem("cue", "content://local/sfx", 500L, 1_000L, 3_000L,
                playbackSpeed = 2f, fadeInMs = 400L, fadeOutMs = 600L)
        ))
        val cue = StudioMoviePreviewAudioPolicy.cues(listOf(source)).single()
        assertEquals(400L, cue.fadeInMs)
        assertEquals(600L, cue.fadeOutMs)
        val startGain = studioAudioGainAtFrame(0L, 48_000L, cue.volume, 19_200L, 28_800L)
        assertEquals(0f, startGain, 0f)
    }

    @Test fun mutedLanesAreNotOpenedForPreview() {
        assertTrue(StudioMoviePreviewAudioPolicy.cues(listOf(track(muted = true))).isEmpty())
    }
    @Test fun previewDecoderCountIsBounded() {
        val tracks = (0..12).map { index -> track().copy(id = "audio-$index") }
        assertEquals(8, StudioMoviePreviewAudioPolicy.cues(tracks).size)
    }
}

class StudioMp4AvSyncPolicyTest {
    @Test fun acceptsAudioAndVideoWithinOneFrameTolerance() {
        assertTrue(StudioMp4AvSyncPolicy.validate(0L, 10_000_000L, 0L, 10_100_000L, 30).isEmpty())
    }
    @Test fun rejectsLargeStartOrEndDrift() {
        assertEquals(2, StudioMp4AvSyncPolicy.validate(0L, 10_000_000L, 300_000L, 10_400_000L, 30).size)
    }
    @Test fun rejectsInvalidFrameRate() {
        assertEquals(1, StudioMp4AvSyncPolicy.validate(0L, 1L, 0L, 1L, 0).size)
    }
}

class StudioMovieExportPerformancePolicyTest {
    @Test fun warnsForLowMemoryAndSevereThermalState() {
        val warnings = StudioMovieExportPerformancePolicy.warnings(3, 64L * 1024L * 1024L, 10_000L)
        assertEquals(2, warnings.size)
    }
    @Test fun doesNotWarnForHealthyDiagnosticSnapshot() {
        assertTrue(StudioMovieExportPerformancePolicy.warnings(1, 512L * 1024L * 1024L, 10_000L).isEmpty())
    }
    @Test fun reportsWhenExportTakesMoreThanTwiceMovieDuration() {
        assertEquals(1, StudioMovieExportPerformancePolicy.slowExportWarnings(25_000L, 10_000L).size)
        assertTrue(StudioMovieExportPerformancePolicy.slowExportWarnings(15_000L, 10_000L).isEmpty())
    }
}
