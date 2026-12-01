package com.nearer.app

import android.graphics.Matrix
import androidx.media3.effect.MatrixTransformation
import androidx.media3.common.util.UnstableApi

internal data class StudioPhotoMotionFrame(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float
)

internal data class StudioPhotoMotionPlan(
    val durationUs: Long,
    val startScale: Float,
    val endScale: Float,
    val startOffsetX: Float,
    val endOffsetX: Float,
    val startOffsetY: Float,
    val endOffsetY: Float
) {
    fun frameAt(presentationTimeUs: Long): StudioPhotoMotionFrame {
        val linear = (presentationTimeUs.coerceIn(0L, durationUs).toDouble() / durationUs.toDouble()).toFloat()
        // Smoothstep starts and ends gently, avoiding abrupt movement at photo boundaries.
        val progress = linear * linear * (3f - 2f * linear)
        return StudioPhotoMotionFrame(
            scale = lerp(startScale, endScale, progress),
            offsetX = lerp(startOffsetX, endOffsetX, progress),
            offsetY = lerp(startOffsetY, endOffsetY, progress)
        )
    }

    private fun lerp(start: Float, end: Float, progress: Float) =
        start + (end - start) * progress
}

/** Deterministic Ken Burns-style movement for still photos; no AI, decoding or network work. */
internal object StudioPhotoMotionPlanner {
    fun kenBurnsZoomIn(durationMs: Long): StudioPhotoMotionPlan {
        require(durationMs in 1L..StudioRenderPlanBuilder.MAX_DURATION_MS) {
            "Photo motion duration must be within the supported 24-hour range."
        }
        return StudioPhotoMotionPlan(
            durationUs = durationMs * 1_000L,
            startScale = 1.04f,
            endScale = 1.16f,
            startOffsetX = -0.035f,
            endOffsetX = 0.035f,
            startOffsetY = 0.015f,
            endOffsetY = -0.015f
        )
    }
}

/** Time-varying Media3 matrix effect shared by CompositionPlayer preview and Transformer export. */
@UnstableApi
internal class StudioPhotoMotionEffect(
    private val plan: StudioPhotoMotionPlan
) : MatrixTransformation {
    override fun getMatrix(presentationTimeUs: Long): Matrix {
        val frame = plan.frameAt(presentationTimeUs)
        return Matrix().apply {
            setValues(floatArrayOf(
                frame.scale, 0f, frame.offsetX,
                0f, frame.scale, frame.offsetY,
                0f, 0f, 1f
            ))
        }
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}
