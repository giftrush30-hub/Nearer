package com.nearer.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

/** Shared accent token used by separate Compose screens. */
internal val BlueAccent = NeaRerPalette.AccentBlue

/** Five persistent destinations keep the phone navigation clear and thumb-friendly. */
internal data class NeaRerDestination(
    val id: String,
    val label: String,
    val glyph: String
)

internal object NeaRerNavigation {
    /** Home, Chats, Share and Games are the only active primary departments. More is a Coming Soon directory. */
    /** A first-time user lands on the Home hub immediately after finishing setup. */
    const val defaultDestinationId = "home"

    val destinations = listOf(
        NeaRerDestination("home", "Home", "⌂"),
        NeaRerDestination("chats", "Chats", "▤"),
        NeaRerDestination("share", "Share", "⇧"),
        NeaRerDestination("games", "Games", "♟"),
        NeaRerDestination("more", "More", "⋯")
    )
}

