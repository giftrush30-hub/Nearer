package com.nearer.app

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import androidx.media3.common.OverlaySettings
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.CanvasOverlay
import androidx.media3.effect.GlEffect
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.StaticOverlaySettings
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Timestamp-driven particle overlay using Canvas primitives.
 *
 * CanvasOverlay still uses Media3's overlay bitmap, but avoids our former additional full-frame
 * IntArray and pixel-by-pixel CPU raster pass. This is a memory/CPU reduction, not GPU simulation.
 */
@UnstableApi
internal class StudioParticleCanvasOverlay(
    private val emitters: List<StudioParticleEmitter>
) : CanvasOverlay(true) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        strokeCap = Paint.Cap.ROUND
    }
    private companion object { const val MAX_OVERLAY_PIXELS = 8_294_400L }
    private val overlaySettings = StaticOverlaySettings.Builder()
        .setOverlayFrameAnchor(0f, 0f)
        .setBackgroundFrameAnchor(0f, 0f)
        .setScale(1f, 1f)
        .setAlphaScale(1f)
        .build()

    override fun configure(videoSize: Size) {
        require(videoSize.width > 0 && videoSize.height > 0) { "Particle overlay received invalid video dimensions." }
        require(videoSize.width.toLong() * videoSize.height <= MAX_OVERLAY_PIXELS) {
            "Particle overlay exceeds the 4K UHD memory safety limit."
        }
        super.configure(videoSize)
    }

    override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
        // CanvasOverlay reuses its backing bitmap; clear each timestamp to prevent particle trails.
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        if (presentationTimeUs < 0L) return
        val frame = StudioOfflineParticleEngine.frameAt(presentationTimeUs, emitters)
        if (!frame.isValid) {
            throw VideoFrameProcessingException(
                frame.errors.joinToString(" ").ifBlank { "Particle simulation failed." },
                presentationTimeUs
            )
        }
        if (frame.particles.isEmpty()) return

        val minDimension = min(canvas.width, canvas.height).toFloat()
        frame.particles.forEach { particle ->
            val x = ((particle.x + 1f) * 0.5f * canvas.width)
                .coerceIn(-minDimension, canvas.width + minDimension)
            val y = ((1f - particle.y) * 0.5f * canvas.height)
                .coerceIn(-minDimension, canvas.height + minDimension)
            val radius = max(1f, particle.size * minDimension * 0.5f)
            val alpha = (Color.alpha(particle.colorArgb) * particle.opacity).toInt().coerceIn(0, 255)
            if (alpha == 0) return@forEach
            val red = Color.red(particle.colorArgb)
            val green = Color.green(particle.colorArgb)
            val blue = Color.blue(particle.colorArgb)

            when (particle.preset) {
                StudioParticlePreset.FIRE, StudioParticlePreset.EXPLOSION -> {
                    paint.style = Paint.Style.FILL
                    paint.color = Color.argb((alpha * 0.18f).toInt(), red, green, blue)
                    canvas.drawCircle(x, y, radius * 1.8f, paint)
                }
                StudioParticlePreset.SMOKE -> {
                    paint.style = Paint.Style.FILL
                    paint.color = Color.argb((alpha * 0.18f).toInt(), red, green, blue)
                    canvas.drawCircle(x, y, radius * 1.45f, paint)
                }
                else -> Unit
            }

            paint.color = Color.argb(alpha, red, green, blue)
            if (particle.preset == StudioParticlePreset.SPARKS || particle.preset == StudioParticlePreset.LIGHTNING) {
                val angle = Math.toRadians(particle.rotationDegrees.toDouble())
                val halfLength = radius * if (particle.preset == StudioParticlePreset.LIGHTNING) 4f else 2.6f
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(1f, radius * 0.7f)
                canvas.drawLine(
                    x - cos(angle).toFloat() * halfLength,
                    y - sin(angle).toFloat() * halfLength,
                    x + cos(angle).toFloat() * halfLength,
                    y + sin(angle).toFloat() * halfLength,
                    paint
                )
                paint.style = Paint.Style.FILL
            } else {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(x, y, radius, paint)
            }
        }
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = overlaySettings
}

@UnstableApi
internal object StudioParticleMedia3OverlayFactory {
    fun create(emitters: List<StudioParticleEmitter>): GlEffect {
        require(emitters.isNotEmpty()) { "At least one particle emitter is required." }
        val validation = StudioOfflineParticleEngine.validate(emitters)
        require(validation.isEmpty()) { validation.joinToString(" ") }
        return OverlayEffect(listOf(StudioParticleCanvasOverlay(emitters)))
    }
}
