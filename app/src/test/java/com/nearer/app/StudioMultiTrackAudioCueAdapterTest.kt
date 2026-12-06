package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMultiTrackAudioCueAdapterTest {
    @Test fun mapsOverlappingAudioLaneClipsToIndependentCues() {
        val tracks = listOf(
            StudioTimelineTrack("voice", "Voice", StudioTrackKind.AUDIO, items = listOf(
                StudioTimelineItem("take-a", "content://voice/a", 1_000, 200, 2_200, volume = 0.8f),
                StudioTimelineItem("take-b", "content://voice/b", 1_500, 0, 1_000, volume = 0.5f)
            ))
        )
        val result = StudioMultiTrackAudioCueAdapter.build(tracks)
        assertTrue(result.isValid)
        assertEquals(2, result.cues.size)
        assertEquals(1_000L, result.cues[0].timelineStartMs)
        assertEquals(1_500L, result.cues[1].timelineStartMs)
        assertEquals(0.8f, result.cues[0].gain)
        assertEquals(3_000L, result.durationMs)
    }

    @Test fun passesFadeEnvelopesIntoTheOfflineAudioMix() {
        val tracks = listOf(StudioTimelineTrack("voice", "Voice", StudioTrackKind.AUDIO, items = listOf(
            StudioTimelineItem("line", "content://voice/line", 0L, 0L, 6_000L, fadeInMs = 750L, fadeOutMs = 1_250L)
        )))
        val cue = StudioMultiTrackAudioCueAdapter.build(tracks).cues.single()
        assertEquals(750L, cue.fadeInMs)
        assertEquals(1_250L, cue.fadeOutMs)
        assertTrue(StudioAudioMixPlanner.samplesAt(listOf(cue), 0L, 48_000).single().gain == 0f)
        assertTrue(StudioAudioMixPlanner.samplesAt(listOf(cue), 6_000L - 1L, 48_000).single().gain < 0.01f)
    }

    @Test fun carriesStereoPanIntoTheOfflinePcmMix() {
        val tracks = listOf(StudioTimelineTrack("voice", "Voice", StudioTrackKind.AUDIO, items = listOf(
            StudioTimelineItem("line", "content://voice/line", 0L, 0L, 2_000L, pan = -0.7f)
        )))
        val cue = StudioMultiTrackAudioCueAdapter.build(tracks).cues.single()
        val sample = StudioAudioMixPlanner.samplesAt(listOf(cue), 500L, 48_000).single()
        assertEquals(-0.7f, cue.pan, 0.001f)
        assertTrue(sample.leftFactor > sample.rightFactor)
    }

    @Test fun respectsMutedLanesAndExcludesLegacyMusicBed() {
        val tracks = listOf(
            StudioTimelineTrack("audio-music", "Background music", StudioTrackKind.AUDIO, items = listOf(
                StudioTimelineItem("legacy", "content://music", 0, 0, 5_000)
            )),
            StudioTimelineTrack("muted", "Muted", StudioTrackKind.AUDIO, muted = true, items = listOf(
                StudioTimelineItem("voice", "content://voice", 0, 0, 1_000)
            ))
        )
        val result = StudioMultiTrackAudioCueAdapter.build(tracks)
        assertTrue(result.isValid)
        assertEquals(1, result.cues.size)
        assertTrue(result.cues.single().muted)
    }

    @Test fun rejectsMissingSourcesInvalidGainAndRemoteSources() {
        val tracks = listOf(
            StudioTimelineTrack("voice", "Voice", StudioTrackKind.AUDIO, items = listOf(
                StudioTimelineItem("missing", null, 0, 0, 1_000),
                StudioTimelineItem("loud", "content://voice", 0, 0, 1_000, volume = 1.5f),
                StudioTimelineItem("remote", "https://example.com/a.wav", 0, 0, 1_000)
            ))
        )
        val result = StudioMultiTrackAudioCueAdapter.build(tracks)
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("missing its source") })
        assertTrue(result.errors.any { it.contains("volume") })
        assertTrue(result.errors.any { it.contains("local") })
    }

    @Test fun clipsLongAudioLaneAtMovieEndWithoutExtendingExport() {
        val tracks = listOf(StudioTimelineTrack("fx", "Effects", StudioTrackKind.AUDIO, items = listOf(
            StudioTimelineItem("long", "content://effects/long", 8_000L, 0L, 10_000L)
        )))
        val result = StudioMultiTrackAudioCueAdapter.build(tracks, maximumDurationMs = 10_000L)
        assertTrue(result.isValid)
        assertEquals(2_000L, result.cues.single().sourceOutMs)
        assertEquals(10_000L, result.durationMs)
    }

    @Test fun ignoresNonAudioLanes() {
        val tracks = listOf(
            StudioTimelineTrack("titles", "Titles", StudioTrackKind.TEXT, items = listOf(
                StudioTimelineItem("title", null, 0, 0, 1_000)
            ))
        )
        assertTrue(StudioMultiTrackAudioCueAdapter.build(tracks).cues.isEmpty())
    }
}
