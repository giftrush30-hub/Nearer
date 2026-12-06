package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMp4TrackSampleValidatorTest {
    @Test fun acceptsReadableMonotonicVideoAndAudioSamples() {
        val video = StudioMp4TrackSampleValidator.validate(
            StudioMp4TrackSampleSummary("video/avc", 120, 0L, 3_966_667L, true), "video/"
        )
        val audio = StudioMp4TrackSampleValidator.validate(
            StudioMp4TrackSampleSummary("audio/mp4a-latm", 188, 0L, 3_989_333L, true), "audio/"
        )
        assertTrue(video.isEmpty())
        assertTrue(audio.isEmpty())
    }

    @Test fun rejectsEmptyTrackAndInvalidPresentationTimes() {
        val errors = StudioMp4TrackSampleValidator.validate(
            StudioMp4TrackSampleSummary("video/avc", 0, -1L, -1L, true), "video/"
        )
        // Empty track + one combined invalid-timestamp diagnostic.
        assertEquals(2, errors.size)
    }

    @Test fun rejectsDuplicateOrOutOfOrderSamples() {
        val errors = StudioMp4TrackSampleValidator.validate(
            StudioMp4TrackSampleSummary("audio/mp4a-latm", 3, 0L, 20L, false), "audio/"
        )
        assertEquals(listOf(
            "The finished audio/ track contains duplicate or out-of-order sample timestamps."
        ), errors)
    }

    @Test fun rejectsUnexpectedTrackType() {
        val errors = StudioMp4TrackSampleValidator.validate(
            StudioMp4TrackSampleSummary("text/vtt", 1, 0L, 0L, true), "video/"
        )
        assertEquals(listOf("The finished MP4 contains an unexpected video/ track type."), errors)
    }

    @Test fun rejectsTrackThatEndsBeforeItsFirstSample() {
        val errors = StudioMp4TrackSampleValidator.validate(
            StudioMp4TrackSampleSummary("video/avc", 2, 900L, 800L, true), "video/"
        )
        assertEquals(listOf("The finished video/ track ends before its first sample."), errors)
    }
}
