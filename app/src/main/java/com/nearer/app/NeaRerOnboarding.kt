package com.nearer.app

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class NeaRerAvatarChoice(
    val id: String, val glyph: String, val label: String, val tint: Color,
    val skin: Color, val hair: Color, val outfit: Color,
    val hairStyle: Int, val faceShape: Int, val eyeShape: Int, val accessory: Int
)

// Eight deliberately art-directed identities. IDs stay stable so existing saved profiles
// keep their selected avatar after this visual refresh.
private val NeaRerAvatarChoices = listOf(
    NeaRerAvatarChoice("aurora", "✦", "Aurora", Color(0xFF285D91), Color(0xFFF0C8A6), Color(0xFF382A3C), Color(0xFFD7B65C), 0, 0, 0, 1),
    NeaRerAvatarChoice("spark", "✧", "Spark", Color(0xFF7655A5), Color(0xFF8F583F), Color(0xFF211E2B), Color(0xFF8B6EC5), 1, 1, 1, 2),
    NeaRerAvatarChoice("wave", "≈", "Wave", Color(0xFF247C88), Color(0xFFE4B18A), Color(0xFF1D3446), Color(0xFF4B9EA6), 2, 2, 2, 3),
    NeaRerAvatarChoice("sun", "☼", "Sunrise", Color(0xFF9A6A28), Color(0xFFA66B49), Color(0xFF2A1C17), Color(0xFFD78C3D), 3, 3, 0, 4),
    NeaRerAvatarChoice("orbit", "◉", "Orbit", Color(0xFF425C86), Color(0xFFD49B73), Color(0xFF39251F), Color(0xFF5678A9), 4, 0, 2, 5),
    NeaRerAvatarChoice("bloom", "❋", "Bloom", Color(0xFF9A5274), Color(0xFFF1C9B4), Color(0xFFB96E8C), Color(0xFFB45D83), 5, 1, 1, 6),
    NeaRerAvatarChoice("leaf", "❧", "Leaf", Color(0xFF47745A), Color(0xFF9A664A), Color(0xFF1D2922), Color(0xFF568A64), 6, 2, 2, 7),
    NeaRerAvatarChoice("star", "✴", "Starlight", Color(0xFF6B629D), Color(0xFFD8A17B), Color(0xFF3D2F5B), Color(0xFF8273C7), 7, 3, 0, 8)
)



/**
 * A small per-avatar phase offset prevents the picker from looking like eight copies
 * breathing and blinking together when several portraits are visible at once.
 */
internal fun nearerAvatarMotionPhaseMillis(avatarId: String): Int =
    nearerAvatarPortraitIndex(avatarId) * 137

/** Animate only the active choice; the large selected portrait remains expressive. */
internal fun nearerAvatarChoiceShouldAnimate(isSelected: Boolean): Boolean = isSelected

/** Older Android releases do not expose ValueAnimator.areAnimatorsEnabled(). */
internal fun nearerAvatarSystemAnimationsEnabled(
    sdkInt: Int,
    platformAnimationsEnabled: Boolean
): Boolean = sdkInt < 26 || platformAnimationsEnabled

/** Convert blink progress into the remaining visible eye aperture. */
internal fun nearerAvatarEyeOpening(blinkAmount: Float): Float =
    1f - blinkAmount.coerceIn(0f, 1f)

/** Scale eyelid contour offsets with the aperture so every eye shape closes cleanly. */
internal fun nearerAvatarEyeContourOffset(offset: Float, blinkAmount: Float): Float =
    offset * nearerAvatarEyeOpening(blinkAmount)

internal data class NeaRerAvatarMotionProfile(
    val breathingMillis: Int,
    val swayMillis: Int,
    val glintMillis: Int,
    val cheekMillis: Int,
    val blinkMillis: Int,
    val blinkLeadMillis: Int,
    val gazeMillis: Int,
    val expressionMillis: Int
)

/**
 * Give each portrait a distinct, calm rhythm rather than making the whole avatar picker
 * blink and breathe in lockstep. Values are deterministic for stable, testable behavior.
 */
internal fun nearerAvatarMotionProfile(avatarId: String): NeaRerAvatarMotionProfile {
    val index = nearerAvatarPortraitIndex(avatarId)
    return NeaRerAvatarMotionProfile(
        breathingMillis = 3_600 + index * 95,
        swayMillis = 6_400 + index * 260,
        glintMillis = 3_800 + index * 310,
        cheekMillis = 3_000 + index * 170,
        blinkMillis = 5_000 + index * 230,
        blinkLeadMillis = 700 + (index % 3) * 90,
        gazeMillis = 7_200 + index * 310,
        expressionMillis = 6_800 + index * 275
    )
}

/** Stable atlas slot lookup; unknown legacy values safely fall back to the first portrait. */
internal fun nearerAvatarPortraitIndex(avatarId: String): Int = when (avatarId) {
    "aurora" -> 0
    "spark" -> 1
    "wave" -> 2
    "sun" -> 3
    "orbit" -> 4
    "bloom" -> 5
    "leaf" -> 6
    "star" -> 7
    else -> 0
}

/**
 * Lightweight, locally drawn welcome artwork. It reuses the app's avatar illustrations
 * and Compose text instead of downloading photos, so onboarding works offline and stays small.
 */
@Composable
private fun NeaRerWelcomeArtwork() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeaRerAvatarBadge("bloom", Modifier.size(58.dp))
            NeaRerAvatarBadge("orbit", Modifier.size(78.dp))
            NeaRerAvatarBadge("spark", Modifier.size(58.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = Color(0xFF263D5B), shape = RoundedCornerShape(18.dp)) {
                Text("Hi there! 👋", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
            }
            Surface(color = Color(0xFF3B3150), shape = RoundedCornerShape(18.dp)) {
                Text("Let’s connect 💛", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
            }
        }
    }
}

@Composable
internal fun NeaRerAvatarBadge(
    avatarId: String,
    modifier: Modifier = Modifier,
    animateMotion: Boolean = true
) {
    // Keep stable IDs so existing saved profile choices continue to resolve.
    val avatar = NeaRerAvatarChoices.firstOrNull { it.id == avatarId } ?: NeaRerAvatarChoices.first()
    // Every illustrated identity receives the same living treatment, with slightly varied rhythms
    // so a row of avatars does not look like a synchronized animation loop.
    // ValueAnimator.areAnimatorsEnabled() exists from API 26 (Android 8.0).
    // Older supported phones keep the lightweight avatar motion enabled without calling
    // an unavailable framework method.
    val platformAnimationsEnabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
        ValueAnimator.areAnimatorsEnabled()
    val systemAnimationsEnabled = nearerAvatarSystemAnimationsEnabled(
        Build.VERSION.SDK_INT,
        platformAnimationsEnabled
    )
    val motionEnabled = animateMotion && systemAnimationsEnabled
    val motionProfile = nearerAvatarMotionProfile(avatar.id)
    val breathingDuration = motionProfile.breathingMillis
    val swayDuration = motionProfile.swayMillis
    val glintDuration = motionProfile.glintMillis
    val cheekDuration = motionProfile.cheekMillis
    val blinkDuration = motionProfile.blinkMillis
    val blinkLead = motionProfile.blinkLeadMillis
    val gazeDuration = motionProfile.gazeMillis
    val expressionDuration = motionProfile.expressionMillis
    val motion = rememberInfiniteTransition(label = "nearer-living-avatar")
    val breathing = if (motionEnabled) motion.animateFloat(
        initialValue = 1f,
        targetValue = 1.014f,
        animationSpec = infiniteRepeatable(
            animation = tween(breathingDuration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(nearerAvatarMotionPhaseMillis(avatar.id), StartOffsetType.FastForward)
        ),
        label = "avatar-breathing"
    ) else remember { mutableFloatStateOf(1f) }
    // A tiny head-led settling motion: hold, lean, settle, then a smaller counter-tilt.
    // Long still moments matter; continuous rocking reads as a loop rather than behaviour.
    val sway = if (motionEnabled) motion.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = swayDuration
                0f at 0
                0f at swayDuration * 2 / 10
                0.48f at swayDuration * 3 / 10
                0.48f at swayDuration * 4 / 10
                0.08f at swayDuration * 5 / 10
                0.08f at swayDuration * 6 / 10
                -0.34f at swayDuration * 7 / 10
                -0.34f at swayDuration * 8 / 10
                0f at swayDuration
            },
            initialStartOffset = StartOffset(nearerAvatarMotionPhaseMillis(avatar.id), StartOffsetType.FastForward)
        ),
        label = "avatar-natural-head-tilt"
    ) else remember { mutableFloatStateOf(0f) }
    // Tiny changing catchlights keep every portrait subtly attentive without moving the whole face.
    val eyeGlint = if (motionEnabled) motion.animateFloat(
        initialValue = -0.012f,
        targetValue = 0.012f,
        animationSpec = infiniteRepeatable(
            animation = tween(glintDuration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(nearerAvatarMotionPhaseMillis(avatar.id), StartOffsetType.FastForward)
        ),
        label = "avatar-eye-catchlight"
    ) else remember { mutableFloatStateOf(0f) }
    val cheekGlow = if (motionEnabled) motion.animateFloat(
        initialValue = 0.035f,
        targetValue = 0.085f,
        animationSpec = infiniteRepeatable(
            animation = tween(cheekDuration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(nearerAvatarMotionPhaseMillis(avatar.id), StartOffsetType.FastForward)
        ),
        label = "avatar-smile-warmth"
    ) else remember { mutableFloatStateOf(0.035f) }

    // Eyes make quick, purposeful jumps and then rest on a target. The long holds
    // between glances prevent the familiar "robot scanning" effect.
    val gazeX = if (motionEnabled) motion.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = gazeDuration
                0f at 0
                0f at gazeDuration * 22 / 100
                0.017f at gazeDuration * 24 / 100
                0.017f at gazeDuration * 34 / 100
                0f at gazeDuration * 36 / 100
                0f at gazeDuration * 57 / 100
                -0.014f at gazeDuration * 59 / 100
                -0.014f at gazeDuration * 69 / 100
                0f at gazeDuration * 72 / 100
                0f at gazeDuration
            },
            initialStartOffset = StartOffset(nearerAvatarMotionPhaseMillis(avatar.id), StartOffsetType.FastForward)
        ),
        label = "avatar-purposeful-eye-saccades"
    ) else remember { mutableFloatStateOf(0f) }
    val gazeY = if (motionEnabled) motion.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = gazeDuration
                0f at 0
                0f at gazeDuration * 23 / 100
                -0.006f at gazeDuration * 25 / 100
                -0.006f at gazeDuration * 33 / 100
                0f at gazeDuration * 36 / 100
                0f at gazeDuration * 58 / 100
                0.004f at gazeDuration * 60 / 100
                0.004f at gazeDuration * 67 / 100
                0f at gazeDuration
            },
            initialStartOffset = StartOffset(nearerAvatarMotionPhaseMillis(avatar.id), StartOffsetType.FastForward)
        ),
        label = "avatar-natural-eye-height"
    ) else remember { mutableFloatStateOf(0f) }
    // A tiny smile variation makes the face feel warm and responsive without changing identity.
    val expression = if (motionEnabled) motion.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = expressionDuration
                0.22f at 0
                0.22f at expressionDuration * 2 / 10
                0.58f at expressionDuration * 4 / 10
                0.72f at expressionDuration * 5 / 10
                0.48f at expressionDuration * 7 / 10
                0.22f at expressionDuration
            },
            initialStartOffset = StartOffset(nearerAvatarMotionPhaseMillis(avatar.id), StartOffsetType.FastForward)
        ),
        label = "avatar-changing-smile"
    ) else remember { mutableFloatStateOf(0.22f) }

    // Mostly single blinks, with an occasional paired blink in a longer three-beat cycle.
    // The extra pause makes the pattern less metronomic without adding random state or work.
    val blink = if (motionEnabled) motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = blinkDuration * 3
                0f at 0
                // First relaxed blink.
                0f at blinkDuration - blinkLead
                0.82f at blinkDuration - blinkLead + 80
                1f at blinkDuration - blinkLead + 140
                0f at blinkDuration - blinkLead + 230
                // A second single blink, then a short double-blink flourish.
                0f at blinkDuration * 2 - blinkLead
                0.82f at blinkDuration * 2 - blinkLead + 80
                1f at blinkDuration * 2 - blinkLead + 140
                0f at blinkDuration * 2 - blinkLead + 230
                0f at blinkDuration * 2 - blinkLead + 360
                0.82f at blinkDuration * 2 - blinkLead + 440
                1f at blinkDuration * 2 - blinkLead + 500
                0f at blinkDuration * 2 - blinkLead + 590
                0f at blinkDuration * 3
            },
            initialStartOffset = StartOffset(nearerAvatarMotionPhaseMillis(avatar.id), StartOffsetType.FastForward)
        ),
        label = "avatar-natural-blink"
    ) else remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .graphicsLayer {
                scaleX = breathing.value
                scaleY = breathing.value
                rotationZ = sway.value
            }
    ) {
        NeaRerVectorAvatarPortrait(
            avatar = avatar,
            modifier = Modifier.fillMaxSize(),
            gazeX = { gazeX.value },
            gazeY = { gazeY.value },
            smile = { expression.value },
            blink = { blink.value },
            glint = { eyeGlint.value }
        )
        // Lightweight eyelid pass: no extra bitmaps, network calls, or animation library.
        // Coordinates are normalized to the face crop and stay clipped to the portrait.
        if (motionEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Cache the size-dependent eyelid path; animated values are read only
                    // in the draw callback so each frame avoids rebuilding the composition tree.
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val lidLine = Path().apply {
                            moveTo(w * 0.315f, h * 0.462f)
                            quadraticTo(w * 0.365f, h * 0.480f, w * 0.415f, h * 0.462f)
                            moveTo(w * 0.585f, h * 0.462f)
                            quadraticTo(w * 0.635f, h * 0.480f, w * 0.685f, h * 0.462f)
                        }
                        onDrawBehind {
                            val amount = blink.value.coerceIn(0f, 1f)
                            // Warmth remains a restrained overlay on the existing smile artwork.
                            val warmth = cheekGlow.value
                            drawOval(
                                color = Color(0xFFE98B83).copy(alpha = warmth),
                                topLeft = Offset(w * 0.235f, h * 0.535f),
                                size = Size(w * 0.15f, h * 0.055f)
                            )
                            drawOval(
                                color = Color(0xFFE98B83).copy(alpha = warmth),
                                topLeft = Offset(w * 0.615f, h * 0.535f),
                                size = Size(w * 0.15f, h * 0.055f)
                            )
                            if (amount > 0.02f) {
                                // The eye geometry itself closes below; this fine curved lid
                                // line completes the closed-eye expression without a flat overlay.
                                drawPath(
                                    lidLine,
                                    color = Color(0xFF49352F).copy(alpha = amount * 0.88f),
                                    style = Stroke(width = w * 0.009f)
                                )
                            }
                        }
                    }
            )
        }
    }
}

/**
 * Resolution-independent portrait artwork. Every feature is drawn as vector geometry
 * at the actual display size, avoiding the soft/pixelated look of the old bitmap atlas.
 */
@Composable
private fun NeaRerVectorAvatarPortrait(
    avatar: NeaRerAvatarChoice,
    modifier: Modifier = Modifier,
    gazeX: () -> Float = { 0f },
    gazeY: () -> Float = { 0f },
    smile: () -> Float = { 0.5f },
    blink: () -> Float = { 0f },
    glint: () -> Float = { 0f }
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Read animated values in the draw phase, not composition, to avoid rebuilding
        // the onboarding/profile UI on every animation frame.
        val blinkAmount = blink().coerceIn(0f, 1f)
        // Close the eye aperture completely at the blink peak; gaze settles as the lids meet.
        val eyeOpening = nearerAvatarEyeOpening(blinkAmount)
        val gazeOffsetX = gazeX().coerceIn(-0.014f, 0.014f) * eyeOpening
        val gazeOffsetY = gazeY().coerceIn(-0.008f, 0.008f) * eyeOpening
        val smileAmount = smile().coerceIn(0f, 1f)
        val glintOffset = glint().coerceIn(-0.012f, 0.012f)
        fun p(x: Float, y: Float) = Offset(w * x, h * y)
        val background = Brush.linearGradient(
            colors = listOf(avatar.tint.copy(alpha = 0.98f), avatar.tint.copy(alpha = 0.72f), Color(0xFF10233B)),
            start = p(0f, 0f), end = p(1f, 1f)
        )
        drawRect(background)
        drawCircle(Color.White.copy(alpha = 0.10f), w * 0.43f, p(0.5f, 0.48f))
        // Neck and shoulders.
        drawRoundRect(avatar.skin.copy(red = (avatar.skin.red * 0.88f), green = (avatar.skin.green * 0.88f), blue = (avatar.skin.blue * 0.88f)),
            p(0.405f, 0.665f), Size(w * 0.19f, h * 0.20f), CornerRadius(w * 0.045f))
        val shirt = Path().apply {
            moveTo(w * 0.12f, h)
            quadraticTo(w * 0.16f, h * 0.76f, w * 0.39f, h * 0.78f)
            lineTo(w * 0.61f, h * 0.78f)
            quadraticTo(w * 0.84f, h * 0.76f, w * 0.88f, h)
            close()
        }
        drawPath(shirt, Brush.verticalGradient(listOf(avatar.outfit.copy(red = (avatar.outfit.red * 1.12f).coerceAtMost(1f)), avatar.outfit, avatar.outfit.copy(alpha = 0.78f)), 0f, h))
        val collar = Path().apply {
            moveTo(w * 0.39f, h * 0.79f)
            lineTo(w * 0.50f, h * 0.90f)
            lineTo(w * 0.61f, h * 0.79f)
        }
        drawPath(collar, Color(0xFF10233B).copy(alpha = 0.22f), style = Stroke(w * 0.012f))
        drawLine(Color.White.copy(alpha = 0.18f), p(0.20f, 0.91f), p(0.80f, 0.91f), w * 0.008f)
        // Ears with softly shaded inner folds.
        drawOval(avatar.skin.copy(red = (avatar.skin.red * 0.94f)), p(0.205f, 0.405f), Size(w * 0.13f, h * 0.20f))
        drawOval(avatar.skin.copy(red = (avatar.skin.red * 0.94f)), p(0.665f, 0.405f), Size(w * 0.13f, h * 0.20f))
        drawArc(Color(0xFF754D43).copy(alpha = 0.34f), 205f, 130f, false, p(0.225f, 0.445f), Size(w * 0.07f, h * 0.105f), style = Stroke(w * 0.009f))
        drawArc(Color(0xFF754D43).copy(alpha = 0.34f), 205f, 130f, false, p(0.705f, 0.445f), Size(w * 0.07f, h * 0.105f), style = Stroke(w * 0.009f))
        val face = Path().apply {
            when (avatar.faceShape % 4) {
                0 -> {
                    moveTo(w * 0.27f, h * 0.29f)
                    quadraticTo(w * 0.50f, h * 0.17f, w * 0.73f, h * 0.29f)
                    lineTo(w * 0.70f, h * 0.59f)
                    quadraticTo(w * 0.66f, h * 0.75f, w * 0.50f, h * 0.77f)
                    quadraticTo(w * 0.34f, h * 0.75f, w * 0.30f, h * 0.59f)
                }
                1 -> {
                    moveTo(w * 0.25f, h * 0.31f)
                    quadraticTo(w * 0.50f, h * 0.15f, w * 0.75f, h * 0.31f)
                    quadraticTo(w * 0.78f, h * 0.58f, w * 0.65f, h * 0.73f)
                    quadraticTo(w * 0.50f, h * 0.82f, w * 0.35f, h * 0.73f)
                    quadraticTo(w * 0.22f, h * 0.58f, w * 0.25f, h * 0.31f)
                }
                2 -> {
                    moveTo(w * 0.29f, h * 0.27f)
                    quadraticTo(w * 0.50f, h * 0.19f, w * 0.71f, h * 0.27f)
                    lineTo(w * 0.75f, h * 0.56f)
                    quadraticTo(w * 0.70f, h * 0.73f, w * 0.50f, h * 0.75f)
                    quadraticTo(w * 0.30f, h * 0.73f, w * 0.25f, h * 0.56f)
                }
                else -> {
                    moveTo(w * 0.26f, h * 0.30f)
                    quadraticTo(w * 0.50f, h * 0.14f, w * 0.74f, h * 0.30f)
                    quadraticTo(w * 0.77f, h * 0.54f, w * 0.68f, h * 0.68f)
                    quadraticTo(w * 0.50f, h * 0.80f, w * 0.32f, h * 0.68f)
                    quadraticTo(w * 0.23f, h * 0.54f, w * 0.26f, h * 0.30f)
                }
            }
            close()
        }
        drawPath(face, Brush.linearGradient(listOf(avatar.skin.copy(red = (avatar.skin.red * 1.08f).coerceAtMost(1f)), avatar.skin, avatar.skin.copy(red = (avatar.skin.red * 0.82f))), p(0.25f, 0.25f), p(0.75f, 0.78f)))
        // Hair silhouette and individual curved locks.
        val hairTop = Path().apply {
            when (avatar.hairStyle % 8) {
                0 -> {
                    moveTo(w * 0.19f, h * 0.45f)
                    quadraticTo(w * 0.12f, h * 0.09f, w * 0.50f, h * 0.10f)
                    quadraticTo(w * 0.88f, h * 0.09f, w * 0.81f, h * 0.45f)
                    quadraticTo(w * 0.72f, h * 0.29f, w * 0.50f, h * 0.28f)
                    quadraticTo(w * 0.29f, h * 0.28f, w * 0.19f, h * 0.45f)
                }
                1 -> {
                    moveTo(w * 0.18f, h * 0.47f)
                    quadraticTo(w * 0.12f, h * 0.14f, w * 0.49f, h * 0.11f)
                    quadraticTo(w * 0.84f, h * 0.11f, w * 0.82f, h * 0.43f)
                    lineTo(w * 0.73f, h * 0.36f)
                    quadraticTo(w * 0.48f, h * 0.24f, w * 0.27f, h * 0.39f)
                }
                2 -> {
                    moveTo(w * 0.16f, h * 0.48f)
                    quadraticTo(w * 0.10f, h * 0.08f, w * 0.50f, h * 0.09f)
                    quadraticTo(w * 0.91f, h * 0.08f, w * 0.84f, h * 0.48f)
                    quadraticTo(w * 0.50f, h * 0.30f, w * 0.16f, h * 0.48f)
                }
                3 -> {
                    moveTo(w * 0.20f, h * 0.46f)
                    quadraticTo(w * 0.17f, h * 0.12f, w * 0.53f, h * 0.13f)
                    quadraticTo(w * 0.84f, h * 0.13f, w * 0.80f, h * 0.45f)
                    quadraticTo(w * 0.64f, h * 0.30f, w * 0.48f, h * 0.34f)
                    quadraticTo(w * 0.32f, h * 0.29f, w * 0.20f, h * 0.46f)
                }
                4, 5 -> {
                    moveTo(w * 0.17f, h * 0.48f)
                    quadraticTo(w * 0.14f, h * 0.10f, w * 0.50f, h * 0.10f)
                    quadraticTo(w * 0.86f, h * 0.10f, w * 0.83f, h * 0.48f)
                    lineTo(w * 0.78f, h * 0.83f)
                    quadraticTo(w * 0.68f, h * 0.88f, w * 0.68f, h * 0.54f)
                    quadraticTo(w * 0.50f, h * 0.29f, w * 0.30f, h * 0.54f)
                    lineTo(w * 0.30f, h * 0.88f)
                    quadraticTo(w * 0.18f, h * 0.84f, w * 0.17f, h * 0.48f)
                }
                else -> {
                    moveTo(w * 0.17f, h * 0.45f)
                    quadraticTo(w * 0.12f, h * 0.10f, w * 0.50f, h * 0.11f)
                    quadraticTo(w * 0.88f, h * 0.10f, w * 0.83f, h * 0.45f)
                    quadraticTo(w * 0.50f, h * 0.28f, w * 0.17f, h * 0.45f)
                }
            }
            close()
        }
        val hairBrush = Brush.verticalGradient(
            listOf(avatar.hair.copy(red = (avatar.hair.red * 1.22f).coerceAtMost(1f)), avatar.hair),
            0f, h * 0.88f
        )
        drawPath(hairTop, hairBrush)
        // Keep texture and style details strictly inside the hair silhouette.
        clipPath(hairTop) {
            val strandCount = 7 + (avatar.hairStyle % 4) * 3
            for (i in 0 until strandCount) {
                val x = 0.23f + i * (0.54f / (strandCount - 1))
                drawLine(
                    color = Color.White.copy(alpha = 0.10f),
                    start = p(x, 0.17f + (i % 3) * 0.018f),
                    end = p(x + 0.018f, 0.29f + (i % 2) * 0.025f),
                    strokeWidth = w * 0.006f
                )
            }
            when (avatar.hairStyle % 8) {
                1, 5 -> {
                    // Fine braid/loc detailing along the hairline.
                    for (i in 0..7) {
                        val x = 0.24f + i * 0.075f
                        drawLine(avatar.hair.copy(alpha = 0.72f), p(x, 0.18f), p(x + 0.035f, 0.30f), w * 0.014f)
                    }
                }
                2 -> {
                    // Soft curl texture for a rounded natural style.
                    for (i in 0..10) {
                        val angle = i * (Math.PI.toFloat() * 2f / 11f)
                        drawCircle(avatar.hair.copy(red = (avatar.hair.red * 1.16f).coerceAtMost(1f)), w * 0.035f,
                            p(0.50f + kotlin.math.cos(angle) * 0.30f, 0.19f + kotlin.math.sin(angle) * 0.07f))
                    }
                }
                3, 7 -> {
                    // Side-swept fringe.
                    val fringe = Path().apply {
                        moveTo(w * 0.22f, h * 0.34f)
                        quadraticTo(w * 0.42f, h * 0.18f, w * 0.78f, h * 0.31f)
                        quadraticTo(w * 0.62f, h * 0.34f, w * 0.43f, h * 0.36f)
                        close()
                    }
                    drawPath(fringe, avatar.hair)
                }
                6 -> {
                    drawCircle(avatar.hair, w * 0.105f, p(0.50f, 0.105f))
                    drawCircle(avatar.hair.copy(alpha = 0.75f), w * 0.07f, p(0.50f, 0.105f))
                }
            }
        }
        // Each portrait has its own gentle eye and brow character, while all expressions
        // remain open, calm and welcoming at small avatar sizes.
        val irisColor = when (avatar.id) {
            "aurora" -> Color(0xFF80533F)
            "spark" -> Color(0xFF56372F)
            "wave" -> Color(0xFF967044)
            "sun" -> Color(0xFF684332)
            "orbit" -> Color(0xFF8B5B3D)
            "bloom" -> Color(0xFF765044)
            "leaf" -> Color(0xFF694A36)
            else -> Color(0xFF94643E)
        }
        for (x in listOf(0.365f, 0.635f)) {
            val brow = Path().apply {
                moveTo(w * (x - 0.052f), h * 0.405f)
                quadraticTo(
                    w * x,
                    h * ((if (avatar.eyeShape % 3 == 2) 0.379f else if (avatar.eyeShape % 3 == 1) 0.386f else 0.383f) - smileAmount * 0.006f),
                    w * (x + 0.052f),
                    h * 0.405f
                )
            }
            drawPath(brow, avatar.hair.copy(alpha = 0.70f), style = Stroke(width = w * 0.009f))
            // A smile gently narrows the eyes, linking two facial features into one
            // expression instead of animating the mouth in isolation.
            val eyeRelaxation = (1f - smileAmount.coerceIn(0f, 1f) * 0.12f).coerceIn(0.88f, 1f)
            val eyeCenterY = 0.461f
            val eyeHalfHeight = 0.029f * eyeRelaxation * eyeOpening
            val eyeTop = eyeCenterY - eyeHalfHeight
            val eyeBottom = eyeCenterY + eyeHalfHeight
            val eyeWhite = Path().apply {
                when (avatar.eyeShape % 3) {
                    0 -> addOval(androidx.compose.ui.geometry.Rect(w * (x - 0.046f), h * eyeTop, w * (x + 0.046f), h * eyeBottom))
                    1 -> {
                        moveTo(w * (x - 0.049f), h * eyeCenterY)
                        quadraticTo(
                            w * x,
                            h * (eyeTop - nearerAvatarEyeContourOffset(0.014f, blinkAmount)),
                            w * (x + 0.049f),
                            h * eyeCenterY
                        )
                        quadraticTo(
                            w * x,
                            h * (eyeBottom + nearerAvatarEyeContourOffset(0.010f, blinkAmount)),
                            w * (x - 0.049f),
                            h * eyeCenterY
                        )
                        close()
                    }
                    else -> addOval(androidx.compose.ui.geometry.Rect(w * (x - 0.041f), h * (eyeTop - 0.004f), w * (x + 0.041f), h * (eyeBottom + 0.004f)))
                }
            }
            drawPath(eyeWhite, Color(0xFFFFF8F0))
            val irisWidth = if (avatar.eyeShape % 3 == 2) 0.038f else 0.041f
            val irisTop = 0.4615f - 0.0235f * eyeOpening + gazeOffsetY
            drawOval(irisColor.copy(red = (irisColor.red * 0.88f).coerceAtLeast(0f)), p(x - irisWidth / 2f + gazeOffsetX, irisTop), Size(w * irisWidth, h * 0.047f * eyeOpening))
            drawOval(irisColor, p(x - irisWidth * 0.39f + gazeOffsetX, irisTop + h * 0.002f * eyeOpening), Size(w * irisWidth * 0.78f, h * 0.043f * eyeOpening))
            drawOval(Color(0xFF30252A), p(x - 0.0105f + gazeOffsetX, 0.461f - 0.019f * eyeOpening + gazeOffsetY), Size(w * 0.021f, h * 0.036f * eyeOpening))
            // Catchlights live inside the eye geometry, so they follow gaze and disappear
            // completely at full closure instead of floating over a closed eyelid.
            drawCircle(Color.White.copy(alpha = 0.98f * eyeOpening), w * 0.010f * eyeOpening, p(x - 0.010f + gazeOffsetX + glintOffset, 0.461f - 0.014f * eyeOpening + gazeOffsetY))
            drawCircle(Color.White.copy(alpha = 0.58f * eyeOpening), w * 0.004f * eyeOpening, p(x + 0.013f + gazeOffsetX + glintOffset, 0.461f + 0.002f * eyeOpening + gazeOffsetY))
            drawArc(avatar.hair.copy(alpha = 0.20f), 190f, 160f, false,
                p(x - 0.048f, 0.427f), Size(w * 0.096f, h * 0.064f), style = Stroke(width = w * 0.004f))
        }
        // A delicate nose, softly blended cheeks and a small relaxed smile.
        drawLine(Color(0xFF805A4B).copy(alpha = 0.19f), p(0.505f, 0.478f), p(0.495f, 0.542f), w * 0.008f)
        drawArc(Color(0xFF805A4B).copy(alpha = 0.32f), 15f, 150f, false, p(0.466f, 0.535f), Size(w * 0.068f, h * 0.032f), style = Stroke(w * 0.007f))
        drawCircle(Color(0xFF805A4B).copy(alpha = 0.24f), w * 0.005f, p(0.475f, 0.565f))
        drawCircle(Color(0xFF805A4B).copy(alpha = 0.24f), w * 0.005f, p(0.525f, 0.565f))
        drawOval(Color(0xFFFFA39A).copy(alpha = 0.13f), p(0.285f, 0.548f), Size(w * 0.12f, h * 0.075f))
        drawOval(Color(0xFFFFA39A).copy(alpha = 0.13f), p(0.595f, 0.548f), Size(w * 0.12f, h * 0.075f))
        drawCircle(Color(0xFFE98B83).copy(alpha = 0.19f), w * 0.045f, p(0.34f, 0.57f))
        drawCircle(Color(0xFFE98B83).copy(alpha = 0.19f), w * 0.045f, p(0.66f, 0.57f))
        // A consistent closed, rounded smile; only its curve changes slightly over time.
        val smileDepth = 0.029f + smileAmount * 0.014f
        val smile = Path().apply {
            moveTo(w * 0.414f, h * 0.626f)
            quadraticTo(w * 0.50f, h * (0.626f + smileDepth), w * 0.586f, h * 0.626f)
            quadraticTo(w * 0.50f, h * (0.640f + smileAmount * 0.009f), w * 0.414f, h * 0.626f)
            close()
        }
        drawPath(smile, Color(0xFF985C58).copy(alpha = 0.78f))
        drawCircle(Color(0xFF985C58).copy(alpha = 0.35f), w * 0.0045f, p(0.414f, 0.626f))
        drawCircle(Color(0xFF985C58).copy(alpha = 0.35f), w * 0.0045f, p(0.586f, 0.626f))
        val softTeeth = Path().apply {
            moveTo(w * 0.444f, h * 0.628f)
            quadraticTo(w * 0.50f, h * 0.640f, w * 0.556f, h * 0.628f)
            quadraticTo(w * 0.50f, h * 0.635f, w * 0.444f, h * 0.628f)
            close()
        }
        drawPath(softTeeth, Color(0xFFFFF0E4).copy(alpha = 0.42f + smileAmount * 0.20f))
        // Soft cheek and forehead highlights add dimension without a plastic 3D effect.
        drawOval(Color.White.copy(alpha = 0.12f), p(0.31f, 0.31f), Size(w * 0.10f, h * 0.19f))
        // Small identity details stay understated so the face remains the focus.
        if (avatar.id == "wave" || avatar.id == "leaf") {
            val freckle = avatar.hair.copy(alpha = 0.22f)
            for (side in listOf(0, 1)) {
                val baseX = if (side == 0) 0.365f else 0.635f
                for (dot in 0..2) {
                    drawCircle(freckle, w * 0.0035f, p(baseX + (dot - 1) * 0.018f, 0.574f + (dot % 2) * 0.012f))
                }
            }
        }
        when (avatar.accessory % 4) {
            0 -> {
                // Soft rounded glasses with a light bridge, never heavy dark blocks.
                val frame = Color(0xFF39485A).copy(alpha = 0.82f)
                for (x in listOf(0.365f, 0.635f)) {
                    drawRoundRect(frame, p(x - 0.078f, 0.418f), Size(w * 0.156f, h * 0.088f), CornerRadius(w * 0.040f), style = Stroke(width = w * 0.010f))
                }
                drawLine(frame, p(0.443f, 0.458f), p(0.557f, 0.458f), w * 0.009f)
            }
            1 -> {
                // A tiny warm hair clip adds personality without crowding the eyes.
                drawRoundRect(avatar.tint.copy(alpha = 0.96f), p(0.705f, 0.235f), Size(w * 0.085f, h * 0.035f), CornerRadius(w * 0.018f))
                drawCircle(Color(0xFFFFD84D), w * 0.010f, p(0.747f, 0.252f))
            }
            2 -> {
                // A slim gold headband follows the hairline.
                val band = Path().apply {
                    moveTo(w * 0.23f, h * 0.30f)
                    quadraticTo(w * 0.50f, h * 0.16f, w * 0.77f, h * 0.30f)
                }
                drawPath(band, Color(0xFFFFD84D).copy(alpha = 0.92f), style = Stroke(width = w * 0.018f))
            }
            else -> {
                // Small matching earrings are visible but remain secondary to the face.
                drawCircle(Color(0xFFFFD84D), w * 0.018f, p(0.245f, 0.585f))
                drawCircle(Color(0xFFFFD84D), w * 0.018f, p(0.755f, 0.585f))
                drawCircle(Color.White.copy(alpha = 0.62f), w * 0.006f, p(0.240f, 0.580f))
                drawCircle(Color.White.copy(alpha = 0.62f), w * 0.006f, p(0.750f, 0.580f))
            }
        }
    }
}

internal data class NeaRerOnboardingQuestion(
    val id: String,
    val prompt: String,
    val options: List<String>,
    val emoji: String
)

internal data class NeaRerOnboardingPosition(val page: Int, val questionIndex: Int)

internal fun moveNeaRerOnboardingBack(position: NeaRerOnboardingPosition): NeaRerOnboardingPosition =
    if (position.page == 2 && position.questionIndex > 0) {
        position.copy(questionIndex = position.questionIndex - 1)
    } else if (position.page > 0) {
        position.copy(page = position.page - 1)
    } else {
        position
    }

internal fun moveNeaRerOnboardingNext(
    position: NeaRerOnboardingPosition,
    questionCount: Int
): NeaRerOnboardingPosition = when {
    position.page == 2 && position.questionIndex < questionCount - 1 ->
        position.copy(questionIndex = position.questionIndex + 1)
    position.page < 5 -> position.copy(page = position.page + 1)
    else -> position
}

internal fun skipNeaRerOnboardingQuestion(
    position: NeaRerOnboardingPosition,
    questionCount: Int
): NeaRerOnboardingPosition = if (position.questionIndex < questionCount - 1) {
    position.copy(questionIndex = position.questionIndex + 1)
} else {
    position.copy(page = 3)
}

internal fun skipAllNeaRerOnboardingQuestions(position: NeaRerOnboardingPosition): NeaRerOnboardingPosition =
    position.copy(page = 3)

internal fun normalizeNeaRerDisplayName(rawName: String): String =
    rawName.trim().replace(Regex("[\\r\\n|]"), " ").replace(Regex("\\s+"), " ").take(24)

internal fun updateNeaRerOnboardingSelection(
    questionId: String,
    selectedOptions: Set<String>,
    option: String
): Set<String> = if (questionId == "interests") {
    if (option in selectedOptions) selectedOptions - option else selectedOptions + option
} else {
    if (option in selectedOptions) emptySet() else setOf(option)
}

internal val NeaRerOnboardingQuestions = listOf(
    NeaRerOnboardingQuestion("personality", "Which words feel like you?", listOf("Calm", "Adventurous", "Creative", "Funny", "Thoughtful", "A little of everything"), "😊"),
    NeaRerOnboardingQuestion("reason", "What would you love to do here?", listOf("Chat with friends", "Share files", "Meet people", "Join groups", "Play games", "A bit of everything"), "💬"),
    NeaRerOnboardingQuestion("interests", "What do you enjoy?", listOf("Music", "Technology", "Sports", "Art", "Learning", "Movies"), "🎨"),
    NeaRerOnboardingQuestion("values", "What matters most to you?", listOf("Privacy", "Real friendship", "Creativity", "Community", "Freedom", "Keeping things simple"), "💛"),
    NeaRerOnboardingQuestion("free_time", "What do you like doing in your free time?", listOf("Listening to music", "Reading", "Gaming", "Creating things", "Exploring", "Relaxing"), "🌟"),
    NeaRerOnboardingQuestion("welcome", "How should NeaRer feel when you use it?", listOf("Warm and friendly", "Simple and quiet", "Fun and lively", "Surprise me"), "👋")
)


@Composable
internal fun NeaRerOnboarding(
    publicId: String,
    onComplete: (String, String, Uri?, Map<String, String>, String?) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var idCopied by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(0) }
    var questionIndex by remember { mutableIntStateOf(0) }
    BackHandler(enabled = page > 0) {
        val previous = moveNeaRerOnboardingBack(NeaRerOnboardingPosition(page, questionIndex))
        page = previous.page
        questionIndex = previous.questionIndex
    }
    var displayName by remember { mutableStateOf("") }
    var optionalPhoneNumber by remember { mutableStateOf("") }
    var avatarId by remember { mutableStateOf("orbit") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    val answers = remember { mutableStateMapOf<String, String>() }
    var permissionSummary by remember { mutableStateOf("You can choose what to allow. You can change permissions later in Android settings.") }
    val setupPermissionsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        val granted = results.count { it.value }
        val total = results.size
        permissionSummary = when {
            total == 0 -> "Your phone does not need any extra setup permissions right now."
            granted == total -> "Great — the requested Share and nearby permissions are enabled."
            granted > 0 -> "$granted of $total permissions were allowed. You can enable the others later in Android settings."
            else -> "No permissions were allowed. You can still finish setup and grant them later when you use Share."
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            photoUri = uri
        }
    }
    val photoBitmap by produceState<Bitmap?>(initialValue = null, photoUri) {
        value = photoUri?.let { uri ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, bounds)
                    }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                    var sample = 1
                    while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, options)
                    }
                }.getOrNull()
            }
        }
    }
    val selectedPhotoBitmap = photoBitmap
    val pages = listOf("Welcome", "Your name", "A little about you", "Your look", "Your NeaRer ID", "Permissions")
    val cleanName = normalizeNeaRerDisplayName(displayName)
    val canContinue = page != 1 || cleanName.isNotBlank()

    Surface(modifier = Modifier.fillMaxSize(), color = NeaRerPalette.Midnight) {
        // Android's native sans-serif (Roboto on Android) keeps the clean, familiar reading feel.
        CompositionLocalProvider(LocalTextStyle provides NeaRerTypography.Body) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.nearer_logo),
                        contentDescription = "NeaRer",
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                    )
                    Text(
                        text = buildAnnotatedString {
                            append("Nea")
                            withStyle(SpanStyle(color = Color(0xFFFFD12D))) { append("R") }
                            append("er")
                        },
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp
                    )
                }
                Surface(color = Color(0xFF1B304B), shape = RoundedCornerShape(50), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF334A67))) {
                    Text("One app. Many things.", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = Color(0xFFD4DFEC), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.15.sp)
                }
            }
            Spacer(Modifier.height(26.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFF14263D),
                shape = RoundedCornerShape(22.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2B4059))
            ) {
                Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Getting started", color = Color(0xFFDCE7F5), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("${page + 1} of ${pages.size}", color = Color(0xFFFFD45A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        pages.forEachIndexed { index, _ ->
                            Box(modifier = Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if (index <= page) Color(0xFFFFD12D) else Color(0xFF30435B)))
                        }
                    }
                }
            }
            Spacer(Modifier.height(25.dp))
            Text(
                when (page) {
                    0 -> "Hey there! 👋 Welcome to NeaRer."
                    1 -> "What should we call you? 😊"
                    2 -> "Tell us a little about you 💛"
                    3 -> "Let’s add your look! 🎨"
                    4 -> "You’re all set! 🎉"
                    else -> "Let’s get your phone ready 💛"
                },
                color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 33.sp, letterSpacing = (-0.65).sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                when (page) {
                    0 -> "Chat, share, learn and have fun with your friends — even offline."
                    1 -> "Your friends will see this name. You can change it later."
                    2 -> "There are no wrong answers. Choose what you like, or skip. 😊"
                    3 -> "Pick a face or add your photo. You can do this later."
                    4 -> "Here’s your NeaRer ID! It helps people find you nearby."
                    else -> "Set up NeaRer to show your photos, videos and music, and find nearby phones. You choose what to allow."
                },
                color = Color(0xFFB8C7D9), fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 20.sp
            )
            Spacer(Modifier.height(28.dp))

            when (page) {
                0 -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(Color(0xFF1B3554), Color(0xFF13243A), Color(0xFF1B2D45)))).border(1.dp, Color(0xFF38516E), RoundedCornerShape(28.dp)).padding(vertical = 26.dp, horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Image(painterResource(R.drawable.nearer_logo), contentDescription = "NeaRer logo", modifier = Modifier.size(82.dp).clip(RoundedCornerShape(22.dp)))
                            Text(
                                text = buildAnnotatedString {
                                    append("Nea")
                                    withStyle(SpanStyle(color = Color(0xFFFFD12D))) { append("R") }
                                    append("er")
                                },
                                color = Color.White,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.7).sp
                            )
                            NeaRerWelcomeArtwork()
                            Text("YOUR PEOPLE. YOUR WORLD.", color = Color(0xFFFFD45A), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                            Text("Chat, share, play and find new things — all in one place.", color = Color(0xFFD7E1EE), fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
                            Surface(color = Color(0xFF10243A), shape = RoundedCornerShape(50), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF344D69))) {
                                Text("WORKS ONLINE & OFFLINE", modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp), color = Color(0xFFB9CBE1), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.35.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
                1 -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF172A43),
                        shape = RoundedCornerShape(24.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF304762))
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                            Text("YOUR PROFILE", color = Color(0xFFFFD12D), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                            Text("What name should we show?", color = Color(0xFFDCE7F5), fontSize = 13.sp, lineHeight = 19.sp)
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it.take(24) },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                singleLine = true,
                                label = { Text("Your name") },
                                placeholder = { Text("e.g. Gift, Daniel, Zee…") },
                                supportingText = {
                                    Text(
                                        "${cleanName.length}/24",
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.End,
                                        color = Color(0xFF9FB2CC)
                                    )
                                },
                                shape = RoundedCornerShape(16.dp)
                            )
                            OutlinedTextField(
                                value = optionalPhoneNumber,
                                onValueChange = { value -> optionalPhoneNumber = value.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' || it == '(' || it == ')' }.take(24) },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                label = { Text("Phone number (optional)") },
                                placeholder = { Text("e.g. +234 800 000 0000") },
                                shape = RoundedCornerShape(16.dp)
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = Color(0xFF102239),
                                shape = RoundedCornerShape(14.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2B435E))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    Text("🔒", fontSize = 16.sp)
                                    Text(
                                        "You do not need to add your phone number. Your NeaRer ID is what people use to find you. Your number stays private on this phone.",
                                        color = Color(0xFFB9CBE1),
                                        fontSize = 11.sp,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    }
                }
                2 -> {
                    val question = NeaRerOnboardingQuestions[questionIndex]
                    val selectedOptions = answers[question.id].orEmpty().split(" | ").filter { it.isNotBlank() }.toSet()
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                            NeaRerOnboardingQuestions.forEachIndexed { index, _ ->
                                Box(modifier = Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (index <= questionIndex) Color(0xFFFFD12D) else Color(0xFF30435C)))
                            }
                        }
                        Surface(color = Color(0xFF172A43), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text("${question.emoji}", fontSize = 34.sp)
                                Text("QUESTION ${questionIndex + 1} OF ${NeaRerOnboardingQuestions.size}", color = Color(0xFFFFD12D), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                                Text(question.prompt, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                                Text(if (question.id == "interests") "Pick as many as you like." else "Choose one answer.", color = Color(0xFFB9CBE1), fontSize = 12.sp)
                                Text("No rush. You can skip this. 💛", color = Color(0xFF8195AF), fontSize = 11.sp)
                                question.options.chunked(2).forEach { optionRow ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                                        optionRow.forEach { option ->
                                            val isSelected = option in selectedOptions
                                            Row(
                                                modifier = Modifier.weight(1f)
                                                    .height(54.dp)
                                                    .clip(RoundedCornerShape(15.dp))
                                                    .background(if (isSelected) Color(0xFF493D24) else Color(0xFF1A2B42))
                                                    .border(1.dp, if (isSelected) Color(0xFFFFD12D) else Color(0xFF304762), RoundedCornerShape(15.dp))
                                                    .semantics { selected = isSelected }
                                                    .clickable(role = Role.Button) {
                                                        val updated = updateNeaRerOnboardingSelection(question.id, selectedOptions, option)
                                                        if (updated.isEmpty()) answers.remove(question.id)
                                                        else answers[question.id] = updated.joinToString(" | ")
                                                    }
                                                    .padding(horizontal = 11.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    option,
                                                    modifier = Modifier.weight(1f),
                                                    color = if (isSelected) Color(0xFFFFE39A) else Color(0xFFDCE7F5),
                                                    fontSize = 12.sp,
                                                    lineHeight = 16.sp,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                                )
                                                if (isSelected) {
                                                    Box(
                                                        modifier = Modifier.padding(start = 5.dp).size(19.dp).clip(CircleShape).background(Color(0xFFFFD12D)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text("✓", color = Color(0xFF17263A), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                                    }
                                                }
                                            }
                                        }
                                        if (optionRow.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        Text("There are no wrong answers. This helps make NeaRer feel more like you. 💛", color = Color(0xFFB9CBE1), fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                }
                3 -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF203B5D), Color(0xFF14263D), Color(0xFF1A2D47))))
                            .border(1.dp, Color(0xFF405A78), RoundedCornerShape(26.dp))
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(158.dp).clip(CircleShape)
                                .background(Brush.radialGradient(listOf(Color(0xFF456789), Color(0xFF1B304A), Color(0xFF14243A))))
                                .border(1.5.dp, Color(0x88FFD12D), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selectedPhotoBitmap != null) {
                                Image(
                                    selectedPhotoBitmap.asImageBitmap(),
                                    contentDescription = "Your chosen profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(142.dp).clip(CircleShape)
                                )
                            } else {
                                NeaRerAvatarBadge(avatarId, Modifier.size(142.dp))
                            }
                        }
                        Text(
                            if (selectedPhotoBitmap != null) "Your photo is ready 💛" else "Meet your NeaRer avatar",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (selectedPhotoBitmap != null) "This photo will represent you on NeaRer."
                            else "Your avatar smiles, blinks and moves gently. It works offline, with no camera needed.",
                            color = Color(0xFFB9CBE1),
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("PICK YOUR AVATAR", color = Color(0xFF9FB2CC), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.0.sp)
                    Spacer(Modifier.height(12.dp))
                    NeaRerAvatarChoices.chunked(4).forEach { rowChoices ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            rowChoices.forEach { choice ->
                                val isSelected = avatarId == choice.id && photoUri == null
                                Column(
                                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                        .background(if (isSelected) Color(0xFF263D5B) else Color(0xFF17263A))
                                        .border(1.dp, if (isSelected) Color(0xFFFFD12D) else Color(0xFF2B3D55), RoundedCornerShape(16.dp))
                                        .semantics {
                                            selected = isSelected
                                            contentDescription = "${choice.label} avatar"
                                        }
                                        .clickable(role = Role.Button) { avatarId = choice.id; photoUri = null }
                                        .padding(vertical = 11.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(contentAlignment = Alignment.TopEnd) {
                                        NeaRerAvatarBadge(choice.id, Modifier.size(52.dp), animateMotion = nearerAvatarChoiceShouldAnimate(isSelected))
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier.padding(1.dp).size(17.dp).clip(CircleShape).background(Color(0xFFFFD12D)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("✓", color = Color(0xFF17263A), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(choice.label, color = if (isSelected) Color(0xFFFFE39A) else Color(0xFFDCE7F5), fontSize = 10.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Button(onClick = { photoPicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF244B78)), shape = RoundedCornerShape(14.dp)) { Text(if (photoUri == null) "Choose your photo 📷" else "Choose another photo") }
                    Text("No photo? That’s okay. You can change this later.", color = Color(0xFFB9CBE1), fontSize = 12.sp, textAlign = TextAlign.Center)
                }
                4 -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Color(0xFF203B5D), Color(0xFF13263E), Color(0xFF182D47)))).border(1.dp, Color(0xFF49617B), RoundedCornerShape(26.dp)).padding(vertical = 28.dp, horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (selectedPhotoBitmap != null) {
                                Image(selectedPhotoBitmap.asImageBitmap(), contentDescription = "Your profile photo", contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp).clip(CircleShape))
                            } else {
                                NeaRerAvatarBadge(avatarId, Modifier.size(64.dp))
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("✦ YOUR NEARER ID ✦", color = Color(0xFFFFD12D), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(cleanName.ifBlank { "NeaRer friend" }, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Surface(color = Color(0xFF0D1D30), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF8B7330))) {
                                Text(publicId.ifBlank { "Preparing your ID…" }, modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp), color = Color(0xFFFFD12D), fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("YOUR PERSONAL NEARER ID", color = Color(0xFFB9CBE1), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Your ID helps friends find you nearby. It is not your password.", color = Color(0xFF8195AF), fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 18.sp)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(publicId))
                            idCopied = true
                        },
                        enabled = publicId.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = if (idCopied) Color(0xFF245847) else Color(0xFF244B78)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Text(if (idCopied) "Copied to clipboard ✓" else "Copy my NeaRer ID", fontWeight = FontWeight.Bold)
                    }
                }
                else -> {
                    val mediaPermissions = listOf(FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC)
                        .flatMap { AndroidFileCatalog.mediaPermissionsFor(it).toList() }.distinct()
                    val nearbyPermissions = NearbyPermissionPolicy.runtimePermissions(Build.VERSION.SDK_INT).toTypedArray()
                    val requiredPermissions = (mediaPermissions.toList() + nearbyPermissions.toList()).distinct()
                    val missingPermissions = requiredPermissions.filter {
                        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF172A43)).border(1.dp, Color(0xFF304762), RoundedCornerShape(24.dp)).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("📁  YOUR PHOTOS, VIDEOS & MUSIC", color = Color(0xFFFFD12D), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Let NeaRer show your photos, videos and music in Share. Your phone will ask if you want to allow this.", color = Color(0xFFDCE7F5), fontSize = 13.sp, lineHeight = 19.sp)
                        Text("📡  NEARBY PHONES", color = Color(0xFFFFD12D), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Allow NeaRer to find nearby phones for offline sharing. Some phones may also ask you to allow Location.", color = Color(0xFFDCE7F5), fontSize = 13.sp, lineHeight = 19.sp)
                        Text("Choose documents and downloads when you need them. NeaRer cannot open all your files on its own.", color = Color(0xFF9FB2CC), fontSize = 11.sp, lineHeight = 16.sp)
                        Button(
                            onClick = {
                                if (missingPermissions.isEmpty()) {
                                    permissionSummary = "Share and nearby access are already allowed."
                                } else {
                                    setupPermissionsLauncher.launch(missingPermissions.toTypedArray())
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD12D), contentColor = Color(0xFF152238)),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text(if (missingPermissions.isEmpty()) "Already allowed ✓" else "Allow access") }
                        Text(permissionSummary, color = Color(0xFFB9CBE1), fontSize = 12.sp, lineHeight = 18.sp)
                        Text("You can skip this now. NeaRer will ask again when you need it.", color = Color(0xFF8195AF), fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (page > 0) {
                    Button(
                        onClick = {
                            val previous = moveNeaRerOnboardingBack(NeaRerOnboardingPosition(page, questionIndex))
                            page = previous.page
                            questionIndex = previous.questionIndex
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF26374D)),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Back") }
                }
                Button(
                    onClick = {
                        if (page == 5) {
                            onComplete(cleanName, avatarId, photoUri, answers.toMap(), optionalPhoneNumber.trim().ifBlank { null })
                        } else {
                            val next = moveNeaRerOnboardingNext(
                                NeaRerOnboardingPosition(page, questionIndex),
                                NeaRerOnboardingQuestions.size
                            )
                            page = next.page
                            questionIndex = next.questionIndex
                        }
                    },
                    enabled = canContinue,
                    modifier = Modifier.weight(if (page > 0) 1f else 1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD12D), contentColor = Color(0xFF152238)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (page == 5) "Go to Home  →" else if (page == 2 && questionIndex < NeaRerOnboardingQuestions.lastIndex) "Next question →" else if (page == 0) "Let’s get started 💛" else "Continue  →", fontWeight = FontWeight.Bold)
                }
            }
            if (page == 2) {
                Text("Skip this question", modifier = Modifier.padding(top = 10.dp).clickable(role = Role.Button) {
                    val next = skipNeaRerOnboardingQuestion(
                        NeaRerOnboardingPosition(page, questionIndex),
                        NeaRerOnboardingQuestions.size
                    )
                    page = next.page
                    questionIndex = next.questionIndex
                }, color = Color(0xFFB8C8DD), fontSize = 13.sp)
                Text("Skip all questions", modifier = Modifier.padding(top = 8.dp).clickable(role = Role.Button) {
                    val next = skipAllNeaRerOnboardingQuestions(NeaRerOnboardingPosition(page, questionIndex))
                    page = next.page
                    questionIndex = next.questionIndex
                }, color = Color(0xFFB8C8DD), fontSize = 13.sp)
            }
            if (page == 3) {
                Text("Skip for now", modifier = Modifier.padding(top = 14.dp).clickable(role = Role.Button) { photoUri = null; page = 4 }, color = Color(0xFFB8C8DD), fontSize = 13.sp)
            }
            Spacer(Modifier.height(20.dp))
            Text("Your profile stays on this phone. You can change it any time.", color = Color(0xFF8799B0), fontSize = 10.sp, textAlign = TextAlign.Center, lineHeight = 15.sp)
        }
        }
    }
}


@Composable
internal fun NeaRerProfileEditor(
    currentName: String,
    currentAvatarId: String,
    currentPhotoPath: String?,
    onSave: (String, String, Uri?, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var name by remember(currentName) { mutableStateOf(currentName) }
    var avatarId by remember(currentAvatarId) { mutableStateOf(currentAvatarId) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var removePhoto by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { photoUri = uri; removePhoto = false }
    }
    val preview by produceState<Bitmap?>(initialValue = null, photoUri, currentPhotoPath, removePhoto) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val selectedUri = photoUri
                val selectedPath = currentPhotoPath
                if (removePhoto || (selectedUri == null && selectedPath == null)) {
                    null
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    if (selectedUri != null) {
                        context.contentResolver.openInputStream(selectedUri)?.use {
                            BitmapFactory.decodeStream(it, null, bounds)
                        }
                    } else {
                        BitmapFactory.decodeFile(selectedPath, bounds)
                    }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                        null
                    } else {
                        var sample = 1
                        while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
                        val options = BitmapFactory.Options().apply {
                            inSampleSize = sample
                            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                        }
                        if (selectedUri != null) {
                            context.contentResolver.openInputStream(selectedUri)?.use {
                                BitmapFactory.decodeStream(it, null, options)
                            }
                        } else {
                            BitmapFactory.decodeFile(selectedPath, options)
                        }
                    }
                }
            }.getOrNull()
        }
    }
    val loadedPreview = preview
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF17263A),
        title = { Text("Your NeaRer profile", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(max = minOf(420.dp, maxHeight * 0.62f))
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                if (loadedPreview != null) {
                    Image(loadedPreview.asImageBitmap(), contentDescription = "Profile photo preview", modifier = Modifier.size(92.dp).clip(CircleShape))
                } else {
                    NeaRerAvatarBadge(avatarId, Modifier.size(92.dp))
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(24) },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true,
                    label = { Text("Display name") },
                    supportingText = {
                        Text(
                            "${name.length}/24",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End,
                            color = Color(0xFF9FB2CC)
                        )
                    }
                )
                Text("YOUR AVATAR", color = Color(0xFFFFD12D), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                NeaRerAvatarChoices.chunked(4).forEach { choices ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        choices.forEach { choice ->
                            val isSelected = avatarId == choice.id && photoUri == null && (removePhoto || currentPhotoPath == null)
                            Column(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) Color(0xFF263D5B) else Color(0xFF203047))
                                    .border(1.dp, if (isSelected) Color(0xFFFFD12D) else Color(0xFF344A64), RoundedCornerShape(14.dp))
                                    .semantics { selected = isSelected }
                                    .clickable(role = Role.Button) { avatarId = choice.id; photoUri = null; removePhoto = true }
                                    .padding(vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    NeaRerAvatarBadge(choice.id, Modifier.size(46.dp), animateMotion = nearerAvatarChoiceShouldAnimate(isSelected))
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier.padding(1.dp).size(16.dp).clip(CircleShape).background(Color(0xFFFFD12D)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("✓", color = Color(0xFF17263A), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(choice.label, color = if (isSelected) Color(0xFFFFE39A) else Color(0xFFDCE7F5), fontSize = 9.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                }
                Button(
                    onClick = { picker.launch("image/*") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF244B78))
                ) { Text("Choose profile photo") }
                if (currentPhotoPath != null || photoUri != null) {
                    TextButton(onClick = { photoUri = null; removePhoto = true }) {
                        Text("Remove profile photo", color = Color(0xFFFFC1B8))
                    }
                }
                    Text("Your name, avatar and photo stay on this phone until you share or back them up.", color = Color(0xFF9FB2CC), fontSize = 11.sp, textAlign = TextAlign.Center)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim().replace(Regex("\\s+"), " ").take(24), avatarId, photoUri, removePhoto) },
                enabled = name.isNotBlank()
            ) { Text("Save changes", color = Color(0xFFFFD12D), fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Color(0xFFB8C8DD)) }
        }
    )
}
