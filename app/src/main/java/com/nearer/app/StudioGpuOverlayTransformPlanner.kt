package com.nearer.app

import android.opengl.Matrix

internal data class StudioGpuOverlayTransform(
    val backgroundAnchorX: Float = 0f,
    val backgroundAnchorY: Float = 0f,
    val overlayAnchorX: Float = 0f,
    val overlayAnchorY: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotationDegrees: Float = 0f
)

internal data class StudioGpuOverlayTransformPlan(
    val matrix: FloatArray?,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty() && matrix != null
}

/** Media3-compatible overlay transform matrix planner, independent of GLES state. */
internal object StudioGpuOverlayTransformPlanner {
    fun plan(
        overlayWidth: Int,
        overlayHeight: Int,
        backgroundWidth: Int,
        backgroundHeight: Int,
        transform: StudioGpuOverlayTransform
    ): StudioGpuOverlayTransformPlan {
        val errors = mutableListOf<String>()
        if (overlayWidth <= 0 || overlayHeight <= 0 || backgroundWidth <= 0 || backgroundHeight <= 0) {
            errors += "Overlay and background dimensions must be positive."
        }
        val values = listOf(
            transform.backgroundAnchorX, transform.backgroundAnchorY,
            transform.overlayAnchorX, transform.overlayAnchorY,
            transform.scaleX, transform.scaleY, transform.rotationDegrees
        )
        if (values.any { !it.isFinite() }) errors += "Overlay transform contains non-finite values."
        if (transform.backgroundAnchorX !in -1f..1f || transform.backgroundAnchorY !in -1f..1f) {
            errors += "Background anchor must be within -1..1."
        }
        if (transform.overlayAnchorX !in -1f..1f || transform.overlayAnchorY !in -1f..1f) {
            errors += "Overlay anchor must be within -1..1."
        }
        if (transform.scaleX == 0f || transform.scaleY == 0f) {
            errors += "Overlay scale must be non-zero; negative values are allowed for mirroring."
        }
        if (transform.rotationDegrees !in -36_000f..36_000f) {
            errors += "Overlay rotation is outside -36000..36000 degrees."
        }
        if (errors.isNotEmpty()) return StudioGpuOverlayTransformPlan(null, errors.distinct())

        val identity = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
        val backgroundAnchor = identity.copyOf()
        val aspectRatio = identity.copyOf()
        val scale = identity.copyOf()
        val scaleInverse = identity.copyOf()
        val overlayAnchor = identity.copyOf()
        val rotate = identity.copyOf()
        val overlayAspect = identity.copyOf()
        val overlayAspectInverse = identity.copyOf()
        val result = identity.copyOf()

        Matrix.translateM(backgroundAnchor, 0, transform.backgroundAnchorX, transform.backgroundAnchorY, 0f)
        Matrix.scaleM(
            aspectRatio, 0,
            overlayWidth.toFloat() / backgroundWidth.toFloat(),
            overlayHeight.toFloat() / backgroundHeight.toFloat(),
            1f
        )
        Matrix.scaleM(scale, 0, transform.scaleX, transform.scaleY, 1f)
        if (!Matrix.invertM(scaleInverse, 0, scale, 0)) {
            return StudioGpuOverlayTransformPlan(null, listOf("Overlay scale matrix is not invertible."))
        }
        Matrix.translateM(overlayAnchor, 0, -transform.overlayAnchorX, -transform.overlayAnchorY, 0f)
        Matrix.rotateM(rotate, 0, transform.rotationDegrees, 0f, 0f, 1f)
        Matrix.scaleM(overlayAspect, 0, overlayHeight.toFloat() / overlayWidth.toFloat(), 1f, 1f)
        if (!Matrix.invertM(overlayAspectInverse, 0, overlayAspect, 0)) {
            return StudioGpuOverlayTransformPlan(null, listOf("Overlay aspect-ratio matrix is not invertible."))
        }

        // Match Media3 OverlayMatrixProvider's transform order.
        Matrix.multiplyMM(result, 0, result, 0, backgroundAnchor, 0)
        Matrix.multiplyMM(result, 0, result, 0, aspectRatio, 0)
        Matrix.multiplyMM(result, 0, result, 0, scale, 0)
        Matrix.multiplyMM(result, 0, result, 0, overlayAnchor, 0)
        Matrix.multiplyMM(result, 0, result, 0, scaleInverse, 0)
        Matrix.multiplyMM(result, 0, result, 0, overlayAspect, 0)
        Matrix.multiplyMM(result, 0, result, 0, rotate, 0)
        Matrix.multiplyMM(result, 0, result, 0, overlayAspectInverse, 0)
        Matrix.multiplyMM(result, 0, result, 0, scale, 0)
        if (result.any { !it.isFinite() }) {
            return StudioGpuOverlayTransformPlan(null, listOf("Overlay transform produces a non-finite matrix."))
        }
        return StudioGpuOverlayTransformPlan(result, emptyList())
    }
}
