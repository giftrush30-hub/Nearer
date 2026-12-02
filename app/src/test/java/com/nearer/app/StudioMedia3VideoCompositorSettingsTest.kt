package com.nearer.app

import androidx.media3.common.util.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class StudioMedia3VideoCompositorSettingsTest {
    @Test fun settingsExposeConfiguredZOrderAndOutputSizeForGpuFoundation() {
        val settings = StudioMedia3VideoCompositorSettings(
            layouts = listOf(
                StudioCompositorLayerLayout(4, -1f, -1f, 1f, 1f, zIndex = 9),
                StudioCompositorLayerLayout(2, -0.5f, -0.5f, 0.5f, 0.5f, zIndex = 1)
            ),
            fallbackOutputSize = Size(1280, 720)
        )

        assertEquals(9, settings.zIndexFor(4))
        assertEquals(1, settings.zIndexFor(2))
        assertEquals(640, settings.getOutputSize(mutableListOf(Size(640, 360))).width)
        assertEquals(360, settings.getOutputSize(mutableListOf(Size(640, 360))).height)
        assertEquals(1280, settings.getOutputSize(mutableListOf()).width)
        assertEquals(720, settings.getOutputSize(mutableListOf()).height)
    }

    @Test fun defaultMedia3SourceOverKeepsFirstRegisteredInputOnTop() {
        val backToFront = listOf(0, 1, 2)
            .sortedBy(StudioGpuMedia3ZOrder::defaultSourceOverZIndex)
        assertEquals(listOf(2, 1, 0), backToFront)
    }

    @Test fun unconfiguredInputsUseStableInputOrder() {
        val settings = StudioMedia3VideoCompositorSettings(emptyList())
        assertEquals(0, settings.zIndexFor(0))
        assertEquals(7, settings.zIndexFor(7))
    }
}
