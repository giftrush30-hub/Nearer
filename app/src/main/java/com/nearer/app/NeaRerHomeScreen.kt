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
@Composable
internal fun NeaRerHomeScreen(
    displayName: String,
    avatarId: String,
    onlineMode: Boolean,
    onOnlineModeChange: (Boolean) -> Unit,
    onOpen: (String) -> Unit
) {
    val firstName = displayName.trim().substringBefore(" ").ifBlank { "friend" }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(NeaRerPalette.Gold.copy(alpha = 0.8f), NeaRerPalette.RaisedPanel)
                        ),
                        CircleShape
                    )
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                NeaRerAvatarBadge(avatarId, Modifier.size(56.dp), animateMotion = true)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "YOUR NEARER SPACE",
                    color = NeaRerPalette.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp
                )
                Text(
                    "Good to see you, $firstName",
                    color = NeaRerPalette.TextPrimary,
                    style = NeaRerTypography.Display,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Your world, a little closer.",
                    color = NeaRerPalette.TextMuted,
                    style = NeaRerTypography.Supporting
                )
            }
        }

        ConnectionModeCard(onlineMode = onlineMode, onModeChange = onOnlineModeChange)
        GiftRushOnlineAccountCard(onlineMode = onlineMode)

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = NeaRerPalette.Panel,
            border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.28f))
        ) {
            Box(
                modifier = Modifier
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF203B5D), Color(0xFF172A43), Color(0xFF18283D))
                        )
                    )
                    .padding(19.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text(
                        "WELCOME TO NEARER",
                        color = NeaRerPalette.Gold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp
                    )
                    Text(
                        "Your people. Your ideas. Your everyday.",
                        color = NeaRerPalette.TextPrimary,
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Chat, share files, create, learn and enjoy — all from one simple home.",
                        color = Color(0xFFD0DCEC),
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Surface(
                        modifier = Modifier.clickable { onOpen("Chats") },
                        shape = RoundedCornerShape(13.dp),
                        color = NeaRerPalette.Gold
                    ) {
                        Text(
                            "Open your chats  →",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                            color = NeaRerPalette.Midnight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        NeaRerInvitationCard(compact = true, onSendApk = { onOpen("Share") })

        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            HomeSectionHeading("Start something", "Your everyday shortcuts")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                HomeActionTile("Chats", "Messages", "✉", Modifier.weight(1f), "💬") { onOpen("Chats") }
                HomeActionTile("Share", "Send files", "⇧", Modifier.weight(1f), "📁") { onOpen("Share") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                HomeActionTile("Nearby", "Find nearby phones", "◎", Modifier.weight(1f), "👥") { onOpen("Nearby") }
                HomeActionTile("Create", "Make something", "✦", Modifier.weight(1f), "🎬") { onOpen("Studio") }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            HomeSectionHeading("Explore NeaRer", "More ways to create, discover and enjoy")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                HomeFeatureTile("Studio", "Videos, photos and sound", "▣", Modifier.weight(1f)) { onOpen("Studio") }
                HomeFeatureTile("Library", "Read, listen and learn", "▤", Modifier.weight(1f)) { onOpen("Library") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                HomeFeatureTile("Movies", "Enjoy your media", "▶", Modifier.weight(1f)) { onOpen("Movies") }
                HomeFeatureTile("More tools", "Explore all departments", "⋯", Modifier.weight(1f)) { onOpen("More") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                HomeFeatureTile("Business", "Tools for your work", "◇", Modifier.weight(1f)) { onOpen("Business Center") }
                HomeFeatureTile("Your files", "Browse saved files", "▱", Modifier.weight(1f)) { onOpen("File Hub") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                HomeFeatureTile("Community", "Posts and conversations", "◎", Modifier.weight(1f)) { onOpen("Community") }
                HomeFeatureTile("Learn", "Simple guided lessons", "✎", Modifier.weight(1f)) { onOpen("Academy") }
                HomeFeatureTile("Fast Share", "Share beyond NeaRer", "↗", Modifier.weight(1f)) { onOpen("Fast Share") }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth().clickable { onOpen("Nearby") },
            color = NeaRerPalette.Panel,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, NeaRerPalette.Border)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    color = NeaRerPalette.RaisedPanel,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("◎", color = NeaRerPalette.Gold, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Nearby hub", color = NeaRerPalette.TextPrimary, style = NeaRerTypography.Label)
                    Text(
                        "Find NeaRer phones, discover people and connect nearby.",
                        color = NeaRerPalette.TextMuted,
                        style = NeaRerTypography.Supporting
                    )
                }
                Text("›", color = NeaRerPalette.Gold, fontSize = 25.sp)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = NeaRerPalette.Panel.copy(alpha = 0.72f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, NeaRerPalette.Border)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Text("◈", color = NeaRerPalette.Gold, fontSize = 23.sp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("NeaRer Wallet", color = NeaRerPalette.TextPrimary, style = NeaRerTypography.Label)
                    Text("A new part of NeaRer is on the way.", color = NeaRerPalette.TextMuted, style = NeaRerTypography.Supporting)
                }
                Text("COMING SOON", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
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
        shape = RoundedCornerShape(21.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("◈", color = NeaRerPalette.Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("YOUR CONNECTION MODE", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                    Text("Choose how NeaRer works", color = NeaRerPalette.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Text(if (onlineMode) "ONLINE" else "OFFLINE", color = if (onlineMode) NeaRerPalette.Mint else NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                ModeChoice(
                    title = "OFFLINE",
                    subtitle = "No internet needed",
                    symbol = "⌁",
                    selected = !onlineMode,
                    modifier = Modifier.weight(1f),
                    onClick = { onModeChange(false) }
                )
                ModeChoice(
                    title = "ONLINE",
                    subtitle = "Internet services",
                    symbol = "◎",
                    selected = onlineMode,
                    modifier = Modifier.weight(1f),
                    onClick = { onModeChange(true) }
                )
            }
            Text(
                if (onlineMode) {
                    "Turn on mobile data or connect to Wi-Fi to use NeaRer online services. Nearby chats and file sharing can still work without internet."
                } else {
                    "Use nearby chats, local sharing and saved content without mobile data. Switch to Online whenever you need internet-powered services."
                },
                color = NeaRerPalette.TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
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
