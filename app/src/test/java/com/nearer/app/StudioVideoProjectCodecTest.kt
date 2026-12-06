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
    @Test fun freezeFrameFlagIsIgnoredForVideoClips() {
        val invalid = StudioVideoProjectState(
            clips = listOf(StudioVideoClipState(
                "content://video/a", "Video", 2_000L, 0L, 2_000L,
                isImage = false, isFreezeFrame = true
            )),
            backgroundAudioUri = null,
            backgroundAudioName = ""
        )
        assertFalse(StudioVideoProjectCodec.decode(StudioVideoProjectCodec.encode(invalid)).clips.single().isFreezeFrame)
    }

    @Test fun versionThreeProjectsDefaultToNormalPhotosNotFreezeFrames() {
        val legacy = """{"version":3,"clips":[{"uri":"content://image/photo.jpg","name":"Photo","durationMs":5000,"inMs":0,"outMs":5000,"isImage":true,"playbackSpeed":1.0}]}"""
        val restored = StudioVideoProjectCodec.decodeResult(legacy)
        assertEquals(StudioVideoProjectLoadStatus.READY, restored.status)
        assertTrue(restored.project.clips.single().isImage)
        assertFalse(restored.project.clips.single().isFreezeFrame)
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

    @Test fun photoAndSpeedMetadataRoundTripAndLegacyProjectsRemainReadable() {
        val project = StudioVideoProjectState(
            clips = listOf(
                StudioVideoClipState("content://image/photo.jpg", "Photo", 5_000L, 0L, 5_000L, true, 1f),
                StudioVideoClipState("file:///freeze.png", "Freeze frame", 30_000L, 0L, 30_000L, true, 1f, true),
                StudioVideoClipState("content://video/a", "Fast clip", 8_000L, 0L, 8_000L, false, 2f)
            ),
            backgroundAudioUri = null,
            backgroundAudioName = ""
        )
        val restored = StudioVideoProjectCodec.decode(StudioVideoProjectCodec.encode(project))
        assertEquals(project, restored)
        assertTrue(restored.clips.first().isImage)
        assertTrue(restored.clips[1].isFreezeFrame)
        assertEquals(2f, restored.clips[2].playbackSpeed, 0.0001f)

        val legacy = """{"version":1,"clips":[{"uri":"content://video/a","name":"Old clip","durationMs":2000,"inMs":0,"outMs":2000}]}"""
        val migrated = StudioVideoProjectCodec.decodeResult(legacy)
        assertEquals(StudioVideoProjectLoadStatus.READY, migrated.status)
        assertFalse(migrated.project.clips.single().isImage)
        assertFalse(migrated.project.clips.single().isFreezeFrame)
    }

}
