package com.nearer.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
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
 * Lightweight department directory. It contains labels and local click routes only;
 * it does not create department repositories, scan files, or preload department data.
 */
@Composable
internal fun NeaRerHomeScreen(
    displayName: String,
    onOpen: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                "YOUR SPACE",
                color = NeaRerPalette.Gold,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            Text(
                "Welcome, ${displayName.trim().ifBlank { "friend" }}",
                color = NeaRerPalette.TextPrimary,
                style = NeaRerTypography.Display
            )
            Text(
                "Chat, create and share — all in one place.",
                color = NeaRerPalette.TextMuted,
                style = NeaRerTypography.Body
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeSectionHeading("Quick access", "The things you may need first")
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                QuickAccessTile("Chats", "Messages", "01", Modifier.weight(1f)) { onOpen("Chats") }
                QuickAccessTile("Share", "Send files", "02", Modifier.weight(1f)) { onOpen("Share") }
                QuickAccessTile("People", "Find people", "03", Modifier.weight(1f)) { onOpen("People") }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeSectionHeading("Connect", "Stay close to your people")
            DepartmentRow("People", "Find and connect with nearby people", "P") { onOpen("People") }
            DepartmentRow("Community", "Groups, conversations and shared games", "C") { onOpen("Games") }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeSectionHeading("Create", "Bring your ideas to life")
            DepartmentRow("Studio", "Edit videos, photos and sound", "S") { onOpen("Studio") }
            DepartmentRow("Film School", "Learn step by step, at your pace", "F") { onOpen("Academy") }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeSectionHeading("Read and watch", "Enjoy your saved content")
            DepartmentRow("Library", "Books, Bible, dictionary and audio", "L") { onOpen("Library") }
            DepartmentRow("Movies", "Your saved videos and movie collection", "M") { onOpen("Movies") }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeSectionHeading("Tools", "Useful spaces for everyday work")
            DepartmentRow("Business Center", "Manage your business tools", "B") { onOpen("Business Center") }
            DepartmentRow("File Hub", "Browse and organise files on your phone", "H") { onOpen("File Hub") }
            DepartmentRow("Fast Share", "Share with phones using a local Wi-Fi link", "F") { onOpen("Fast Share") }
            ComingSoonRow("NeaRer Wallet", "A new way to manage payments is coming")
        }
    }
}

@Composable
private fun HomeSectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = NeaRerPalette.TextPrimary, style = NeaRerTypography.SectionTitle)
        Text(subtitle, color = NeaRerPalette.TextMuted, style = NeaRerTypography.Supporting)
    }
}

@Composable
private fun QuickAccessTile(
    title: String,
    subtitle: String,
    number: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(number, color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = NeaRerPalette.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun DepartmentRow(
    title: String,
    description: String,
    monogram: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                color = NeaRerPalette.RaisedPanel,
                shape = RoundedCornerShape(13.dp)
            ) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Text(monogram, color = NeaRerPalette.Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = NeaRerPalette.TextPrimary, style = NeaRerTypography.Label)
                Text(description, color = NeaRerPalette.TextMuted, style = NeaRerTypography.Supporting, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text("›", color = NeaRerPalette.Gold, fontSize = 25.sp, fontWeight = FontWeight.Light)
        }
    }
}

@Composable
private fun ComingSoonRow(title: String, description: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NeaRerPalette.Panel.copy(alpha = 0.65f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                color = NeaRerPalette.RaisedPanel,
                shape = RoundedCornerShape(13.dp)
            ) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Text("W", color = NeaRerPalette.Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = NeaRerPalette.TextPrimary, style = NeaRerTypography.Label)
                Text(description, color = NeaRerPalette.TextMuted, style = NeaRerTypography.Supporting)
            }
            Text("COMING SOON", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
        }
    }
}
