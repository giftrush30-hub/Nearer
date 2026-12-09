package com.nearer.app

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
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
    var lastAnimatedPage by remember(uri) { mutableStateOf(pageIndex) }
    var renderedPageIndex by remember(uri) { mutableStateOf(-1) }
    var curlFromRight by remember(uri) { mutableStateOf(true) }
    val pageTurn = remember(uri) { Animatable(0f) }

    LaunchedEffect(renderedPageIndex) {
        // Animate only after the requested PDF page is actually rendered.
        // This keeps the fold visible on slower phones instead of animating
        // the previous bitmap while the new page is still loading.
        if (renderedPageIndex >= 0 && renderedPageIndex != lastAnimatedPage) {
            curlFromRight = renderedPageIndex > lastAnimatedPage
            lastAnimatedPage = renderedPageIndex
            pageTurn.snapTo(0f)
            pageTurn.animateTo(1f, tween(420))
            pageTurn.animateTo(0f, tween(180))
        }
    }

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
                                Triple(output, renderer.pageCount, safePage)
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
        rendered.onSuccess { (image, count, renderedPage) ->
            bitmap = image
            pageCount = count
            pageIndex = renderedPage
            renderedPageIndex = renderedPage
        }.onFailure { error = it.message ?: "Unable to render this PDF." }
        loading = false
    }
    DisposableEffect(bitmap) {
        val displayed = bitmap
        onDispose { displayed?.recycle() }
    }

    Column(Modifier.fillMaxSize().background(Midnight).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("‹  LIBRARY", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Text("PDF READER", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Text(title, color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2)
        Surface(color = Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.weight(1f).fillMaxWidth().pointerInput(pageIndex, pageCount, loading) {
            var dragDistance = 0f
            detectHorizontalDragGestures(
                onHorizontalDrag = { change, amount ->
                    dragDistance += amount
                    change.consume()
                },
                onDragEnd = {
                    if (!loading && pageCount > 0 && dragDistance < -72f) pageIndex = (pageIndex + 1).coerceAtMost(pageCount - 1)
                    else if (!loading && pageCount > 0 && dragDistance > 72f) pageIndex = (pageIndex - 1).coerceAtLeast(0)
                    dragDistance = 0f
                },
                onDragCancel = { dragDistance = 0f }
            )
        }) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    loading -> Text("Rendering page…", color = Muted, modifier = Modifier.padding(30.dp))
                    error.isNotBlank() -> Text(error, color = Gold, modifier = Modifier.padding(24.dp))
                    bitmap != null -> Image(
                        bitmap!!.asImageBitmap(),
                        contentDescription = "PDF page ${pageIndex + 1}",
                        modifier = Modifier.fillMaxWidth().drawWithContent {
                            drawContent()
                            val progress = pageTurn.value
                            if (progress > 0.01f) {
                                val foldWidth = size.width * 0.36f * progress
                                val edgeX = if (curlFromRight) size.width - foldWidth else foldWidth
                                val fold = Path().apply {
                                    if (curlFromRight) {
                                        moveTo(size.width, 0f)
                                        cubicTo(size.width - foldWidth * 0.18f, size.height * 0.25f, edgeX, size.height * 0.36f, edgeX, size.height * 0.5f)
                                        cubicTo(edgeX, size.height * 0.64f, size.width - foldWidth * 0.18f, size.height * 0.75f, size.width, size.height)
                                    } else {
                                        moveTo(0f, 0f)
                                        cubicTo(foldWidth * 0.18f, size.height * 0.25f, edgeX, size.height * 0.36f, edgeX, size.height * 0.5f)
                                        cubicTo(edgeX, size.height * 0.64f, foldWidth * 0.18f, size.height * 0.75f, 0f, size.height)
                                    }
                                    close()
                                }
                                drawPath(fold, androidx.compose.ui.graphics.Color(0x55302010))
                                drawPath(fold, Brush.linearGradient(
                                    colors = listOf(
                                        androidx.compose.ui.graphics.Color(0xFFE2D7C2),
                                        androidx.compose.ui.graphics.Color(0xFFFFFDF7),
                                        androidx.compose.ui.graphics.Color(0xFFB6A78D)
                                    ),
                                    start = Offset(if (curlFromRight) size.width - foldWidth else 0f, 0f),
                                    end = Offset(if (curlFromRight) size.width else foldWidth, size.height)
                                ))
                            }
                        },
                        contentScale = ContentScale.FillWidth
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { pageIndex = (pageIndex - 1).coerceAtLeast(0) }, enabled = pageIndex > 0 && !loading, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)) { Text("Previous") }
            Text(if (pageCount == 0) "—" else "Page ${pageIndex + 1} of $pageCount", color = White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Button(onClick = { pageIndex = (pageIndex + 1).coerceAtMost(pageCount - 1) }, enabled = pageCount > 0 && pageIndex < pageCount - 1 && !loading, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)) { Text("Next") }
        }
        if (pageCount > 0) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = pageInput,
                    onValueChange = { pageInput = it.filter(Char::isDigit).take(7); pageInputError = "" },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("Page number", color = Muted) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                        focusedTextColor = White, unfocusedTextColor = White,
                        cursorColor = Gold, focusedIndicatorColor = Gold, unfocusedIndicatorColor = Panel
                    )
                )
                Button(onClick = {
                    val requested = pageInput.toIntOrNull()
                    if (requested == null || requested !in 1..pageCount) {
                        pageInputError = "Enter a page from 1 to $pageCount."
                    } else {
                        pageIndex = requested - 1
                        pageInputError = ""
                    }
                }, enabled = !loading, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)) {
                    Text("GO")
                }
            }
            if (pageInputError.isNotBlank()) Text(pageInputError, color = Gold, fontSize = 10.sp)
        }
        LibraryGenericAnnotationControls(documentKey = uri.toString(), locationKey = "page:$pageIndex")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                bookmarkedPage = pageIndex
                readingPrefs.edit().putInt(bookmarkKey, pageIndex).apply()
            }, enabled = pageCount > 0 && !loading, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)) {
                Text(if (bookmarkedPage == pageIndex) "BOOKMARKED" else "BOOKMARK PAGE")
            }
            Button(onClick = { pageIndex = bookmarkedPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)) },
                enabled = bookmarkedPage >= 0 && pageCount > 0 && !loading, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)) {
                Text(if (bookmarkedPage >= 0) "GO TO PAGE ${bookmarkedPage + 1}" else "NO BOOKMARK")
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
    var searchQuery by remember(uri) { mutableStateOf("") }
    var selectedMatchIndex by remember(uri) { mutableStateOf(0) }
    BackHandler(enabled = searchQuery.isNotBlank()) {
        searchQuery = ""
        selectedMatchIndex = 0
    }
    var textLayout by remember(uri) { mutableStateOf<TextLayoutResult?>(null) }
    val scrollState = rememberScrollState()
    val matches = remember(content, searchQuery) {
        val source = content.orEmpty()
        val found = mutableListOf<Int>()
        if (searchQuery.isNotBlank()) {
            var from = 0
            while (from < source.length && found.size < 2_000) {
                val next = source.indexOf(searchQuery, startIndex = from, ignoreCase = true)
                if (next < 0) break
                found += next
                from = next + searchQuery.length.coerceAtLeast(1)
            }
        }
        found
    }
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
    LaunchedEffect(searchQuery) { selectedMatchIndex = 0 }
    LaunchedEffect(matches, selectedMatchIndex, textLayout) {
        if (matches.isNotEmpty() && selectedMatchIndex in matches.indices) {
            val layout = textLayout
            if (layout != null) {
                val line = layout.getLineForOffset(matches[selectedMatchIndex])
                scrollState.animateScrollTo(layout.getLineTop(line).toInt().coerceAtLeast(0))
            }
        }
    }
    val highlightedText = remember(content, searchQuery, matches, selectedMatchIndex) {
        val source = content.orEmpty()
        buildAnnotatedString {
            var cursor = 0
            matches.forEachIndexed { index, matchStart ->
                val matchEnd = (matchStart + searchQuery.length).coerceAtMost(source.length)
                if (matchStart >= cursor && matchEnd > matchStart) {
                    append(source.substring(cursor, matchStart))
                    withStyle(
                        SpanStyle(
                            background = if (index == selectedMatchIndex) Gold else Gold.copy(alpha = 0.28f),
                            color = Midnight
                        )
                    ) { append(source.substring(matchStart, matchEnd)) }
                    cursor = matchEnd
                }
            }
            append(source.substring(cursor))
        }
    }

    Column(Modifier.fillMaxSize().background(Midnight).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("‹  Back to Library", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
        Text(title, color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2)
        if (content != null) {
            TextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Find a word or phrase", color = Muted) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                    focusedTextColor = White, unfocusedTextColor = White, cursorColor = Gold,
                    focusedIndicatorColor = Gold, unfocusedIndicatorColor = Panel
                )
            )
            if (searchQuery.isNotBlank()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (matches.isEmpty()) "No matches in this preview"
                        else "${selectedMatchIndex + 1} of ${matches.size}${if (matches.size == 2_000) " or more" else ""} found",
                        color = Muted, fontSize = 11.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { if (matches.isNotEmpty()) selectedMatchIndex = (selectedMatchIndex - 1 + matches.size) % matches.size },
                            enabled = matches.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)
                        ) { Text("Previous") }
                        Button(
                            onClick = { if (matches.isNotEmpty()) selectedMatchIndex = (selectedMatchIndex + 1) % matches.size },
                            enabled = matches.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
                        ) { Text("Next") }
                    }
                }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().verticalScroll(scrollState).padding(15.dp)) {
                if (content != null) {
                    Text(
                        highlightedText,
                        color = White,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        onTextLayout = { textLayout = it }
                    )
                } else {
                    Text(error.ifBlank { "Opening text…" }, color = if (error.isNotBlank()) Gold else White, fontSize = 13.sp, lineHeight = 20.sp)
                }
                if (truncated) {
                    Text(
                        "Preview limited to the first 1,000,000 characters. Search covers this preview only. Your original file has not been changed.",
                        color = Gold,
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        }
        LibraryGenericAnnotationControls(documentKey = uri.toString(), locationKey = "text:0")
        Text("Your text is read on this phone. Search works without internet.", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun LibraryGenericAnnotationControls(documentKey: String, locationKey: String) {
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
            Text("MY NOTES & BOOKMARKS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    database.save(documentKey, locationKey, "BOOKMARK")
                    refresh++
                }, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) {
                    Text("BOOKMARK HERE")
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
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)) {
                    Text(if (editingId == null) "SAVE NOTE" else "UPDATE NOTE")
                }
            }
            TextField(value = note, onValueChange = { note = it.take(2_000) },
                modifier = Modifier.fillMaxWidth(), placeholder = { Text("Write a private note for this location") },
                colors = TextFieldDefaults.colors(focusedContainerColor = Midnight, unfocusedContainerColor = Midnight,
                    focusedTextColor = White, unfocusedTextColor = White, cursorColor = Gold,
                    focusedIndicatorColor = Gold, unfocusedIndicatorColor = Midnight))
            annotations.forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (item.kind == "BOOKMARK") "Saved bookmark" else item.body.ifBlank { "Saved ${item.kind.lowercase()}" },
                            color = White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        if (item.kind == "NOTE") Text("EDIT", color = Gold, fontSize = 9.sp,
                            modifier = Modifier.clickable { editingId = item.id; note = item.body })
                        Text("REMOVE", color = Gold, fontSize = 9.sp,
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
                Text("Editing a saved note", color = Gold, fontSize = 10.sp,
                    modifier = Modifier.clickable { editingId = null; note = "" })
            }
            Text("Stored privately on this phone.", color = Muted, fontSize = 9.sp)
        }
    }
}
