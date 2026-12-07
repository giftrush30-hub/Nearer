package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ScannerGuidedSessionTest {
    @Test
    fun startsAtFirstStepAndTracksProgress() {
        val state = ScannerGuidedSessionReducer.reduce(
            ScannerGuidedSessionState(),
            ScannerGuidedSessionAction.Start("eyes", 4)
        )
        assertEquals("eyes", state.guideId)
        assertEquals(0, state.stepIndex)
        assertEquals(4, state.stepCount)
        assertEquals(ScannerGuidedSessionStage.ACTIVE, state.stage)
        assertEquals(0.25f, state.progress)
    }

    @Test
    fun nextAndBackStayInsideGuideBounds() {
        val start = ScannerGuidedSessionReducer.reduce(
            ScannerGuidedSessionState(),
            ScannerGuidedSessionAction.Start("face", 2)
        )
        val second = ScannerGuidedSessionReducer.reduce(start, ScannerGuidedSessionAction.Next)
        assertEquals(1, second.stepIndex)
        val back = ScannerGuidedSessionReducer.reduce(second, ScannerGuidedSessionAction.Back)
        assertEquals(0, back.stepIndex)
        val firstBack = ScannerGuidedSessionReducer.reduce(back, ScannerGuidedSessionAction.Back)
        assertEquals(0, firstBack.stepIndex)
    }

    @Test
    fun pauseAndResumePreserveTheCurrentStep() {
        val active = ScannerGuidedSessionReducer.reduce(
            ScannerGuidedSessionReducer.reduce(
                ScannerGuidedSessionState(),
                ScannerGuidedSessionAction.Start("mouth", 3)
            ),
            ScannerGuidedSessionAction.Next
        )
        val paused = ScannerGuidedSessionReducer.reduce(active, ScannerGuidedSessionAction.Pause)
        assertEquals(ScannerGuidedSessionStage.PAUSED, paused.stage)
        assertEquals(1, paused.stepIndex)
        assertEquals(paused, ScannerGuidedSessionReducer.reduce(paused, ScannerGuidedSessionAction.Next))
        val resumed = ScannerGuidedSessionReducer.reduce(paused, ScannerGuidedSessionAction.Resume)
        assertEquals(ScannerGuidedSessionStage.ACTIVE, resumed.stage)
        assertEquals(1, resumed.stepIndex)
    }

    @Test
    fun finalNextCompletesAndFurtherNavigationIsIgnored() {
        val start = ScannerGuidedSessionReducer.reduce(
            ScannerGuidedSessionState(),
            ScannerGuidedSessionAction.Start("wound", 1)
        )
        val complete = ScannerGuidedSessionReducer.reduce(start, ScannerGuidedSessionAction.Next)
        assertEquals(ScannerGuidedSessionStage.COMPLETED, complete.stage)
        assertEquals(1f, complete.progress)
        assertEquals(complete, ScannerGuidedSessionReducer.reduce(complete, ScannerGuidedSessionAction.Next))
        assertEquals(complete, ScannerGuidedSessionReducer.reduce(complete, ScannerGuidedSessionAction.Back))
    }

    @Test
    fun invalidStartDoesNotReplaceAnActiveGuide() {
        val active = ScannerGuidedSessionReducer.reduce(
            ScannerGuidedSessionState(),
            ScannerGuidedSessionAction.Start("eyes", 3)
        )
        assertEquals(active, ScannerGuidedSessionReducer.reduce(active, ScannerGuidedSessionAction.Start(" ", 2)))
        assertEquals(active, ScannerGuidedSessionReducer.reduce(active, ScannerGuidedSessionAction.Start("eyes", 0)))
        assertNotEquals(ScannerGuidedSessionStage.PAUSED, active.stage)
    }
}
