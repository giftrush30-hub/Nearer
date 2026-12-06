package com.nearer.app

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun LibraryPdfReaderScreen(uri: Uri, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val readingPrefs = remember(context) { context.getSharedPreferences("nearer_library_reading", android.content.Context.MODE_PRIVATE) }
    val lastPageKey = "last-page:$uri"
    val bookmarkKey = "bookmark-page:$uri"
    var pageIndex by remember(uri) { mutableStateOf(readingPrefs.getInt(lastPageKey, 0).coerceAtLeast(0)) }
    var bookmarkedPage by remember(uri) { mutableStateOf(readingPrefs.getInt(bookmarkKey, -1)) }
    var pageCount by remember(uri) { mutableStateOf(0) }
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(uri) { mutableStateOf(true) }
    var error by remember(uri) { mutableStateOf("") }
    var pageInput by remember(uri) { mutableStateOf("") }
    var pageInputError by remember(uri) { mutableStateOf("") }

    LaunchedEffect(uri, pageIndex) {
        readingPrefs.edit().putInt(lastPageKey, pageIndex).apply()
        loading = true
        error = ""
        val rendered = withContext(Dispatchers.IO) {
            runCatching {
                val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: throw IllegalStateException("Android could not open this PDF.")
                descriptor.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        require(renderer.pageCount > 0) { "This PDF has no readable pages." }
                        val safePage = pageIndex.coerceIn(0, renderer.pageCount - 1)
                        val page = renderer.openPage(safePage)
                        try {
                            val renderSize = libraryPdfRenderSize(page.width, page.height)
                            val output = Bitmap.createBitmap(
                                renderSize.width,
                                renderSize.height,
                                Bitmap.Config.ARGB_8888
                            )
                            try {
                                page.render(output, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                output to renderer.pageCount
                            } catch (failure: Throwable) {
                                output.recycle()
                                throw failure
                            }
                        } finally {
                            page.close()
                        }
                    }
                }
            }
        }
        rendered.onSuccess { (image, count) ->
            bitmap = image
            pageCount = count
            pageIndex = pageIndex.coerceIn(0, count - 1)
        }.onFailure { error = it.message ?: "Unable to render this PDF." }
        loading = false
    }
    DisposableEffect(bitmap) {
        val displayed = bitmap
        onDispose { displayed?.recycle() }
    }

    Column(Modifier.fillMaxSize().background(Midnight).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("‹  Back to Library", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Text("YOUR PDF", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Text(title, color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2)
        Surface(color = Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    loading -> Text("Rendering page…", color = Muted, modifier = Modifier.padding(30.dp))
                    error.isNotBlank() -> Text(error, color = Gold, modifier = Modifier.padding(24.dp))
                    bitmap != null -> Image(bitmap!!.asImageBitmap(), contentDescription = "PDF page ${pageIndex + 1}", modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { pageIndex = (pageIndex - 1).coerceAtLeast(0) }, enabled = pageIndex > 0 && !loading, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)) { Text("Previous") }
            Text(if (pageCount == 0) "—" else "Page ${pageIndex + 1} of $pageCount", color = White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Button(onClick = { pageIndex = (pageIndex + 1).coerceAtMost(pageCount - 1) }, enabled = pageCount > 0 && pageIndex < pageCount - 1 && !loading, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)) { Text("Next") }
        }
        if (pageCount > 0) {
            Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Go to a page", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            value = pageInput,
                            onValueChange = { value -> pageInput = value.filter { it.isDigit() }.take(6) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("Page 1 to $pageCount") },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Midnight,
                                unfocusedContainerColor = Midnight,
                                focusedTextColor = White,
                                unfocusedTextColor = White,
                                cursorColor = Mint,
                                focusedIndicatorColor = Mint,
                                unfocusedIndicatorColor = Midnight
                            )
                        )
                        Button(
                            onClick = {
                                val requested = pageInput.toIntOrNull()
                                if (requested != null && requested in 1..pageCount) {
                                    pageIndex = requested - 1
                                    pageInput = ""
                                    pageInputError = ""
                                } else {
                                    pageInputError = "Enter a page number from 1 to $pageCount."
                                }
                            },
                            enabled = !loading && pageInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                        ) { Text("GO") }
                    }
                    Text(
                        pageInputError.ifBlank { "Jump straight to any page in this document." },
                        color = if (pageInputError.isBlank()) Muted else Gold,
                        fontSize = 10.sp
                    )
                }
            }
        }
        LibraryGenericAnnotationControls(documentKey = uri.toString(), locationKey = "page:$pageIndex", allowBookmarks = false)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                bookmarkedPage = pageIndex
                readingPrefs.edit().putInt(bookmarkKey, pageIndex).apply()
            }, enabled = pageCount > 0 && !loading, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)) {
                Text(if (bookmarkedPage == pageIndex) "Page saved" else "Save this page")
            }
            Button(onClick = { pageIndex = bookmarkedPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)) },
                enabled = bookmarkedPage >= 0 && pageCount > 0 && !loading, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)) {
                Text(if (bookmarkedPage >= 0) "Return to page ${bookmarkedPage + 1}" else "No saved page")
            }
        }
        Text("Your last page and one bookmark are saved on this phone. Pages are rendered locally; no PDF upload or internet connection is required.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
    }
}

@Composable
internal fun LibraryTextReaderScreen(uri: Uri, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var content by remember(uri) { mutableStateOf<String?>(null) }
    var truncated by remember(uri) { mutableStateOf(false) }
    var error by remember(uri) { mutableStateOf("") }
    LaunchedEffect(uri) {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    readLibraryTextBounded(reader)
                } ?: throw IllegalStateException("Android could not open this text file.")
            }
        }
        result.onSuccess {
            content = it.text
            truncated = it.truncated
        }.onFailure { error = it.message ?: "Unable to read this file." }
    }
    Column(Modifier.fillMaxSize().background(Midnight).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("‹  LIBRARY", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
        Text(title, color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Surface(color = Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(15.dp)) {
                Text(content ?: if (error.isNotBlank()) error else "Opening text…", color = if (error.isNotBlank()) Gold else White, fontSize = 13.sp, lineHeight = 20.sp)
                if (truncated) {
                    Text(
                        "Preview limited to the first 1,000,000 characters. Your original file has not been changed.",
                        color = Gold,
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        }
        LibraryGenericAnnotationControls(documentKey = uri.toString(), locationKey = "text:0")
        Text("Local text reader · up to 1,000,000 characters displayed", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun LibraryGenericAnnotationControls(documentKey: String, locationKey: String, allowBookmarks: Boolean = true) {
    val context = LocalContext.current
    val database = remember(context) { LibraryAnnotationsDatabase(context) }
    DisposableEffect(database) { onDispose { database.close() } }
    var refresh by remember(documentKey, locationKey) { mutableStateOf(0) }
    var note by remember(documentKey, locationKey) { mutableStateOf("") }
    var editingId by remember(documentKey, locationKey) { mutableStateOf<String?>(null) }
    val annotations = remember(documentKey, locationKey, refresh) {
        database.list(documentKey).filter { it.locationKey == locationKey }
    }
    Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (allowBookmarks) "MY NOTES & BOOKMARKS" else "MY NOTES", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (allowBookmarks) {
                    Button(onClick = {
                        database.save(documentKey, locationKey, "BOOKMARK")
                        refresh++
                    }, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)) {
                        Text("Save bookmark")
                    }
                }
                Button(onClick = {
                    if (note.isNotBlank()) {
                        val currentId = editingId
                        if (currentId == null) database.save(documentKey, locationKey, "NOTE", body = note.trim())
                        else database.update(currentId, quote = "", body = note.trim(), colorArgb = 0L)
                        note = ""
                        editingId = null
                        refresh++
                    }
                }, enabled = note.isNotBlank(), modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)) {
                    Text(if (editingId == null) "Save note" else "Update note")
                }
            }
            TextField(value = note, onValueChange = { note = it.take(2_000) },
                modifier = Modifier.fillMaxWidth(), placeholder = { Text("Write a private note for this location") },
                colors = TextFieldDefaults.colors(focusedContainerColor = Midnight, unfocusedContainerColor = Midnight,
                    focusedTextColor = White, unfocusedTextColor = White, cursorColor = Mint,
                    focusedIndicatorColor = Mint, unfocusedIndicatorColor = Midnight))
            annotations.forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (item.kind == "BOOKMARK") "Saved bookmark" else item.body.ifBlank { "Saved ${item.kind.lowercase()}" },
                            color = White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        if (item.kind == "NOTE") Text("Edit", color = Mint, fontSize = 10.sp,
                            modifier = Modifier.clickable { editingId = item.id; note = item.body })
                        Text("Remove", color = Gold, fontSize = 10.sp,
                            modifier = Modifier.clickable {
                                database.delete(item.id)
                                if (editingId == item.id) { editingId = null; note = "" }
                                refresh++
                            })
                    }
                    if (item.quote.isNotBlank()) Text("“${item.quote}”", color = Muted, fontSize = 10.sp)
                }
            }
            if (editingId != null) {
                Text("Editing a saved note", color = Mint, fontSize = 10.sp,
                    modifier = Modifier.clickable { editingId = null; note = "" })
            }
            Text("Stored privately on this phone.", color = Muted, fontSize = 9.sp)
        }
    }
}
