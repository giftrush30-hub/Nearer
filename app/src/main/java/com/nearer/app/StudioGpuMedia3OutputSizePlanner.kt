package com.nearer.app

import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi

/** Computes output dimensions from the actual synchronized frame batch, matching Media3 semantics. */
@UnstableApi
internal object StudioGpuMedia3OutputSizePlanner {
    fun plan(settings: VideoCompositorSettings, inputSizes: List<Size>): Size {
        require(inputSizes.isNotEmpty()) { "At least one input frame is required to plan compositor output." }
        val requested = settings.getOutputSize(inputSizes.toMutableList())
        val width = requested.width.takeIf { it > 0 } ?: inputSizes.maxOf { it.width }
        val height = requested.height.takeIf { it > 0 } ?: inputSizes.maxOf { it.height }
        require(width > 0 && height > 0) { "Compositor output dimensions must be positive." }
        return Size(width, height)
    }
}
