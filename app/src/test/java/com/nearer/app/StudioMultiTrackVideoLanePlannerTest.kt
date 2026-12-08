package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMultiTrackVideoLanePlannerTest {
    @Test fun preservesUserAddedVideoAndAudioLanesWhenMainTracksRefresh() {
        val generated = StudioMultiTrackProject(
            tracks = listOf(StudioTimelineTrack("video-main", "Main", StudioTrackKind.VIDEO)),
            durationMs = 0L
        )
        val previous = StudioMultiTrackProject(
            tracks = listOf(
                StudioTimelineTrack("video-main", "Old main", StudioTrackKind.VIDEO),
                StudioTimelineTrack("video-overlay", "Overlay", StudioTrackKind.VIDEO, items = listOf(
                    StudioTimelineItem("overlay", "content://video/overlay", 4_000L, 0L, 2_000L)
                )),
                StudioTimelineTrack("audio-voice", "Voice", StudioTrackKind.AUDIO, items = listOf(
                    StudioTimelineItem("voice", "content://audio/voice", 1_000L, 0L, 6_000L)
                )),
                StudioTimelineTrack("audio-music", "Music", StudioTrackKind.AUDIO)
            ),
            durationMs = 6_000L
        )

        val merged = StudioMultiTrackVideoLanePlanner.preserveSecondaryLanes(generated, previous)

        assertEquals(listOf("video-main", "video-overlay", "audio-voice"), merged.tracks.map { it.id })
        assertEquals(6_000L, merged.durationMs)
        assertEquals("content://video/overlay", merged.tracks[1].items.single().sourceUri)
    }

    @Test fun mapsSavedOverlayClipsToStableTimelineWindows() {
        val project = StudioMultiTrackProject(
            tracks = listOf(
                StudioTimelineTrack("video-main", "Main", StudioTrackKind.VIDEO),
                StudioTimelineTrack("video-overlay", "Picture in picture", StudioTrackKind.VIDEO, items = listOf(
                    StudioTimelineItem("overlay-a", "content://video/a", 1_000L, 500L, 2_500L, playbackSpeed = 2f, opacity = 0.8f),
                    StudioTimelineItem("overlay-b", "content://video/b", 2_000L, 0L, 1_000L)
                ))
            ),
            durationMs = 3_000L
        )

        val plan = StudioMultiTrackVideoLanePlanner.build(project, maximumDurationMs = 3_000L)

        assertTrue(plan.isValid)
        assertEquals(2, plan.windows.size)
        assertEquals(1_000L, plan.windows[0].startMs)
        assertEquals(1_000L, plan.windows[0].durationMs)
        assertEquals(0.8f, plan.windows[0].opacity)
        assertEquals(1, plan.windows[0].zIndex)
        assertEquals(3_000L, plan.durationMs)
    }

    @Test fun rejectsOverlappingClipsInsideOneOverlayRow() {
        val project = StudioMultiTrackProject(
            tracks = listOf(StudioTimelineTrack("video-overlay", "Overlay", StudioTrackKind.VIDEO, items = listOf(
                StudioTimelineItem("a", "content://video/a", 0L, 0L, 2_000L),
                StudioTimelineItem("b", "content://video/b", 1_500L, 0L, 1_000L)
            ))),
            durationMs = 2_500L
        )

        val plan = StudioMultiTrackVideoLanePlanner.build(project)

        assertFalse(plan.isValid)
        assertTrue(plan.errors.any { it.contains("same extra video row overlap") })
    }

    @Test fun rejectsMissingSourcesAndUnsafeOpacity() {
        val project = StudioMultiTrackProject(
            tracks = listOf(StudioTimelineTrack("video-overlay", "Overlay", StudioTrackKind.VIDEO, items = listOf(
                StudioTimelineItem("a", null, 0L, 0L, 1_000L, opacity = 1.5f)
            ))),
            durationMs = 1_000L
        )

        val plan = StudioMultiTrackVideoLanePlanner.build(project)

        assertFalse(plan.isValid)
        assertTrue(plan.errors.any { it.contains("missing its saved media file") })
        assertTrue(plan.errors.any { it.contains("invalid timing or transparency") })
    }

    @Test fun excludesMainPictureLaneAndAcceptsSequentialRows() {
        val project = StudioMultiTrackProject(
            tracks = listOf(
                StudioTimelineTrack("video-main", "Main", StudioTrackKind.VIDEO, items = listOf(
                    StudioTimelineItem("main", "content://video/main", 0L, 0L, 2_000L)
                )),
                StudioTimelineTrack("video-overlay", "Overlay", StudioTrackKind.VIDEO, items = listOf(
                    StudioTimelineItem("a", "content://video/a", 0L, 0L, 1_000L),
                    StudioTimelineItem("b", "content://video/b", 1_000L, 0L, 1_000L)
                ))
            ),
            durationMs = 2_000L
        )

        val plan = StudioMultiTrackVideoLanePlanner.build(project, maximumDurationMs = 2_000L)

        assertTrue(plan.isValid)
        assertEquals(2, plan.windows.size)
        assertTrue(plan.windows.all { it.trackId == "video-overlay" })
    }
}
