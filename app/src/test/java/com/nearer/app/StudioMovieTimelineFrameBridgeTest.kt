package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Test

class StudioMovieTimelineFrameBridgeTest {
    @Test fun repeatedSourceFilesReceiveDistinctTimelineItemIds() {
        val source = "content://media/video/shared"
        assertNotEquals(
            StudioVideoClipItemIdentity.id(0, source),
            StudioVideoClipItemIdentity.id(1, source)
        )
    }

    @Test fun resolvesTheRequestedOccurrenceFromTheSavedTimelinePlan() {
        val source = "content://media/video/shared"
        val clips = listOf(
            StudioTimelineItem(
                id = StudioVideoClipItemIdentity.id(0, source),
                sourceUri = source,
                timelineStartMs = 0L,
                sourceInMs = 0L,
                sourceOutMs = 2_000L
            ),
            StudioTimelineItem(
                id = StudioVideoClipItemIdentity.id(1, source),
                sourceUri = source,
                timelineStartMs = 2_000L,
                sourceInMs = 500L,
                sourceOutMs = 2_500L,
                opacity = 0.65f,
                playbackSpeed = 2f
            )
        )
        val project = StudioMultiTrackEditor.fromVideoSources(clips)

        val command = StudioMovieTimelineFrameBridge.commandForClip(project, 1, source)

        assertNotNull(command)
        assertEquals("video-main", command!!.trackId)
        assertEquals(StudioVideoClipItemIdentity.id(1, source), command.itemId)
        assertEquals(500_000L, command.sourceTimeUs)
        assertEquals(0.65f, command.transform.opacity, 0.0001f)
    }

    @Test fun returnsNoCommandForAClipNotPresentInTheSavedTimeline() {
        val project = StudioMultiTrackEditor.fromVideoSources(emptyList())

        assertNull(StudioMovieTimelineFrameBridge.commandForClip(
            project, 0, "content://media/video/missing"
        ))
    }
}
