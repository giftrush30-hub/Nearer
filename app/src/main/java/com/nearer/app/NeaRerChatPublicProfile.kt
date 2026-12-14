package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal data class NeaRerChatPublicProfile(
    val id: String,
    val displayName: String,
    val username: String,
    val bio: String?,
    val country: String?,
    val profilePhotoUrl: String?,
    val publicTitle: String?
)

internal object NeaRerChatPublicProfilePolicy {
    fun parse(response: JSONObject): NeaRerChatPublicProfile? {
        val user = response.optJSONObject("user") ?: return null
        val id = user.optString("id").takeIf { it.isNotBlank() && it != "null" } ?: return null
        val name = user.optString("full_name").trim().takeIf { it.isNotBlank() && it != "null" }
            ?: user.optString("username").trim().takeIf { it.isNotBlank() && it != "null" }
            ?: return null
        val username = user.optString("username").trim().removePrefix("@")
            .takeIf { it.isNotBlank() && it != "null" }.orEmpty()
        val bio = user.optString("leadership_bio").trim()
            .takeIf { it.isNotBlank() && it != "null" }?.take(1000)
        val country = user.optString("country").trim()
            .takeIf { it.isNotBlank() && it != "null" }?.take(80)
        val photo = user.optString("profile_photo_url").trim()
            .takeIf { (it.startsWith("https://") || it.startsWith("data:image/")) && it.length <= 8_000_000 }
        val verifiedLeadership = user.optBoolean("is_verified_founder") ||
            user.optBoolean("is_executive_officer") || user.optBoolean("is_senior_executive_officer")
        val title = if (verifiedLeadership) {
            user.optString("leadership_title").trim().takeIf { it.isNotBlank() && it != "null" }?.take(80)
        } else null
        return NeaRerChatPublicProfile(id, name, username, bio, country, photo, title)
    }
}

private data class LoadedProfilePhoto(val bitmap: Bitmap, val jpegBytes: ByteArray)

private suspend fun loadPublicProfilePhoto(source: String): LoadedProfilePhoto? = withContext(Dispatchers.IO) {
    runCatching {
        val bytes = if (source.startsWith("data:image/")) {
            val comma = source.indexOf(',')
            require(comma in 1 until source.lastIndex)
            val header = source.substring(0, comma)
            require(header.startsWith("data:image/jpeg;base64") ||
                header.startsWith("data:image/png;base64") ||
                header.startsWith("data:image/webp;base64"))
            Base64.decode(source.substring(comma + 1), Base64.DEFAULT)
        } else {
            require(source.startsWith("https://"))
            val connection = URL(source).openConnection() as HttpsURLConnection
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.instanceFollowRedirects = true
            try {
                connection.connect()
                require(connection.url.protocol.equals("https", true))
                require(connection.responseCode in 200..299)
                require(connection.contentType.orEmpty().lowercase().startsWith("image/"))
                val output = ByteArrayOutputStream()
                connection.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 5 * 1024 * 1024)
                        output.write(buffer, 0, count)
                    }
                }
                output.toByteArray()
            } finally {
                connection.disconnect()
            }
        }
        require(bytes.isNotEmpty() && bytes.size <= 5 * 1024 * 1024)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: throw IllegalArgumentException("This profile photo could not be decoded.")
        val jpeg = ByteArrayOutputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 94, output))
            output.toByteArray()
        }
        LoadedProfilePhoto(bitmap, jpeg)
    }.getOrNull()
}

@Composable
internal fun NeaRerChatRemoteAvatar(
    photoUrl: String?,
    fallbackLabel: String,
    modifier: Modifier = Modifier
) {
    var loadedPhoto by remember(photoUrl) { mutableStateOf<LoadedProfilePhoto?>(null) }
    LaunchedEffect(photoUrl) {
        loadedPhoto = null
        if (!photoUrl.isNullOrBlank()) loadedPhoto = loadPublicProfilePhoto(photoUrl)
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = NeaRerPalette.Panel
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (loadedPhoto != null) {
                Image(
                    bitmap = loadedPhoto!!.bitmap.asImageBitmap(),
                    contentDescription = "Member profile photo",
                    modifier = Modifier.size(46.dp),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    fallbackLabel.trim().firstOrNull()?.uppercase() ?: "N",
                    color = NeaRerPalette.Gold,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
internal fun NeaRerChatPublicProfileDialog(
    profile: NeaRerChatPublicProfile,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loadedPhoto by remember(profile.profilePhotoUrl) { mutableStateOf<LoadedProfilePhoto?>(null) }
    var photoLoading by remember(profile.profilePhotoUrl) { mutableStateOf(false) }
    var showFullPhoto by remember { mutableStateOf(false) }
    var savingPhoto by remember { mutableStateOf(false) }

    val savePhoto = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/jpeg")
    ) { destination: Uri? ->
        val bytes = loadedPhoto?.jpegBytes
        if (destination != null && bytes != null) {
            scope.launch {
                savingPhoto = true
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(destination, "w")?.use { it.write(bytes) }
                            ?: throw IllegalStateException("Could not open the selected save location.")
                    }.isSuccess
                }
                Toast.makeText(
                    context,
                    if (saved) "Profile photo saved." else "Could not save this profile photo.",
                    Toast.LENGTH_SHORT
                ).show()
                savingPhoto = false
            }
        }
    }

    LaunchedEffect(profile.profilePhotoUrl) {
        loadedPhoto = null
        val source = profile.profilePhotoUrl
        if (!source.isNullOrBlank()) {
            photoLoading = true
            loadedPhoto = loadPublicProfilePhoto(source)
            photoLoading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Member profile", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(184.dp).clickable(enabled = loadedPhoto != null) { showFullPhoto = true },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        loadedPhoto != null -> Image(
                            bitmap = loadedPhoto!!.bitmap.asImageBitmap(),
                            contentDescription = "Full-size profile photo",
                            modifier = Modifier.size(184.dp),
                            contentScale = ContentScale.Crop
                        )
                        photoLoading -> CircularProgressIndicator(color = NeaRerPalette.Gold)
                        else -> Surface(
                            modifier = Modifier.size(104.dp),
                            shape = CircleShape,
                            color = NeaRerPalette.Panel
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(profile.displayName.take(1).uppercase(), color = NeaRerPalette.Gold, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Text(profile.displayName, color = NeaRerPalette.TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                if (profile.username.isNotBlank()) {
                    Text("@${profile.username}", color = NeaRerPalette.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                profile.publicTitle?.let {
                    Text(it, color = NeaRerPalette.Mint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                profile.bio?.let {
                    Surface(color = NeaRerPalette.Panel, shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) {
                        Text(it, modifier = Modifier.fillMaxWidth().padding(13.dp), color = NeaRerPalette.TextPrimary, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
                profile.country?.let {
                    Text(it, color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                }
                if (profile.profilePhotoUrl.isNullOrBlank()) {
                    Text("This member has not added a profile photo.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                } else if (!photoLoading && loadedPhoto == null) {
                    Text("The profile photo could not be loaded right now.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                }
                Text("Only details shared on the member's public NeaRer profile are shown.", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        },
        confirmButton = {
            if (loadedPhoto != null) {
                TextButton(
                    enabled = !savingPhoto,
                    onClick = { savePhoto.launch("nearer-${profile.username.ifBlank { "profile" }}-photo.jpg") }
                ) { Text(if (savingPhoto) "Saving…" else "Save photo", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = NeaRerPalette.TextMuted) }
        },
        containerColor = NeaRerPalette.Midnight
    )

    if (showFullPhoto && loadedPhoto != null) {
        Dialog(onDismissRequest = { showFullPhoto = false }) {
            Surface(
                color = NeaRerPalette.Midnight,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = loadedPhoto!!.bitmap.asImageBitmap(),
                        contentDescription = "Full-size profile photo",
                        modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                        contentScale = ContentScale.Fit
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { savePhoto.launch("nearer-${profile.username.ifBlank { "profile" }}-photo.jpg") }) {
                            Text("Save photo", color = NeaRerPalette.Gold)
                        }
                        TextButton(onClick = { showFullPhoto = false }) { Text("Close", color = NeaRerPalette.TextMuted) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NeaRerNearbyPeerProfileDialog(
    displayName: String,
    avatarId: String,
    identityId: String,
    connected: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nearby profile", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Spacer(Modifier.height(3.dp))
                ChatsProfileAvatar(avatarId, null, Modifier.size(112.dp))
                Text(displayName, color = NeaRerPalette.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text(if (connected) "CONNECTED NEARBY" else "SAVED NEARBY IDENTITY", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                Surface(color = NeaRerPalette.Panel, shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("NEARER ID", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                        Text(identityId.ifBlank { "Not available" }, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    "Nearby currently shares this member's name and NeaRer avatar. Their actual photo and bio are not yet part of the nearby profile exchange.",
                    color = NeaRerPalette.TextMuted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = NeaRerPalette.Gold) } },
        containerColor = NeaRerPalette.Midnight
    )
}
