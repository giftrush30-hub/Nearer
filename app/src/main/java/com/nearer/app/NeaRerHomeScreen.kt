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
 * NeaRer Home is the single entry point for nearby discovery and the four active
 * destinations. Future departments are visible as Coming Soon, never as broken routes.
 */
@Composable
internal fun NeaRerHomeScreen(
    displayName: String,
    avatarId: String,
    onOpen: (String) -> Unit
) {
    val firstName = displayName.trim().substringBefore(" ").ifBlank { "friend" }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp)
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
                Text("YOUR NEARER SPACE", color = NeaRerPalette.Gold, fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Text("Good to see you, $firstName", color = NeaRerPalette.TextPrimary,
                    style = NeaRerTypography.Display, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Your world, a little closer.", color = NeaRerPalette.TextMuted,
                    style = NeaRerTypography.Supporting)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = NeaRerPalette.Panel,
            border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.28f))
        ) {
            Box(
                modifier = Modifier.background(
                    Brush.linearGradient(listOf(Color(0xFF203B5D), Color(0xFF172A43), Color(0xFF18283D)))
                ).padding(19.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text("WELCOME TO NEARER", color = NeaRerPalette.Gold, fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                    Text("Your people. Your conversations. Your everyday.",
                        color = NeaRerPalette.TextPrimary, fontSize = 22.sp, lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold)
                    Text("Chat privately, share files nearby and enjoy games with people around you.",
                        color = Color(0xFFD0DCEC), fontSize = 13.sp, lineHeight = 19.sp)
                    Surface(
                        modifier = Modifier.clickable { onOpen("Chats") },
                        shape = RoundedCornerShape(13.dp), color = NeaRerPalette.Gold
                    ) {
                        Text("Open your chats  →", modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                            color = NeaRerPalette.Midnight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth().clickable { onOpen("Nearby") },
            color = NeaRerPalette.Panel,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.32f))
        ) {
            Row(
                modifier = Modifier.padding(17.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Surface(modifier = Modifier.size(48.dp), color = NeaRerPalette.RaisedPanel,
                    shape = CircleShape) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("◎", color = NeaRerPalette.Gold, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("NEARBY NEARER", color = NeaRerPalette.Gold, fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                    Text("Find people around you", color = NeaRerPalette.TextPrimary,
                        style = NeaRerTypography.Label)
                    Text("One place to discover and connect. Chats, Share and Games use the same nearby connection.",
                        color = NeaRerPalette.TextMuted, style = NeaRerTypography.Supporting)
                }
                Text("›", color = NeaRerPalette.Gold, fontSize = 26.sp)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            HomeSectionHeading("Your NeaRer", "The four things available now")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                HomeActionTile("Chats", "Messages and contacts", "✉", Modifier.weight(1f), "💬") { onOpen("Chats") }
                HomeActionTile("Share", "Send and receive files", "⇧", Modifier.weight(1f), "📁") { onOpen("Share") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                HomeActionTile("Games", "Play with your people", "♟", Modifier.weight(1f), "🎲") { onOpen("Games") }
                HomeActionTile("Nearby", "Discover NeaRer users", "◎", Modifier.weight(1f), "📡") { onOpen("Nearby") }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeSectionHeading("More is coming", "We're keeping NeaRer focused while the next departments are prepared.")
            listOf(
                "Studio" to "Video, photo and sound creation",
                "Library" to "Books, reading and listening",
                "Movies" to "Watch and enjoy together",
                "Business" to "Tools for businesses",
                "Wallet" to "Payments and money tools",
                "Academy" to "Guided learning",
                "Directory" to "Places and communities",
            "People" to "A separate people directory",
            "File Hub" to "A dedicated file organisation space",
            "Flash" to "Quick nearby signals",
            "Community" to "Groups and community spaces"
            ).forEach { (name, description) ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NeaRerPalette.Panel.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(15.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(name, color = NeaRerPalette.TextPrimary, style = NeaRerTypography.Label)
                            Text(description, color = NeaRerPalette.TextMuted, style = NeaRerTypography.Supporting)
                        }
                        Text("COMING SOON", color = NeaRerPalette.Gold, fontSize = 9.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    }
                }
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
        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(glyph, color = NeaRerPalette.Gold, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(emoji, fontSize = 17.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = NeaRerPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = NeaRerPalette.TextMuted, fontSize = 11.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
