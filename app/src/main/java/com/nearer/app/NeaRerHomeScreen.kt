package com.nearer.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
                "WELCOME TO YOUR SPACE 💛",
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
                "Your people, your ideas and lots to enjoy — all in one place.",
                color = NeaRerPalette.TextMuted,
                style = NeaRerTypography.Body
            )
            Text(
                "ONE APP, MANY POSSIBILITIES",
                color = NeaRerPalette.Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeSectionHeading("Start here 👋", "What would you like to do?")
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                QuickAccessTile("Chats", "Your chats", "01", Modifier.weight(1f)) { onOpen("Chats") }
                QuickAccessTile("Share", "Share things", "02", Modifier.weight(1f)) { onOpen("Share") }
                QuickAccessTile("People", "Meet people", "03", Modifier.weight(1f)) { onOpen("People") }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeSectionHeading("Stay close 💬", "Find your people and spend time together")
            DepartmentRow("People", "Find people around you and say hello", "👋") { onOpen("People") }
            DepartmentRow("Community", "Meet, chat and have fun together", "💬") { onOpen("Games") }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeSectionHeading("Make something 🎨", "Try your ideas and learn as you go")
            DepartmentRow("Studio", "Make lovely videos, photos and sounds", "🎬") { onOpen("Studio") }
            DepartmentRow("Film School", "Easy lessons, one step at a time", "🎓") { onOpen("Academy") }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeSectionHeading("Read and watch 📚", "Pick up where you left off")
            DepartmentRow("Library", "Read, listen and learn at your own pace", "📚") { onOpen("Library") }
            DepartmentRow("Movies", "Your videos, ready when you are", "🎥") { onOpen("Movies") }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeSectionHeading("More to explore ✨", "A few more things you can do")
            DepartmentRow("Business Center", "Simple tools to help your business grow", "💼") { onOpen("Business Center") }
            DepartmentRow("File Hub", "Find your files without the stress", "📁") { onOpen("File Hub") }
            DepartmentRow("Fast Share", "Send files to people nearby", "⚡") { onOpen("Fast Share") }
            ComingSoonRow("NeaRer Wallet", "Something helpful is on the way. Stay tuned! 💛")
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
                    Text(monogram, color = NeaRerPalette.Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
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
