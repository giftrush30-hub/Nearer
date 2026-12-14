package com.nearer.app

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private data class OnlineMemberPhoto(val bytes: ByteArray, val bitmap: android.graphics.Bitmap, val mimeType: String)

@Composable
internal fun NeaRerOnlineMemberProfileDialog(
    member: JSONObject,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val name = member.optString("fullName").ifBlank { member.optString("full_name") }
        .ifBlank { member.optString("username", "NeaRer member") }
    val username = member.optString("username")
    val bio = member.optString("bio").ifBlank { member.optString("profileBio") }
        .ifBlank { member.optString("profile_bio") }
        .ifBlank { member.optString("leadershipBio") }
        .ifBlank { member.optString("leadership_bio") }
    val photoUrl = member.optString("profilePhotoUrl").ifBlank { member.optString("profile_photo_url") }
        .ifBlank { member.optString("photoUrl") }
    // Saving is opt-in: a missing permission field never silently grants downloads.
    val canSavePhoto = member.optBoolean("allowPhotoSave", member.optBoolean("allow_photo_save", false))
    var photo by remember(photoUrl) { mutableStateOf<OnlineMemberPhoto?>(null) }
    var photoLoading by remember(photoUrl) { mutableStateOf(false) }
    var showFullPhoto by remember { mutableStateOf(false) }

    val savePicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/*")) { destination: Uri? ->
        val current = photo
        if (destination != null && current != null && canSavePhoto) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(destination, "w")?.use { it.write(current.bytes) }
                            ?: error("Could not open the selected save location.")
                    }.isSuccess
                }
                Toast.makeText(context, if (saved) "Profile photo saved to your phone." else "Could not save this photo.", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(photoUrl) {
        photo = null
        if (photoUrl.isBlank()) return@LaunchedEffect
        photoLoading = true
        photo = withContext(Dispatchers.IO) {
            runCatching {
                val uri = java.net.URI(photoUrl)
                require(uri.scheme.equals("https", true) && !uri.host.isNullOrBlank() && uri.userInfo == null)
                val client = OkHttpClient.Builder()
                    .connectTimeout(8, TimeUnit.SECONDS)
                    .readTimeout(12, TimeUnit.SECONDS)
                    .callTimeout(15, TimeUnit.SECONDS)
                    .build()
                client.newCall(Request.Builder().url(photoUrl).get().build()).execute().use { response ->
                    require(response.isSuccessful) { "Photo could not be loaded." }
                    val body = response.body ?: error("Photo is unavailable.")
                    require(body.contentLength() in 1..(6L * 1024L * 1024L)) { "Photo is too large to display." }
                    val bytes = body.bytes()
                    require(bytes.size in 1..(6 * 1024 * 1024))
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Unsupported photo." }
                    val largestSide = maxOf(bounds.outWidth, bounds.outHeight)
                    val sampleSize = (largestSide / 2048).coerceAtLeast(1)
                    val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
                        ?: error("Unsupported photo.")
                    OnlineMemberPhoto(bytes, bitmap, response.header("Content-Type") ?: "image/jpeg")
                }
            }.getOrNull()
        }
        photoLoading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Member profile", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 210.dp, max = 300.dp)
                        .background(NeaRerPalette.Midnight, RoundedCornerShape(20.dp))
                        .clickable(enabled = photo != null) { showFullPhoto = true },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        photo != null -> Image(
                            bitmap = photo!!.bitmap.asImageBitmap(),
                            contentDescription = "$name profile photo",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                        photoLoading -> Text("Loading profile photo…", color = Color.White, fontSize = 12.sp)
                        else -> Surface(shape = CircleShape, color = NeaRerPalette.AccentBlue, modifier = Modifier.size(94.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(name.take(1).uppercase(), color = NeaRerPalette.TextPrimary, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Text(name, color = NeaRerPalette.TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                if (username.isNotBlank()) Text("@$username", color = NeaRerPalette.Gold, fontSize = 12.sp)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NeaRerPalette.Panel,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("ABOUT", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                        Text(
                            bio.ifBlank { "This member hasn't added a bio yet." },
                            color = NeaRerPalette.TextPrimary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
                if (photo != null && canSavePhoto) {
                    Button(
                        onClick = {
                            val extension = when (photo?.mimeType?.substringBefore(";")?.lowercase()) {
                                "image/png" -> "png"
                                "image/webp" -> "webp"
                                "image/gif" -> "gif"
                                else -> "jpg"
                            }
                            savePicker.launch("NeaRer-" + username.ifBlank { "member" } + "-profile." + extension)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                    ) { Text("Save photo to phone", fontWeight = FontWeight.Bold) }
                } else if (photo != null) {
                    Text("This member hasn't allowed profile-photo downloads.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = NeaRerPalette.Gold) } }
    )

    if (showFullPhoto && photo != null) {
        Dialog(
            onDismissRequest = { showFullPhoto = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xFF080B12)).padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = photo!!.bitmap.asImageBitmap(),
                    contentDescription = "$name full-size profile photo",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
                TextButton(
                    onClick = { showFullPhoto = false },
                    modifier = Modifier.align(Alignment.TopEnd)
                ) { Text("Close", color = Color.White) }
                if (canSavePhoto) {
                    Button(
                        onClick = {
                            val extension = when (photo?.mimeType?.substringBefore(";")?.lowercase()) {
                                "image/png" -> "png"
                                "image/webp" -> "webp"
                                "image/gif" -> "gif"
                                else -> "jpg"
                            }
                            savePicker.launch("NeaRer-" + username.ifBlank { "member" } + "-profile." + extension)
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeaRerPalette.Gold,
                            contentColor = NeaRerPalette.Midnight
                        )
                    ) { Text("Save photo to phone", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
