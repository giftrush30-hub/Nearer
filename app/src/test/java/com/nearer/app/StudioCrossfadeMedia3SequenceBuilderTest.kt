package com.nearer.app

import androidx.media3.common.C
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.common.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioCrossfadeMedia3SequenceBuilderTest {
    @Test fun buildsSeparateVideoOnlySequencesForOverlappingClips() {
        val items = listOf(
            EditedMediaItem.Builder(MediaItem.fromUri("content://video/a")).setRemoveAudio(true).build(),
            EditedMediaItem.Builder(MediaItem.fromUri("content://video/b")).setRemoveAudio(true).build()
        )
        val result = StudioCrossfadeMedia3SequenceBuilder.build(items, listOf(4_000L, 3_000L), 600)
        assertEquals(2, result.videoSequences.size)
        assertEquals(setOf(C.TRACK_TYPE_VIDEO), result.videoSequences[0].trackTypes)
        assertEquals(3_400_000L, result.plan.clips[1].startUs)
        assertEquals(1, result.plan.transitions.size)
    }
}
