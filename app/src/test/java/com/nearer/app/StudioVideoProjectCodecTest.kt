package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioVideoProjectCodecTest {
    @Test fun restoresClipOrderTrimPointsAndMusic() {
        val original = StudioVideoProjectState(
            clips = listOf(
                StudioVideoClipState("content://video/a", "Opening", 10_000L, 500L, 8_500L),
                StudioVideoClipState("content://video/b", "Ending", 6_000L, 0L, 6_000L)
            ),
            backgroundAudioUri = "content://audio/music",
            backgroundAudioName = "Score"
        )
        assertEquals(original, StudioVideoProjectCodec.decode(StudioVideoProjectCodec.encode(original)))
    }

    @Test fun clampsInvalidTrimRangesAndSkipsBrokenClips() {
        val raw = """{"version":1,"clips":[{"uri":"content://video/a","durationMs":5000,"inMs":9000,"outMs":1},{"name":"no uri"},{"uri":"content://video/b","durationMs":200}]}"""
        val restored = StudioVideoProjectCodec.decode(raw)
        assertEquals(1, restored.clips.size)
        assertEquals(4_500L, restored.clips.single().inMs)
        assertEquals(5_000L, restored.clips.single().outMs)
    }

    @Test fun rejectsUnknownVersionsAndLimitsClipCount() {
        assertTrue(StudioVideoProjectCodec.decode("""{"version":9,"clips":[]}""").clips.isEmpty())
        val clips = (1..15).map { StudioVideoClipState("content://video/$it", "Clip $it", 1_000L, 0L, 1_000L) }
        assertEquals(12, StudioVideoProjectCodec.decode(StudioVideoProjectCodec.encode(StudioVideoProjectState(clips, null, ""))).clips.size)
    }
    @Test fun distinguishesNewProjectsFromUnsupportedAndCorruptSavedProjects() {
        val empty = StudioVideoProjectCodec.decodeResult(null)
        assertEquals(StudioVideoProjectLoadStatus.EMPTY, empty.status)
        assertTrue(empty.canEdit)

        val future = StudioVideoProjectCodec.decodeResult("""{"version":7,"clips":[]}""")
        assertEquals(StudioVideoProjectLoadStatus.UNSUPPORTED_VERSION, future.status)
        assertEquals(7, future.storedVersion)
        assertFalse(future.canEdit)

        val corrupt = StudioVideoProjectCodec.decodeResult("{not valid json")
        assertEquals(StudioVideoProjectLoadStatus.CORRUPT, corrupt.status)
        assertFalse(corrupt.canEdit)
    }

    @Test fun roundTripsStillImageClipMetadata() {
        val project = StudioVideoProjectState(
            clips = listOf(StudioVideoClipState("content://image/photo.jpg", "Photo", 5_000L, 0L, 5_000L, true)),
            backgroundAudioUri = null,
            backgroundAudioName = ""
        )
        val restored = StudioVideoProjectCodec.decode(StudioVideoProjectCodec.encode(project))
        assertEquals(project, restored)
        assertTrue(restored.clips.single().isImage)
    }

    @Test fun readsLegacyVersionOneProjectsAsVideoClips() {
        val legacy = """{"version":1,"clips":[{"uri":"content://video/a","name":"Old clip","durationMs":2000,"inMs":0,"outMs":2000}]}"""
        val restored = StudioVideoProjectCodec.decodeResult(legacy)
        assertEquals(StudioVideoProjectLoadStatus.READY, restored.status)
        assertFalse(restored.project.clips.single().isImage)
    }

    @Test fun roundTripsStillImageClipMetadata() {
        val project = StudioVideoProjectState(
            clips = listOf(StudioVideoClipState("content://image/photo.jpg", "Photo", 5_000L, 0L, 5_000L, true)),
            backgroundAudioUri = null,
            backgroundAudioName = ""
        )
        val restored = StudioVideoProjectCodec.decode(StudioVideoProjectCodec.encode(project))
        assertEquals(project, restored)
        assertTrue(restored.clips.single().isImage)
    }

    @Test fun readsLegacyVersionOneProjectsAsVideoClips() {
        val legacy = """{"version":1,"clips":[{"uri":"content://video/a","name":"Old clip","durationMs":2000,"inMs":0,"outMs":2000}]}"""
        val restored = StudioVideoProjectCodec.decodeResult(legacy)
        assertEquals(StudioVideoProjectLoadStatus.READY, restored.status)
        assertFalse(restored.project.clips.single().isImage)
    }

    @Test fun persistsPerClipSpeedAlongsidePhotoType() {
        val project = StudioVideoProjectState(
            clips = listOf(StudioVideoClipState("content://video/a", "Clip", 8_000L, 0L, 8_000L, false, 2f)),
            backgroundAudioUri = null,
            backgroundAudioName = ""
        )
        val restored = StudioVideoProjectCodec.decode(StudioVideoProjectCodec.encode(project))
        assertEquals(project, restored)
        assertEquals(2f, restored.clips.single().playbackSpeed)
    }

    @Test fun validSavedProjectsAreMarkedEditable() {
        val saved = StudioVideoProjectState(
            clips = listOf(StudioVideoClipState("content://video/a", "Clip", 2_000L, 0L, 2_000L)),
            backgroundAudioUri = null,
            backgroundAudioName = ""
        )
        val result = StudioVideoProjectCodec.decodeResult(StudioVideoProjectCodec.encode(saved))
        assertEquals(StudioVideoProjectLoadStatus.READY, result.status)
        assertTrue(result.canEdit)
        assertEquals(saved, result.project)
    }

}
