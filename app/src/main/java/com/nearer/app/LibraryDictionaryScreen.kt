package com.nearer.app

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
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun LibraryDictionaryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val database = remember(context) { LibraryDictionaryDatabase(context) }
    DisposableEffect(database) { onDispose { database.close() } }
    var query by remember { mutableStateOf("") }
    var selectedSavedWord by remember { mutableStateOf<String?>(null) }
    var savedWordNote by remember { mutableStateOf("") }
    var refresh by remember { mutableStateOf(0) }
    val results = remember(query, refresh) { database.search(query) }
    val saved = remember(refresh) { database.savedWords() }
    val packPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            LibraryDictionaryPackImporter(context).import(uri)
        }.onSuccess { count -> Toast.makeText(context, "Installed $count dictionary entries.", Toast.LENGTH_LONG).show(); refresh++ }
            .onFailure { Toast.makeText(context, it.message ?: "Dictionary pack could not be installed.", Toast.LENGTH_LONG).show() }
    }
    val history = remember(refresh) { database.history() }

    Column(Modifier.fillMaxSize().background(Midnight).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("‹  BACK", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
        Text("Your Dictionary", color = White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
        Text("Find the meaning of a word, save useful words and come back to them later. Works without internet.", color = Muted, fontSize = 12.sp)
        TextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, placeholder = { Text("Type a word here", color = Muted) },
            colors = TextFieldDefaults.colors(focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                focusedTextColor = White, unfocusedTextColor = White, cursorColor = Mint,
                focusedIndicatorColor = Mint, unfocusedIndicatorColor = Panel))
        Button(onClick = { packPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }, colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)) { Text("ADD DICTIONARY FILE") }
        if (database.entryCount() == 0) {
            Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Your dictionary is waiting for its first word list", color = White, fontWeight = FontWeight.Bold)
                    Text("Add a dictionary file to start seeing meanings here. Your saved words will stay on this phone.", color = Muted, fontSize = 12.sp)
                    Text("NeaRer only shows meanings from a dictionary you add. It will not make up answers or use your data.", color = Gold, fontSize = 11.sp)
                }
            }
        }
        if (results.isNotEmpty()) {
            Text("MEANINGS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            results.forEach { entry ->
                Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(entry.headword, color = White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text("＋ Save word", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { database.saveWord(entry.headword); refresh++ })
                        }
                        Text(listOf(entry.pronunciation, entry.partOfSpeech).filter { it.isNotBlank() }.joinToString(" · "), color = Gold, fontSize = 10.sp)
                        Text(entry.definition, color = White, fontSize = 13.sp, lineHeight = 19.sp)
                        if (entry.examples.isNotBlank()) Text(entry.examples, color = Muted, fontSize = 11.sp)
                        Text("Source: ${entry.source} · ${entry.license}", color = Muted, fontSize = 9.sp)
                        Text(entry.attribution, color = Muted, fontSize = 9.sp)
                    }
                }
            }
        } else if (query.isNotBlank() && database.entryCount() > 0) {
            Text("No meaning found for “$query”. Try another spelling or add a bigger dictionary.", color = Muted, fontSize = 12.sp)
        }
        Text("WORDS YOU SAVED", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        if (saved.isEmpty()) Text("Save a word and it will be waiting for you here.", color = Muted, fontSize = 11.sp)
        saved.forEach { word ->
            Row(Modifier.fillMaxWidth().clickable {
                query = word
                selectedSavedWord = word
                savedWordNote = database.savedWordNote(word)
            }.padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(word, color = White, fontSize = 13.sp)
                Text("Remove", color = Muted, fontSize = 11.sp, modifier = Modifier.clickable {
                    database.removeSavedWord(word)
                    if (selectedSavedWord == word) selectedSavedWord = null
                    refresh++
                })
            }
        }
        selectedSavedWord?.let { word ->
            Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("A note about $word", color = White, fontWeight = FontWeight.Bold)
                    Text("Write a short reminder or an example. It stays on this phone.", color = Muted, fontSize = 11.sp)
                    TextField(
                        value = savedWordNote,
                        onValueChange = { if (it.length <= 2_000) savedWordNote = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Add your note") },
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
                    Button(onClick = {
                        database.updateSavedWordNote(word, savedWordNote)
                        refresh++
                        Toast.makeText(context, "Your note is saved.", Toast.LENGTH_SHORT).show()
                    }, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)) {
                        Text("Save note")
                    }
                }
            }
        }
        if (history.isNotEmpty()) {
            Text("WORDS YOU LOOKED UP", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(history.joinToString("  ·  "), color = Muted, fontSize = 11.sp)
        }
        Button(onClick = { query = ""; refresh++ }, colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)) {
            Text("Clear search")
        }
    }
}
