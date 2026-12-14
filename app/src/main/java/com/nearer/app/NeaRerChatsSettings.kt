package com.nearer.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One familiar home for a member's Chats profile, privacy and account controls.
 * Local profile data remains on this phone; online account controls use the
 * existing NeaRer service and do not replace the offline identity.
 */
@Composable
internal fun NeaRerChatsSettingsDialog(
    onlineMode: Boolean,
    readReceiptsEnabled: Boolean,
    onReadReceiptsEnabledChange: (Boolean) -> Unit,
    contactIdentitySharingEnabled: Boolean,
    onContactIdentitySharingEnabledChange: (Boolean) -> Unit,
    onRequestNotifications: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val localPreferences = remember(context) {
        context.getSharedPreferences("nearer_local", android.content.Context.MODE_PRIVATE)
    }
    val displayName = localPreferences.getString("display_name", "NeaRer User")
        ?.takeIf { it.isNotBlank() } ?: "NeaRer User"
    val avatarId = localPreferences.getString("profile_avatar_id", "orbit") ?: "orbit"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Chats settings", fontWeight = FontWeight.Bold)
                Text("Your profile, privacy and account", fontSize = 11.sp, color = NeaRerPalette.TextMuted)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NeaRerPalette.RaisedPanel,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Border)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(58.dp),
                            shape = CircleShape,
                            color = NeaRerPalette.Panel,
                            border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.35f))
                        ) {
                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                NeaRerAvatarBadge(avatarId, Modifier.size(54.dp), animateMotion = false)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(displayName, color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Your NeaRer profile on this phone", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            Text("Offline identity stays available", color = NeaRerPalette.Mint, fontSize = 10.sp)
                        }
                    }
                }

                SettingsSectionTitle("ACCOUNT & SECURITY")
                NeaRerOnlineAccountCard(onlineMode = onlineMode)

                SettingsSectionTitle("PRIVACY")
                SettingsToggleRow(
                    title = "Read receipts",
                    description = "Let people know when you have read their messages.",
                    checked = readReceiptsEnabled,
                    onCheckedChange = onReadReceiptsEnabledChange
                )
                SettingsToggleRow(
                    title = "Share contact identity",
                    description = "Allow nearby contacts to recognise your saved phone identity.",
                    checked = contactIdentitySharingEnabled,
                    onCheckedChange = onContactIdentitySharingEnabledChange
                )

                SettingsSectionTitle("NOTIFICATIONS")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NeaRerPalette.Panel,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Border)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Message alerts", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Manage NeaRer notification permission on this phone.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                        Button(
                            onClick = onRequestNotifications,
                            shape = RoundedCornerShape(11.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeaRerPalette.Gold,
                                contentColor = NeaRerPalette.Midnight
                            )
                        ) { Text("Notification settings", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                    }
                }

                SettingsSectionTitle("CHATS")
                Text(
                    "Pinned, starred, archived and muted conversations are available from the chat list. Your offline messages stay on this phone.",
                    color = NeaRerPalette.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = NeaRerPalette.Gold) }
        }
    )
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        title,
        color = NeaRerPalette.Gold,
        fontSize = 9.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.2.sp
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Text(description, color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
