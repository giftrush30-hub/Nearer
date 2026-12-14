package com.nearer.app

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material3.TextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    profileDisplayName: String,
    profileAvatarId: String,
    profilePhotoPath: String?,
    nearbyIdentityId: String,
    onSaveProfile: (String, String, android.net.Uri?, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val displayName = profileDisplayName
    val avatarId = profileAvatarId
    val clipboard = LocalClipboardManager.current
    var profilePhotoBitmap by remember(profilePhotoPath) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(profilePhotoPath) {
        profilePhotoBitmap = withContext(Dispatchers.IO) {
            profilePhotoPath?.let { path -> runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull() }
        }
    }
    var showEditProfile by remember { mutableStateOf(false) }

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
                                if (profilePhotoBitmap != null) {
                                    Image(
                                        bitmap = profilePhotoBitmap!!,
                                        contentDescription = "Your profile photo",
                                        modifier = Modifier.size(58.dp),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    NeaRerAvatarBadge(avatarId, Modifier.size(54.dp), animateMotion = false)
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(displayName, color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Your NeaRer profile on this phone", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            Text("Offline identity stays available", color = NeaRerPalette.Mint, fontSize = 10.sp)
                        }
                        TextButton(onClick = { showEditProfile = true }) {
                            Text("Edit", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NeaRerPalette.Panel,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Border)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("NeaRer ID", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Text(nearbyIdentityId, color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                        }
                        TextButton(onClick = { clipboard.setText(AnnotatedString(nearbyIdentityId)) }) {
                            Text("Copy", color = NeaRerPalette.Gold, fontSize = 11.sp)
                        }
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NeaRerPalette.Panel,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Border)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            if (profilePhotoPath != null && java.io.File(profilePhotoPath).exists()) "Profile photo is saved" else "No profile photo added",
                            color = NeaRerPalette.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showEditProfile = true },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                            ) { Text(if (profilePhotoPath == null) "Add photo" else "Change photo", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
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
                    "Archive or mute conversations from the chat list. Your offline messages stay on this phone.",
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

    if (showEditProfile) {
        NeaRerChatsProfileEditorDialog(
            currentName = displayName,
            currentAvatarId = avatarId,
            currentPhotoPath = profilePhotoPath,
            onSave = { name: String, avatar: String, photo: Uri?, remove: Boolean ->
                onSaveProfile(name, avatar, photo, remove)
                showEditProfile = false
            },
            onDismiss = { showEditProfile = false }
        )
    }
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


@Composable
private fun NeaRerChatsProfileEditorDialog(
    currentName: String,
    currentAvatarId: String,
    currentPhotoPath: String?,
    onSave: (String, String, Uri?, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    var selectedPhoto by remember { mutableStateOf<Uri?>(null) }
    var removePhoto by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedPhoto = uri
            removePhoto = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit your profile", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Display name", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                TextField(
                    value = name,
                    onValueChange = { name = it.take(24).replace(Regex("[\\r\\n|]"), " ") },
                    singleLine = true,
                    placeholder = { Text("Your name") }
                )
                Text(
                    when {
                        selectedPhoto != null -> "A new photo is selected."
                        removePhoto -> "Your current photo will be removed."
                        currentPhotoPath != null -> "A profile photo is saved on this phone."
                        else -> "You are using your NeaRer avatar."
                    },
                    color = NeaRerPalette.TextMuted,
                    fontSize = 10.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { photoPicker.launch(arrayOf("image/*")) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeaRerPalette.Gold,
                            contentColor = NeaRerPalette.Midnight
                        )
                    ) { Text(if (currentPhotoPath == null && selectedPhoto == null) "Choose photo" else "Change photo", fontSize = 10.sp) }
                    if (currentPhotoPath != null || selectedPhoto != null) {
                        TextButton(onClick = { selectedPhoto = null; removePhoto = true }) {
                            Text("Remove", color = NeaRerPalette.Gold, fontSize = 10.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = { onSave(name.trim(), currentAvatarId, selectedPhoto, removePhoto) }
            ) { Text("Save", color = NeaRerPalette.Gold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = NeaRerPalette.TextMuted) }
        }
    )
}
