package com.nearer.app

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import com.nearer.app.bible.BibleWorkspaceScreen
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong

private data class LibraryEntry(
    val uri: Uri,
    val name: String,
    val mime: String,
    val kind: String,
    val sizeBytes: Long,
    val favourite: Boolean,
    val addedAt: Long,
    val lastOpenedAt: Long = 0L
)

private fun libraryKind(mime: String, name: String): String {
    val lower = name.lowercase()
    return when {
        mime == "application/pdf" || lower.endsWith(".pdf") -> "PDF"
        mime.contains("epub") || lower.endsWith(".epub") -> "BOOK"
        mime.startsWith("image/") -> "IMAGE"
        mime.startsWith("audio/") -> "AUDIO"
        mime.startsWith("video/") -> "VIDEO"
        mime.contains("word") || lower.endsWith(".doc") || lower.endsWith(".docx") -> "WORD"
        mime.contains("sheet") || lower.endsWith(".xls") || lower.endsWith(".xlsx") || lower.endsWith(".csv") -> "SHEET"
        mime.contains("presentation") || lower.endsWith(".ppt") || lower.endsWith(".pptx") -> "SLIDES"
        mime.startsWith("text/") || lower.endsWith(".rtf") || lower.endsWith(".txt") -> "TEXT"
        else -> "FILE"
    }
}

private fun librarySizeLabel(bytes: Long): String = when {
    bytes <= 0L -> "Size unavailable"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
}

@Composable
internal fun LibraryWorkspaceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("nearer_library_collection", Context.MODE_PRIVATE) }
    // The Library is opened on demand. Restore its saved index on IO so a large
    // collection never makes the first Library frame wait on disk or JSON parsing.
    val entries = remember(preferences) { mutableStateListOf<LibraryEntry>() }
    var collectionLoading by remember { mutableStateOf(true) }
    var collectionLoadFailed by remember { mutableStateOf(false) }
    LaunchedEffect(preferences) {
        val restored = withContext(Dispatchers.IO) {
            runCatching {
                val saved = JSONArray(preferences.getString("entries", "[]"))
                buildList {
                    for (index in 0 until saved.length()) {
                        val item = saved.optJSONObject(index) ?: continue
                        val uri = runCatching { Uri.parse(item.optString("uri")) }.getOrNull() ?: continue
                        // Keep records even when Android revoked a URI grant; never erase metadata.
                        add(LibraryEntry(uri, item.optString("name", "Untitled"), item.optString("mime", "*/*"), item.optString("kind", "FILE"), item.optLong("size", 0L), item.optBoolean("favourite"), item.optLong("added"), item.optLong("lastOpened", 0L)))
                    }
                }
            }
        }
        restored.onSuccess { entries.addAll(it) }
        collectionLoadFailed = restored.isFailure
        collectionLoading = false
    }
    // This writer is app-process scoped rather than composition scoped: leaving Library
    // must not cancel a user's pending metadata save.
    val saveScope = remember(preferences) { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    val saveMutex = remember { Mutex() }
    val saveGeneration = remember { AtomicLong(0L) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var showFavourites by remember { mutableStateOf(false) }
    var readingEntry by remember { mutableStateOf<LibraryEntry?>(null) }
    var showBible by remember { mutableStateOf(false) }
    var showDictionary by remember { mutableStateOf(false) }
    var audioEntry by remember { mutableStateOf<LibraryEntry?>(null) }
    var relinkTargetUri by remember { mutableStateOf<Uri?>(null) }
    BackHandler(enabled = showBible) { showBible = false }
    BackHandler(enabled = showDictionary) { showDictionary = false }
    BackHandler(enabled = audioEntry != null) { audioEntry = null }
    BackHandler(enabled = readingEntry != null) { readingEntry = null }
    // On the Library shelf, Back first clears collection search and temporary filters.
    // The next Back is then free to leave Library through the parent department stack.
    BackHandler(enabled = query.isNotBlank() || filter != "ALL" || showFavourites) {
        query = ""
        filter = "ALL"
        showFavourites = false
    }

    fun saveCollection() {
        // Never replace a saved collection after a failed restore. Serialize writes so
        // a slower older snapshot cannot overwrite a newer user change.
        if (collectionLoading || collectionLoadFailed) return
        val snapshot = entries.toList()
        val generation = saveGeneration.incrementAndGet()
        saveScope.launch {
            saveMutex.withLock {
                if (generation != saveGeneration.get()) return@withLock
                val json = JSONArray()
                snapshot.forEach { entry ->
                    json.put(JSONObject().put("uri", entry.uri.toString()).put("name", entry.name).put("mime", entry.mime).put("kind", entry.kind).put("size", entry.sizeBytes).put("favourite", entry.favourite).put("added", entry.addedAt).put("lastOpened", entry.lastOpenedAt))
                }
                preferences.edit().putString("entries", json.toString()).commit()
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { selected ->
        selected.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (entries.none { it.uri == uri }) {
                    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Untitled file"
                    var size = 0L
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                        }
                    }
                    val mime = context.contentResolver.getType(uri) ?: "*/*"
                    entries.add(0, LibraryEntry(uri, name, mime, libraryKind(mime, name), size, false, System.currentTimeMillis()))
                }
            }.onFailure { failure ->
                Toast.makeText(
                    context,
                    failure.message ?: "NeaRer could not add this file. Please try again.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        saveCollection()
    }

    val relinkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { replacementUri ->
        val previousUri = relinkTargetUri
        relinkTargetUri = null
        if (replacementUri != null && previousUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    replacementUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                val index = entries.indexOfFirst { it.uri == previousUri }
                if (index >= 0) {
                    val previous = entries[index]
                    var name = replacementUri.lastPathSegment?.substringAfterLast('/') ?: previous.name
                    var size = 0L
                    context.contentResolver.query(
                        replacementUri,
                        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                        null, null, null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                        }
                    }
                    val mime = context.contentResolver.getType(replacementUri) ?: "*/*"
                    entries[index] = LibraryEntry(
                        replacementUri, name, mime, libraryKind(mime, name), size,
                        previous.favourite, previous.addedAt, previous.lastOpenedAt
                    )
                    saveCollection()
                }
            }.onFailure { failure ->
                Toast.makeText(
                    context,
                    failure.message ?: "NeaRer could not restore access to that file. Please try again.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun markOpened(entry: LibraryEntry): LibraryEntry {
        val index = entries.indexOfFirst { it.uri == entry.uri }
        if (index < 0) return entry
        val updated = entries[index].copy(lastOpenedAt = System.currentTimeMillis())
        entries[index] = updated
        saveCollection()
        return updated
    }

    fun openEntry(entry: LibraryEntry) {
        val hasReadGrant = context.contentResolver.persistedUriPermissions.any {
            it.uri == entry.uri && it.isReadPermission
        }
        if (!hasReadGrant) {
            relinkTargetUri = entry.uri
            relinkPicker.launch(arrayOf("*/*"))
            return
        }

        when {
            entry.kind == "PDF" -> readingEntry = markOpened(entry)
            entry.kind == "AUDIO" -> audioEntry = markOpened(entry)
            entry.kind == "BOOK" && entry.name.endsWith(".epub", true) -> {
                runCatching {
                    context.startActivity(
                        Intent(context, LibraryEpubReaderActivity::class.java)
                            .putExtra(LibraryEpubReaderActivity.EXTRA_URI, entry.uri.toString())
                            .putExtra(LibraryEpubReaderActivity.EXTRA_TITLE, entry.name)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    )
                }.onSuccess { markOpened(entry) }
                    .onFailure { Toast.makeText(context, it.message ?: "Unable to open this EPUB.", Toast.LENGTH_LONG).show() }
            }
            entry.kind == "TEXT" && (entry.name.endsWith(".txt", true) || entry.mime == "text/plain") ->
                readingEntry = markOpened(entry)
            else -> runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(entry.uri, entry.mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                )
            }.onSuccess { markOpened(entry) }
                .onFailure { Toast.makeText(context, it.message ?: "No installed app could open this file.", Toast.LENGTH_LONG).show() }
        }
    }

    val continueReading = entries
        .filter { it.lastOpenedAt > 0L && it.kind in setOf("PDF", "BOOK", "TEXT", "WORD", "SHEET", "SLIDES") }
        .sortedByDescending { it.lastOpenedAt }
        .take(5)

    val filtered = entries.filter { entry ->
        (filter == "ALL" || entry.kind == filter) &&
            (!showFavourites || entry.favourite) &&
            (query.isBlank() || entry.name.contains(query.trim(), ignoreCase = true))
    }

    if (showDictionary) {
        AnimatedVisibility(visible = true, enter = slideInHorizontally(initialOffsetX = { it / 2 }) + fadeIn()) {
            LibraryDictionaryScreen(onBack = { showDictionary = false })
        }
        return
    }

    if (audioEntry != null) {
        val entry = audioEntry!!
        LibraryAudioPlayerScreen(uri = entry.uri, title = entry.name, onBack = { audioEntry = null })
        return
    }

    if (showBible) {
        AnimatedVisibility(visible = true, enter = slideInHorizontally(initialOffsetX = { it / 2 }) + fadeIn()) {
            BibleWorkspaceScreen(onBack = { showBible = false })
        }
        return
    }

    if (readingEntry != null) {
        val entry = readingEntry!!
        AnimatedVisibility(visible = true, enter = slideInHorizontally(initialOffsetX = { it / 2 }) + fadeIn()) {
            if (entry.kind == "PDF") LibraryPdfReaderScreen(uri = entry.uri, title = entry.name, onBack = { readingEntry = null })
            else LibraryTextReaderScreen(uri = entry.uri, title = entry.name, onBack = { readingEntry = null })
        }
    } else Column(
        modifier = Modifier.fillMaxSize().background(Midnight).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("‹  MORE", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Text("YOUR PRIVATE COLLECTION", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Surface(color = Panel, shape = RoundedCornerShape(24.dp)) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("NEARER LIBRARY", color = White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                Text("Everything worth keeping. All in one place.", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("Books, PDFs, documents and media you choose. NeaRer keeps your collection list and reading state on this phone. Local files work offline; cloud-backed files may still depend on their provider.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                if (collectionLoading) {
                    Text("Opening your saved collection…", color = Muted, fontSize = 11.sp)
                } else if (collectionLoadFailed) {
                    Text("Your saved collection could not be read. NeaRer has left it untouched; try closing and reopening Library.", color = Gold, fontSize = 11.sp, lineHeight = 16.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Midnight, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(entries.size.toString(), color = White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                            Text("SAVED ITEMS", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(color = Midnight, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(entries.count { it.favourite }.toString(), color = Gold, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                            Text("FAVOURITES", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Button(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !collectionLoading && !collectionLoadFailed, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)) {
                    Text("＋  Add books & files", fontWeight = FontWeight.Bold)
                }
            }
        }
        Text("OPEN A SHELF", color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f).clickable { showBible = true }) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = Midnight, shape = RoundedCornerShape(topStart = 7.dp, topEnd = 14.dp, bottomEnd = 7.dp, bottomStart = 7.dp),
                        modifier = Modifier.fillMaxWidth().height(118.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Text("✦", color = Gold, fontSize = 20.sp)
                            Column {
                                Text("THE HOLY", color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text("BIBLE", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text("NEARER WORD", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    }
                    Text("Bible & Study", color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Read, compare and understand Scripture", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    Text("OPEN SHELF  ›", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
            Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f).clickable { showDictionary = true }) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = Midnight, shape = RoundedCornerShape(topStart = 7.dp, topEnd = 14.dp, bottomEnd = 7.dp, bottomStart = 7.dp),
                        modifier = Modifier.fillMaxWidth().height(118.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Text("Aa", color = Gold, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                            Column {
                                Text("THE", color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text("WORD BOOK", color = Gold, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text("LEARN A LITTLE MORE", color = Muted, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("Dictionary", color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Discover meanings and grow your words", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    Text("OPEN SHELF  ›", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("AUDIO & AUDIOBOOKS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Open an audio file from your collection for background playback, media controls and a sleep timer.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Text("Choose AUDIO in the collection below to play.", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (continueReading.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("CONTINUE READING", color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("RECENT", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                continueReading.forEach { entry ->
                    Surface(
                        color = Panel,
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.fillMaxWidth().clickable { openEntry(entry) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = Midnight,
                                shape = RoundedCornerShape(topStart = 5.dp, topEnd = 11.dp, bottomEnd = 5.dp, bottomStart = 5.dp),
                                modifier = Modifier.size(width = 44.dp, height = 58.dp)
                            ) {
                                Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                    Text(if (entry.kind == "BOOK") "BOOK" else entry.kind, color = Gold, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                    Text(entry.name.take(1).uppercase(), color = White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                                    Text("NEARER", color = Muted, fontSize = 6.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(entry.name, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(entry.kind + " · Opened recently", color = Muted, fontSize = 9.sp)
                            }
                            Text("OPEN", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search your collection", color = Muted) },
            leadingIcon = { Text("⌕", color = Gold, fontSize = 21.sp) },
            shape = RoundedCornerShape(14.dp),
            colors = TextFieldDefaults.colors(focusedContainerColor = Panel, unfocusedContainerColor = Panel, focusedTextColor = White, unfocusedTextColor = White, cursorColor = Gold, focusedIndicatorColor = Gold, unfocusedIndicatorColor = Panel, focusedPlaceholderColor = Muted, unfocusedPlaceholderColor = Muted)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL", "FAVOURITES").forEach { item ->
                val active = if (item == "ALL") !showFavourites else showFavourites
                Surface(color = if (active) Gold.copy(alpha = 0.18f) else Panel, shape = RoundedCornerShape(12.dp), modifier = Modifier.clickable { showFavourites = item == "FAVOURITES" }) {
                    Text(item, color = if (active) Gold else Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp))
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("ALL", "PDF", "BOOK", "WORD", "SHEET", "SLIDES", "TEXT", "IMAGE", "AUDIO", "VIDEO", "FILE").forEach { item ->
                val active = filter == item
                Surface(color = if (active) Gold else Panel, shape = RoundedCornerShape(10.dp), modifier = Modifier.clickable { filter = item }) {
                    Text(item, color = if (active) Midnight else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp))
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (showFavourites) "YOUR FAVOURITES" else "YOUR COLLECTION", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text("${filtered.size} ITEMS", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        if (filtered.isEmpty()) {
            Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        when {
                            collectionLoading -> "Opening your collection…"
                            collectionLoadFailed -> "Your saved collection is safe"
                            entries.isEmpty() -> "Your library starts here"
                            else -> "Nothing found"
                        },
                        color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        when {
                            collectionLoading -> "Your saved list is being restored in the background."
                            collectionLoadFailed -> "NeaRer did not overwrite your saved collection. Close Library and try again."
                            entries.isEmpty() -> "Bring in a book, PDF, document or any file you want close at hand."
                            else -> "Try another search or choose a different collection filter."
                        },
                        color = Muted, fontSize = 12.sp, lineHeight = 18.sp
                    )
                }
            }
        } else {
            filtered.forEach { entry ->
                Surface(color = Panel, shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                        Surface(color = Midnight, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(44.dp)) {
                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                Text(when (entry.kind) {
                                    "PDF" -> "PDF"
                                    "BOOK" -> "EP"
                                    "WORD" -> "W"
                                    "SHEET" -> "X"
                                    "SLIDES" -> "P"
                                    "IMAGE" -> "◈"
                                    "AUDIO" -> "♫"
                                    "VIDEO" -> "▶"
                                    else -> "▤"
                                }, color = Gold, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(entry.name, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            val hasReadGrant = context.contentResolver.persistedUriPermissions.any { it.uri == entry.uri && it.isReadPermission }
                            Text(
                                entry.kind + "  •  " + librarySizeLabel(entry.sizeBytes) +
                                    if (hasReadGrant) "" else "  •  ACCESS NEEDS RENEWAL",
                                color = if (hasReadGrant) Muted else Gold,
                                fontSize = 9.sp
                            )
                        }
                        Text(if (entry.favourite) "★" else "☆", color = Gold, fontSize = 19.sp, modifier = Modifier.clickable {
                            val index = entries.indexOfFirst { it.uri == entry.uri }
                            if (index >= 0) {
                                entries[index] = entries[index].copy(favourite = !entries[index].favourite)
                                saveCollection()
                            }
                        }.padding(5.dp))
                        val hasReadGrant = context.contentResolver.persistedUriPermissions.any { it.uri == entry.uri && it.isReadPermission }
                        Text(
                            if (!hasReadGrant) "RELINK" else if (entry.kind == "PDF" || (entry.kind == "TEXT" && (entry.name.endsWith(".txt", true) || entry.mime == "text/plain"))) "READ" else "OPEN",
                            color = if (hasReadGrant) Gold else Gold,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { openEntry(entry) }.padding(5.dp))
                        Text("×", color = Muted, fontSize = 17.sp, modifier = Modifier.clickable {
                            entries.removeAll { it.uri == entry.uri }
                            saveCollection()
                            MediaUriGrantRegistry.releaseIfUnreferenced(context, entry.uri)
                        }.padding(5.dp))
                    }
                }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("THE NEARER DIFFERENCE", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Your files are not uploaded. NeaRer remembers only the files you select and the access Android grants. Opening a file uses an app already installed on your phone.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}
