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
        Text("‹  LIBRARY", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
        Text("OFFLINE DICTIONARY", color = White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
        Text("Look up words already installed on this phone. No online search is made.", color = Muted, fontSize = 12.sp)
        TextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, placeholder = { Text("Search a word", color = Muted) },
            colors = TextFieldDefaults.colors(focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                focusedTextColor = White, unfocusedTextColor = White, cursorColor = Mint,
                focusedIndicatorColor = Mint, unfocusedIndicatorColor = Panel))
        Button(onClick = { packPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }, colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)) { Text("INSTALL OFFLINE DICTIONARY PACK") }
        if (database.entryCount() == 0) {
            Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("No dictionary pack installed yet", color = White, fontWeight = FontWeight.Bold)
                    Text("The offline index and saved-word storage are ready. A rights-cleared English dataset still needs to be installed before definitions can appear.", color = Muted, fontSize = 12.sp)
                    Text("NeaRer will not invent definitions or silently download a dictionary.", color = Gold, fontSize = 11.sp)
                }
            }
        }
        if (results.isNotEmpty()) {
            Text("DEFINITIONS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            results.forEach { entry ->
                Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(entry.headword, color = White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text("＋ SAVE", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold,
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
            Text("No installed entry starts with “$query”.", color = Muted, fontSize = 12.sp)
        }
        Text("SAVED WORDS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        if (saved.isEmpty()) Text("Words you save will stay on this phone.", color = Muted, fontSize = 11.sp)
        saved.forEach { word ->
            Row(Modifier.fillMaxWidth().clickable { query = word }.padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(word, color = White, fontSize = 13.sp)
                Text("REMOVE", color = Muted, fontSize = 9.sp, modifier = Modifier.clickable {
                    database.removeSavedWord(word); refresh++
                })
            }
        }
        if (history.isNotEmpty()) {
            Text("RECENT LOOKUPS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(history.joinToString("  ·  "), color = Muted, fontSize = 11.sp)
        }
        Button(onClick = { query = ""; refresh++ }, colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)) {
            Text("Clear search")
        }
    }
}
