package com.nearer.app

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Home stays light and simple. It shows the main places people use most.
 * It does not start nearby scans or make network calls by itself.
 */
internal fun nearerHomeNearbyHint(status: String, connected: Boolean, scanning: Boolean): String {
    if (connected) return "You are linked to a nearby NeaRer phone."
    if (scanning) return "Looking for NeaRer phones nearby…"

    val normalized = status.trim().lowercase()
    return when {
        normalized.contains("turn on both wi-fi") ->
            "Turn on Wi-Fi and Bluetooth to find nearby NeaRer phones. No mobile data needed."
        normalized.contains("turn on bluetooth") || normalized.contains("turn on wi-fi") ->
            "Turn on Wi-Fi and Bluetooth to find nearby phones. No mobile data needed."
        normalized.contains("permission") || normalized.contains("location") ->
            "Allow access so NeaRer can find nearby phones."
        normalized.contains("nearby people will appear automatically") ->
            "Nearby phones show here while NeaRer is open."
        else -> "Find NeaRer phones close to you."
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
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                NeaRerPalette.Gold.copy(alpha = 0.85f),
                                NeaRerPalette.RaisedPanel
                            )
                        ),
                        CircleShape
                    )
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                NeaRerAvatarBadge(avatarId, Modifier.size(52.dp), animateMotion = true)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    "YOUR NEARER",
                    color = NeaRerPalette.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    "Good to see you, $firstName",
                    color = NeaRerPalette.TextPrimary,
                    style = NeaRerTypography.Display,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "What do you want to do?",
                    color = NeaRerPalette.TextMuted,
                    style = NeaRerTypography.Supporting
                )
            }
        }

        ConnectionModeCard(
            onlineMode = onlineMode,
            onModeChange = onOnlineModeChange
        )

        if (onlineMode) {
            GiftRushOnlineAccountCard(onlineMode = true)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HomeActionTile(
                title = "Chats",
                subtitle = "Your messages",
                glyph = "✉",
                modifier = Modifier.weight(1f)
            ) { onOpen("Chats") }

            HomeActionTile(
                title = "Share",
                subtitle = "Send files",
                glyph = "⇧",
                modifier = Modifier.weight(1f)
            ) { onOpen("Share") }
        }

        HomeWideActionTile(
            title = "Games",
            subtitle = "Play with friends",
            glyph = "♟",
            onClick = { onOpen("Games") }
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpen("Nearby") },
            color = NeaRerPalette.Panel,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, NeaRerPalette.Border)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    color = NeaRerPalette.RaisedPanel,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            "◎",
                            color = NeaRerPalette.Gold,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        "Nearby phones",
                        color = NeaRerPalette.TextPrimary,
                        style = NeaRerTypography.Label
                    )
                    Text(
                        nearbyStatus,
                        color = NeaRerPalette.TextMuted,
                        style = NeaRerTypography.Supporting,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text("›", color = NeaRerPalette.Gold, fontSize = 24.sp)
            }
        }
    }
}

@Composable
private fun HomeActionTile(
    title: String,
    subtitle: String,
    glyph: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(112.dp)
            .clickable(onClick = onClick),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(19.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                glyph,
                color = NeaRerPalette.Gold,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    title,
                    color = NeaRerPalette.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    subtitle,
                    color = NeaRerPalette.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeWideActionTile(
    title: String,
    subtitle: String,
    glyph: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clickable(onClick = onClick),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Surface(
                modifier = Modifier.size(43.dp),
                color = NeaRerPalette.RaisedPanel,
                shape = RoundedCornerShape(13.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        glyph,
                        color = NeaRerPalette.Gold,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    title,
                    color = NeaRerPalette.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    subtitle,
                    color = NeaRerPalette.TextMuted,
                    fontSize = 11.sp
                )
            }
            Text("›", color = NeaRerPalette.Gold, fontSize = 24.sp)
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
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    "APP MODE",
                    color = NeaRerPalette.TextMuted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    if (onlineMode) "Online" else "Offline",
                    color = NeaRerPalette.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (onlineMode) "Use online features" else "Use NeaRer without data",
                    color = NeaRerPalette.TextMuted,
                    fontSize = 10.sp
                )
            }
            Switch(
                checked = onlineMode,
                onCheckedChange = onModeChange
            )
        }
    }
}
