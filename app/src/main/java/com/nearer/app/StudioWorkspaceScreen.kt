package com.nearer.app

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

private data class StudioAsset(val uri: Uri, val name: String, val kind: String)

@androidx.media3.common.util.UnstableApi
@androidx.media3.common.util.ExperimentalApi
@Composable
internal fun StudioWorkspaceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var editingAsset by remember { mutableStateOf<StudioAsset?>(null) }
    var recordingAudio by remember { mutableStateOf(false) }
    var mixingAudio by remember { mutableStateOf(false) }
    var videoTimeline by remember { mutableStateOf(false) }
    var videoProjects by remember { mutableStateOf(false) }
    var selectedVideoProjectId by remember { mutableStateOf<String?>(null) }
    var filmSchool by remember { mutableStateOf(false) }
    var threeDScene by remember { mutableStateOf(false) }
    val preferences = remember(context) {
        context.getSharedPreferences("nearer_studio_workspace", android.content.Context.MODE_PRIVATE)
    }
    val assets = remember(context) {
        mutableStateListOf<StudioAsset>().apply {
            val saved = runCatching { JSONArray(preferences.getString("assets", "[]")) }.getOrNull()
            if (saved != null) {
                for (index in 0 until saved.length()) {
                    val item = saved.optJSONObject(index) ?: continue
                    val uri = runCatching { Uri.parse(item.optString("uri")) }.getOrNull() ?: continue
                    val hasGrant = context.contentResolver.persistedUriPermissions.any {
                        it.uri == uri && it.isReadPermission
                    }
                    val isLocalRecording = uri.scheme == "file" && runCatching { File(uri.path.orEmpty()).isFile }.getOrDefault(false)
                    if (hasGrant || isLocalRecording) add(StudioAsset(uri, item.optString("name", "Media asset"), item.optString("kind", "Media")))
                }
            }
        }
    }
    fun persistAssets() {
        val json = JSONArray()
        assets.forEach { asset ->
            json.put(JSONObject().put("uri", asset.uri.toString()).put("name", asset.name).put("kind", asset.kind))
        }
        preferences.edit().putString("assets", json.toString()).apply()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { selected ->
        selected.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (assets.none { it.uri == uri }) {
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Media asset"
                    val mime = context.contentResolver.getType(uri).orEmpty()
                    val kind = when {
                        mime.startsWith("image/") -> "PHOTO"
                        mime.startsWith("video/") -> "VIDEO"
                        mime.startsWith("audio/") -> "AUDIO"
                        else -> "MEDIA"
                    }
                    assets.add(0, StudioAsset(uri, name, kind))
                }
            }
        }
        persistAssets()
        // Photo Studio should open the selected picture directly, not make users
        // hunt for it again in the local files list.
        selected.firstOrNull()?.let { uri ->
            assets.firstOrNull { it.uri == uri && it.kind == "PHOTO" }?.let { editingAsset = it }
        }
    }

    if (threeDScene) {
        StudioFilament3DPreview(
            projectId = selectedVideoProjectId ?: "workspace",
            onBack = { threeDScene = false },
            onMoviePreview = if (selectedVideoProjectId != null) {
                { threeDScene = false; videoProjects = false; videoTimeline = true }
            } else null
        )
    } else if (filmSchool) {
        StudioFilmSchoolScreen(onBack = { filmSchool = false })
    } else if (videoTimeline && selectedVideoProjectId != null) {
        StudioVideoTimelineScreen(projectId = selectedVideoProjectId!!, onBack = { videoTimeline = false; videoProjects = true })
    } else if (videoProjects) {
        StudioVideoProjectsScreen(
            onOpenProject = { id -> selectedVideoProjectId = id; videoProjects = false; videoTimeline = true },
            onBack = { videoProjects = false }
        )
    } else if (mixingAudio) {
        StudioAudioMixerScreen(onBack = { mixingAudio = false })
    } else if (recordingAudio) {
        StudioAudioRecorderScreen(onBack = { recordingAudio = false }, onRecorded = { uri, name ->
            if (assets.none { it.uri == uri }) assets.add(0, StudioAsset(uri, name, "AUDIO"))
            persistAssets()
            recordingAudio = false
            editingAsset = StudioAsset(uri, name, "AUDIO")
        })
    } else if (editingAsset != null) {
        val asset = editingAsset!!
        when (asset.kind) {
            "VIDEO" -> StudioVideoEditorScreen(uri = asset.uri, title = asset.name, onBack = { editingAsset = null })
            "PHOTO" -> StudioPhotoEditorScreen(uri = asset.uri, title = asset.name, onBack = { editingAsset = null })
            "AUDIO" -> StudioAudioEditorScreen(uri = asset.uri, title = asset.name, onBack = { editingAsset = null })
            else -> StudioAudioEditorScreen(uri = asset.uri, title = asset.name, onBack = { editingAsset = null })
        }
    } else Column(
        modifier = Modifier.fillMaxSize().background(Midnight).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("‹  Back", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onBack).padding(vertical = 10.dp))
            Surface(color = Panel, shape = RoundedCornerShape(50.dp)) {
                Row(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("●", color = Mint, fontSize = 8.sp)
                    Text("Works offline", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)) {
            Text("Make something you’ll love.", color = White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("What would you like to make today?", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("Pick a space to begin. Your original files stay safe on this phone.",
                color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
        }

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Choose your studio", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text("3 ready · 1 coming soon", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }

        // Compact two-column launch grid keeps the creative destinations visible without long stacked cards.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioDestinationTile("▶", "Movie Studio", "Video editing", Gold, Modifier.weight(1f)) { videoProjects = true }
            StudioDestinationTile("♫", "Audio Studio", "Record and mix", Mint, Modifier.weight(1f)) { mixingAudio = true }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioDestinationTile("▧", "Photo Studio", "Edit pictures", Gold, Modifier.weight(1f)) {
                picker.launch(arrayOf("image/*"))
            }
            StudioDestinationTile("✦", "Graphics Studio", "Coming soon", Muted, Modifier.weight(1f), enabled = false) { }
        }
        if (selectedVideoProjectId != null) {
            Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().clickable { videoTimeline = true }.padding(horizontal = 13.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Continue your last movie", color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Pick up where you stopped", color = Muted, fontSize = 10.sp)
                    }
                    Text("›", color = Gold, fontSize = 22.sp)
                }
            }
        }
        StudioHomeAction("●", "Record audio", "Capture your voice or music") { recordingAudio = true }

        Surface(color = Panel, shape = RoundedCornerShape(22.dp)) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(color = Midnight, shape = RoundedCornerShape(12.dp)) {
                        Text("✦", color = Gold, fontSize = 22.sp, modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Graphics Studio", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Designs, flyers and posters", color = Muted, fontSize = 11.sp)
                    }
                    Surface(color = Midnight, shape = RoundedCornerShape(50.dp)) {
                        Text("Coming soon", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                    }
                }
                Text("Turn your ideas into designs.", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Create flyers, posters, invitations, business adverts, banners and more. We're preparing a dedicated design space.",
                    color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        Text("More creative tools", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Surface(color = Panel, shape = RoundedCornerShape(20.dp)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioHomeAction("◇", "Characters and 3D scenes", "Work with supported models and animations") { threeDScene = true }
                StudioHomeAction("▶", "Film School", "Friendly lessons that teach you one step at a time") { filmSchool = true }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Your Studio files", color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("${assets.size} on this phone", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        if (assets.isEmpty()) {
            Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Your creative work will appear here", color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Choose a photo, video or audio file to start. Your original files stay unchanged.",
                        color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        } else {
            assets.forEach { asset ->
                Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(asset.name, color = White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            Text(asset.kind, color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        if (asset.kind == "VIDEO" || asset.kind == "PHOTO" || asset.kind == "AUDIO") Text("Edit", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { editingAsset = asset }.padding(7.dp))
                        Text("Open", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                            runCatching {
                                val localFile = if (asset.uri.scheme == "file") File(asset.uri.path.orEmpty()) else null
                                val openUri = if (localFile != null) androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", localFile) else asset.uri
                                val mime = context.contentResolver.getType(asset.uri) ?: if (asset.kind == "AUDIO") "audio/mp4" else "*/*"
                                context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(openUri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                            }
                        }.padding(8.dp))
                        Text("×", color = Muted, fontSize = 18.sp, modifier = Modifier.clickable {
                            runCatching { context.contentResolver.releasePersistableUriPermission(asset.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                            assets.remove(asset)
                            persistAssets()
                        }.padding(6.dp))
                    }
                }
            }
        }
        Text("Your work stays on this phone", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text("Your original photos, videos and recordings stay unchanged. Finished exports are saved as separate files.",
            color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun StudioHomeAction(
    symbol: String,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(color = Midnight, shape = RoundedCornerShape(12.dp)) {
            Text(symbol, color = Gold, fontSize = 19.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Text("›", color = Mint, fontSize = 22.sp)
    }
}


@Composable
private fun StudioDestinationTile(
    symbol: String,
    title: String,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.heightIn(min = 112.dp).clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Surface(color = Midnight, shape = RoundedCornerShape(11.dp)) {
                    Text(symbol, color = accent, fontSize = 19.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                }
                Text(if (enabled) "OPEN  ›" else "SOON", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(subtitle, color = Muted, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun StudioDestinationCard(
    symbol: String,
    category: String,
    subtitle: String,
    headline: String,
    description: String,
    buttonLabel: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Surface(color = Panel, shape = RoundedCornerShape(22.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(color = Midnight, shape = RoundedCornerShape(12.dp)) {
                    Text(symbol, color = accent, fontSize = 22.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(category, color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    Text(subtitle, color = Muted, fontSize = 11.sp)
                }
            }
            Text(headline, color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(description, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Midnight)) {
                Text("$buttonLabel  ›", fontWeight = FontWeight.Bold, letterSpacing = 0.sp)
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                Button(onClick = onSecondaryAction, modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = accent)) {
                    Text(secondaryActionLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
