package com.nearer.app

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object NeaRerInvitationPolicy {
    // Deliberately blank until a NeaRer-controlled public download domain is configured.
    // Never expose the legacy GitHub owner/repository URL as an official member link.
    const val OFFICIAL_RELEASES_URL = ""

    fun invitationText(): String {
        val message = "Come closer. Join NeaRer! Chat, share files and discover more together."
        return if (OFFICIAL_RELEASES_URL.isBlank()) message
        else "$message Get NeaRer here: $OFFICIAL_RELEASES_URL"
    }
}

@Composable
internal fun NeaRerInvitationCard(compact: Boolean, onSendApk: (() -> Unit)? = null) {
    val context = LocalContext.current
    val inviteQr = remember(NeaRerInvitationPolicy.OFFICIAL_RELEASES_URL) {
        NeaRerInvitationPolicy.OFFICIAL_RELEASES_URL.takeIf { it.startsWith("https://") }
            ?.let { OpenSendQrCode.createBitmap(it, 480).asImageBitmap() }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 13.dp else 17.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("BRING SOMEONE CLOSER", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Text("NeaRer is better together.", color = NeaRerPalette.TextPrimary, fontSize = if (compact) 15.sp else 19.sp, fontWeight = FontWeight.Bold)
            Text("Invite your people to chat, share and discover NeaRer with you.", color = NeaRerPalette.TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
            if (inviteQr != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(14.dp), color = androidx.compose.ui.graphics.Color.White, modifier = Modifier.padding(5.dp)) {
                        Image(bitmap = inviteQr, contentDescription = "Scan to open the official NeaRer download page", modifier = Modifier.padding(5.dp).size(if (compact) 88.dp else 112.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("SCAN TO JOIN", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                        Text("Open NeaRer’s official download page with your camera.", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
                        Text("Latest public APK appears when a release is published.", color = NeaRerPalette.TextMuted, fontSize = 9.sp, lineHeight = 13.sp)
                    }
                }
            } else {
                Text("The official NeaRer download link will appear here when it is ready.", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, NeaRerInvitationPolicy.invitationText())
                        runCatching {
                            context.startActivity(Intent.createChooser(intent, "Invite someone to NeaRer"))
                        }.onFailure {
                            Toast.makeText(context, "No sharing app is available right now.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                ) { Text(if (NeaRerInvitationPolicy.OFFICIAL_RELEASES_URL.isBlank()) "Invite" else "Share link", fontWeight = FontWeight.Bold, fontSize = 12.sp) }

            }
            if (onSendApk != null) {
                Button(
                    onClick = onSendApk,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.RaisedPanel, contentColor = NeaRerPalette.Gold)
                ) { Text("Share APK in Share  →", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
        }
    }
}
