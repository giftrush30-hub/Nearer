package com.nearer.app
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ScannerObservationScreen(departmentId: String, departmentTitle: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var items by remember { mutableStateOf(ScannerObservationStore.list(context).filter { it.departmentId == departmentId }) }
    var message by remember { mutableStateOf("Write what you noticed. Your notes stay on this phone.") }
    Column(Modifier.fillMaxSize().background(NeaRerPalette.Midnight).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Text(departmentTitle.uppercase(), color = NeaRerPalette.Gold, fontSize = 11.sp)
        Text("My notes", color = NeaRerPalette.TextPrimary, fontSize = 24.sp)
        Text("Save notes, compare what you see and set reminders. NeaRer cannot yet tell you what a plant, animal or object is, or find faults in a machine.", color = NeaRerPalette.TextMuted, fontSize = 13.sp, lineHeight = 20.sp)
        OutlinedTextField(title, { title = it.take(80) }, label = { Text("Short title") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(note, { note = it.take(1000) }, label = { Text("What did you see or notice?") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            val saved = ScannerObservationStore.add(context, departmentId, title, note)
            if (saved != null) {
                items = listOf(saved) + items
                ScannerHistoryStore.record(context, departmentId, "Observation saved", saved.title)
                title = ""; note = ""; message = "Saved privately on this phone."
            } else message = "Add a short title and a note before saving."
        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("SAVE MY NOTE") }
        Text(message, color = NeaRerPalette.TextMuted, fontSize = 11.sp)
        Text("SAVED NOTES", color = NeaRerPalette.Gold, fontSize = 11.sp)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.take(20).forEach { item ->
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row { Text(item.title, color = NeaRerPalette.TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f)) }
                        Text(item.note, color = NeaRerPalette.TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                        Button(onClick = {
                            ScannerObservationStore.delete(context, item.id)
                            items = items.filterNot { it.id == item.id }
                        }, colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Midnight, contentColor = NeaRerPalette.TextPrimary)) { Text("DELETE THIS NOTE") }
                    }
                }
            }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("BACK TO CHECKS") }
    }
}
