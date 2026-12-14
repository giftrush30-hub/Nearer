package com.nearer.app

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Premium Chats settings hub. Account/session actions remain owned by the
 * existing online account card; local profile and nearby identity
 * remain separate and available without an internet connection.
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
    var showEditProfile by remember { mutableStateOf(false) }
    var showProfileDetails by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Chats settings", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp)
                Text("Make your messaging experience yours.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 590.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { showProfileDetails = true },
                    color = NeaRerPalette.RaisedPanel,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.32f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ChatsProfileAvatar(profileAvatarId, profilePhotoPath, Modifier.size(64.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(profileDisplayName, color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Your NeaRer identity", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                            Text("View profile  ›", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        TextButton(onClick = { showEditProfile = true }) {
                            Text("Edit", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NeaRerPalette.Panel,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Border)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("YOUR NEARER ID", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                            Text(nearbyIdentityId, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Your offline identity stays available on this phone.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                        }
                        TextButton(onClick = { clipboard.setText(AnnotatedString(nearbyIdentityId)) }) {
                            Text("Copy", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold)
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
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onRequestNotifications),
                    color = NeaRerPalette.Panel,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Border)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SettingsIconTile("♢")
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Message notifications", color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Manage NeaRer alerts in your phone settings.", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
                        }
                        Text("Open  ›", color = NeaRerPalette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                SettingsSectionTitle("CHAT EXPERIENCE")
                SettingsInfoRow(
                    symbol = "☆",
                    title = "Starred conversations",
                    description = "Keep important conversations easy to find from the inbox filters."
                )
                SettingsInfoRow(
                    symbol = "◷",
                    title = "Archive and mute",
                    description = "Manage individual conversations directly from their chat-list actions."
                )
                SettingsInfoRow(
                    symbol = "↗",
                    title = "Online and Nearby",
                    description = "Your online account and offline identity work side by side."
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold) }
        }
    )

    if (showProfileDetails) {
        NeaRerChatsProfileDialog(
            displayName = profileDisplayName,
            avatarId = profileAvatarId,
            photoPath = profilePhotoPath,
            identityId = nearbyIdentityId,
            onEdit = { showProfileDetails = false; showEditProfile = true },
            onCopyId = { clipboard.setText(AnnotatedString(nearbyIdentityId)) },
            onDismiss = { showProfileDetails = false }
        )
    }
    if (showEditProfile) {
        NeaRerChatsProfileEditorDialog(
            currentName = profileDisplayName,
            currentAvatarId = profileAvatarId,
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
internal fun ChatsProfileAvatar(avatarId: String, photoPath: String?, modifier: Modifier = Modifier) {
    var photo by remember(photoPath) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(photoPath) {
        photo = withContext(Dispatchers.IO) {
            photoPath?.let { path -> runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull() }
        }
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = NeaRerPalette.Panel,
        border = BorderStroke(2.dp, NeaRerPalette.Gold.copy(alpha = 0.55f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (photo != null) {
                Image(bitmap = photo!!, contentDescription = "Profile photo", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                NeaRerAvatarBadge(avatarId, Modifier.fillMaxSize(), animateMotion = false)
            }
        }
    }
}

@Composable
internal fun NeaRerChatsProfileDialog(
    displayName: String,
    avatarId: String,
    photoPath: String?,
    identityId: String,
    onEdit: () -> Unit,
    onCopyId: () -> Unit,
    onDismiss: () -> Unit
) {
    var showPhotoViewer by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your profile", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 470.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Spacer(Modifier.height(4.dp))
                ChatsProfileAvatar(avatarId, photoPath, Modifier.size(104.dp).clickable(enabled = photoPath != null) { showPhotoViewer = true })
                if (photoPath != null) {
                    Text("Tap your photo to view it full screen.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                }
                Text(displayName, color = NeaRerPalette.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("NEARER MEMBER", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NeaRerPalette.Panel,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Border)
                ) {
                    Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("NEARER ID", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                        Text(identityId, color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("This ID represents your nearby NeaRer identity on this phone.", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 15.sp)
                    }
                }
                Text("Your local profile remains available even when you are offline.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = onEdit) { Text("Edit profile", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onCopyId) { Text("Copy ID", color = NeaRerPalette.Gold) }
                TextButton(onClick = onDismiss) { Text("Close", color = NeaRerPalette.TextMuted) }
            }
        }
    )
    if (showPhotoViewer && photoPath != null) {
        NeaRerProfilePhotoViewer(
            photoPath = photoPath,
            onDismiss = { showPhotoViewer = false }
        )
    }
}

@Composable
private fun NeaRerProfilePhotoViewer(
    photoPath: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photo by remember(photoPath) { mutableStateOf<ImageBitmap?>(null) }
    var saving by remember { mutableStateOf(false) }
    val savePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/jpeg")
    ) { destination ->
        if (destination != null) {
            saving = true
            val savedPath = photoPath
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        val source = java.io.File(savedPath)
                        context.contentResolver.openOutputStream(destination, "w")?.use { output ->
                            source.inputStream().use { input -> input.copyTo(output) }
                        } ?: error("Could not open the selected save location.")
                    }.isSuccess
                }
                saving = false
                Toast.makeText(
                    context,
                    if (saved) "Profile photo saved to your phone." else "Could not save this photo. Please try again.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
    LaunchedEffect(photoPath) {
        photo = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(photoPath)?.asImageBitmap() }.getOrNull()
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF080B12)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close", color = Color.White) }
                }
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (photo != null) {
                        Image(
                            bitmap = photo!!,
                            contentDescription = "Full-size profile photo",
                            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Text("Photo unavailable", color = Color.White)
                    }
                }
                Button(
                    onClick = { savePicker.launch("NeaRer-profile-photo.jpg") },
                    enabled = photo != null && !saving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeaRerPalette.Gold,
                        contentColor = NeaRerPalette.Midnight
                    )
                ) {
                    Text(if (saving) "Saving…" else "Save photo to phone", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SettingsIconTile(symbol: String) {
    Surface(color = NeaRerPalette.RaisedPanel, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(38.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, color = NeaRerPalette.Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SettingsInfoRow(symbol: String, title: String, description: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SettingsIconTile(symbol)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Text(description, color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
            }
        }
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
internal fun NeaRerChatsProfileEditorDialog(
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
