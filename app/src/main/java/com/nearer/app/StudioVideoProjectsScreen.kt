package com.nearer.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import java.util.UUID
import java.text.DateFormat
import java.util.Date




/** Local project manager. Source media stays in its original location; only editor settings are copied. */
@Composable
internal fun StudioVideoProjectsScreen(
    onOpenProject: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val store = remember(context) { StudioProjectLibraryStore(context) }
    val projects = remember { mutableStateListOf<StudioProjectRecord>() }
    var nameDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<StudioProjectRecord?>(null) }
    var name by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var catalogueProtected by remember(store) { mutableStateOf(!store.readResult().canWrite) }
    var catalogueStatus by remember(store) { mutableStateOf(store.readResult().status) }

    fun refresh() {
        val result = store.readResult()
        catalogueProtected = !result.canWrite
        catalogueStatus = result.status
        projects.clear()
        projects.addAll(result.library.projects.filter { it.kind == "VIDEO" && !it.archived })
    }
    fun migrateLegacyProjectIfNeeded() {
        val migration = context.getSharedPreferences("nearer_studio_projects_migration", Context.MODE_PRIVATE)
        if (migration.getBoolean("legacy_video_migrated", false)) return
        val catalogue = store.readResult()
        if (!catalogue.canWrite) return
        val current = catalogue.library.projects
        if (current.isNotEmpty()) {
            migration.edit().putBoolean("legacy_video_migrated", true).apply()
            return
        }
        val legacyTimeline = context.getSharedPreferences("nearer_studio_video_timeline", Context.MODE_PRIVATE)
        val hasLegacyWork = legacyTimeline.contains("project_v1")
        if (!hasLegacyWork) {
            migration.edit().putBoolean("legacy_video_migrated", true).apply()
            return
        }
        val id = "legacy-video-project"
        StudioVideoProjectPreferences.copy(context, null, id)
        val migrated = store.upsert(
            StudioProjectRecord(
                id = id,
                title = "My first movie",
                kind = "VIDEO",
                updatedAtMs = System.currentTimeMillis(),
                payloadJson = legacyTimeline.getString("project_v1", "{}") ?: "{}"
            )
        )
        if (migrated) migration.edit().putBoolean("legacy_video_migrated", true).apply()
    }
    LaunchedEffect(context) {
        migrateLegacyProjectIfNeeded()
        refresh()
    }

    if (nameDialog) {
        AlertDialog(
            onDismissRequest = { nameDialog = false; renameTarget = null },
            title = { Text(if (renameTarget == null) "Name your movie" else "Rename movie") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    singleLine = true,
                    label = { Text("Movie name") },
                    placeholder = { Text("My movie") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (catalogueProtected) return@TextButton
                    val cleanName = name.trim().ifBlank { "My movie" }
                    val targetId = renameTarget
                    if (targetId == null) {
                        val id = UUID.randomUUID().toString()
                        if (store.upsert(StudioProjectRecord(id, cleanName, "VIDEO", System.currentTimeMillis(), "{}"))) {
                            refresh()
                            onOpenProject(id)
                        } else {
                            refresh()
                        }
                    } else {
                        store.readResult().library.projects.firstOrNull { it.id == targetId }?.let {
                            store.upsert(it.copy(title = cleanName, updatedAtMs = System.currentTimeMillis()))
                        }
                        refresh()
                    }
                    nameDialog = false
                    renameTarget = null
                }, enabled = !catalogueProtected) { Text("SAVE") }
            },
            dismissButton = {
                TextButton(onClick = { nameDialog = false; renameTarget = null }) { Text("CANCEL") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${target.title}?") },
            text = { Text("This removes the movie's edit settings from NeaRer. Your original videos, photos and music are not deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    if (catalogueProtected) return@TextButton
                    if (store.remove(target.id)) {
                        StudioVideoProjectPreferences.clear(context, target.id)
                    }
                    refresh()
                    deleteTarget = null
                }, enabled = !catalogueProtected) { Text("DELETE") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("KEEP") } }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Midnight).verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("‹  BACK TO STUDIO", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Text("MY MOVIES", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Text("My movies", color = White, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
        Text("Pick up where you stopped, or start a new movie. Your edits are kept on this phone, and your original media stays untouched.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
        if (catalogueProtected) {
            Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("MOVIE CATALOGUE PROTECTED", color = Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text(
                        when (catalogueStatus) {
                            StudioProjectLibraryLoadStatus.UNSUPPORTED_VERSION -> "These saved projects use a newer NeaRer catalogue format. They are read-only here and have not been overwritten."
                            StudioProjectLibraryLoadStatus.CORRUPT -> "NeaRer could not safely read every saved movie record. Editing the catalogue is paused so your projects are not erased."
                            else -> "The saved movie catalogue is read-only until it can be checked safely."
                        },
                        color = Muted, fontSize = 11.sp, lineHeight = 16.sp
                    )
                }
            }
        }
        if (projects.isNotEmpty()) {
            Text("${projects.size} SAVED MOVIES", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it.take(80) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Find a movie") },
                placeholder = { Text("Search by movie name") }
            )
        }
        Button(
            onClick = { if (!catalogueProtected) { name = ""; renameTarget = null; nameDialog = true } },
            enabled = !catalogueProtected,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
        ) { Text("＋  MAKE A NEW MOVIE", fontWeight = FontWeight.Bold) }

        if (projects.isEmpty()) {
            Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Your movie shelf is ready", color = White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Your saved movies will appear here. Start one now, then come back whenever you want to continue editing.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        } else {
            val visibleProjects = projects
                .filter { it.title.contains(searchQuery.trim(), ignoreCase = true) }
                .sortedByDescending { it.updatedAtMs }
            if (visibleProjects.isEmpty()) {
                Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No movie matches that name", color = White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Try another name or clear your search. Your saved movies are still safe.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        TextButton(onClick = { searchQuery = "" }) { Text("CLEAR SEARCH") }
                    }
                }
            }
            visibleProjects.forEach { project ->
                Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(project.title, color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("SAVED ON THIS PHONE  ·  ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(project.updatedAtMs))}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Button(onClick = { onOpenProject(project.id) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)) {
                            Text("CONTINUE EDITING", fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("RENAME", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(enabled = !catalogueProtected) {
                                name = project.title; renameTarget = project.id; nameDialog = true
                            }.padding(8.dp))
                            Text("MAKE A COPY", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(enabled = !catalogueProtected) {
                                val duplicateId = UUID.randomUUID().toString()
                                if (store.upsert(project.copy(id = duplicateId, title = "${project.title} copy".take(80), updatedAtMs = System.currentTimeMillis()))) {
                                    StudioVideoProjectPreferences.copy(context, project.id, duplicateId)
                                }
                                refresh()
                            }.padding(8.dp))
                            Text("DELETE PROJECT", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(enabled = !catalogueProtected) { deleteTarget = project }.padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}
