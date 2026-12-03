package com.nearer.app

/**
 * Deterministic play/pause clock for the interactive 3D preview.
 * Time spent paused is excluded, so resuming never jumps the characters forward.
 */
internal class StudioFilamentPreviewClock {
    private var previousFrameNanos: Long? = null
    private var wasPlaying = false
    private var elapsedNanos = 0L

    fun advance(frameTimeNanos: Long, playing: Boolean): Long {
        require(frameTimeNanos >= 0L)
        val previous = previousFrameNanos
        if (previous != null && wasPlaying) {
            elapsedNanos = Math.addExact(elapsedNanos, (frameTimeNanos - previous).coerceAtLeast(0L))
        }
        previousFrameNanos = frameTimeNanos
        wasPlaying = playing
        return elapsedNanos
    }

    fun reset() {
        previousFrameNanos = null
        wasPlaying = false
        elapsedNanos = 0L
    }
}
