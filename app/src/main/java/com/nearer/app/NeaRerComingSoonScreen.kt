package com.nearer.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun NeaRerComingSoonScreen(
    title: String,
    subtitle: String,
    description: String,
    highlights: List<String>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("‹  BACK TO MORE", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold)
        }
        Surface(modifier = Modifier.fillMaxWidth(), color = NeaRerPalette.Panel, shape = RoundedCornerShape(26.dp)) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Surface(color = NeaRerPalette.Midnight, shape = RoundedCornerShape(50.dp)) {
                    Text("COMING SOON", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp, modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp))
                }
                Text(title, color = NeaRerPalette.TextPrimary, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
                Text(subtitle, color = NeaRerPalette.Gold, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(description, color = NeaRerPalette.TextMuted, fontSize = 13.sp, lineHeight = 20.sp)
                Spacer(Modifier.padding(top = 2.dp))
                Text("WHAT WE'RE PREPARING", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                highlights.forEachIndexed { index, item ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${index + 1}", color = NeaRerPalette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(item, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
                Text("We're preparing this space carefully. It will appear here when it's ready.", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }
    }
}
