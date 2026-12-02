package com.nearer.app

import androidx.media3.common.MediaItem
import androidx.media3.transformer.EditedMediaItem
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StudioCrossfadeMedia3SequenceBuilderTest {
    @Test
    fun firstRegisteredClipRemainsTheTopLayerForGpuSourceOver() {
        val items = listOf(
            EditedMediaItem.Builder(MediaItem.fromUri("file:///clip-0.mp4")).build(),
            EditedMediaItem.Builder(MediaItem.fromUri("file:///clip-1.mp4")).build(),
            EditedMediaItem.Builder(MediaItem.fromUri("file:///clip-2.mp4")).build()
        )

        val composition = StudioCrossfadeMedia3SequenceBuilder.build(
            items = items,
            clipDurationsMs = listOf(2_000L, 2_000L, 2_000L),
            transitionDurationMs = 500
        )

        // GPU batches are rendered in ascending z-index (back to front), while Media3's
        // source-over contract places the first registered sequence above later sequences.
        assertTrue(composition.compositorSettings.zIndexFor(0) > composition.compositorSettings.zIndexFor(1))
        assertTrue(composition.compositorSettings.zIndexFor(1) > composition.compositorSettings.zIndexFor(2))
    }
}
