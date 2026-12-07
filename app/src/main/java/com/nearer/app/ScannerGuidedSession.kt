package com.nearer.app

/** Shared lifecycle for beginner-friendly, step-by-step Scanner guides. */
internal enum class ScannerGuidedSessionStage {
    IDLE,
    ACTIVE,
    PAUSED,
    COMPLETED
}

internal data class ScannerGuidedSessionState(
    val guideId: String? = null,
    val stepIndex: Int = 0,
    val stepCount: Int = 0,
    val stage: ScannerGuidedSessionStage = ScannerGuidedSessionStage.IDLE
) {
    val progress: Float
        get() = if (stepCount <= 0) 0f else ((stepIndex + 1).toFloat() / stepCount).coerceIn(0f, 1f)
}

internal sealed interface ScannerGuidedSessionAction {
    data class Start(val guideId: String, val stepCount: Int) : ScannerGuidedSessionAction
    data object Next : ScannerGuidedSessionAction
    data object Back : ScannerGuidedSessionAction
    data object Pause : ScannerGuidedSessionAction
    data object Resume : ScannerGuidedSessionAction
    data object Finish : ScannerGuidedSessionAction
}

/** Pure reducer: the UI owns state, while every guide follows the same transition rules. */
internal object ScannerGuidedSessionReducer {
    fun reduce(
        state: ScannerGuidedSessionState,
        action: ScannerGuidedSessionAction
    ): ScannerGuidedSessionState = when (action) {
        is ScannerGuidedSessionAction.Start -> {
            val id = action.guideId.trim()
            if (id.isBlank() || action.stepCount <= 0) state
            else ScannerGuidedSessionState(
                guideId = id,
                stepIndex = 0,
                stepCount = action.stepCount,
                stage = ScannerGuidedSessionStage.ACTIVE
            )
        }
        ScannerGuidedSessionAction.Next -> {
            if (state.stage != ScannerGuidedSessionStage.ACTIVE || state.stepCount <= 0) state
            else if (state.stepIndex >= state.stepCount - 1) {
                state.copy(stepIndex = state.stepCount - 1, stage = ScannerGuidedSessionStage.COMPLETED)
            } else state.copy(stepIndex = state.stepIndex + 1)
        }
        ScannerGuidedSessionAction.Back -> {
            if (state.stage == ScannerGuidedSessionStage.ACTIVE) {
                state.copy(stepIndex = (state.stepIndex - 1).coerceAtLeast(0))
            } else state
        }
        ScannerGuidedSessionAction.Pause -> {
            if (state.stage == ScannerGuidedSessionStage.ACTIVE) state.copy(stage = ScannerGuidedSessionStage.PAUSED) else state
        }
        ScannerGuidedSessionAction.Resume -> {
            if (state.stage == ScannerGuidedSessionStage.PAUSED) state.copy(stage = ScannerGuidedSessionStage.ACTIVE) else state
        }
        ScannerGuidedSessionAction.Finish -> ScannerGuidedSessionState()
    }
}
