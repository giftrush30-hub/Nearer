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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
    val avatar = NeaRerAvatarChoices.firstOrNull { it.id == avatarId } ?: NeaRerAvatarChoices.first()
    // Respect Android's system animation scale (including the user's animator-off setting).
    // This also keeps the portrait still on devices where motion has been disabled for comfort.
    val motionEnabled = animateMotion && ValueAnimator.areAnimatorsEnabled()
    // Small, offline Compose animations: natural blinks, gentle breathing and a barely
    // perceptible shift. They pause automatically when this composable leaves composition.
    val motion = rememberInfiniteTransition(label = "nearer-avatar-motion")
    val avatarIndex = NeaRerAvatarChoices.indexOfFirst { it.id == avatarId }.coerceAtLeast(0)
    val blinkCycle = 4_350 + (avatarIndex * 190)
    // Keep animation state reads in the draw/layer phases. This avoids recomposing the
    // onboarding/profile screen for every animation frame on entry-level devices.
    val blinkState = if (motionEnabled) motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = blinkCycle
                0f at 0
                0f at (blinkCycle - 580)
                1f at (blinkCycle - 490)
                0f at (blinkCycle - 400)
                0f at blinkCycle
            }
        ),
        label = "avatar-blink-draw"
    ) else remember { mutableStateOf(0f) }
    val swayState = if (motionEnabled) motion.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 7_800
                0f at 0
                -0.18f at 1_700
                -0.10f at 2_500
                0.16f at 3_800
                0.20f at 4_350
                0.05f at 5_600
                0f at 6_700
                0f at 7_800
            }
        ),
        label = "avatar-sway-layer"
    ) else remember { mutableStateOf(0f) }
    val breathState = if (motionEnabled) motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3_100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "avatar-breath-draw"
    ) else remember { mutableStateOf(0f) }
    val gazeState = if (motionEnabled) motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 5_200
                0f at 0
                0f at 1_700
                1f at 1_920
                1f at 2_180
                0f at 2_460
                0f at 5_200
            }
        ),
        label = "avatar-gaze"
    ) else remember { mutableStateOf(0f) }
    // A restrained expression cycle keeps the portrait emotionally present without
    // turning it into a constantly bouncing sticker.
    val expressionState = if (motionEnabled) motion.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 7_600
                0.08f at 0
                0.18f at 900
                0.72f at 1_650
                0.64f at 2_350
                0.22f at 3_250
                0.08f at 4_500
                0.08f at 7_600
            }
        ),
        label = "avatar-expression"
    ) else remember { mutableStateOf(0.08f) }
    Canvas(
        modifier = modifier
            .graphicsLayer {
                rotationZ = swayState.value
                translationY = (breathState.value - 0.5f) * 1.2f
            }
            .clip(CircleShape)
    ) {
        val eyeOpen = (1f - blinkState.value).coerceIn(0f, 1f)
        val breath = breathState.value
        val w = size.width
        val h = size.height
        val shoulderLift = (breath - 0.5f) * h * 0.008f
        val expression = expressionState.value
        val gazeOffset = if (motionEnabled) (gazeState.value - 0.5f) * size.width * 0.009f else 0f
        val skinLight = avatar.skin.copy(red = (avatar.skin.red + 0.10f).coerceAtMost(1f), green = (avatar.skin.green + 0.07f).coerceAtMost(1f), blue = (avatar.skin.blue + 0.05f).coerceAtMost(1f))
        val skinShade = Color(
            red = (avatar.skin.red * 0.78f).coerceAtLeast(0f),
            green = (avatar.skin.green * 0.73f).coerceAtLeast(0f),
            blue = (avatar.skin.blue * 0.70f).coerceAtLeast(0f)
        )
        val ink = Color(0xFF251F25)
        // Each identity has its own iris tone rather than sharing a four-colour template.
        val eyeColor = when (avatar.id) {
            "aurora" -> Color(0xFF567A83)
            "spark" -> Color(0xFF6A5B91)
            "wave" -> Color(0xFF65754C)
            "sun" -> Color(0xFF825A3D)
            "orbit" -> Color(0xFF536B83)
            "bloom" -> Color(0xFF4D8581)
            "leaf" -> Color(0xFF53664B)
            else -> Color(0xFF80604B)
        }
        val cheekTint = Color(0xFFD77D79)
        val hairHighlight = Color.White.copy(alpha = 0.12f)
        val smileHalfWidth = when (avatar.id) {
            "aurora" -> 0.064f
            "spark" -> 0.058f
            "wave" -> 0.061f
            "sun" -> 0.060f
            "orbit" -> 0.062f
            "bloom" -> 0.066f
            "leaf" -> 0.059f
            else -> 0.063f
        }
        val cheekWarmth = (0.10f + expression * 0.12f).coerceIn(0.10f, 0.23f)

        // A deeper, softly lit backdrop avoids the plastic badge / toy-sticker look.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(avatar.tint.copy(red = (avatar.tint.red * 1.10f).coerceAtMost(1f), green = (avatar.tint.green * 1.10f).coerceAtMost(1f), blue = (avatar.tint.blue * 1.10f).coerceAtMost(1f)), avatar.tint.copy(red = avatar.tint.red * 0.58f, green = avatar.tint.green * 0.58f, blue = avatar.tint.blue * 0.62f)),
                center = Offset(w * 0.48f, h * 0.34f),
                radius = w * 0.82f
            )
        )
        drawOval(Color.White.copy(alpha = 0.035f), Offset(w * 0.19f, h * 0.12f), Size(w * 0.62f, h * 0.58f))

        // Shoulders and neck use a natural bust crop rather than toy-like blocks.
        val shoulders = Path().apply {
            moveTo(w * 0.02f, h)
            cubicTo(w * 0.05f, h * 0.78f - shoulderLift, w * 0.27f, h * 0.70f - shoulderLift, w * 0.39f, h * 0.70f - shoulderLift)
            lineTo(w * 0.61f, h * 0.70f - shoulderLift)
            cubicTo(w * 0.77f, h * 0.70f - shoulderLift, w * 0.96f, h * 0.80f - shoulderLift, w * 0.99f, h)
            close()
        }
        drawPath(shoulders, brush = Brush.verticalGradient(listOf(avatar.outfit.copy(red = (avatar.outfit.red + 0.10f).coerceAtMost(1f), green = (avatar.outfit.green + 0.10f).coerceAtMost(1f), blue = (avatar.outfit.blue + 0.10f).coerceAtMost(1f)), avatar.outfit, avatar.outfit.copy(red = (avatar.outfit.red * 0.72f), green = (avatar.outfit.green * 0.72f), blue = (avatar.outfit.blue * 0.72f))), startY = h * 0.70f, endY = h))
        val lapel = Path().apply {
            moveTo(w * 0.34f, h * 0.76f - shoulderLift)
            lineTo(w * 0.50f, h * 0.91f)
            lineTo(w * 0.66f, h * 0.76f - shoulderLift)
            cubicTo(w * 0.60f, h * 0.73f - shoulderLift, w * 0.40f, h * 0.73f - shoulderLift, w * 0.34f, h * 0.76f - shoulderLift)
            close()
        }
        drawPath(lapel, Color.White.copy(alpha = 0.12f))
        drawPath(
            Path().apply {
                moveTo(w * 0.19f, h * 0.91f)
                quadraticTo(w * 0.50f, h * 0.82f, w * 0.81f, h * 0.91f)
            },
            avatar.outfit.copy(alpha = 0.55f),
            style = Stroke(width = w * 0.012f)
        )

        val neck = Path().apply {
            moveTo(w * 0.41f, h * 0.58f)
            lineTo(w * 0.59f, h * 0.58f)
            lineTo(w * 0.62f, h * 0.76f - shoulderLift)
            cubicTo(w * 0.55f, h * 0.82f - shoulderLift, w * 0.45f, h * 0.82f - shoulderLift, w * 0.38f, h * 0.76f - shoulderLift)
            close()
        }
        drawPath(neck, skinShade)
        drawOval(skinLight.copy(alpha = 0.45f), Offset(w * 0.43f, h * 0.61f), Size(w * 0.14f, h * 0.12f))

        // Hair silhouette behind the face.
        val hairBack = Path().apply {
            when (avatar.hairStyle) {
                // Neat cropped silhouette with a softly tapered nape.
                0 -> {
                    moveTo(w * 0.25f, h * 0.43f)
                    cubicTo(w * 0.20f, h * 0.17f, w * 0.34f, h * 0.08f, w * 0.51f, h * 0.08f)
                    cubicTo(w * 0.72f, h * 0.07f, w * 0.82f, h * 0.22f, w * 0.75f, h * 0.46f)
                    lineTo(w * 0.69f, h * 0.60f)
                    cubicTo(w * 0.64f, h * 0.66f, w * 0.60f, h * 0.60f, w * 0.61f, h * 0.55f)
                    lineTo(w * 0.39f, h * 0.55f)
                    cubicTo(w * 0.39f, h * 0.64f, w * 0.32f, h * 0.66f, w * 0.29f, h * 0.58f)
                    close()
                }
                // Longer layered hair framing the jaw and shoulders.
                1 -> {
                    moveTo(w * 0.21f, h * 0.43f)
                    cubicTo(w * 0.17f, h * 0.12f, w * 0.34f, h * 0.06f, w * 0.51f, h * 0.07f)
                    cubicTo(w * 0.78f, h * 0.06f, w * 0.84f, h * 0.25f, w * 0.79f, h * 0.50f)
                    lineTo(w * 0.82f, h * 0.77f)
                    cubicTo(w * 0.73f, h * 0.83f, w * 0.68f, h * 0.68f, w * 0.67f, h * 0.61f)
                    lineTo(w * 0.34f, h * 0.61f)
                    cubicTo(w * 0.32f, h * 0.72f, w * 0.25f, h * 0.83f, w * 0.18f, h * 0.76f)
                    lineTo(w * 0.24f, h * 0.48f)
                    close()
                }
                // Natural textured coils, broad but softly rounded.
                2 -> {
                    moveTo(w * 0.22f, h * 0.47f)
                    cubicTo(w * 0.15f, h * 0.24f, w * 0.21f, h * 0.08f, w * 0.38f, h * 0.09f)
                    cubicTo(w * 0.42f, h * 0.01f, w * 0.58f, h * 0.02f, w * 0.62f, h * 0.09f)
                    cubicTo(w * 0.80f, h * 0.08f, w * 0.86f, h * 0.25f, w * 0.77f, h * 0.48f)
                    lineTo(w * 0.72f, h * 0.62f)
                    cubicTo(w * 0.66f, h * 0.69f, w * 0.62f, h * 0.62f, w * 0.62f, h * 0.57f)
                    lineTo(w * 0.38f, h * 0.57f)
                    cubicTo(w * 0.36f, h * 0.67f, w * 0.29f, h * 0.69f, w * 0.27f, h * 0.59f)
                    close()
                }
                // Soft tapered bob with a curved silhouette.
                3 -> {
                    moveTo(w * 0.22f, h * 0.43f)
                    cubicTo(w * 0.18f, h * 0.13f, w * 0.35f, h * 0.06f, w * 0.52f, h * 0.07f)
                    cubicTo(w * 0.78f, h * 0.08f, w * 0.84f, h * 0.26f, w * 0.78f, h * 0.53f)
                    cubicTo(w * 0.75f, h * 0.68f, w * 0.67f, h * 0.72f, w * 0.63f, h * 0.59f)
                    lineTo(w * 0.37f, h * 0.59f)
                    cubicTo(w * 0.31f, h * 0.72f, w * 0.23f, h * 0.68f, w * 0.21f, h * 0.55f)
                    close()
                }
                // Side-parted medium cut with extra crown volume.
                4 -> {
                    moveTo(w * 0.20f, h * 0.44f)
                    cubicTo(w * 0.18f, h * 0.14f, w * 0.33f, h * 0.05f, w * 0.53f, h * 0.08f)
                    cubicTo(w * 0.79f, h * 0.08f, w * 0.85f, h * 0.27f, w * 0.77f, h * 0.51f)
                    lineTo(w * 0.70f, h * 0.62f)
                    cubicTo(w * 0.64f, h * 0.64f, w * 0.63f, h * 0.57f, w * 0.63f, h * 0.53f)
                    lineTo(w * 0.36f, h * 0.53f)
                    cubicTo(w * 0.34f, h * 0.65f, w * 0.25f, h * 0.66f, w * 0.23f, h * 0.55f)
                    close()
                }
                // Braided crown, with a wider gathered profile.
                5 -> {
                    moveTo(w * 0.20f, h * 0.44f)
                    cubicTo(w * 0.18f, h * 0.20f, w * 0.30f, h * 0.09f, w * 0.44f, h * 0.10f)
                    cubicTo(w * 0.50f, h * 0.01f, w * 0.66f, h * 0.06f, w * 0.69f, h * 0.14f)
                    cubicTo(w * 0.84f, h * 0.22f, w * 0.83f, h * 0.39f, w * 0.77f, h * 0.53f)
                    lineTo(w * 0.72f, h * 0.63f)
                    lineTo(w * 0.28f, h * 0.63f)
                    close()
                }
                // Short textured curls, rounded at the temples.
                6 -> {
                    moveTo(w * 0.22f, h * 0.46f)
                    cubicTo(w * 0.14f, h * 0.27f, w * 0.20f, h * 0.08f, w * 0.39f, h * 0.10f)
                    cubicTo(w * 0.46f, h * 0.01f, w * 0.59f, h * 0.03f, w * 0.65f, h * 0.11f)
                    cubicTo(w * 0.83f, h * 0.12f, w * 0.86f, h * 0.31f, w * 0.77f, h * 0.48f)
                    lineTo(w * 0.69f, h * 0.57f)
                    lineTo(w * 0.31f, h * 0.57f)
                    close()
                }
                // High ponytail profile, swept away from the face.
                7 -> {
                    moveTo(w * 0.23f, h * 0.45f)
                    cubicTo(w * 0.19f, h * 0.19f, w * 0.32f, h * 0.08f, w * 0.49f, h * 0.10f)
                    cubicTo(w * 0.64f, h * 0.00f, w * 0.82f, h * 0.09f, w * 0.82f, h * 0.25f)
                    cubicTo(w * 0.87f, h * 0.42f, w * 0.78f, h * 0.54f, w * 0.73f, h * 0.60f)
                    lineTo(w * 0.30f, h * 0.60f)
                    close()
                }
                // High gathered style with visible crown volume.
                else -> {
                    moveTo(w * 0.24f, h * 0.44f)
                    cubicTo(w * 0.19f, h * 0.19f, w * 0.31f, h * 0.10f, w * 0.43f, h * 0.12f)
                    cubicTo(w * 0.42f, h * 0.00f, w * 0.61f, h * 0.00f, w * 0.64f, h * 0.12f)
                    cubicTo(w * 0.80f, h * 0.13f, w * 0.83f, h * 0.28f, w * 0.76f, h * 0.49f)
                    lineTo(w * 0.71f, h * 0.63f)
                    cubicTo(w * 0.66f, h * 0.70f, w * 0.62f, h * 0.62f, w * 0.62f, h * 0.56f)
                    lineTo(w * 0.38f, h * 0.56f)
                    cubicTo(w * 0.35f, h * 0.66f, w * 0.29f, h * 0.68f, w * 0.27f, h * 0.59f)
                    close()
                }
            }
        }
        drawPath(hairBack, avatar.hair)

        // Fine, individually placed strand highlights give each hairstyle a finished illustrated look.
        val strandInk = hairHighlight.copy(alpha = 0.72f)
        when (avatar.hairStyle) {
            0, 4, 6 -> for (i in 0..4) {
                val x = w * (0.34f + i * 0.065f)
                drawPath(Path().apply { moveTo(x, h * (0.17f + (i % 2) * 0.012f)); cubicTo(x + w * 0.012f, h * 0.205f, x + w * 0.018f, h * 0.245f, x + w * 0.035f, h * 0.275f) }, strandInk, style = Stroke(width = w * 0.006f))
            }
            1, 5, 7 -> for (i in 0..5) {
                val x = w * (0.28f + i * 0.078f)
                drawPath(Path().apply { moveTo(x, h * 0.205f); cubicTo(x + w * 0.018f, h * 0.25f, x - w * 0.006f, h * 0.29f, x + w * 0.012f, h * 0.335f) }, strandInk.copy(alpha = 0.58f), style = Stroke(width = w * 0.005f))
            }
            2, 3 -> for (i in 0..6) {
                val x = w * (0.265f + i * 0.067f)
                drawArc(strandInk.copy(alpha = 0.58f), 205f, 82f, false, Offset(x, h * 0.115f + (i % 2) * h * 0.018f), Size(w * 0.055f, h * 0.075f), style = Stroke(width = w * 0.005f))
            }
        }
        // Ears sit behind the face and remain visible at the sides.
        drawOval(skinShade, Offset(w * 0.245f, h * 0.39f), Size(w * 0.12f, h * 0.17f))
        drawOval(skinShade, Offset(w * 0.635f, h * 0.39f), Size(w * 0.12f, h * 0.17f))
        drawOval(avatar.skin, Offset(w * 0.27f, h * 0.40f), Size(w * 0.075f, h * 0.13f))
        drawOval(avatar.skin, Offset(w * 0.655f, h * 0.40f), Size(w * 0.075f, h * 0.13f))

        val jawWidth = when (avatar.faceShape) {
            1 -> 0.150f
            2 -> 0.142f
            3 -> 0.130f
            else -> 0.125f
        }
        val face = Path().apply {
            moveTo(w * 0.29f, h * 0.30f)
            cubicTo(w * 0.32f, h * 0.17f, w * 0.68f, h * 0.17f, w * 0.71f, h * 0.30f)
            lineTo(w * (0.50f + jawWidth), h * 0.51f)
            cubicTo(w * (0.50f + jawWidth * 0.78f), h * 0.62f, w * 0.56f, h * 0.67f, w * 0.50f, h * 0.68f)
            cubicTo(w * 0.44f, h * 0.67f, w * (0.50f - jawWidth * 0.78f), h * 0.62f, w * (0.50f - jawWidth), h * 0.51f)
            close()
        }
        drawPath(face, brush = Brush.verticalGradient(listOf(skinLight, avatar.skin, skinShade), startY = h * 0.22f, endY = h * 0.70f))
        drawOval(Color.White.copy(alpha = 0.075f), Offset(w * 0.37f, h * 0.29f), Size(w * 0.24f, h * 0.27f))
        drawOval(skinShade.copy(alpha = 0.12f), Offset(w * 0.32f, h * 0.49f), Size(w * 0.12f, h * 0.12f))
        drawOval(skinShade.copy(alpha = 0.12f), Offset(w * 0.56f, h * 0.49f), Size(w * 0.12f, h * 0.12f))

        // Soft facial contour lighting adds dimension while preserving the saved face identity.
        drawOval(skinLight.copy(alpha = 0.12f), Offset(w * 0.345f, h * 0.335f), Size(w * 0.075f, h * 0.24f))
        drawOval(skinShade.copy(alpha = 0.10f), Offset(w * 0.585f, h * 0.365f), Size(w * 0.055f, h * 0.22f))
        drawPath(Path().apply {
            moveTo(w * 0.315f, h * 0.47f)
            cubicTo(w * 0.325f, h * 0.57f, w * 0.39f, h * 0.635f, w * 0.50f, h * 0.65f)
            cubicTo(w * 0.61f, h * 0.635f, w * 0.675f, h * 0.57f, w * 0.685f, h * 0.47f)
        }, skinShade.copy(alpha = 0.16f), style = Stroke(width = w * 0.008f))
        // Hairline and fringe vary by the saved avatar choice.
        when (avatar.hairStyle) {
            0 -> {
                val fringe = Path().apply {
                    moveTo(w * 0.27f, h * 0.38f)
                    cubicTo(w * 0.24f, h * 0.14f, w * 0.40f, h * 0.08f, w * 0.54f, h * 0.12f)
                    cubicTo(w * 0.72f, h * 0.12f, w * 0.77f, h * 0.25f, w * 0.70f, h * 0.40f)
                    cubicTo(w * 0.64f, h * 0.31f, w * 0.58f, h * 0.28f, w * 0.50f, h * 0.30f)
                    cubicTo(w * 0.41f, h * 0.31f, w * 0.34f, h * 0.35f, w * 0.27f, h * 0.38f)
                    close()
                }
                drawPath(fringe, avatar.hair)
            }
            1 -> {
                val fringe = Path().apply {
                    moveTo(w * 0.27f, h * 0.40f)
                    cubicTo(w * 0.23f, h * 0.14f, w * 0.40f, h * 0.08f, w * 0.55f, h * 0.12f)
                    cubicTo(w * 0.74f, h * 0.15f, w * 0.76f, h * 0.31f, w * 0.70f, h * 0.40f)
                    cubicTo(w * 0.61f, h * 0.30f, w * 0.60f, h * 0.22f, w * 0.54f, h * 0.21f)
                    cubicTo(w * 0.47f, h * 0.31f, w * 0.37f, h * 0.32f, w * 0.27f, h * 0.40f)
                    close()
                }
                drawPath(fringe, avatar.hair)
            }
            2 -> {
                val fringe = Path().apply {
                    moveTo(w * 0.28f, h * 0.39f)
                    cubicTo(w * 0.27f, h * 0.15f, w * 0.40f, h * 0.10f, w * 0.52f, h * 0.12f)
                    cubicTo(w * 0.69f, h * 0.11f, w * 0.75f, h * 0.25f, w * 0.71f, h * 0.40f)
                    cubicTo(w * 0.63f, h * 0.30f, w * 0.57f, h * 0.28f, w * 0.50f, h * 0.29f)
                    cubicTo(w * 0.40f, h * 0.29f, w * 0.34f, h * 0.34f, w * 0.28f, h * 0.39f)
                    close()
                }
                drawPath(fringe, avatar.hair)
                for (i in 0..5) {
                    val x = w * (0.30f + i * 0.075f)
                    drawLine(hairHighlight, Offset(x, h * 0.20f), Offset(x + w * 0.025f, h * 0.32f), strokeWidth = w * 0.012f)
                }
            }
            4 -> {
                val fringe = Path().apply {
                    moveTo(w * 0.25f, h * 0.38f)
                    cubicTo(w * 0.22f, h * 0.15f, w * 0.38f, h * 0.07f, w * 0.55f, h * 0.11f)
                    cubicTo(w * 0.75f, h * 0.13f, w * 0.78f, h * 0.27f, w * 0.69f, h * 0.39f)
                    cubicTo(w * 0.60f, h * 0.29f, w * 0.47f, h * 0.28f, w * 0.25f, h * 0.38f)
                    close()
                }
                drawPath(fringe, avatar.hair)
            }
            5 -> {
                val fringe = Path().apply {
                    moveTo(w * 0.25f, h * 0.39f)
                    cubicTo(w * 0.22f, h * 0.14f, w * 0.38f, h * 0.08f, w * 0.53f, h * 0.11f)
                    cubicTo(w * 0.72f, h * 0.12f, w * 0.77f, h * 0.28f, w * 0.70f, h * 0.40f)
                    cubicTo(w * 0.63f, h * 0.29f, w * 0.59f, h * 0.27f, w * 0.50f, h * 0.29f)
                    cubicTo(w * 0.40f, h * 0.30f, w * 0.32f, h * 0.34f, w * 0.25f, h * 0.39f)
                    close()
                }
                drawPath(fringe, avatar.hair)
                for (i in 0..4) {
                    val x = w * (0.34f + i * 0.07f)
                    drawArc(hairHighlight, 190f, 95f, false, Offset(x, h * 0.19f), Size(w * 0.05f, h * 0.09f), style = Stroke(width = w * 0.008f))
                }
            }
            6 -> {
                val fringe = Path().apply {
                    moveTo(w * 0.24f, h * 0.40f)
                    cubicTo(w * 0.22f, h * 0.17f, w * 0.39f, h * 0.08f, w * 0.53f, h * 0.12f)
                    cubicTo(w * 0.72f, h * 0.11f, w * 0.78f, h * 0.26f, w * 0.72f, h * 0.41f)
                    cubicTo(w * 0.63f, h * 0.29f, w * 0.40f, h * 0.29f, w * 0.24f, h * 0.40f)
                    close()
                }
                drawPath(fringe, avatar.hair)
            }
            7 -> {
                val fringe = Path().apply {
                    moveTo(w * 0.27f, h * 0.38f)
                    cubicTo(w * 0.24f, h * 0.15f, w * 0.41f, h * 0.09f, w * 0.55f, h * 0.12f)
                    cubicTo(w * 0.73f, h * 0.14f, w * 0.77f, h * 0.25f, w * 0.69f, h * 0.38f)
                    cubicTo(w * 0.61f, h * 0.29f, w * 0.43f, h * 0.29f, w * 0.27f, h * 0.38f)
                    close()
                }
                drawPath(fringe, avatar.hair)
            }
            else -> {
                val fringe = Path().apply {
                    moveTo(w * 0.29f, h * 0.38f)
                    cubicTo(w * 0.27f, h * 0.17f, w * 0.40f, h * 0.11f, w * 0.51f, h * 0.13f)
                    cubicTo(w * 0.66f, h * 0.11f, w * 0.74f, h * 0.22f, w * 0.71f, h * 0.38f)
                    cubicTo(w * 0.61f, h * 0.29f, w * 0.42f, h * 0.30f, w * 0.29f, h * 0.38f)
                    close()
                }
                drawPath(fringe, avatar.hair)
            }
        }

        // Character-specific hair accents create visibly different silhouettes at avatar size.
        when (avatar.hairStyle) {
            1 -> {
                // Long, softly tapered side locks.
                drawPath(
                    Path().apply {
                        moveTo(w * 0.255f, h * 0.34f)
                        cubicTo(w * 0.22f, h * 0.49f, w * 0.22f, h * 0.66f, w * 0.18f, h * 0.77f)
                        quadraticTo(w * 0.30f, h * 0.74f, w * 0.32f, h * 0.57f)
                        close()
                    },
                    avatar.hair
                )
                drawPath(
                    Path().apply {
                        moveTo(w * 0.745f, h * 0.34f)
                        cubicTo(w * 0.78f, h * 0.49f, w * 0.78f, h * 0.66f, w * 0.82f, h * 0.77f)
                        quadraticTo(w * 0.70f, h * 0.74f, w * 0.68f, h * 0.57f)
                        close()
                    },
                    avatar.hair
                )
            }
            2 -> {
                // Small overlapping coils, kept inside the crown so they read as natural texture.
                for (i in 0..6) {
                    val x = w * (0.29f + i * 0.07f)
                    val y = if (i % 2 == 0) h * 0.16f else h * 0.115f
                    drawCircle(avatar.hair, w * 0.047f, Offset(x, y))
                    drawArc(
                        hairHighlight,
                        startAngle = 205f,
                        sweepAngle = 105f,
                        useCenter = false,
                        topLeft = Offset(x - w * 0.034f, y - w * 0.034f),
                        size = Size(w * 0.068f, w * 0.068f),
                        style = Stroke(width = w * 0.008f)
                    )
                }
            }
            3 -> {
                // A gathered crown bun and a refined hairline.
                drawCircle(avatar.hair, w * 0.105f, Offset(w * 0.57f, h * 0.075f))
                drawCircle(hairHighlight, w * 0.052f, Offset(w * 0.55f, h * 0.045f))
                drawPath(
                    Path().apply {
                        moveTo(w * 0.29f, h * 0.37f)
                        quadraticTo(w * 0.40f, h * 0.28f, w * 0.50f, h * 0.30f)
                        quadraticTo(w * 0.61f, h * 0.27f, w * 0.71f, h * 0.37f)
                    },
                    hairHighlight.copy(alpha = 0.85f),
                    style = Stroke(width = w * 0.012f)
                )
            }
            else -> {
                // A side-swept part and soft highlight on the short style.
                drawPath(
                    Path().apply {
                        moveTo(w * 0.35f, h * 0.19f)
                        cubicTo(w * 0.43f, h * 0.13f, w * 0.55f, h * 0.13f, w * 0.65f, h * 0.20f)
                    },
                    hairHighlight,
                    style = Stroke(width = w * 0.012f)
                )
            }
        }

        // Individually art-directed hairline accents for the expanded eight-style set.
        when (avatar.hairStyle) {
            4 -> {
                drawPath(Path().apply { moveTo(w * 0.31f, h * 0.19f); quadraticTo(w * 0.47f, h * 0.12f, w * 0.68f, h * 0.22f) }, hairHighlight, style = Stroke(width = w * 0.012f))
            }
            5 -> {
                for (i in 0..5) {
                    val x = w * (0.30f + i * 0.075f)
                    drawCircle(hairHighlight, w * 0.018f, Offset(x, h * 0.13f + (i % 2) * h * 0.018f))
                }
            }
            6 -> {
                for (i in 0..5) {
                    val x = w * (0.28f + i * 0.075f)
                    drawArc(hairHighlight, 190f, 135f, false, Offset(x, h * 0.12f), Size(w * 0.06f, h * 0.08f), style = Stroke(width = w * 0.009f))
                }
            }
            7 -> {
                drawPath(Path().apply { moveTo(w * 0.33f, h * 0.18f); cubicTo(w * 0.45f, h * 0.10f, w * 0.57f, h * 0.12f, w * 0.68f, h * 0.20f) }, hairHighlight, style = Stroke(width = w * 0.014f))
            }
        }

        // Quiet, carefully placed facial details keep the portraits mature and readable.
        val eyeHalfHeight = h * (when (avatar.eyeShape) { 1 -> 0.040f; 2 -> 0.029f; else -> 0.035f }) * eyeOpen
        val eyeTilt = when (avatar.eyeShape) {
            1 -> -h * 0.0045f
            2 -> h * 0.0035f
            else -> 0f
        }
        val leftEye = Path().apply {
            moveTo(w * 0.385f, h * 0.435f)
            cubicTo(w * 0.405f, h * 0.435f - eyeHalfHeight + eyeTilt, w * 0.455f, h * 0.435f - eyeHalfHeight - eyeTilt, w * 0.475f, h * 0.435f)
            cubicTo(w * 0.455f, h * 0.435f + eyeHalfHeight, w * 0.405f, h * 0.435f + eyeHalfHeight, w * 0.385f, h * 0.435f)
            close()
        }
        val rightEye = Path().apply {
            moveTo(w * 0.525f, h * 0.435f)
            cubicTo(w * 0.545f, h * 0.435f - eyeHalfHeight - eyeTilt, w * 0.595f, h * 0.435f - eyeHalfHeight + eyeTilt, w * 0.615f, h * 0.435f)
            cubicTo(w * 0.595f, h * 0.435f + eyeHalfHeight, w * 0.545f, h * 0.435f + eyeHalfHeight, w * 0.525f, h * 0.435f)
            close()
        }
        if (eyeOpen > 0.08f) {
            drawPath(leftEye, Color(0xFFFFF5EA))
            drawPath(rightEye, Color(0xFFFFF5EA))
        } else {
            // A fully closed lid line makes the blink read clearly instead of leaving pin-dot eyes.
            val closedLid = Path().apply {
                moveTo(w * 0.385f, h * 0.435f)
                quadraticTo(w * 0.43f, h * 0.448f, w * 0.475f, h * 0.435f)
                moveTo(w * 0.525f, h * 0.435f)
                quadraticTo(w * 0.57f, h * 0.448f, w * 0.615f, h * 0.435f)
            }
            drawPath(closedLid, Color(0xFF49352F), style = Stroke(width = w * 0.012f))
        }
        val irisSize = if (avatar.eyeShape == 1) 0.017f else 0.015f
        drawCircle(eyeColor, w * irisSize * eyeOpen, Offset(w * 0.438f + gazeOffset, h * 0.436f))
        drawCircle(eyeColor, w * irisSize * eyeOpen, Offset(w * 0.562f + gazeOffset, h * 0.436f))
        if (eyeOpen > 0.18f) {
            // Two tiny catchlights give the eyes depth; upper lids keep them from reading as dots.
            drawCircle(Color.White.copy(alpha = 0.96f), w * 0.0065f * eyeOpen, Offset(w * 0.442f + gazeOffset, h * 0.429f))
            drawCircle(Color.White.copy(alpha = 0.96f), w * 0.0065f * eyeOpen, Offset(w * 0.566f + gazeOffset, h * 0.429f))
            val lid = Color(0xFF49352F).copy(alpha = 0.48f)
            drawPath(Path().apply {
                moveTo(w * 0.382f, h * 0.432f)
                quadraticTo(w * 0.43f, h * (0.405f - expression * 0.004f), w * 0.478f, h * 0.432f)
                moveTo(w * 0.522f, h * 0.432f)
                quadraticTo(w * 0.57f, h * (0.405f - expression * 0.004f), w * 0.618f, h * 0.432f)
            }, lid, style = Stroke(width = w * 0.006f))
        }

        // Fine upper lashes and warm lower-lid shading improve eye definition at profile size.
        val lash = avatar.hair.copy(alpha = 0.72f)
        drawPath(Path().apply {
            moveTo(w * 0.382f, h * 0.432f); quadraticTo(w * 0.43f, h * 0.397f, w * 0.478f, h * 0.432f)
            moveTo(w * 0.522f, h * 0.432f); quadraticTo(w * 0.57f, h * 0.397f, w * 0.618f, h * 0.432f)
        }, lash, style = Stroke(width = w * 0.009f))
        for (i in 0..2) {
            val dx = w * (0.397f + i * 0.018f)
            drawLine(lash, Offset(dx, h * 0.421f), Offset(dx - w * 0.006f, h * 0.409f), w * 0.0045f)
            val rx = w * (0.603f - i * 0.018f)
            drawLine(lash, Offset(rx, h * 0.421f), Offset(rx + w * 0.006f, h * 0.409f), w * 0.0045f)
        }
        drawPath(Path().apply {
            moveTo(w * 0.395f, h * 0.463f); quadraticTo(w * 0.43f, h * 0.474f, w * 0.465f, h * 0.463f)
            moveTo(w * 0.535f, h * 0.463f); quadraticTo(w * 0.57f, h * 0.474f, w * 0.605f, h * 0.463f)
        }, skinShade.copy(alpha = 0.22f), style = Stroke(width = w * 0.005f))
        // Small, distinct accessories are rendered as part of the portrait, not emoji overlays.
        when (avatar.accessory) {
            1 -> {
                drawCircle(Color(0xFFE9C77C), w * 0.019f, Offset(w * 0.285f, h * 0.55f))
                drawCircle(Color(0xFFE9C77C), w * 0.019f, Offset(w * 0.715f, h * 0.55f))
            }
            2 -> {
                drawCircle(Color(0xFFD9B8F4), w * 0.022f, Offset(w * 0.285f, h * 0.55f))
                drawCircle(Color(0xFFD9B8F4), w * 0.022f, Offset(w * 0.715f, h * 0.55f))
            }
            3 -> {
                drawCircle(Color(0xFFE8C98D), w * 0.013f, Offset(w * 0.50f, h * 0.565f))
                drawCircle(Color(0xFFB9E0DC), w * 0.009f, Offset(w * 0.50f, h * 0.565f))
            }
            4 -> {
                drawPath(Path().apply { moveTo(w * 0.47f, h * 0.075f); quadraticTo(w * 0.50f, h * 0.04f, w * 0.53f, h * 0.075f) }, Color(0xFFE7C477), style = Stroke(width = w * 0.018f))
            }
            5 -> {
                drawCircle(Color(0xFFE5C17D), w * 0.016f, Offset(w * 0.285f, h * 0.55f))
                drawCircle(Color(0xFFE5C17D), w * 0.016f, Offset(w * 0.715f, h * 0.55f))
                drawLine(Color(0xFFE5C17D), Offset(w * 0.285f, h * 0.55f), Offset(w * 0.285f, h * 0.59f), w * 0.006f)
                drawLine(Color(0xFFE5C17D), Offset(w * 0.715f, h * 0.55f), Offset(w * 0.715f, h * 0.59f), w * 0.006f)
            }
            6 -> {
                drawCircle(Color(0xFFE8B7C9), w * 0.021f, Offset(w * 0.285f, h * 0.55f))
                drawCircle(Color(0xFFE8B7C9), w * 0.021f, Offset(w * 0.715f, h * 0.55f))
            }
            7 -> {
                drawCircle(Color(0xFFB8D2B6), w * 0.015f, Offset(w * 0.285f, h * 0.55f))
                drawCircle(Color(0xFFB8D2B6), w * 0.015f, Offset(w * 0.715f, h * 0.55f))
            }
            8 -> {
                drawCircle(Color(0xFFE9C77C), w * 0.016f, Offset(w * 0.50f, h * 0.56f))
            }
        }

        // Slightly different brow shapes stop the set from feeling like one face recoloured.
        val browLift = (when (avatar.id) {
            "aurora" -> 0.374f
            "spark" -> 0.382f
            "wave" -> 0.389f
            "sun" -> 0.378f
            "orbit" -> 0.370f
            "bloom" -> 0.386f
            "leaf" -> 0.392f
            else -> 0.376f
        }) - expression * 0.006f
        val brows = Path().apply {
            moveTo(w * 0.38f, h * 0.405f)
            quadraticTo(w * 0.43f, h * browLift, w * 0.48f, h * 0.405f)
            moveTo(w * 0.52f, h * 0.405f)
            quadraticTo(w * 0.57f, h * browLift, w * 0.62f, h * 0.405f)
        }
        drawPath(brows, avatar.hair.copy(alpha = 0.88f), style = Stroke(width = w * 0.014f))
        val nose = Path().apply {
            moveTo(w * 0.50f, h * 0.445f)
            quadraticTo(w * 0.485f, h * 0.49f, w * 0.50f, h * 0.50f)
        }
        drawPath(nose, skinShade.copy(alpha = 0.72f), style = Stroke(width = w * 0.009f))
        drawPath(
            Path().apply {
                moveTo(w * 0.505f, h * 0.454f)
                quadraticTo(w * 0.512f, h * 0.478f, w * 0.505f, h * 0.490f)
            },
            skinLight.copy(alpha = 0.52f),
            style = Stroke(width = w * 0.008f)
        )
        drawLine(skinShade.copy(alpha = 0.65f), Offset(w * 0.485f, h * 0.505f), Offset(w * 0.50f, h * 0.508f), strokeWidth = w * 0.006f)
        // Warmth gently rises with the smile, making the expression reach the whole face.
        drawOval(cheekTint.copy(alpha = cheekWarmth), Offset(w * 0.345f, h * (0.485f - expression * 0.004f)), Size(w * 0.085f, h * 0.045f))
        drawOval(cheekTint.copy(alpha = cheekWarmth), Offset(w * 0.57f, h * (0.485f - expression * 0.004f)), Size(w * 0.085f, h * 0.045f))
        // A few delicate freckles give selected faces their own recognisable character.
        if (avatar.id == "wave" || avatar.id == "leaf") {
            for (i in 0..2) {
                val x = w * (0.385f + i * 0.025f)
                val y = h * (0.505f + (i % 2) * 0.008f)
                drawCircle(skinShade.copy(alpha = 0.24f), w * 0.0032f, Offset(x, y))
                drawCircle(skinShade.copy(alpha = 0.24f), w * 0.0032f, Offset(w - x, y))
            }
        }
        val smileDepth = when (avatar.faceShape) {
            1 -> 0.558f
            2 -> 0.548f
            3 -> 0.551f
            else -> 0.553f
        }
        // A soft, changing expression replaces the fixed painted-on smile.
        val smile = Path().apply {
            val left = 0.50f - smileHalfWidth
            val right = 0.50f + smileHalfWidth
            val smileY = smileDepth - expression * 0.018f
            moveTo(w * left, h * 0.542f)
            cubicTo(w * (left + 0.020f), h * (0.548f + breath * 0.002f), w * 0.472f, h * smileY, w * 0.50f, h * smileY)
            cubicTo(w * 0.528f, h * smileY, w * (right - 0.020f), h * (0.548f + breath * 0.002f), w * right, h * 0.542f)
        }
        drawPath(smile, Color(0xFF82434A).copy(alpha = 0.94f), style = Stroke(width = w * 0.014f))
        drawPath(
            Path().apply {
                moveTo(w * (0.50f - smileHalfWidth * 0.72f), h * 0.548f)
                quadraticTo(w * 0.50f, h * (0.565f - expression * 0.012f), w * (0.50f + smileHalfWidth * 0.72f), h * 0.548f)
            },
            Color(0xFFB96C70).copy(alpha = 0.30f + expression * 0.12f),
            style = Stroke(width = w * 0.008f)
        )
        // Softly filled lips give the smile more shape than a single outline.
        drawPath(Path().apply {
            moveTo(w * (0.50f - smileHalfWidth), h * 0.543f)
            cubicTo(w * 0.465f, h * 0.535f, w * 0.482f, h * 0.531f, w * 0.50f, h * 0.538f)
            cubicTo(w * 0.518f, h * 0.531f, w * 0.535f, h * 0.535f, w * (0.50f + smileHalfWidth), h * 0.543f)
            cubicTo(w * 0.526f, h * 0.563f, w * 0.474f, h * 0.563f, w * (0.50f - smileHalfWidth), h * 0.543f)
            close()
        }, Color(0xFF9C555B).copy(alpha = 0.26f + expression * 0.10f))
        drawPath(Path().apply { moveTo(w * 0.477f, h * 0.548f); quadraticTo(w * 0.50f, h * 0.553f, w * 0.523f, h * 0.548f) }, Color(0xFFFFD6C9).copy(alpha = 0.55f), style = Stroke(width = w * 0.004f))
        // Natural smile creases, almost invisible at small sizes.
        drawPath(Path().apply {
            moveTo(w * 0.432f, h * 0.536f)
            quadraticTo(w * 0.442f, h * 0.548f, w * 0.451f, h * 0.550f)
            moveTo(w * 0.549f, h * 0.550f)
            quadraticTo(w * 0.558f, h * 0.548f, w * 0.568f, h * 0.536f)
        }, skinShade.copy(alpha = 0.34f), style = Stroke(width = w * 0.005f))
        // Smile dimples are deliberately subtle and only appear on selected personalities.
        if (avatar.id == "aurora" || avatar.id == "bloom" || avatar.id == "star") {
            val dimpleAlpha = 0.12f + expression * 0.12f
            drawCircle(skinShade.copy(alpha = dimpleAlpha), w * 0.0045f, Offset(w * (0.50f - smileHalfWidth * 0.96f), h * 0.544f))
            drawCircle(skinShade.copy(alpha = dimpleAlpha), w * 0.0045f, Offset(w * (0.50f + smileHalfWidth * 0.96f), h * 0.544f))
        }

        // A soft highlight and small accessories add personality without clutter.
        drawOval(Color.White.copy(alpha = 0.08f), Offset(w * 0.35f, h * 0.49f), Size(w * 0.07f, h * 0.04f))
        drawOval(Color.White.copy(alpha = 0.08f), Offset(w * 0.58f, h * 0.49f), Size(w * 0.07f, h * 0.04f))
        if (avatar.hairStyle == 1 || avatar.hairStyle == 3) {
            drawCircle(Color(0xFFFFD36A), w * 0.018f, Offset(w * 0.285f, h * 0.55f))
            drawCircle(Color(0xFFFFD36A), w * 0.018f, Offset(w * 0.715f, h * 0.55f))
        }
        drawPath(
            Path().apply {
                moveTo(w * 0.36f, h * 0.77f)
                quadraticTo(w * 0.50f, h * 0.83f, w * 0.64f, h * 0.77f)
            },
            Color.White.copy(alpha = 0.14f),
            style = Stroke(width = w * 0.009f)
        )
        // Restrained champagne-gold rim ties the portrait back to NeaRer's royal identity.
        drawCircle(
            color = Color(0x55E6C779),
            radius = w * 0.491f,
            center = Offset(w * 0.5f, h * 0.5f),
            style = Stroke(width = w * 0.006f)
        )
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
    var page by remember { mutableStateOf(0) }
    var questionIndex by remember { mutableStateOf(0) }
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
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp),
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
                    Text("YOUR SPACE STARTS HERE", modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), color = Color(0xFFB9CBE1), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.45.sp)
                }
            }
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                pages.forEachIndexed { index, _ ->
                    Box(modifier = Modifier.weight(1f).height(if (index == page) 6.dp else 4.dp).clip(CircleShape).background(if (index <= page) Color(0xFFFFD12D) else Color(0xFF26374D)))
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("STEP ${page + 1} OF ${pages.size}", color = Color(0xFFFFD12D), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text(pages[page].uppercase(), color = Color(0xFF8195AF), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            }
            Spacer(Modifier.height(22.dp))
            Text(
                when (page) {
                    0 -> "Hey there! 👋 Welcome to NeaRer."
                    1 -> "What should we call you? 😊"
                    2 -> "Tell us a little about you 💛"
                    3 -> "Let’s add your look! 🎨"
                    4 -> "You’re all set! 🎉"
                    else -> "Let’s get your phone ready 💛"
                },
                color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 35.sp, letterSpacing = (-0.5).sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                when (page) {
                    0 -> "One app, many possibilities. Chat, share, learn and have fun with your people — even offline."
                    1 -> "This is the name your friends will see. You can change it later."
                    2 -> "There are no wrong answers. Pick what feels right, or skip this part. 😊"
                    3 -> "Pick a friendly face or add your photo. You can always do this later."
                    4 -> "Here’s your NeaRer ID! It helps people find you nearby."
                    else -> "A quick setup helps NeaRer show your media and find nearby phones. You stay in control of every permission."
                },
                color = Color(0xFFAAB9CC), fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 21.sp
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
                            Text("YOUR PEOPLE. YOUR WORLD.", color = Color(0xFFFFD12D), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                            Text("Chat, share, create, play and learn — all in one place.", color = Color(0xFFD0DCEC), fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
                            Surface(color = Color(0xFF0F2034).copy(alpha = 0.72f), shape = RoundedCornerShape(50)) {
                                Text("BUILT TO KEEP YOU CONNECTED, EVEN OFFLINE", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = Color(0xFF9FB2CC), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, textAlign = TextAlign.Center)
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
                            Text("Start with the name people know you by.", color = Color(0xFFDCE7F5), fontSize = 13.sp, lineHeight = 19.sp)
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it.take(24) },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                singleLine = true,
                                label = { Text("Display name") },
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
                                        "Your phone number is optional. Your NeaRer ID is your main identity, and your number stays private on this phone.",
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
                                Text(if (question.id == "interests") "Pick as many as you like." else "Choose the one that feels most like you.", color = Color(0xFFB9CBE1), fontSize = 12.sp)
                                Text("Take your time. You can skip this if you like. 💛", color = Color(0xFF8195AF), fontSize = 11.sp)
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
                        Text("No right or wrong answers. This just helps make NeaRer feel more like your space. 💛", color = Color(0xFFB9CBE1), fontSize = 12.sp, textAlign = TextAlign.Center)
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
                            else "Your avatar blinks, looks around and breathes gently. It works offline, with no camera needed.",
                            color = Color(0xFFB9CBE1),
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("CHOOSE A FACE THAT FEELS LIKE YOU", color = Color(0xFF9FB2CC), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.0.sp)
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
                                        NeaRerAvatarBadge(choice.id, Modifier.size(52.dp), animateMotion = isSelected)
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
                    Text("No photo? No problem. You can change this any time.", color = Color(0xFFB9CBE1), fontSize = 12.sp, textAlign = TextAlign.Center)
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
                    Text("Your ID helps people find and recognise you nearby. It is not a password or a recovery key.", color = Color(0xFF8195AF), fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 18.sp)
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
                        Text("📁  PHONE MEDIA", color = Color(0xFFFFD12D), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Allow NeaRer to display your photos, videos and music in Share. Android will show its own permission request. You decide whether to allow it.", color = Color(0xFFDCE7F5), fontSize = 13.sp, lineHeight = 19.sp)
                        Text("📡  NEARBY CONNECTIONS", color = Color(0xFFFFD12D), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Allow nearby-device access so NeaRer can discover another phone for offline sharing. On older Android versions, Android may also ask for Location access for nearby radio discovery.", color = Color(0xFFDCE7F5), fontSize = 13.sp, lineHeight = 19.sp)
                        Text("Documents and downloads are chosen through Android’s secure file picker when you open those sections. NeaRer does not get unrestricted access to every file.", color = Color(0xFF9FB2CC), fontSize = 11.sp, lineHeight = 16.sp)
                        Button(
                            onClick = {
                                if (missingPermissions.isEmpty()) {
                                    permissionSummary = "All requested Share and nearby permissions are already enabled."
                                } else {
                                    setupPermissionsLauncher.launch(missingPermissions.toTypedArray())
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD12D), contentColor = Color(0xFF152238)),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text(if (missingPermissions.isEmpty()) "Permissions already enabled ✓" else "Set up Share and nearby access") }
                        Text(permissionSummary, color = Color(0xFFB9CBE1), fontSize = 12.sp, lineHeight = 18.sp)
                        Text("You can continue without allowing these now. NeaRer will ask again when you use the feature.", color = Color(0xFF8195AF), fontSize = 11.sp, lineHeight = 16.sp)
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
            Text("Your profile is saved on this phone. You can update it whenever you like.", color = Color(0xFF71849E), fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 16.sp)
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
                                    NeaRerAvatarBadge(choice.id, Modifier.size(46.dp), animateMotion = false)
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
