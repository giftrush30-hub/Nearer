package com.nearer.app

import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@UnstableApi
class StudioMultiTrackVideoSequenceAssemblerTest {
    @Test
    fun assemblesTrimmedSecondaryClipAfterMainInput() {
        val project = StudioMultiTrackProject(
            tracks = listOf(
                StudioTimelineTrack(
                    id = "video-main",
                    name = "Main video",
                    kind = StudioTrackKind.VIDEO
                ),
                StudioTimelineTrack(
                    id = "video-overlay-1",
                    name = "Extra video",
                    kind = StudioTrackKind.VIDEO,
                    items = listOf(
                        StudioTimelineItem(
                            id = "overlay-clip-1",
                            sourceUri = "content://nearer/test-video",
                            timelineStartMs = 1_500L,
                            sourceInMs = 500L,
                            sourceOutMs = 4_500L,
                            opacity = 0.6f,
                            playbackSpeed = 1f
                        )
                    )
                )
            ),
            durationMs = 5_500L
        )

        val result = StudioMultiTrackVideoSequenceAssembler.build(
            project = project,
            baseInputCount = 1,
            baseLayouts = listOf(
                StudioCompositorLayerLayout(0, -1f, -1f, 1f, 1f, zIndex = 0)
            ),
            speedProviderForSpeed = { error("Normal-speed clips must not need a speed provider.") }
        )

        assertTrue(result.errors.joinToString(), result.isValid)
        assertEquals(1, result.sequences.size)
        assertEquals(1, result.plan.inputs.single().inputId)
        assertEquals(1_500_000L, result.plan.inputs.single().startUs)
        assertEquals(4_000_000L, result.plan.inputs.single().durationUs)
        assertEquals(0.6f, result.compositorPlan.layouts.single { it.inputId == 1 }.opacity)
        assertEquals(1_500_000L, result.compositorPlan.visibilityWindowsByInputId.getValue(1).startUs)
    }

    @Test
    fun rejectsSecondaryClipWhenCompositionHasNoVisualInputCapacity() {
        val project = StudioMultiTrackProject(
            tracks = listOf(
                StudioTimelineTrack(
                    id = "video-overlay-1",
                    name = "Extra video",
                    kind = StudioTrackKind.VIDEO,
                    items = listOf(
                        StudioTimelineItem(
                            id = "overlay-clip-1",
                            sourceUri = "content://nearer/test-video",
                            timelineStartMs = 0L,
                            sourceInMs = 0L,
                            sourceOutMs = 2_000L
                        )
                    )
                )
            ),
            durationMs = 2_000L
        )

        val result = StudioMultiTrackVideoSequenceAssembler.build(
            project = project,
            baseInputCount = 32,
            baseLayouts = (0 until 32).map { StudioCompositorLayerLayout(it, -1f, -1f, 1f, 1f) },
            speedProviderForSpeed = { error("Normal-speed clips must not need a speed provider.") }
        )

        assertTrue(result.errors.any { it.contains("32 visual-input limit") })
        assertTrue(result.sequences.isEmpty())
    }
}
