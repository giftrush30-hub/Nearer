package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMultiTrackEditorTest {
    private fun project() = StudioMultiTrackProject(
        tracks = listOf(
            StudioTimelineTrack("video-main", "Main video", StudioTrackKind.VIDEO, items = listOf(
                StudioTimelineItem("clip-a", "content://video/a", 0L, 0L, 5_000L),
                StudioTimelineItem("clip-b", "content://video/b", 5_000L, 500L, 3_500L)
            )),
            StudioTimelineTrack("audio-music", "Music", StudioTrackKind.AUDIO, items = listOf(
                StudioTimelineItem("music", "content://audio/music", 0L, 0L, 10_000L)
            ))
        ), durationMs = 10_000L
    )

    @Test fun buildsSeparateSequentialVideoAndIndependentMusicLanes() {
        val result = StudioMultiTrackEditor.fromVideoSources(
            listOf(
                StudioTimelineItem("a", "content://video/a", 999L, 500L, 2_500L),
                StudioTimelineItem("b", "content://video/b", 999L, 0L, 4_000L)
            ),
            "content://audio/music", 8_000L
        )
        assertEquals(0L, result.tracks[0].items[0].timelineStartMs)
        assertEquals(2_000L, result.tracks[0].items[1].timelineStartMs)
        assertEquals(0L, result.tracks[1].items.single().timelineStartMs)
        assertEquals(8_000L, result.durationMs)
    }

    @Test fun movingAndTrimmingItemsUpdatesProjectDuration() {
        val moved = StudioMultiTrackEditor.moveItem(project(), "video-main", "clip-b", 8_000L)!!
        assertEquals(11_000L, moved.durationMs)
        val trimmed = StudioMultiTrackEditor.trimItem(moved, "video-main", "clip-b", 1_000L, 2_000L)!!
        assertEquals(10_000L, trimmed.durationMs)
        assertEquals(1_000L, trimmed.tracks[0].items[1].sourceInMs)
    }

    @Test fun trimmingCannotExpandBeyondTheSelectedSourceRange() {
        val source = project()
        assertNull(StudioMultiTrackEditor.trimItem(source, "video-main", "clip-a", 0L, 5_001L))
        assertNull(StudioMultiTrackEditor.trimItem(source, "video-main", "clip-a", 1_000L, 6_000L))
        assertNull(StudioMultiTrackEditor.trimItem(source, "video-main", "clip-a", -1L, 2_000L))
        val valid = StudioMultiTrackEditor.trimItem(source, "video-main", "clip-a", 1_000L, 4_000L)!!
        val clip = valid.tracks.first { it.id == "video-main" }.items.first()
        assertEquals(1_000L, clip.sourceInMs)
        assertEquals(4_000L, clip.sourceOutMs)
        assertEquals(3_000L, clip.durationMs)
    }

    @Test fun lockedTracksRejectDestructiveEditsButCanBeUnlocked() {
        val locked = StudioMultiTrackEditor.setLocked(project(), "video-main", true)!!
        assertNull(StudioMultiTrackEditor.moveItem(locked, "video-main", "clip-a", 1_000L))
        assertNull(StudioMultiTrackEditor.trimItem(locked, "video-main", "clip-a", 0L, 1_000L))
        val unlocked = StudioMultiTrackEditor.setLocked(locked, "video-main", false)!!
        assertTrue(StudioMultiTrackEditor.moveItem(unlocked, "video-main", "clip-a", 1_000L) != null)
    }

    @Test fun muteAndRemoveOperationsAreLaneSpecific() {
        val muted = StudioMultiTrackEditor.setMuted(project(), "audio-music", true)!!
        assertTrue(muted.tracks.first { it.id == "audio-music" }.muted)
        val removed = StudioMultiTrackEditor.removeItem(muted, "audio-music", "music")!!
        assertTrue(removed.tracks.first { it.id == "audio-music" }.items.isEmpty())
        assertEquals(8_000L, removed.durationMs)
    }

    @Test fun canAddNamedTrackAndRejectsUnsafeTrackGrowth() {
        val expanded = StudioMultiTrackEditor.addTrack(project(), StudioTrackKind.TEXT, "Opening title")!!
        assertEquals(3, expanded.tracks.size)
        assertNull(StudioMultiTrackEditor.addTrack(expanded, StudioTrackKind.TEXT, ""))
        val full = expanded.copy(tracks = (1..32).map { StudioTimelineTrack("t$it", "Track $it", StudioTrackKind.TEXT) })
        assertNull(StudioMultiTrackEditor.addTrack(full, StudioTrackKind.EFFECT, "Too many"))
    }

    @Test fun rejectsEditsThatWouldOverflowTheMaximumTimeline() {
        val nearEnd = StudioMultiTrackProject(
            listOf(StudioTimelineTrack("v", "Video", StudioTrackKind.VIDEO, items = listOf(
                StudioTimelineItem("last", "content://video/last", 86_399_000L, 0L, 2_000L)
            ))), 86_401_000L
        )
        assertNull(StudioMultiTrackEditor.moveItem(nearEnd, "v", "last", 86_400_000L))
    }

    @Test fun invalidMovesAndLockedRemovalsAreRejected() {
        assertNull(StudioMultiTrackEditor.moveItem(project(), "video-main", "clip-a", -1L))
        val locked = StudioMultiTrackEditor.setLocked(project(), "video-main", true)!!
        assertNull(StudioMultiTrackEditor.removeItem(locked, "video-main", "clip-a"))
        assertFalse(StudioMultiTrackEditor.setMuted(project(), "missing", true) != null)
    }

    @Test fun splittingPreservesTotalDurationAndSourceRanges() {
        val split = StudioMultiTrackEditor.splitItem(project(), "video-main", "clip-a", 2_000L)!!
        val items = split.tracks.first { it.id == "video-main" }.items
        assertEquals(3, items.size)
        assertEquals(2_000L, items[0].durationMs)
        assertEquals(3_000L, items[1].durationMs)
        assertEquals(2_000L, items[1].sourceInMs)
        assertEquals(10_000L, split.durationMs)
    }

    @Test fun splitAndDuplicateRejectInvalidOrLockedEdits() {
        assertNull(StudioMultiTrackEditor.splitItem(project(), "video-main", "clip-a", 0L))
        val locked = StudioMultiTrackEditor.setLocked(project(), "video-main", true)!!
        assertNull(StudioMultiTrackEditor.splitItem(locked, "video-main", "clip-a", 2_000L))
        assertNull(StudioMultiTrackEditor.duplicateItem(locked, "video-main", "clip-a", 0L))
    }

    @Test fun duplicateCreatesIndependentTimelineInstanceWithoutChangingSource() {
        val duplicated = StudioMultiTrackEditor.duplicateItem(project(), "video-main", "clip-a", 8_000L)!!
        val items = duplicated.tracks.first { it.id == "video-main" }.items
        assertEquals(3, items.size)
        assertEquals("content://video/a", items.last().sourceUri)
        assertEquals(8_000L, items.last().timelineStartMs)
        assertTrue(items.last().id != "clip-a")
        assertEquals(13_000L, duplicated.durationMs)
    }

    @Test fun itemControlsEnforceOpacityVolumeAndTrackKinds() {
        val opacity = StudioMultiTrackEditor.setItemOpacity(project(), "video-main", "clip-a", 0.4f)!!
        assertEquals(0.4f, opacity.tracks[0].items[0].opacity, 0.001f)
        assertNull(StudioMultiTrackEditor.setItemOpacity(opacity, "video-main", "clip-a", 1.5f))
        val volume = StudioMultiTrackEditor.setItemVolume(project(), "audio-music", "music", 0.6f)!!
        assertEquals(0.6f, volume.tracks[1].items[0].volume, 0.001f)
        assertNull(StudioMultiTrackEditor.setItemVolume(project(), "video-main", "clip-a", 0.5f))
    }

    @Test fun audioFadeControlsAreBoundedAndRemainAttachedToTheClip() {
        val source = project()
        val faded = StudioMultiTrackEditor.setItemFades(source, "audio-music", "music", 1_500L, 2_500L)!!
        val item = faded.tracks.first { it.id == "audio-music" }.items.single()
        assertEquals(1_500L, item.fadeInMs)
        assertEquals(2_500L, item.fadeOutMs)
        assertNull(StudioMultiTrackEditor.setItemFades(faded, "audio-music", "music", 10_001L, 0L))
        assertNull(StudioMultiTrackEditor.setItemFades(faded, "video-main", "clip-a", 100L, 0L))
        val shortened = StudioMultiTrackEditor.trimItem(faded, "audio-music", "music", 0L, 2_000L)!!
            .tracks.first { it.id == "audio-music" }.items.single()
        assertEquals(1_500L, shortened.fadeInMs)
        assertEquals(2_000L, shortened.fadeOutMs)
    }

    @Test fun splittingAudioKeepsOuterFadesAndRemovesFadeAtTheCut() {
        val audio = StudioTimelineTrack("voice", "Voice", StudioTrackKind.AUDIO, items = listOf(
            StudioTimelineItem("take", "content://voice/take", 0L, 0L, 8_000L, fadeInMs = 1_000L, fadeOutMs = 1_500L)
        ))
        val split = StudioMultiTrackEditor.splitItem(StudioMultiTrackProject(listOf(audio), 8_000L), "voice", "take", 4_000L)!!
            .tracks.single().items
        assertEquals(1_000L, split[0].fadeInMs)
        assertEquals(0L, split[0].fadeOutMs)
        assertEquals(0L, split[1].fadeInMs)
        assertEquals(1_500L, split[1].fadeOutMs)
    }

    @Test fun audioPanIsBoundedAndStoredPerClip() {
        val source = project()
        val left = StudioMultiTrackEditor.setItemPan(source, "audio-music", "music", -0.65f)!!
        assertEquals(-0.65f, left.tracks.first { it.id == "audio-music" }.items.single().pan, 0.001f)
        val right = StudioMultiTrackEditor.setItemPan(left, "audio-music", "music", 0.8f)!!
        assertEquals(0.8f, right.tracks.first { it.id == "audio-music" }.items.single().pan, 0.001f)
        assertNull(StudioMultiTrackEditor.setItemPan(right, "audio-music", "music", 1.1f))
        assertNull(StudioMultiTrackEditor.setItemPan(right, "video-main", "clip-a", 0.5f))
    }

    @Test fun tracksCanBeRenamedAndReorderedSafely() {
        val renamed = StudioMultiTrackEditor.renameTrack(project(), "audio-music", "Dialogue")!!
        assertEquals("Dialogue", renamed.tracks[1].name)
        assertNull(StudioMultiTrackEditor.renameTrack(renamed, "audio-music", " "))
        val reordered = StudioMultiTrackEditor.reorderTrack(renamed, "audio-music", 0)!!
        assertEquals("audio-music", reordered.tracks[0].id)
        assertNull(StudioMultiTrackEditor.reorderTrack(reordered, "missing", 0))
    }


    @Test fun independentAudioClipCanMoveTrimSplitMuteAndSetGain() {
        val audio = StudioTimelineTrack("fx", "Sound effects", StudioTrackKind.AUDIO, items = listOf(
            StudioTimelineItem("whoosh", "content://audio/whoosh", 1_000L, 0L, 4_000L)
        ))
        val source = StudioMultiTrackProject(listOf(audio), 5_000L)
        val moved = StudioMultiTrackEditor.moveItem(source, "fx", "whoosh", 2_000L)!!
        val trimmed = StudioMultiTrackEditor.trimItem(moved, "fx", "whoosh", 500L, 3_500L)!!
        val gained = StudioMultiTrackEditor.setItemVolume(trimmed, "fx", "whoosh", 0.35f)!!
        val split = StudioMultiTrackEditor.splitItem(gained, "fx", "whoosh", 2_000L)!!
        val items = split.tracks.single().items
        assertEquals(2, items.size)
        assertEquals(2_000L, items[0].timelineStartMs)
        assertEquals(1_500L, items[0].durationMs)
        assertEquals(3_500L, items[1].timelineStartMs)
        assertEquals(0.35f, items[0].volume, 0.001f)
        val muted = StudioMultiTrackEditor.setMuted(split, "fx", true)!!
        assertTrue(muted.tracks.single().muted)
    }

    @Test fun splitRespectsFastAndSlowPlaybackTimelineDuration() {
        val fastProject = StudioMultiTrackProject(
            listOf(StudioTimelineTrack("v", "Video", StudioTrackKind.VIDEO, items = listOf(
                StudioTimelineItem("fast", "content://video/fast", 1_000L, 0L, 8_000L, playbackSpeed = 2f)
            ))), 5_000L
        )
        val fast = StudioMultiTrackEditor.splitItem(fastProject, "v", "fast", 3_000L)!!
            .tracks.single().items
        assertEquals(1_500L, fast[0].durationMs)
        assertEquals(2_500L, fast[1].timelineStartMs)
        assertEquals(2_500L, fast[1].durationMs)
        assertEquals(5_000L, fast[1].timelineEndMs)

        val slowProject = StudioMultiTrackProject(
            listOf(StudioTimelineTrack("v", "Video", StudioTrackKind.VIDEO, items = listOf(
                StudioTimelineItem("slow", "content://video/slow", 1_000L, 0L, 8_000L, playbackSpeed = 0.5f)
            ))), 17_000L
        )
        val slow = StudioMultiTrackEditor.splitItem(slowProject, "v", "slow", 3_000L)!!
            .tracks.single().items
        assertEquals(6_000L, slow[0].durationMs)
        assertEquals(7_000L, slow[1].timelineStartMs)
        assertEquals(10_000L, slow[1].durationMs)
        assertEquals(17_000L, slow[1].timelineEndMs)
    }

    @Test fun trimOverflowUsesSpeedAdjustedDuration() {
        val fastNearLimit = StudioMultiTrackProject(
            listOf(StudioTimelineTrack("v", "Video", StudioTrackKind.VIDEO, items = listOf(
                StudioTimelineItem("fast", "content://video/fast", 86_397_000L, 0L, 8_000L, playbackSpeed = 2f)
            ))), 86_400_000L
        )
        val trimmedFast = StudioMultiTrackEditor.trimItem(fastNearLimit, "v", "fast", 0L, 4_000L)
        assertTrue(trimmedFast != null)
        assertEquals(86_399_000L, trimmedFast!!.durationMs)

        val slowNearLimit = StudioMultiTrackProject(
            listOf(StudioTimelineTrack("v", "Video", StudioTrackKind.VIDEO, items = listOf(
                StudioTimelineItem("slow", "content://video/slow", 86_399_000L, 0L, 1_000L, playbackSpeed = 0.5f)
            ))), 86_400_000L
        )
        assertNull(StudioMultiTrackEditor.trimItem(slowNearLimit, "v", "slow", 0L, 1_000L))
    }

}
