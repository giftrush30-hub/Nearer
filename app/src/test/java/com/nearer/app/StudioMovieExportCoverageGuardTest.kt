package com.nearer.app

import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class StudioMovieExportCoverageGuardTest {
    @Test fun acceptsTheCurrentSingleVideoAndOptionalMusicLayout() {
        val project = StudioMultiTrackEditor.fromVideoSources(
            videos = listOf(
                StudioTimelineItem("clip-0", "content://media/video/a", 0L, 0L, 2_000L),
                StudioTimelineItem("clip-1", "content://media/video/b", 2_000L, 0L, 3_000L)
            ),
            audioUri = "content://media/audio/music",
            audioDurationMs = 5_000L
        )

        assertTrue(StudioMovieExportCoverageGuard.validate(project).isEmpty())
    }

    @Test fun acceptsAnAdditionalVideoLaneNowThatCompositionAssemblyIsConnected() {
        val project = StudioMultiTrackProject(
            tracks = listOf(
                StudioTimelineTrack("video-main", "Main", StudioTrackKind.VIDEO, items = listOf(
                    StudioTimelineItem("base", "content://media/video/base", 0L, 0L, 3_000L)
                )),
                StudioTimelineTrack("video-overlay", "Overlay", StudioTrackKind.VIDEO, items = listOf(
                    StudioTimelineItem("overlay", "content://media/video/overlay", 500L, 0L, 1_000L)
                ))
            ),
            durationMs = 3_000L
        )

        assertTrue(StudioMovieExportCoverageGuard.validate(project).isEmpty())
        val plan = StudioMultiTrackVideoLanePlanner.build(project)
        assertTrue(plan.isValid)
        assertTrue(plan.windows.size == 1)
    }

    @Test fun acceptsMultipleIndependentAudioLanesAndClips() {
        val project = StudioMultiTrackProject(
            tracks = listOf(
                StudioTimelineTrack("audio-voice", "Voice", StudioTrackKind.AUDIO, items = listOf(
                    StudioTimelineItem("voice-a", "content://media/audio/voice-a", 0L, 0L, 2_000L),
                    StudioTimelineItem("voice-b", "content://media/audio/voice-b", 1_500L, 0L, 1_000L)
                )),
                StudioTimelineTrack("audio-effects", "Sound effects", StudioTrackKind.AUDIO, items = listOf(
                    StudioTimelineItem("sfx", "content://media/audio/sfx", 500L, 0L, 500L)
                ))
            ),
            durationMs = 2_500L
        )

        assertTrue(StudioMovieExportCoverageGuard.validate(project).isEmpty())
        val audio = StudioMultiTrackAudioCueAdapter.build(project.tracks)
        assertTrue(audio.isValid)
        assertTrue(audio.cues.size == 3)
    }

    @Test fun rejectsMultipleMusicItemsWithoutRejectingSupportedIndependentAudioLanes() {
        val project = StudioMultiTrackProject(
            tracks = listOf(
                StudioTimelineTrack("audio-music", "Music", StudioTrackKind.AUDIO, items = listOf(
                    StudioTimelineItem("music-a", "content://media/audio/a", 0L, 0L, 2_000L),
                    StudioTimelineItem("music-b", "content://media/audio/b", 2_000L, 0L, 2_000L)
                )),
                StudioTimelineTrack("audio-effects", "Sound effects", StudioTrackKind.AUDIO, items = listOf(
                    StudioTimelineItem("sfx", "content://media/audio/sfx", 500L, 0L, 500L)
                ))
            ),
            durationMs = 4_000L
        )

        val errors = StudioMovieExportCoverageGuard.validate(project)
        assertTrue(errors.any { it.contains("more than one background-music item") })
        assertFalse(errors.any { it.contains("Additional audio lanes") })
    }

    @Test fun rejectsOverlappingItemsInTheSingleMainVideoLane() {
        val project = StudioMultiTrackProject(
            tracks = listOf(StudioTimelineTrack("video-main", "Main", StudioTrackKind.VIDEO, items = listOf(
                StudioTimelineItem("a", "content://media/video/a", 0L, 0L, 2_000L),
                StudioTimelineItem("b", "content://media/video/b", 1_500L, 0L, 2_000L)
            ))),
            durationMs = 3_500L
        )

        assertFalse(StudioMovieExportCoverageGuard.validate(project).isEmpty())
        assertTrue(StudioMovieExportCoverageGuard.validate(project).single().contains("Two clips on your main video row overlap"))
    }
}
