package com.nearer.app

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import java.io.IOException

internal data class StudioMeshWarpPin(
    val id: String,
    val centerX: Float,
    val centerY: Float,
    val offsetX: Float,
    val offsetY: Float,
    val radius: Float
)

internal data class StudioMeshWarpSettings(val pins: List<StudioMeshWarpPin>, val keyframes: List<StudioMeshWarpKeyframe> = emptyList())

internal object StudioMeshWarpPlanner {
    const val MAX_PINS = 8

    /** Horizontal UV scale that makes shader distances circular in output pixels. */
    fun pixelAspectScale(width: Int, height: Int): Float {
        require(width > 0 && height > 0) { "Frame dimensions must be positive." }
        return width.toFloat() / height.toFloat()
    }

    fun validate(settings: StudioMeshWarpSettings): List<String> = buildList {
        if (settings.pins.size > MAX_PINS) add("Manual shape warp supports at most $MAX_PINS control points.")
        if (settings.pins.map { it.id }.toSet().size != settings.pins.size) add("Shape-warp control point IDs must be unique.")
        settings.pins.forEach { pin ->
            if (pin.id.isBlank() || pin.id.length > 64) add("Shape-warp control point IDs must contain 1–64 characters.")
            val values = listOf(pin.centerX, pin.centerY, pin.offsetX, pin.offsetY, pin.radius)
            if (values.any { !it.isFinite() }) {
                add(pin.id + ": shape-warp values must be finite.")
            } else {
                if (pin.centerX !in 0f..1f || pin.centerY !in 0f..1f) add(pin.id + ": control point position must be inside the picture.")
                if (pin.offsetX !in -0.25f..0.25f || pin.offsetY !in -0.25f..0.25f) add(pin.id + ": shape-warp movement must be within ±25% of the picture.")
                if (pin.radius !in 0.01f..0.5f) add(pin.id + ": influence radius must be within 1%..50% of the picture.")
            }
        }
        settings.keyframes.forEach { keyframe ->
            if (keyframe.pins != settings.pins) {
                val keyframeErrors = validate(StudioMeshWarpSettings(keyframe.pins))
                addAll(keyframeErrors.map { "Keyframe ${keyframe.timeMs}ms: $it" })
            }
        }
        addAll(StudioMeshWarpKeyframePlanner.validate(settings.pins, settings.keyframes))
    }
}

/**
 * Conventional manual local image deformation. Each control point applies a smooth radial
 * displacement in the fragment shader; there is no person detection, AI segmentation or network.
 */
@UnstableApi
internal class StudioMeshWarpEffect(private val settings: StudioMeshWarpSettings) : GlEffect {
    init {
        val errors = StudioMeshWarpPlanner.validate(settings)
        require(errors.isEmpty()) { errors.joinToString(" ") }
    }

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        StudioMeshWarpShaderProgram(context, useHdr, settings)

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = settings.pins.isEmpty()
}

@UnstableApi
private class StudioMeshWarpShaderProgram(
    context: Context,
    useHdr: Boolean,
    private val settings: StudioMeshWarpSettings
) : BaseGlShaderProgram(useHdr, 1) {
    private val glProgram: GlProgram
    private val packedPins = FloatArray(StudioMeshWarpPlanner.MAX_PINS * 4)
    private val packedRadii = FloatArray(StudioMeshWarpPlanner.MAX_PINS)
    private var lastAppliedTimeUs = Long.MIN_VALUE

    init {
        try {
            glProgram = GlProgram(context, R.raw.studio_vertex_shader_es2, R.raw.studio_mesh_warp_fragment_es2)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            val identity = GlUtil.create4x4IdentityMatrix()
            glProgram.setFloatsUniform("uTransformationMatrix", identity)
            glProgram.setFloatsUniform("uTexTransformationMatrix", identity)
            applyPinsAt(settings, 0L)
        } catch (error: IOException) {
            throw VideoFrameProcessingException(error)
        } catch (error: GlUtil.GlException) {
            throw VideoFrameProcessingException(error)
        }
    }

    private fun applyPinsAt(settings: StudioMeshWarpSettings, presentationTimeUs: Long) {
        val pins = StudioMeshWarpKeyframePlanner.pinsAt(settings.pins, settings.keyframes, presentationTimeUs)
        packedPins.fill(0f)
        packedRadii.fill(0f)
        pins.forEachIndexed { index, pin ->
            val offset = index * 4
            packedPins[offset] = pin.centerX
            packedPins[offset + 1] = pin.centerY
            packedPins[offset + 2] = pin.offsetX
            packedPins[offset + 3] = pin.offsetY
            packedRadii[index] = pin.radius
        }
        glProgram.setFloatsUniform("uWarpPins", packedPins)
        glProgram.setFloatsUniform("uWarpRadii", packedRadii)
        glProgram.setFloatUniform("uWarpCount", pins.size.toFloat())
        lastAppliedTimeUs = presentationTimeUs
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        return try {
            glProgram.setFloatUniform(
                "uFrameAspect",
                StudioMeshWarpPlanner.pixelAspectScale(inputWidth, inputHeight)
            )
            Size(inputWidth, inputHeight)
        } catch (error: GlUtil.GlException) {
            throw VideoFrameProcessingException(error)
        }
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            if (settings.keyframes.isNotEmpty() && presentationTimeUs != lastAppliedTimeUs) {
                applyPinsAt(settings, presentationTimeUs)
            }
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (error: GlUtil.GlException) {
            throw VideoFrameProcessingException(error, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (error: GlUtil.GlException) {
            throw VideoFrameProcessingException(error)
        }
    }
}
