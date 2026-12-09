package com.nearer.app

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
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
    var showMoreTools by remember { mutableStateOf(false) }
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
    BackHandler(enabled = threeDScene || filmSchool || videoTimeline || videoProjects || mixingAudio || recordingAudio || editingAsset != null) {
        when {
            threeDScene -> threeDScene = false
            filmSchool -> filmSchool = false
            videoTimeline -> { videoTimeline = false; videoProjects = true }
            videoProjects -> videoProjects = false
            mixingAudio -> mixingAudio = false
            recordingAudio -> recordingAudio = false
            editingAsset != null -> editingAsset = null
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
        modifier = Modifier.fillMaxSize().background(Midnight)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("‹  Back", color = Mint, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Surface(color = Panel, shape = RoundedCornerShape(50.dp)) {
                Row(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("●", color = Mint, fontSize = 8.sp)
                    Text("Works offline", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Studio", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Text("What would you like to create?", color = Muted, fontSize = 14.sp)
        }

        // Four clear destinations replace the former long directory of tool cards.
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioQuickActionCard(
                    modifier = Modifier.weight(1f),
                    symbol = "▶",
                    title = "Video",
                    subtitle = "Make a movie",
                    accent = Gold,
                    onClick = { videoProjects = true }
                )
                StudioQuickActionCard(
                    modifier = Modifier.weight(1f),
                    symbol = "▧",
                    title = "Photo",
                    subtitle = "Edit a picture",
                    accent = Mint,
                    onClick = { picker.launch(arrayOf("image/*")) }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioQuickActionCard(
                    modifier = Modifier.weight(1f),
                    symbol = "♫",
                    title = "Audio",
                    subtitle = "Record and combine sounds",
                    accent = Mint,
                    onClick = { mixingAudio = true }
                )
                StudioQuickActionCard(
                    modifier = Modifier.weight(1f),
                    symbol = "▤",
                    title = "My movies",
                    subtitle = "Your video projects",
                    accent = Gold,
                    onClick = { videoProjects = true }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Recent work", color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("${assets.size} items", color = Muted, fontSize = 11.sp)
            }
            if (assets.isEmpty()) {
                Surface(color = Panel, shape = RoundedCornerShape(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(color = Midnight, shape = RoundedCornerShape(14.dp)) {
                            Text("✦", color = Gold, fontSize = 22.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Your saved work will appear here", color = White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Start by choosing a video, photo or sound.", color = Muted, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    assets.take(6).forEach { asset ->
                        Surface(
                            modifier = Modifier.width(184.dp).clickable { editingAsset = asset },
                            color = Panel,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(color = Midnight, shape = RoundedCornerShape(12.dp)) {
                                    Text(
                                        when (asset.kind) { "VIDEO" -> "▶"; "PHOTO" -> "▧"; "AUDIO" -> "♫"; else -> "▤" },
                                        color = Gold, fontSize = 20.sp,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                                    )
                                }
                                Text(asset.name, color = White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                Text(asset.kind.lowercase().replaceFirstChar { it.uppercase() }, color = Mint, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { showMoreTools = !showMoreTools }.padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("More things you can do", color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Record sound, learn and make 3D objects", color = Muted, fontSize = 11.sp)
                }
                Text(if (showMoreTools) "−" else "+", color = Gold, fontSize = 24.sp)
            }
            if (showMoreTools) {
                Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                        StudioHomeAction("●", "Record audio", "Record your voice or music") { recordingAudio = true }
                        StudioHomeAction("▶", "Film School", "Learn editing step by step") { filmSchool = true }
                        StudioHomeAction("◇", "Characters and 3D", "Explore supported 3D scenes") { threeDScene = true }
                    }
                }
            }
        }

        Text(
            "Your original files stay safe. Finished edits are saved separately.",
            color = Muted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }
}

@Composable
private fun StudioQuickActionCard(
    modifier: Modifier = Modifier,
    symbol: String,
    title: String,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.heightIn(min = 132.dp).clickable(onClick = onClick),
        color = Panel,
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(color = Midnight, shape = RoundedCornerShape(13.dp)) {
                Text(symbol, color = accent, fontSize = 21.sp,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Muted, fontSize = 11.sp)
            }
        }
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
