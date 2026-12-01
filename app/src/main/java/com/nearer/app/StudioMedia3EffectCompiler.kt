package com.nearer.app

import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GaussianBlur
import androidx.media3.effect.GlEffect
import androidx.media3.effect.HslAdjustment

internal data class StudioEffectPlan(
    val effectCount: Int,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

@UnstableApi
internal data class StudioEffectCompilation(
    val effects: List<GlEffect>,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * Validates the supported effect subset without touching Android/GL classes, then constructs
 * concrete Media3 effects only at the export boundary.
 */
@UnstableApi
internal object StudioMedia3EffectCompiler {
    fun plan(nodes: List<StudioVisualEffectNode>): StudioEffectPlan {
        var count = 0
        val errors = mutableListOf<String>()
        nodes.filter { it.enabled }.forEach { node ->
            val parameters = node.parameters
            when (node.kind) {
                StudioVisualEffectKind.BLUR -> {
                    val unknown = parameters.keys - setOf("radius")
                    val radius = parameters["radius"] ?: 0f
                    if (unknown.isNotEmpty()) errors += "${node.id}: unsupported blur parameters: ${unknown.sorted().joinToString()}."
                    else if (!radius.isFinite() || radius !in 0f..64f) errors += "${node.id}: blur radius must be within 0..64."
                    else if (radius > 0f) count++
                }
                StudioVisualEffectKind.COLOR_GRADE -> {
                    val unknown = parameters.keys - setOf("saturation")
                    val saturation = parameters["saturation"] ?: 1f
                    if (unknown.isNotEmpty()) {
                        errors += "${node.id}: this Media3 pass does not yet support colour-grade controls: ${unknown.sorted().joinToString()}."
                    } else if (!saturation.isFinite() || saturation !in 0f..2f) {
                        errors += "${node.id}: Media3 HSL saturation must be within 0..2."
                    } else if (saturation != 1f) count++
                }
                StudioVisualEffectKind.CHROMA_KEY -> {
                    val unknown = parameters.keys - setOf("tolerance", "softness", "despill")
                    val tolerance = parameters["tolerance"] ?: 0.22f
                    val softness = parameters["softness"] ?: 0.12f
                    val despill = parameters["despill"] ?: 0.65f
                    if (unknown.isNotEmpty()) errors += "${node.id}: unsupported chroma-key parameters: ${unknown.sorted().joinToString()}."
                    else if (!tolerance.isFinite() || tolerance !in 0f..1f ||
                        !softness.isFinite() || softness !in 0.001f..1f ||
                        !despill.isFinite() || despill !in 0f..1f) {
                        errors += "${node.id}: chroma-key controls are outside their safe ranges."
                    } else count++
                }
                else -> errors += "${node.id}: ${node.kind} has no Media3 GPU implementation wired yet."
            }
        }
        return if (errors.isEmpty()) StudioEffectPlan(count, emptyList())
        else StudioEffectPlan(0, errors)
    }

    fun compile(nodes: List<StudioVisualEffectNode>): StudioEffectCompilation {
        val plan = plan(nodes)
        if (!plan.isValid) return StudioEffectCompilation(emptyList(), plan.errors)

        val compiled = mutableListOf<GlEffect>()
        nodes.filter { it.enabled }.forEach { node ->
            val parameters = node.parameters
            when (node.kind) {
                StudioVisualEffectKind.BLUR -> {
                    val radius = parameters["radius"] ?: 0f
                    if (radius > 0f) compiled += GaussianBlur(radius)
                }
                StudioVisualEffectKind.COLOR_GRADE -> {
                    val saturation = parameters["saturation"] ?: 1f
                    if (saturation != 1f) {
                        compiled += HslAdjustment.Builder()
                            .adjustSaturation((saturation - 1f) * 100f)
                            .build()
                    }
                }
                StudioVisualEffectKind.CHROMA_KEY -> {
                    compiled += StudioChromaKeyEffect(
                        StudioChromaKeySettings(
                            keyColorArgb = node.keyColorArgb ?: 0xFF00FF00.toInt(),
                            tolerance = parameters["tolerance"] ?: 0.22f,
                            edgeSoftness = parameters["softness"] ?: 0.12f,
                            despill = parameters["despill"] ?: 0.65f
                        )
                    )
                }
                else -> error("Validated effect unexpectedly became unsupported: ${node.kind}")
            }
        }
        return StudioEffectCompilation(compiled, emptyList())
    }
}
