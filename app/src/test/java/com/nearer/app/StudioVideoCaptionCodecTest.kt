package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioVideoCaptionCodecTest {
    @Test fun roundTripPreservesMultipleTimedLayers() {
        val layers = listOf(
            StudioVideoCaptionLayer("a", "Opening title", 0, 0L, 2_500L, 0xFFFFD166.toInt(), 0),
            StudioVideoCaptionLayer("b", "Second line", 1, 1_200L, 3_500L, 0xFF67E8C5.toInt(), 2)
        )
        assertEquals(layers, StudioVideoCaptionCodec.decode(StudioVideoCaptionCodec.encode(layers)))
    }

    @Test fun layerCountIsCappedAtFour() {
        val layers = (0 until 6).map { StudioVideoCaptionLayer("$it", "Layer $it", 0, 0L, 1_000L) }
        assertEquals(4, StudioVideoCaptionCodec.decode(StudioVideoCaptionCodec.encode(layers)).size)
    }

    @Test fun invalidLayerValuesAreNormalized() {
        val safe = StudioVideoCaptionLayer("x".repeat(100), "y".repeat(200), 99, -20L, -40L, 0xFF000000.toInt(), 8).normalized(2)
        assertEquals(64, safe.id.length)
        assertEquals(120, safe.text.length)
        assertEquals(1, safe.clipIndex)
        assertEquals(0L, safe.startMs)
        assertEquals(250L, safe.endMs)
        assertEquals(0xFFFFFFFF.toInt(), safe.colorArgb)
        assertEquals(2, safe.verticalPosition)
    }


    @Test fun movingClipsKeepsCaptionAssignmentsAttachedToMovedClips() {
        val layers = listOf(
            StudioVideoCaptionLayer("a", "First", 0, 0L, 1_000L),
            StudioVideoCaptionLayer("b", "Second", 1, 0L, 1_000L),
            StudioVideoCaptionLayer("c", "Third", 2, 0L, 1_000L)
        )
        val movedDown = remapStudioCaptionLayersForClipMove(layers, 0, 2)
        assertEquals(listOf(2, 0, 1), movedDown.map { it.clipIndex })
        val movedUp = remapStudioCaptionLayersForClipMove(movedDown, 2, 0)
        assertEquals(listOf(0, 1, 2), movedUp.map { it.clipIndex })
    }

    @Test fun deletingClipRemovesItsCaptionsAndShiftsLaterAssignments() {
        val layers = listOf(
            StudioVideoCaptionLayer("a", "First", 0, 0L, 1_000L),
            StudioVideoCaptionLayer("b", "Second", 1, 0L, 1_000L),
            StudioVideoCaptionLayer("c", "Third", 2, 0L, 1_000L)
        )
        val remaining = removeStudioCaptionLayersForClip(layers, 1)
        assertEquals(listOf("a", "c"), remaining.map { it.id })
        assertEquals(listOf(0, 1), remaining.map { it.clipIndex })
    }

    @Test fun movingClipsMovesTheirMeshWarpKeyframesWithThem() {
        val first = listOf(StudioMeshWarpKeyframe(100L, emptyList()))
        val second = listOf(StudioMeshWarpKeyframe(250L, emptyList()))
        val third = listOf(StudioMeshWarpKeyframe(400L, emptyList()))
        val movedDown = StudioTimelineKeyframeRemapper.move(mapOf(0 to first, 1 to second, 2 to third), 0, 2)
        assertEquals(mapOf(0 to second, 1 to third, 2 to first), movedDown)
        val movedUp = StudioTimelineKeyframeRemapper.move(movedDown, 2, 0)
        assertEquals(mapOf(0 to first, 1 to second, 2 to third), movedUp)
    }

    @Test fun deletingClipRemovesItsWarpKeyframesAndShiftsLaterClips() {
        val frames = (0..2).associateWith { listOf(StudioMeshWarpKeyframe(it * 100L, emptyList())) }
        val result = StudioTimelineKeyframeRemapper.remove(frames, 1)
        assertEquals(mapOf(0 to frames.getValue(0), 1 to frames.getValue(2)), result)
    }

    @Test fun splittingClipKeepsKeyframesOnTheCorrectHalfAndResetsSecondHalfTime() {
        val first = StudioMeshWarpKeyframe(500L, emptyList())
        val boundary = StudioMeshWarpKeyframe(1_000L, emptyList())
        val second = StudioMeshWarpKeyframe(1_500L, emptyList())
        val later = listOf(StudioMeshWarpKeyframe(200L, emptyList()))
        val result = StudioTimelineKeyframeRemapper.split(mapOf(0 to listOf(first, boundary, second), 1 to later), 0, 1_000L)
        assertEquals(listOf(first, boundary), result[0])
        assertEquals(listOf(second.copy(timeMs = 500L)), result[1])
        assertEquals(later, result[2])
    }

    @Test fun duplicatingClipCopiesItsWarpKeyframesAndShiftsLaterClips() {
        val first = listOf(StudioMeshWarpKeyframe(100L, emptyList()))
        val second = listOf(StudioMeshWarpKeyframe(200L, emptyList()))
        val result = StudioTimelineKeyframeRemapper.duplicate(mapOf(0 to first, 1 to second), 0)
        assertEquals(first, result[0])
        assertEquals(first, result[1])
        assertEquals(second, result[2])
    }

    @Test fun duplicatingClipCopiesItsCaptionsWithoutMovingOriginalAssignments() {
        val layers = listOf(
            StudioVideoCaptionLayer("first", "First clip", 0, 100L, 900L),
            StudioVideoCaptionLayer("second", "Second clip", 1, 200L, 800L),
            StudioVideoCaptionLayer("third", "Third clip", 2, 300L, 700L)
        )
        val duplicated = duplicateStudioCaptionLayersForClip(layers, 0)
        assertEquals(listOf(0, 2, 3, 1), duplicated.map { it.clipIndex })
        assertEquals("First clip", duplicated.last().text)
        assertEquals(100L, duplicated.last().startMs)
        assertTrue(duplicated.last().id != "first")
        assertEquals(listOf("first", "second", "third"), duplicated.take(3).map { it.id })
    }

    @Test fun duplicatingClipDoesNotExceedFourCaptionLayers() {
        val layers = (0 until 4).map { StudioVideoCaptionLayer("c$it", "Caption $it", 0, 0L, 1_000L) }
        assertEquals(layers, duplicateStudioCaptionLayersForClip(layers, 0))
    }

    @Test fun malformedAndUnknownVersionsDecodeEmpty() {
        assertTrue(StudioVideoCaptionCodec.decode("{broken").isEmpty())
        assertTrue(StudioVideoCaptionCodec.decode("{\"version\":99}").isEmpty())
    }

    @Test fun splittingClipKeepsCaptionsOnTheCorrectHalfAndShiftsLaterClips() {
        val layers = listOf(
            StudioVideoCaptionLayer("before", "Before", 0, 0L, 1_000L),
            StudioVideoCaptionLayer("crossing", "Crossing", 0, 1_500L, 2_500L),
            StudioVideoCaptionLayer("after", "After", 0, 2_200L, 2_800L),
            StudioVideoCaptionLayer("next-clip", "Next", 1, 0L, 1_000L)
        )

        val split = splitStudioCaptionLayersForClip(layers, splitClipIndex = 0, splitOffsetMs = 2_000L)

        assertEquals(listOf("before", "crossing", "after", "next-clip"), split.map { it.id })
        assertEquals(listOf(0, 0, 1, 2), split.map { it.clipIndex })
        assertEquals(2_000L, split[1].endMs)
        assertEquals(200L, split[2].startMs)
        assertEquals(800L, split[2].endMs)
    }

    @Test fun invalidSplitLeavesCaptionAssignmentsUnchanged() {
        val layers = listOf(StudioVideoCaptionLayer("a", "Caption", 0, 0L, 1_000L))
        assertEquals(layers, splitStudioCaptionLayersForClip(layers, -1, 500L))
        assertEquals(layers, splitStudioCaptionLayersForClip(layers, 0, 0L))
    }

}
