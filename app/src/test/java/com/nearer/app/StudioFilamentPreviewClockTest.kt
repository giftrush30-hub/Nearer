package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class StudioFilamentPreviewClockTest {
    @Test
    fun pausedFramesDoNotAdvancePlayback() {
        val clock = StudioFilamentPreviewClock()
        assertEquals(0L, clock.advance(1_000_000_000L, true))
        assertEquals(500_000_000L, clock.advance(1_500_000_000L, true))
        assertEquals(500_000_000L, clock.advance(5_000_000_000L, false))
        assertEquals(500_000_000L, clock.advance(8_000_000_000L, false))
        assertEquals(500_000_000L, clock.advance(8_100_000_000L, true))
        assertEquals(700_000_000L, clock.advance(8_300_000_000L, true))
    }

    @Test
    fun resetStartsANewPlaybackEpoch() {
        val clock = StudioFilamentPreviewClock()
        clock.advance(10_000L, true)
        clock.advance(20_000L, true)
        clock.reset()
        assertEquals(0L, clock.advance(100_000L, true))
        assertEquals(50_000L, clock.advance(150_000L, true))
    }

    @Test
    fun backwardsFrameTimestampsDoNotSubtractElapsedTime() {
        val clock = StudioFilamentPreviewClock()
        clock.advance(100L, true)
        assertEquals(0L, clock.advance(50L, true))
        assertEquals(50L, clock.advance(150L, true))
    }
    @Test
    fun addingAnotherCharacterDoesNotRequireRestartingTheMovieClock() {
        val clock = StudioFilamentPreviewClock()
        assertEquals(0L, clock.advance(1_000_000_000L, true))
        assertEquals(2_000_000_000L, clock.advance(3_000_000_000L, true))

        // Roster changes keep this same clock instance: an actor added mid-playback
        // must join the current timeline instead of restarting existing actors at zero.
        assertEquals(2_500_000_000L, clock.advance(3_500_000_000L, true))
    }

}
