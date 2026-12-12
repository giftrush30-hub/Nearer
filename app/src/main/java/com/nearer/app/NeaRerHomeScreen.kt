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
 * Personal landing page for NeaRer. This is deliberately a lightweight directory:
 * it renders no department data, starts no discovery scans and makes no network calls.
 */
/**
 * Keep the Home Nearby shortcut useful without showing a fake connecting state.
 * Startup radio guidance is surfaced immediately; live connection/search state wins.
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
        else -> "Find and connect to people close to you."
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Box(
                modifier = Modifier.size(58.dp).background(
                    Brush.linearGradient(listOf(NeaRerPalette.Gold.copy(alpha = 0.8f), NeaRerPalette.RaisedPanel)),
                    CircleShape
                ).padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                NeaRerAvatarBadge(avatarId, Modifier.size(52.dp), animateMotion = true)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("YOUR NEARER SPACE", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text("Good to see you, $firstName", color = NeaRerPalette.TextPrimary, style = NeaRerTypography.Display, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("What would you like to do today?", color = NeaRerPalette.TextMuted, style = NeaRerTypography.Supporting)
            }
        }
        ConnectionModeCard(onlineMode = onlineMode, onModeChange = onOnlineModeChange)
        if (onlineMode) GiftRushOnlineAccountCard(onlineMode = true)
        FlashHomeCard(onClick = { onOpen("Flash") })
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            HomeActionTile("Chats", "Your messages", "✉", Modifier.weight(1f), "💬") { onOpen("Chats") }
            HomeActionTile("Share", "Send anything", "⇧", Modifier.weight(1f), "📁") { onOpen("Share") }
        }
        NeaRerInvitationCard(compact = true, onSendApk = { onOpen("Share") })
        Surface(
            modifier = Modifier.fillMaxWidth().clickable { onOpen("Nearby") },
            color = NeaRerPalette.Panel,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, NeaRerPalette.Border)
        ) {
            Row(Modifier.padding(horizontal = 15.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Surface(modifier = Modifier.size(40.dp), color = NeaRerPalette.RaisedPanel, shape = RoundedCornerShape(12.dp)) {
                    Box(contentAlignment = Alignment.Center) { Text("◎", color = NeaRerPalette.Gold, fontSize = 23.sp, fontWeight = FontWeight.Bold) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Nearby", color = NeaRerPalette.TextPrimary, style = NeaRerTypography.Label)
                    Text(nearbyStatus, color = NeaRerPalette.TextMuted, style = NeaRerTypography.Supporting, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text("›", color = NeaRerPalette.Gold, fontSize = 24.sp)
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth().clickable { onOpen("More") },
            color = NeaRerPalette.Panel,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, NeaRerPalette.Border)
        ) {
            Row(Modifier.padding(horizontal = 15.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Surface(modifier = Modifier.size(40.dp), color = NeaRerPalette.RaisedPanel, shape = RoundedCornerShape(12.dp)) {
                    Box(contentAlignment = Alignment.Center) { Text("⋯", color = NeaRerPalette.Gold, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Explore more", color = NeaRerPalette.TextPrimary, style = NeaRerTypography.Label)
                    Text("Studio, Library, Movies and other tools.", color = NeaRerPalette.TextMuted, style = NeaRerTypography.Supporting)
                }
                Text("›", color = NeaRerPalette.Gold, fontSize = 24.sp)
            }
        }
    }
}

@Composable
private fun FlashHomeCard(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = Color.Transparent,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(Color(0xFF263B5B), Color(0xFF101B2D), Color(0xFF17243A))))
                .padding(horizontal = 17.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.size(54.dp),
                color = NeaRerPalette.Gold.copy(alpha = 0.13f),
                shape = RoundedCornerShape(17.dp),
                border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.35f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("ϟ", color = NeaRerPalette.Gold, fontSize = 31.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("NEARER FLASH", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.25.sp)
                    Surface(color = NeaRerPalette.Gold.copy(alpha = 0.14f), shape = RoundedCornerShape(20.dp)) {
                        Text("SIGNAL", modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp), color = NeaRerPalette.Gold, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text("Send preset signals without mobile data", color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Cellular voice coverage required · Airtime may apply", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("EXPLORE FLASH  ›", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
            }
            Text("›", color = NeaRerPalette.Gold, fontSize = 27.sp, fontWeight = FontWeight.Light)
        }
    }
}

@Composable
private fun HomeSectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = NeaRerPalette.TextPrimary, style = NeaRerTypography.SectionTitle)
        Text(subtitle, color = NeaRerPalette.TextMuted, style = NeaRerTypography.Supporting)
    }
}

@Composable
private fun HomeActionTile(
    title: String,
    subtitle: String,
    glyph: String,
    modifier: Modifier,
    emoji: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.height(106.dp).clickable(onClick = onClick),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(glyph, color = NeaRerPalette.Gold, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(emoji, fontSize = 17.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = NeaRerPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = NeaRerPalette.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeFeatureTile(
    title: String,
    description: String,
    glyph: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.height(104.dp).clickable(onClick = onClick),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(17.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier.size(38.dp),
                color = NeaRerPalette.RaisedPanel,
                shape = RoundedCornerShape(12.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(glyph, color = NeaRerPalette.Gold, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(description, color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("CONNECTION", color = NeaRerPalette.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(if (onlineMode) "Online services" else "Offline ready", color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier.background(NeaRerPalette.Midnight, RoundedCornerShape(12.dp)).padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf(false to "Offline", true to "Online").forEach { (online, label) ->
                    Surface(
                        modifier = Modifier.clickable { onModeChange(online) },
                        color = if (onlineMode == online) NeaRerPalette.RaisedPanel else Color.Transparent,
                        shape = RoundedCornerShape(9.dp)
                    ) {
                        Text(
                            label,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            color = if (onlineMode == online) NeaRerPalette.Gold else NeaRerPalette.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeChoice(
    title: String,
    subtitle: String,
    symbol: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = if (selected) NeaRerPalette.RaisedPanel else NeaRerPalette.Midnight,
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) NeaRerPalette.Gold else NeaRerPalette.Border
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(symbol, color = if (selected) NeaRerPalette.Gold else NeaRerPalette.TextMuted, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(title, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, color = NeaRerPalette.TextMuted, fontSize = 10.sp)
            if (selected) Text("SELECTED", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}
