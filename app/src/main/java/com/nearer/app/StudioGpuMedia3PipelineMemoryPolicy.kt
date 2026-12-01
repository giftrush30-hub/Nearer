package com.nearer.app

internal object StudioGpuMedia3PipelineMemoryPolicy {
    const val MAX_COMBINED_GPU_BYTES = 128L * 1024L * 1024L

    fun validate(width: Int, height: Int, outputCapacity: Int): List<String> = buildList {
        if (width <= 0 || height <= 0) add("GPU pipeline dimensions must be positive.")
        if (outputCapacity !in 1..StudioGpuMedia3OutputPoolPolicy.MAX_CAPACITY) {
            add("GPU pipeline output capacity must be within 1..4.")
        }
        if (width > 0 && height > 0 && outputCapacity in 1..StudioGpuMedia3OutputPoolPolicy.MAX_CAPACITY) {
            // Two RGBA8 ping-pong targets plus the bounded RGBA8 output pool.
            val bytesPerPixel = 8L + 4L * outputCapacity.toLong()
            val maxPixels = MAX_COMBINED_GPU_BYTES / bytesPerPixel
            if (width.toLong() > maxPixels / height.toLong()) {
                add("Combined renderer and output-pool allocations exceed the 128 MiB GPU memory budget.")
            }
        }
    }
}
