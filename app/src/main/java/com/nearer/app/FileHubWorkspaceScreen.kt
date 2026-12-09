package com.nearer.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class HubFileAction(val entry: HubFileEntry, val action: String) {
    val file: DocumentFile get() = entry.document
}
private data class HubFileEntry(
    val document: DocumentFile,
    val name: String?,
    val isDirectory: Boolean,
    val mimeType: String?,
    val sizeBytes: Long,
    val lastModifiedAt: Long
)

@Composable
internal fun FileHubWorkspaceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("nearer_file_hub", Context.MODE_PRIVATE) }
    val stack = remember { mutableStateListOf<DocumentFile>() }
    val entries = remember { mutableStateListOf<HubFileEntry>() }
    var listing by remember { mutableStateOf(false) }
    var listingFailed by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var newFolderName by remember { mutableStateOf("") }
    var pendingAction by remember { mutableStateOf<HubFileAction?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var showCreateFolder by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableStateOf(0) }
    var transferStatus by remember { mutableStateOf("") }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    BackHandler(enabled = stack.size > 1) {
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
            query = ""
            refreshKey++
        }
    }

    fun openTree(uri: Uri) {
        val root = DocumentFile.fromTreeUri(context, uri) ?: return
        stack.clear()
        stack.add(root)
        prefs.edit().putString("tree_uri", uri.toString()).apply()
        query = ""
        refreshKey++
    }

    LaunchedEffect(Unit) {
        val saved = prefs.getString("tree_uri", null)?.let(Uri::parse)
        if (saved != null && context.contentResolver.persistedUriPermissions.any { it.uri == saved && it.isReadPermission }) {
            openTree(saved)
        }
    }

    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            openTree(uri)
        }
    }
    val destinationPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val action = pendingAction
        if (uri != null && action != null && action.action in listOf("copy", "move")) {
            val move = action.action == "move"
            val source = action.file
            pendingAction = null
            transferStatus = if (move) "Preparing to move ${source.name}…" else "Preparing to copy ${source.name}…"
            scope.launch {
                // SAF permission grants and DocumentFile metadata can involve provider IPC.
                // Keep all of that work, not just the byte copy, away from the UI thread.
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        // A temporary picker grant still permits this copy/move even if
                        // the provider refuses to persist the grant for future launches.
                        runCatching {
                            context.contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            )
                        }
                        val destination = DocumentFile.fromTreeUri(context, uri)
                            ?: error("That destination folder could not be opened.")
                        require(destination.isDirectory) { "That destination is not a folder." }
                        require(destination.uri != source.uri) { "Choose a different folder." }
                        require(!source.isDirectory) { "Folder copy/move is not enabled yet. Choose an individual file." }
                        val sourceName = source.name ?: "File"
                        var targetName = sourceName
                        var suffix = 1
                        while (destination.findFile(targetName)?.exists() == true) {
                            val dot = sourceName.lastIndexOf('.').takeIf { it > 0 } ?: sourceName.length
                            targetName = sourceName.substring(0, dot) + " ($suffix)" + sourceName.substring(dot)
                            suffix++
                        }
                        val output = destination.createFile(source.type ?: "application/octet-stream", targetName)
                            ?: error("The destination provider could not create the file.")
                        try {
                            val inputStream = context.contentResolver.openInputStream(source.uri)
                                ?: error("The source file could not be read.")
                            val outputStream = context.contentResolver.openOutputStream(output.uri, "w")
                                ?: error("The destination file could not be written.")
                            inputStream.use { input -> outputStream.use { target -> input.copyTo(target) } }
                        } catch (failure: Throwable) {
                            output.delete()
                            throw failure
                        }
                        if (move && !source.delete()) error("The copy succeeded, but Android could not remove the original. Both files are kept.")
                        targetName
                    }
                }
                result.onSuccess { name ->
                    transferStatus = if (move) "Moved $name successfully." else "Copied $name successfully."
                    refreshKey++
                }.onFailure { transferStatus = it.message ?: "File operation failed." }
            }
        }
    }

    val current = stack.lastOrNull()
    // SAF providers can be slow and may represent very large folders. Query and
    // snapshot row metadata on IO, never while Compose is drawing the screen.
    LaunchedEffect(current, refreshKey) {
        listing = current != null
        listingFailed = false
        val result = withContext(Dispatchers.IO) {
            runCatching {
                current?.listFiles().orEmpty().map { file ->
                    HubFileEntry(
                        document = file,
                        name = file.name,
                        isDirectory = file.isDirectory,
                        mimeType = file.type,
                        sizeBytes = if (file.isDirectory) 0L else file.length(),
                        lastModifiedAt = file.lastModified()
                    )
                }.sortedWith(compareByDescending<HubFileEntry> { it.isDirectory }.thenBy { it.name?.lowercase().orEmpty() })
            }
        }
        result.onSuccess { loaded ->
            entries.clear()
            entries.addAll(loaded)
        }.onFailure {
            entries.clear()
            listingFailed = true
        }
        listing = false
    }
    // Search cached names in memory; typing never triggers another storage-provider scan.
    val visibleEntries = entries.filter { query.isBlank() || it.name.orEmpty().contains(query.trim(), ignoreCase = true) }

    fun openFile(entry: HubFileEntry) {
        runCatching {
            val mime = entry.mimeType ?: "*/*"
            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(entry.document.uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }
    }

    fun shareFile(entry: HubFileEntry) {
        runCatching {
            val send = Intent(Intent.ACTION_SEND).setType(entry.mimeType ?: "*/*").putExtra(Intent.EXTRA_STREAM, entry.document.uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(send, "Share with NeaRer"))
        }
    }

    Column(
        Modifier.fillMaxSize().background(Midnight).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("‹  MORE", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Text("LOCAL FILE DESK", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Surface(color = Panel, shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("NEARER FILE HUB", color = White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                Text("Your files. Your folders. One organised place.", color = Mint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("Browse a folder you choose, open files with compatible apps, create folders, rename items and share files. Access stays limited to the folder you select.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Button(onClick = { treePicker.launch(null) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)) {
                    Text(if (current == null) "＋  Choose a folder to browse" else "CHANGE ROOT FOLDER", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (current != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(current.name ?: "Selected folder", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(if (listing) "READING FOLDER…" else "${entries.size} ITEMS · USER-GRANTED ACCESS", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Text("＋ FOLDER", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { newFolderName = ""; showCreateFolder = true }.padding(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                if (stack.size > 1) {
                    Text("‹ UP", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                        stack.removeAt(stack.lastIndex); query = ""; refreshKey++
                    }.padding(vertical = 9.dp, horizontal = 6.dp))
                }
                TextField(value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f), singleLine = true,
                    placeholder = { Text("Search this folder", color = Muted) },
                    colors = TextFieldDefaults.colors(focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                        focusedTextColor = White, unfocusedTextColor = White, cursorColor = Mint,
                        focusedIndicatorColor = Mint, unfocusedIndicatorColor = Panel))
            }
            when {
                listing -> {
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Opening this folder…", color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("NeaRer is reading the folder details in the background.", color = Muted, fontSize = 11.sp)
                    }
                }
                listingFailed -> {
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("This folder could not be read", color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Check that Android still allows access, then choose the folder again.", color = Muted, fontSize = 11.sp)
                    }
                }
                visibleEntries.isEmpty() -> {
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (query.isBlank()) "This folder is empty" else "No matching files", color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Choose another folder or create a folder to organise your files.", color = Muted, fontSize = 11.sp)
                    }
                }
                else -> {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(visibleEntries, key = { it.document.uri.toString() }) { item ->
                            val file = item.document
                            Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Surface(color = Midnight, shape = RoundedCornerShape(10.dp)) {
                                        Text(if (item.isDirectory) "▣" else "▤", color = Mint, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
                                    }
                                    Column(Modifier.weight(1f).clickable {
                                        if (item.isDirectory) { stack.add(file); query = ""; refreshKey++ } else openFile(item)
                                    }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(item.name ?: "Unnamed item", color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                        Text(if (item.isDirectory) "FOLDER" else "${item.mimeType ?: "FILE"} · ${formatHubBytes(item.sizeBytes)}", color = Muted, fontSize = 9.sp)
                                    }
                                    Text("↗", color = Mint, fontSize = 16.sp, modifier = Modifier.clickable { if (item.isDirectory) { stack.add(file); query = ""; refreshKey++ } else openFile(item) }.padding(4.dp))
                                    Text("⋯", color = Gold, fontSize = 19.sp, modifier = Modifier.clickable {
                                        pendingAction = HubFileAction(item, "menu")
                                    }.padding(4.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Start with a folder", color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Select internal storage, an SD card or another folder provider. NeaRer won't scan storage without your permission.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        if (transferStatus.isNotBlank()) Text(transferStatus, color = Mint, fontSize = 11.sp, lineHeight = 16.sp)
        Text("Share Hub remains your nearby transfer tool. File Hub is for browsing and organising local files.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
    }

    if (showCreateFolder) {
        AlertDialog(onDismissRequest = { showCreateFolder = false },
            title = { Text("Create folder", color = White) },
            text = { TextField(value = newFolderName, onValueChange = { newFolderName = it }, singleLine = true, placeholder = { Text("Folder name") }) },
            confirmButton = { TextButton(onClick = {
                val name = newFolderName.trim()
                if (name.isNotEmpty()) {
                    val parent = current
                    showCreateFolder = false
                    transferStatus = "Creating folder…"
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { parent?.createDirectory(name) ?: error("Android could not create that folder.") }
                        }
                        result.onSuccess {
                            transferStatus = "Folder created."
                            refreshKey++
                        }.onFailure {
                            transferStatus = it.message ?: "Folder could not be created."
                        }
                    }
                } else {
                    showCreateFolder = false
                }
            }) { Text("CREATE", color = Mint) } },
            dismissButton = { TextButton(onClick = { showCreateFolder = false }) { Text("CANCEL", color = Muted) } },
            containerColor = Panel
        )
    }

    if (pendingAction?.action == "menu") {
        val action = pendingAction!!
        val entry = action.entry
        val file = entry.document
        AlertDialog(onDismissRequest = { pendingAction = null },
            title = { Text(entry.name ?: "File options", color = White) },
            text = { Text(if (entry.isDirectory) "Folder · last changed ${entry.lastModifiedAt}" else "${entry.mimeType ?: "File"} · ${formatHubBytes(entry.sizeBytes)} · modified ${entry.lastModifiedAt}", color = Muted) },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    Row {
                        TextButton(onClick = { shareFile(entry); pendingAction = null }) { Text("SHARE", color = Mint) }
                        TextButton(onClick = { renameValue = entry.name.orEmpty(); pendingAction = HubFileAction(entry, "rename") }) { Text("RENAME", color = Gold) }
                        TextButton(onClick = { pendingAction = HubFileAction(entry, "delete-confirm") }) { Text("DELETE", color = Gold) }
                    }
                    Row {
                        TextButton(onClick = {
                            if (file.isDirectory) transferStatus = "Folder copy is not enabled yet; choose an individual file."
                            else { pendingAction = HubFileAction(entry, "copy"); destinationPicker.launch(null) }
                        }) { Text("COPY TO…", color = Mint) }
                        TextButton(onClick = {
                            if (file.isDirectory) transferStatus = "Folder move is not enabled yet; choose an individual file."
                            else { pendingAction = HubFileAction(entry, "move"); destinationPicker.launch(null) }
                        }) { Text("MOVE TO…", color = Gold) }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { pendingAction = null }) { Text("CLOSE", color = Muted) } },
            containerColor = Panel
        )
    }

    if (pendingAction?.action == "delete-confirm") {
        val file = pendingAction!!.file
        AlertDialog(onDismissRequest = { pendingAction = null },
            title = { Text("Delete this item?", color = White) },
            text = { Text("This removes the selected item from the folder. This action may not be reversible.", color = Muted) },
            confirmButton = { TextButton(onClick = {
                pendingAction = null
                transferStatus = "Deleting item…"
                scope.launch {
                    val result = withContext(Dispatchers.IO) { runCatching { file.delete().also { deleted -> if (!deleted) error("Android could not delete this item.") } } }
                    result.onSuccess { transferStatus = "Item deleted."; refreshKey++ }
                        .onFailure { transferStatus = it.message ?: "Item could not be deleted." }
                }
            }) { Text("DELETE", color = Gold) } },
            dismissButton = { TextButton(onClick = { pendingAction = null }) { Text("CANCEL", color = Muted) } },
            containerColor = Panel
        )
    }

    if (pendingAction?.action == "rename") {
        val file = pendingAction!!.file
        AlertDialog(onDismissRequest = { pendingAction = null },
            title = { Text("Rename item", color = White) },
            text = { TextField(value = renameValue, onValueChange = { renameValue = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = {
                val name = renameValue.trim()
                if (name.isNotEmpty()) {
                    pendingAction = null
                    transferStatus = "Renaming item…"
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { file.renameTo(name).also { renamed -> if (!renamed) error("Android could not rename this item.") } }
                        }
                        result.onSuccess { transferStatus = "Item renamed."; refreshKey++ }
                            .onFailure { transferStatus = it.message ?: "Item could not be renamed." }
                    }
                } else {
                    pendingAction = null
                }
            }) { Text("SAVE", color = Mint) } },
            dismissButton = { TextButton(onClick = { pendingAction = null }) { Text("CANCEL", color = Muted) } },
            containerColor = Panel
        )
    }
}

private fun formatHubBytes(bytes: Long): String = when {
    bytes <= 0L -> "Size unavailable"
    bytes < 1024L -> "${bytes} B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
}
