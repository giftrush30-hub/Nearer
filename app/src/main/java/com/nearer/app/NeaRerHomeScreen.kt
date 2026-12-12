package com.nearer.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Home is a calm starting point, not a directory of every NeaRer feature.
 * It renders no department data and does not start discovery or network work.
 */
internal fun nearerHomeNearbyHint(status: String, connected: Boolean, scanning: Boolean): String {
    if (connected) return "Connected to a nearby NeaRer phone."
    if (scanning) return "Looking for nearby NeaRer phones…"

    val normalized = status.trim().lowercase()
    return when {
        normalized.contains("turn on bluetooth") ||
            normalized.contains("turn on wi-fi") ||
            normalized.contains("turn on both wi-fi") ->
            "Turn on Wi-Fi and Bluetooth to find nearby NeaRer phones. No mobile data needed."
        normalized.contains("permission") || normalized.contains("location") -> status
        normalized.contains("nearby people will appear automatically") ->
            "Nearby discovery is ready. People appear automatically while NeaRer is open."
        else -> "Find people and connect nearby."
    }
}

@Composable
internal fun NeaRerHomeScreen(
    displayName: String,
    avatarId: String,
    nearbyStatus: String,
    onlineMode: Boolean,
    onOnlineModeChange: (Boolean) -> Unit,
    onOpen: (String) -> Unit
) {
    val firstName = displayName.trim().substringBefore(" ").ifBlank { "friend" }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(NeaRerPalette.RaisedPanel, CircleShape)
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                NeaRerAvatarBadge(avatarId, Modifier.size(48.dp), animateMotion = true)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    "Good to see you, $firstName",
                    color = NeaRerPalette.TextPrimary,
                    fontSize = 23.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "What would you like to do?",
                    color = NeaRerPalette.TextMuted,
                    fontSize = 14.sp,
                    lineHeight = 19.sp
                )
            }
        }

        ConnectionModeCard(onlineMode = onlineMode, onModeChange = onOnlineModeChange)
        if (onlineMode) GiftRushOnlineAccountCard(onlineMode = true)

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HomeDepartmentCard(
                    title = "Chats",
                    description = "Your messages",
                    glyph = "✉",
                    accent = Color(0xFF83BCEB),
                    modifier = Modifier.weight(1f)
                ) { onOpen("Chats") }
                HomeDepartmentCard(
                    title = "Share",
                    description = "Send and receive",
                    glyph = "⇧",
                    accent = Color(0xFF78C9D8),
                    modifier = Modifier.weight(1f)
                ) { onOpen("Share") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HomeDepartmentCard(
                    title = "Nearby",
                    description = nearbyStatus.ifBlank { "People around you" },
                    glyph = "◎",
                    accent = Color(0xFF79C99A),
                    modifier = Modifier.weight(1f),
                    descriptionMaxLines = 2
                ) { onOpen("Nearby") }
                HomeDepartmentCard(
                    title = "Games",
                    description = "Play with friends",
                    glyph = "♟",
                    accent = Color(0xFFB49AEF),
                    modifier = Modifier.weight(1f)
                ) { onOpen("Games") }
            }
        }

        HomeMoreCard(onClick = { onOpen("More") }, onFlashClick = { onOpen("Flash") })
    }
}

@Composable
private fun HomeDepartmentCard(
    title: String,
    description: String,
    glyph: String,
    accent: Color,
    modifier: Modifier,
    descriptionMaxLines: Int = 1,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(128.dp)
            .clickable(onClick = onClick),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 17.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                glyph,
                color = accent,
                fontSize = 27.sp,
                lineHeight = 31.sp,
                fontWeight = FontWeight.Medium
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    title,
                    color = NeaRerPalette.TextPrimary,
                    fontSize = 18.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    description,
                    color = NeaRerPalette.TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = descriptionMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeMoreCard(onClick: () -> Unit, onFlashClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onClick),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(NeaRerPalette.RaisedPanel, RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("⋯", color = NeaRerPalette.Gold, fontSize = 25.sp, fontWeight = FontWeight.Medium)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        "More",
                        color = NeaRerPalette.TextPrimary,
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "More tools and features",
                        color = NeaRerPalette.TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                Text("›", color = NeaRerPalette.Gold, fontSize = 26.sp, fontWeight = FontWeight.Light)
            }
            Surface(
                modifier = Modifier
                    .size(42.dp)
                    .clickable(onClick = onFlashClick),
                color = NeaRerPalette.RaisedPanel,
                shape = RoundedCornerShape(13.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("ϟ", color = NeaRerPalette.Gold, fontSize = 24.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun ConnectionModeCard(
    onlineMode: Boolean,
    onModeChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(17.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    "Connection",
                    color = NeaRerPalette.TextPrimary,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    if (onlineMode) "Online services" else "Ready to use offline",
                    color = NeaRerPalette.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    if (onlineMode) "Online" else "Offline",
                    color = if (onlineMode) NeaRerPalette.Gold else NeaRerPalette.TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Switch(
                    checked = onlineMode,
                    onCheckedChange = onModeChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = NeaRerPalette.Gold,
                        checkedTrackColor = NeaRerPalette.Gold.copy(alpha = 0.30f),
                        checkedBorderColor = NeaRerPalette.Gold.copy(alpha = 0.55f),
                        uncheckedThumbColor = NeaRerPalette.TextMuted,
                        uncheckedTrackColor = NeaRerPalette.Midnight,
                        uncheckedBorderColor = NeaRerPalette.Border
                    )
                )
            }
        }
    }
}
