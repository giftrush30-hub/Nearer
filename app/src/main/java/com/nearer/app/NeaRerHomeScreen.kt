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
    if (scanning) return "Looking for nearby NeaRer phones…"

    val normalized = status.trim().lowercase()
    return when {
        normalized.contains("turn on bluetooth") ||
            normalized.contains("turn on wi-fi") ||
            normalized.contains("turn on both wi-fi") ->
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
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = NeaRerPalette.Panel,
            shape = RoundedCornerShape(25.dp),
            border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.24f))
        ) {
            Row(
                modifier = Modifier
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF263F60), NeaRerPalette.RaisedPanel, NeaRerPalette.Panel)
                        )
                    )
                    .padding(horizontal = 18.dp, vertical = 19.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        "YOUR NEARER",
                        color = NeaRerPalette.Gold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        "Good to see you, $firstName",
                        color = NeaRerPalette.TextPrimary,
                        fontSize = 23.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Your world, closer.",
                        color = Color(0xFFD4DCE8),
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(NeaRerPalette.Gold, NeaRerPalette.RaisedPanel)
                            ),
                            CircleShape
                        )
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    NeaRerAvatarBadge(avatarId, Modifier.size(60.dp), animateMotion = true)
                }
            }
        }

        ConnectionModeCard(
            onlineMode = onlineMode,
            onModeChange = onOnlineModeChange
        )

        if (onlineMode) {
            NeaRerOnlineAccountCard(onlineMode = true)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HomeActionTile(
                title = "Chats",
                subtitle = "Your messages",
                destinationId = "chats",
                modifier = Modifier.weight(1f)
            ) { onOpen("Chats") }

            HomeActionTile(
                title = "Share",
                subtitle = "Send files",
                destinationId = "share",
                modifier = Modifier.weight(1f)
            ) { onOpen("Share") }
        }

        HomeWideActionTile(
            title = "Games",
            subtitle = "Play with friends",
            destinationId = "games",
            onClick = { onOpen("Games") }
        )

        Surface(
            modifier = Modifier.fillMaxWidth().clickable { onOpen("More") },
            color = NeaRerPalette.Panel,
            shape = RoundedCornerShape(21.dp),
            border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.30f))
        ) {
            Row(
                modifier = Modifier
                    .background(Brush.linearGradient(listOf(Color(0xFF263F60), NeaRerPalette.RaisedPanel, NeaRerPalette.Panel)))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    color = NeaRerPalette.Gold.copy(alpha = 0.13f),
                    shape = RoundedCornerShape(15.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.32f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("✦", color = NeaRerPalette.Gold, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("More departments", color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("Explore everything coming to NeaRer", color = Color(0xFFD4DCE8), fontSize = 13.sp, lineHeight = 18.sp)
                }
                Text("VIEW ALL  ›", color = NeaRerPalette.Gold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpen("People") },
            color = NeaRerPalette.Panel,
            shape = RoundedCornerShape(21.dp),
            border = BorderStroke(1.dp, Color(0xFF55D6A6).copy(alpha = 0.22f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    color = Color(0xFF55D6A6).copy(alpha = 0.13f),
                    shape = RoundedCornerShape(15.dp),
                    border = BorderStroke(1.dp, Color(0xFF55D6A6).copy(alpha = 0.28f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        NeaRerNavigationIcon(
                            destinationId = "people",
                            modifier = Modifier.size(28.dp),
                            active = true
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
                        color = Color(0xFFD4DCE8),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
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
    destinationId: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(112.dp)
            .clickable(onClick = onClick),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(21.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            val accent = when (destinationId) {
                "chats" -> Color(0xFF55A7FF)
                "share" -> Color(0xFF42D6C5)
                else -> NeaRerPalette.Gold
            }
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(15.dp),
                color = accent.copy(alpha = 0.13f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    NeaRerNavigationIcon(
                        destinationId = destinationId,
                        modifier = Modifier.size(27.dp),
                        active = true
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    title,
                    color = NeaRerPalette.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 22.sp
                )
                Text(
                    subtitle,
                    color = Color(0xFFD4DCE8),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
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
    destinationId: String,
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
            val accent = when (destinationId) {
                "games" -> Color(0xFFB69AFF)
                else -> NeaRerPalette.Mint
            }
            Surface(
                modifier = Modifier.size(50.dp),
                color = accent.copy(alpha = 0.13f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    NeaRerNavigationIcon(
                        destinationId = destinationId,
                        modifier = Modifier.size(29.dp),
                        active = true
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
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 21.sp
                )
                Text(
                    subtitle,
                    color = Color(0xFFD4DCE8),
                    fontSize = 13.sp,
                    lineHeight = 18.sp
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
                    color = Color(0xFFD4DCE8),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            Switch(
                checked = onlineMode,
                onCheckedChange = onModeChange
            )
        }
    }
}
