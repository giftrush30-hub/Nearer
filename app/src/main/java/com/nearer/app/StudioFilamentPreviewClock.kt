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
        // Count an interval only when both endpoint frames are playing. If playback was
        // paused or resumed between frames, the transition interval is intentionally
        // excluded so time spent paused can never become a resume jump.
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
