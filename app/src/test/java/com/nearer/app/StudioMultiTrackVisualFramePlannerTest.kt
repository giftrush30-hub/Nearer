package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMultiTrackVisualFramePlannerTest {
    @Test fun connectsConcurrentSavedVideoTracksToBackToFrontVisualCommands() {
        val project = StudioMultiTrackProject(
            tracks = listOf(
                StudioTimelineTrack("base", "Base video", StudioTrackKind.VIDEO, items = listOf(
                    StudioTimelineItem("background", "content://media/background", 0L, 0L, 5_000L)
                )),
                StudioTimelineTrack("overlay", "Overlay video", StudioTrackKind.VIDEO, items = listOf(
                    StudioTimelineItem("person", "content://media/person", 1_000L, 500L, 4_500L, opacity = 0.65f)
                )),
                StudioTimelineTrack("music", "Music", StudioTrackKind.AUDIO, items = listOf(
                    StudioTimelineItem("song", "content://media/song", 0L, 0L, 5_000L, volume = 0.4f)
                ))
            ),
            durationMs = 5_000L
        )

        val result = StudioMultiTrackVisualFramePlanner.build(project, 2_000_000L)

        assertTrue(result.isValid)
        assertEquals(2, result.visualPlan.drawCommands.size)
        assertEquals(listOf("background", "person"), result.visualPlan.drawCommands.map { it.itemId })
        assertEquals(listOf(0, 1), result.visualPlan.drawCommands.map { it.zIndex })
        assertEquals(0.65f, result.visualPlan.drawCommands.last().transform.opacity, 0.0001f)
        assertEquals(1, result.framePlan.frameAt(2_000_000L).audioLayers.size)
    }

    @Test fun keepsClipPlaybackSpeedAndTrimWhenBuildingVisualFrame() {
        val project = StudioMultiTrackProject(
            tracks = listOf(StudioTimelineTrack("video", "Video", StudioTrackKind.VIDEO, items = listOf(
                StudioTimelineItem(
                    id = "fast", sourceUri = "content://media/fast", timelineStartMs = 0L,
                    sourceInMs = 1_000L, sourceOutMs = 9_000L, playbackSpeed = 2f
                )
            ))),
            durationMs = 4_000L
        )

        val result = StudioMultiTrackVisualFramePlanner.build(project, 1_500_000L)

        assertTrue(result.isValid)
        assertEquals(4_000_000L, result.visualPlan.drawCommands.single().sourceTimeUs)
    }

    @Test fun excludesInactiveClipsWithoutLosingTheirSavedTrackDefinitions() {
        val project = StudioMultiTrackProject(
            tracks = listOf(StudioTimelineTrack("video", "Video", StudioTrackKind.VIDEO, items = listOf(
                StudioTimelineItem("later", "content://media/later", 2_000L, 0L, 1_000L)
            ))),
            durationMs = 3_000L
        )

        val result = StudioMultiTrackVisualFramePlanner.build(project, 500_000L)

        assertTrue(result.isValid)
        assertTrue(result.visualPlan.drawCommands.isEmpty())
        assertTrue(result.renderPlan.videoTracks.single().clips.any { it.itemId == "later" })
    }

    @Test fun rejectsInvalidOfflineSourcesInsteadOfSilentlyDroppingThem() {
        val project = StudioMultiTrackProject(
            tracks = listOf(StudioTimelineTrack("video", "Video", StudioTrackKind.VIDEO, items = listOf(
                StudioTimelineItem("remote", "https://example.invalid/clip.mp4", 0L, 0L, 1_000L)
            ))),
            durationMs = 1_000L
        )

        val result = StudioMultiTrackVisualFramePlanner.build(project, 100_000L)

        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("only local") })
    }

    @Test fun reportsTextAndEffectLanesAsIncompleteUntilRendererAssetsExist() {
        val project = StudioMultiTrackProject(
            tracks = listOf(
                StudioTimelineTrack("video", "Video", StudioTrackKind.VIDEO, items = listOf(
                    StudioTimelineItem("base", "content://media/base", 0L, 0L, 2_000L)
                )),
                StudioTimelineTrack("titles", "Titles", StudioTrackKind.TEXT, items = listOf(
                    StudioTimelineItem("title", null, 0L, 0L, 1_000L)
                )),
                StudioTimelineTrack("effects", "Effects", StudioTrackKind.EFFECT, items = listOf(
                    StudioTimelineItem("glow", null, 500L, 0L, 1_500L)
                ))
            ),
            durationMs = 2_000L
        )

        val result = StudioMultiTrackVisualFramePlanner.build(project, 500_000L)

        assertTrue(result.isValid)
        assertFalse(result.isComplete)
        assertEquals(2, result.warnings.size)
        assertTrue(result.warnings.all { it.contains("renderer asset") })
    }

}
