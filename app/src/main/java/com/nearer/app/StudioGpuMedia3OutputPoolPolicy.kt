package com.nearer.app

internal object StudioGpuMedia3OutputPoolPolicy {
    const val MAX_CAPACITY = 4
    const val MAX_POOL_BYTES = 64L * 1024L * 1024L

    fun validate(width: Int, height: Int, capacity: Int): List<String> = buildList {
        if (width <= 0 || height <= 0) add("Output texture dimensions must be positive.")
        if (capacity !in 1..MAX_CAPACITY) add("Output texture pool capacity must be within 1..4.")
        if (width > 0 && height > 0 && capacity in 1..MAX_CAPACITY) {
            val maxPixelsPerSlot = MAX_POOL_BYTES / (4L * capacity.toLong())
            if (width.toLong() > maxPixelsPerSlot / height.toLong()) {
                add("Output texture pool exceeds the 64 MiB allocation budget.")
            }
        }
    }
}
