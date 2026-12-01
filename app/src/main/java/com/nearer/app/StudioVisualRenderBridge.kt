package com.nearer.app

import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlEffect

internal data class StudioVisualRenderPlan(
    val pixelEffectCount: Int,
    val maskCount: Int,
    val transformEffectCount: Int,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
    /** Index at which the combined mask effect is inserted into the final chain. */
    val maskInsertionIndex: Int? get() = if (maskCount == 0) null else pixelEffectCount
    val totalEffectCount: Int get() =
        pixelEffectCount + (if (maskCount == 0) 0 else 1) + transformEffectCount
}

@UnstableApi
internal data class StudioVisualRenderCompilation(
    val effects: List<GlEffect>,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * Produces a JVM-testable, allocation-free description before constructing Android/GL effects.
 * This keeps local unit tests independent of Android framework stubs and prevents partial chains.
 */
@UnstableApi
internal object StudioVisualRenderBridge {
    const val MAX_GPU_MASKS = 8
    fun plan(command: StudioVisualDrawCommand): StudioVisualRenderPlan {
        val visual = StudioMedia3EffectCompiler.plan(command.effects)
        val transform = StudioTransformEffectPlanner.plan(command.transform)
        val maskErrors = buildList {
            if (command.masks.size > MAX_GPU_MASKS) {
                add("GPU mask pass supports at most ${MAX_GPU_MASKS} masks.")
            }
            addAll(command.masks.flatMap { StudioKeyframeEvaluator.validateMask(it).errors })
            if (command.transform.maskFeather > 0f && command.masks.isEmpty()) {
                add("Mask feathering requires at least one mask layer.")
            }
        }
        val errors = visual.errors + transform.errors + maskErrors
        if (errors.isNotEmpty()) return StudioVisualRenderPlan(0, 0, 0, errors)

        val transformPlan = requireNotNull(transform.plan)
        val transformCount =
            (if (transformPlan.crop != null) 1 else 0) +
            (if (transformPlan.needsScaleOrRotation) 1 else 0) +
            (if (transformPlan.needsTranslation) 1 else 0) +
            (if (transformPlan.needsBlur) 1 else 0) +
            (if (transformPlan.needsOpacity) 1 else 0)

        return StudioVisualRenderPlan(
            pixelEffectCount = visual.effectCount,
            maskCount = command.masks.size,
            transformEffectCount = transformCount,
            errors = emptyList()
        )
    }

    fun compile(command: StudioVisualDrawCommand): StudioVisualRenderCompilation {
        val plan = plan(command)
        if (!plan.isValid) return StudioVisualRenderCompilation(emptyList(), plan.errors)
        val visual = StudioMedia3EffectCompiler.compile(command.effects)
        val transform = StudioMedia3TransformCompiler.compile(command.transform)
        val maskEffects = if (command.masks.isEmpty()) emptyList() else listOf(
            StudioGpuMaskEffect(command.masks)
        )
        return StudioVisualRenderCompilation(visual.effects + maskEffects + transform.effects, emptyList())
    }
}
