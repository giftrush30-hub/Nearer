package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioVideoTransmuxPlannerTest {
    private val h264 = StudioVideoTrackSignature(
        "video/avc", 1920, 1080, 30, 0, 8, 40, 1, 3, 2, 123, 456
    )

    @Test fun allowsOnlyMatchingFullLengthUneditedVideoTracks() {
        assertTrue(StudioVideoTransmuxPlanner.canTransmux(
            listOf(h264, h264), true, true, true, true
        ))
        assertFalse(StudioVideoTransmuxPlanner.canTransmux(
            listOf(h264, h264.copy(width = 1280)), true, true, true, true
        ))
    }

    @Test fun rejectsUnverifiedVideoCodecs() {
        assertFalse(StudioVideoTransmuxPlanner.canTransmux(
            listOf(h264.copy(mimeType = "video/x-vnd.on2.vp9"), h264.copy(mimeType = "video/x-vnd.on2.vp9")),
            true, true, true, true
        ))
    }

    @Test fun refusesWhenAnyEditWouldRequireVideoRendering() {
        assertFalse(StudioVideoTransmuxPlanner.canTransmux(listOf(h264, h264), false, true, true, true))
        assertFalse(StudioVideoTransmuxPlanner.canTransmux(listOf(h264, h264), true, false, true, true))
        assertFalse(StudioVideoTransmuxPlanner.canTransmux(listOf(h264, h264), true, true, false, true))
        assertFalse(StudioVideoTransmuxPlanner.canTransmux(listOf(h264, h264), true, true, true, false))
        assertFalse(StudioVideoTransmuxPlanner.canTransmux(listOf(h264, null), true, true, true, true))
        assertFalse(StudioVideoTransmuxPlanner.canTransmux(listOf(h264), true, true, true, true))
    }

    @Test fun rejectsInvalidDimensionsEvenWhenAllTracksMatch() {
        assertFalse(StudioVideoTransmuxPlanner.canTransmux(
            listOf(h264.copy(width = 0), h264.copy(width = 0)), true, true, true, true
        ))
        assertFalse(StudioVideoTransmuxPlanner.canTransmux(
            listOf(h264.copy(height = -1), h264.copy(height = -1)), true, true, true, true
        ))
    }

}
