package com.nearer.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun LibraryDictionaryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val database = remember(context) { LibraryDictionaryDatabase(context) }
    DisposableEffect(database) { onDispose { database.close() } }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var refresh by remember { mutableStateOf(0) }
    var selectedEntry by remember { mutableStateOf<DictionaryDefinition?>(null) }
    BackHandler(enabled = selectedEntry != null) { selectedEntry = null }
    var savedNote by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<DictionaryDefinition>()) }
    var searchLoading by remember { mutableStateOf(false) }
    var installingPack by remember { mutableStateOf(false) }
    val saved = remember(refresh) { database.savedWords() }
    val history = remember(refresh) { database.history() }
    val installedEntryCount = remember(refresh) { database.entryCount() }

    // A large offline dictionary must never run its search or pack import on the UI thread.
    LaunchedEffect(query, refresh) {
        searchLoading = true
        val found = withContext(Dispatchers.IO) { database.search(query) }
        results = found
        searchLoading = false
    }

    val packPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !installingPack) {
            installingPack = true
            scope.launch {
                val imported = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        LibraryDictionaryPackImporter(context).import(uri)
                    }
                }
                installingPack = false
                imported.onSuccess { count ->
                    Toast.makeText(context, "Added $count dictionary entries. Your words are ready to explore.", Toast.LENGTH_LONG).show()
                    refresh++
                }.onFailure {
                    Toast.makeText(context, it.message ?: "Dictionary pack could not be installed.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().background(Midnight).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text("‹  BACK TO LIBRARY", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { if (selectedEntry != null) selectedEntry = null else onBack() }.padding(vertical = 8.dp))
            Text("NEARER WORDS", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        }

        // The selected word enters like opening a page; the previous shelf slides away.
        AnimatedContent(
            targetState = selectedEntry,
            transitionSpec = {
                (slideInHorizontally(initialOffsetX = { it / 2 }) + fadeIn()) togetherWith
                    (slideOutHorizontally(targetOffsetX = { -it / 4 }) + fadeOut())
            },
            label = "dictionary-book-opening",
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { entry ->
            if (entry != null) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(color = Panel, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("YOUR WORD PAGE", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                            Text(entry.headword, color = White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                            val pronunciationLine = listOf(entry.pronunciation, entry.partOfSpeech)
                                .filter { it.isNotBlank() }.joinToString("   ·   ")
                            if (pronunciationLine.isNotBlank()) Text(pronunciationLine, color = Gold, fontSize = 12.sp)
                            Text("MEANING", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(entry.definition, color = White, fontSize = 16.sp, lineHeight = 25.sp)
                            if (entry.examples.isNotBlank()) {
                                Surface(color = Midnight, shape = RoundedCornerShape(16.dp)) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("SEE IT IN USE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(entry.examples, color = White, fontSize = 13.sp, lineHeight = 20.sp)
                                    }
                                }
                            }
                            Text("SOURCE & RIGHTS", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text("${entry.source} · ${entry.license}", color = Muted, fontSize = 10.sp)
                            Text(entry.attribution, color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
                        }
                    }
                    val isSaved = saved.any { it.equals(entry.headword, true) }
                    Button(
                        onClick = {
                            if (isSaved) database.removeSavedWord(entry.headword) else database.saveWord(entry.headword)
                            refresh++
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = if (isSaved) Panel else Gold, contentColor = if (isSaved) Gold else Midnight),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(if (isSaved) "★  SAVED — REMOVE FROM MY WORDS" else "＋  SAVE THIS WORD", fontWeight = FontWeight.Bold) }
                    if (isSaved) {
                        Text("MY LEARNING NOTE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        TextField(
                            value = savedNote,
                            onValueChange = { if (it.length <= 2_000) savedNote = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Write what this word means to you, or how you want to use it…", color = Muted) },
                            minLines = 3,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                                focusedTextColor = White, unfocusedTextColor = White,
                                cursorColor = Gold, focusedIndicatorColor = Gold, unfocusedIndicatorColor = Panel
                            )
                        )
                        OutlinedButton(onClick = {
                            database.updateSavedWordNote(entry.headword, savedNote)
                            refresh++
                            Toast.makeText(context, "Your note is saved on this phone.", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.fillMaxWidth()) { Text("SAVE MY NOTE", color = Gold) }
                    }
                    Text("A good way to learn: say the word, read its meaning, then make your own sentence.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Your Dictionary", color = White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Open a word like a page in a book. Learn its meaning, see it in use and keep the words you want to remember.", color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
                    TextField(
                        value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                        singleLine = true, placeholder = { Text("What word would you like to learn?", color = Muted) },
                        shape = RoundedCornerShape(16.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                            focusedTextColor = White, unfocusedTextColor = White, cursorColor = Gold,
                            focusedIndicatorColor = Gold, unfocusedIndicatorColor = Panel
                        )
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { packPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }, enabled = !installingPack,
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)) {
                            Text(if (installingPack) "Installing…" else "＋ Add dictionary", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = { query = ""; refresh++ }) { Text("Clear", color = Gold) }
                    }
                    if (installedEntryCount == 0) {
                        Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("Your word shelves are ready", color = White, fontWeight = FontWeight.Bold)
                                Text("Add a rights-cleared offline dictionary file to begin. NeaRer will show meanings from that source only; it will not invent definitions or quietly use mobile data.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                            }
                        }
                    }
                    if (searchLoading) {
                        Text("Searching your offline dictionary…", color = Muted, fontSize = 11.sp)
                    }
                    if (results.isNotEmpty()) {
                        Text(if (query.isBlank()) "WORDS" else "WORDS THAT MATCH", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        results.forEach { result ->
                            Surface(color = Panel, shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    database.recordLookup(result.headword)
                                    selectedEntry = result
                                    savedNote = if (saved.any { it.equals(result.headword, true) }) database.savedWordNote(result.headword) else ""
                                    refresh++
                                }) {
                                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(result.headword, color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                        Text(listOf(result.pronunciation, result.partOfSpeech).filter { it.isNotBlank() }.joinToString(" · "), color = Gold, fontSize = 10.sp)
                                        Text(result.definition, color = Muted, fontSize = 11.sp, maxLines = 2)
                                    }
                                    Text("OPEN  ›", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else if (query.isNotBlank() && installedEntryCount > 0) {
                        Text("No matching word was found. Try another spelling or a shorter part of the word.", color = Muted, fontSize = 12.sp)
                    }
                    if (saved.isNotEmpty()) {
                        Text("MY SAVED WORDS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        saved.forEach { word ->
                            Row(Modifier.fillMaxWidth().clickable {
                                query = word
                                selectedEntry = database.findExact(word)
                                savedNote = database.savedWordNote(word)
                            }.padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("★  $word", color = White, fontSize = 13.sp)
                                Text("OPEN", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (history.isNotEmpty()) {
                        Text("RECENTLY EXPLORED", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        history.forEach { word ->
                            Surface(
                                color = Panel,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    val exact = database.findExact(word)
                                    if (exact != null) {
                                        query = word
                                        selectedEntry = exact
                                        savedNote = database.savedWordNote(word)
                                        refresh++
                                    }
                                }
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(word, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text("OPEN  ›", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Text("Your saved words and notes stay on this phone.", color = Muted, fontSize = 10.sp)
                }
            }
        }
    }
}
