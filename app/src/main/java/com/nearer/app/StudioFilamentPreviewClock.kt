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
        val monotonicFrameTime = previous?.let { maxOf(it, frameTimeNanos) } ?: frameTimeNanos
        // Count a frame interval only when playback is active at both ends. If the user pauses
        // between callbacks, the first paused callback must not charge the paused interval.
        if (previous != null && wasPlaying && playing) {
            elapsedNanos = Math.addExact(elapsedNanos, monotonicFrameTime - previous)
        }
        previousFrameNanos = monotonicFrameTime
        wasPlaying = playing
        return elapsedNanos
    }

    fun reset() {
        previousFrameNanos = null
        wasPlaying = false
        elapsedNanos = 0L
    }
}
