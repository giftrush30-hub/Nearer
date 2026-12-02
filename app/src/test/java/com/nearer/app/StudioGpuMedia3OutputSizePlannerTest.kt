package com.nearer.app

import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Test

@UnstableApi
class StudioGpuMedia3OutputSizePlannerTest {
    @Test
    fun defaultSettingsFollowThePrimaryInputForEachSynchronizedBatch() {
        val settings = VideoCompositorSettings.DEFAULT

        assertEquals(
            Size(640, 360),
            StudioGpuMedia3OutputSizePlanner.plan(
                settings,
                listOf(Size(640, 360), Size(1920, 1080))
            )
        )
        assertEquals(
            Size(1920, 1080),
            StudioGpuMedia3OutputSizePlanner.plan(
                settings,
                listOf(Size(1920, 1080), Size(640, 360))
            )
        )
    }

    @Test
    fun studioLayoutSettingsUseTheCurrentBatchDimensions() {
        val settings = StudioMedia3VideoCompositorSettings(
            layouts = listOf(
                StudioCompositorLayerLayout(
                    inputId = 0,
                    left = -1f,
                    bottom = -1f,
                    right = 1f,
                    top = 1f
                )
            ),
            fallbackOutputSize = Size(1280, 720)
        )

        assertEquals(
            Size(1920, 1080),
            StudioGpuMedia3OutputSizePlanner.plan(
                settings,
                listOf(Size(640, 360), Size(1920, 1080))
            )
        )
    }
}
