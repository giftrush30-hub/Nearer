package com.nearer.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Original NeaRer brand tokens: midnight navy and gold lead the interface; mint is reserved for semantic feedback. */
internal object NeaRerPalette {
    val SignatureBlue = Color(0xFF005091)
    val SignatureGold = Color(0xFFFFC928)
    val LogoWhite = Color(0xFFFFFFFF)
    val Midnight = Color(0xFF101A2B)
    val Panel = Color(0xFF1A2940)
    val RaisedPanel = Color(0xFF203858)
    val AccentBlue = Color(0xFF2563EB)
    val Gold = Color(0xFFFFD12D)
    val Mint = Color(0xFF69E0C0)
    val TextPrimary = Color(0xFFF6F8FC)
    val TextMuted = Color(0xFFA8B6C9)
    val Border = Color(0xFF26364D)
    val LightCanvas = Color(0xFFF6F8FC)
    val LightSurface = Color(0xFFFFFFFF)
    val LightPanel = Color(0xFFEEF2F8)
    val LightTextPrimary = Color(0xFF101A2B)
    val LightTextMuted = Color(0xFF536174)
}

/** Shared Android sans-serif type scale. FontFamily.Default resolves to the platform sans-serif (Roboto on Android). */
internal object NeaRerTypography {
    val Display = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp)
    val ScreenTitle = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp)
    val SectionTitle = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp)
    val Body = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp)
    val Supporting = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp)
    val Label = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp)
    val Timestamp = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 16.sp)
}

/** Consistent spacing and corner values for new and refreshed screens. */
internal object NeaRerDimensions {
    const val Space1 = 4
    const val Space2 = 8
    const val Space3 = 12
    const val Space4 = 16
    const val Space5 = 20
    const val Space6 = 24
    const val CornerSmall = 12
    const val CornerMedium = 16
    const val CornerLarge = 22
}


/**
 * Shared department masthead: one calm layout, a distinct accent and the
 * same custom vector icon used in primary navigation.
 */
@Composable
internal fun NeaRerDepartmentHero(
    destinationId: String,
    eyebrow: String,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = NeaRerPalette.Panel,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f))
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = 0.16f),
                            NeaRerPalette.RaisedPanel.copy(alpha = 0.96f),
                            NeaRerPalette.Panel
                        )
                    )
                )
                .padding(horizontal = 17.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.size(58.dp),
                shape = RoundedCornerShape(18.dp),
                color = accent.copy(alpha = 0.13f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.34f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    NeaRerNavigationIcon(
                        destinationId = destinationId,
                        modifier = Modifier.size(32.dp),
                        active = true
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    eyebrow.uppercase(),
                    color = accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.35.sp
                )
                Text(
                    title,
                    color = NeaRerPalette.TextPrimary,
                    fontSize = 23.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    subtitle,
                    color = NeaRerPalette.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}


/**
 * NeaRer signature mark: a clean white N-form, twin gold motion strokes and
 * four small lights on the royal-blue tile. Drawn locally so it is crisp at
 * every display density and available without network or image assets.
 */
@Composable
internal fun NeaRerBrandMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val tile = Path().apply {
            moveTo(w * 0.22f, h * 0.04f)
            lineTo(w * 0.78f, h * 0.04f)
            quadraticTo(w * 0.96f, h * 0.04f, w * 0.96f, h * 0.22f)
            lineTo(w * 0.96f, h * 0.78f)
            quadraticTo(w * 0.96f, h * 0.96f, w * 0.78f, h * 0.96f)
            lineTo(w * 0.22f, h * 0.96f)
            quadraticTo(w * 0.04f, h * 0.96f, w * 0.04f, h * 0.78f)
            lineTo(w * 0.04f, h * 0.22f)
            quadraticTo(w * 0.04f, h * 0.04f, w * 0.22f, h * 0.04f)
            close()
        }
        drawPath(tile, Color(0xFF07549A))
        drawPath(
            Path().apply {
                moveTo(w * 0.29f, h * 0.70f)
                lineTo(w * 0.29f, h * 0.30f)
                lineTo(w * 0.70f, h * 0.70f)
                lineTo(w * 0.70f, h * 0.30f)
            },
            Color.White,
            style = Stroke(width = w * 0.105f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        )
        drawPath(
            Path().apply {
                moveTo(w * 0.24f, h * 0.77f)
                cubicTo(w * 0.40f, h * 0.67f, w * 0.59f, h * 0.67f, w * 0.76f, h * 0.77f)
            },
            NeaRerPalette.SignatureGold,
            style = Stroke(width = w * 0.045f, cap = StrokeCap.Round)
        )
        drawPath(
            Path().apply {
                moveTo(w * 0.34f, h * 0.84f)
                cubicTo(w * 0.46f, h * 0.78f, w * 0.55f, h * 0.78f, w * 0.67f, h * 0.84f)
            },
            NeaRerPalette.SignatureGold.copy(alpha = 0.9f),
            style = Stroke(width = w * 0.035f, cap = StrokeCap.Round)
        )
        listOf(
            Offset(w * 0.24f, h * 0.19f),
            Offset(w * 0.38f, h * 0.13f),
            Offset(w * 0.62f, h * 0.13f),
            Offset(w * 0.76f, h * 0.19f)
        ).forEach { dot ->
            drawCircle(NeaRerPalette.SignatureGold, w * 0.025f, dot)
        }
    }
}

/** Shared accent token used by separate Compose screens. */
internal val BlueAccent = NeaRerPalette.AccentBlue

/** Five clear destinations keep discovery one tap away without crowding the main menu. */
internal data class NeaRerDestination(
    val id: String,
    val label: String,
    val glyph: String
)

internal object NeaRerNavigation {
    /** Single source of truth for the five primary destinations shown by MainActivity. */
    /** A first-time user lands on the Home hub immediately after finishing setup. */
    const val defaultDestinationId = "home"

    val destinations = listOf(
        NeaRerDestination("home", "Home", "⌂"),
        NeaRerDestination("chats", "Chats", "▤"),
        NeaRerDestination("share", "Share", "⇧"),
        NeaRerDestination("games", "Games", "♟"),
        NeaRerDestination("people", "People", "◎")
    )
}

@Composable
internal fun NeaRerMoreHub(
    onOpenGames: () -> Unit,
    onOpenFlash: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "YOUR NEARER TOOLS",
                color = NeaRerPalette.Gold,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp
            )
            Text(
                "More ways to stay close",
                color = NeaRerPalette.TextPrimary,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Find more things to enjoy without filling up your main menu.",
                color = NeaRerPalette.TextMuted,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
        MoreHubCard(
            glyph = "♜",
            title = "Game Zone",
            description = "Play Ludo and other games with people you connect with.",
            accent = NeaRerPalette.Gold,
            onClick = onOpenGames
        )
        MoreHubCard(
            glyph = "⌁",
            title = "NeaRer Flash",
            description = "Send and receive quick signals when your phones can connect.",
            accent = NeaRerPalette.Gold,
            onClick = onOpenFlash
        )
    }
}

@Composable
private fun MoreHubCard(
    glyph: String,
    title: String,
    description: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                color = NeaRerPalette.RaisedPanel,
                shape = RoundedCornerShape(15.dp)
            ) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Text(glyph, color = accent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(description, color = NeaRerPalette.TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
            }
            Text("›", color = accent, fontSize = 26.sp, fontWeight = FontWeight.Light)
        }
    }
}
