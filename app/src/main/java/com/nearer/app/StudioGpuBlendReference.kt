package com.nearer.app

/**
 * Straight-alpha RGBA pixel used by the deterministic CPU reference for the GPU blend shader.
 *
 * This is a small-image/test oracle only. It is not a full-resolution video rendering fallback.
 */
internal data class StudioRgba(
    val red: Float,
    val green: Float,
    val blue: Float,
    val alpha: Float
)

/**
 * Reference implementation of studio_blend_fragment_es2.glsl.
 *
 * The GPU compositor must use the same source-over alpha equation and blend-channel definitions.
 * Keep this implementation graphics-free so the equations can be tested on the JVM.
 */
internal object StudioGpuBlendReference {
    private const val ALPHA_EPSILON = 0.00001f

    fun composite(
        backdrop: StudioRgba,
        source: StudioRgba,
        opacity: Float,
        mode: StudioVisualBlendMode
    ): StudioRgba {
        validate(backdrop, "backdrop")
        validate(source, "source")
        require(opacity.isFinite() && opacity in 0f..1f) {
            "Layer opacity must be finite and within 0..1."
        }

        val sourceAlpha = source.alpha * opacity
        val backdropAlpha = backdrop.alpha
        val outputAlpha = sourceAlpha + backdropAlpha * (1f - sourceAlpha)
        if (outputAlpha <= ALPHA_EPSILON) return StudioRgba(0f, 0f, 0f, 0f)

        fun channel(backdropValue: Float, sourceValue: Float): Float {
            val blended = blendChannel(backdropValue, sourceValue, mode)
            val premultiplied =
                (1f - sourceAlpha) * backdropAlpha * backdropValue +
                    (1f - backdropAlpha) * sourceAlpha * sourceValue +
                    sourceAlpha * backdropAlpha * blended
            return (premultiplied / outputAlpha).coerceIn(0f, 1f)
        }

        return StudioRgba(
            red = channel(backdrop.red, source.red),
            green = channel(backdrop.green, source.green),
            blue = channel(backdrop.blue, source.blue),
            alpha = outputAlpha.coerceIn(0f, 1f)
        )
    }

    private fun blendChannel(
        backdrop: Float,
        source: Float,
        mode: StudioVisualBlendMode
    ): Float = when (mode) {
        StudioVisualBlendMode.NORMAL -> source
        StudioVisualBlendMode.ADD -> (backdrop + source).coerceAtMost(1f)
        StudioVisualBlendMode.MULTIPLY -> source * backdrop
        StudioVisualBlendMode.SCREEN -> 1f - (1f - source) * (1f - backdrop)
        StudioVisualBlendMode.OVERLAY -> if (backdrop <= 0.5f) {
            2f * source * backdrop
        } else {
            1f - 2f * (1f - source) * (1f - backdrop)
        }
        StudioVisualBlendMode.DARKEN -> minOf(source, backdrop)
        StudioVisualBlendMode.LIGHTEN -> maxOf(source, backdrop)
    }

    private fun validate(color: StudioRgba, name: String) {
        require(
            color.red.isFinite() && color.red in 0f..1f &&
                color.green.isFinite() && color.green in 0f..1f &&
                color.blue.isFinite() && color.blue in 0f..1f &&
                color.alpha.isFinite() && color.alpha in 0f..1f
        ) {
            "$name RGBA channels must be finite and within 0..1."
        }
    }
}
