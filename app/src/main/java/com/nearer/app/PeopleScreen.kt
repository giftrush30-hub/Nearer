package com.nearer.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private data class LocalPhoneContact(val id: String, val name: String, val number: String)

@Composable
internal fun PeopleScreen(
    meshRecipients: List<MeshRecipient>,
    hybridPeers: Map<String, String>,
    hybridPeerStableIds: Map<String, String>,
    profileRefreshKey: String,
    scanning: Boolean,
    onSelectMeshRecipient: (String) -> Unit,
    onOpenChat: () -> Unit,
    onFindNearby: () -> Unit,
    onConnectNearby: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val contacts = remember { mutableStateListOf<LocalPhoneContact>() }
    val savedIds = remember { mutableStateListOf<String>() }
    val linkedContactIds = remember { mutableStateMapOf<String, String>() }
    var selectedContactForLink by remember { mutableStateOf<LocalPhoneContact?>(null) }
    var idDraft by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var loadingContacts by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("Your address book stays on this phone. NeaRer IDs can be linked when someone shares theirs with you.") }
    val hasContactsPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun loadContacts() {
        loadingContacts = true
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                val result = LinkedHashMap<String, LocalPhoneContact>()
                runCatching {
                    context.contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(
                            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER
                        ),
                        null, null,
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE NOCASE ASC"
                    )?.use { cursor ->
                        val idCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                        val nameCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                        val numberCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        while (cursor.moveToNext()) {
                            if (idCol < 0 || nameCol < 0 || numberCol < 0) continue
                            val id = cursor.getString(idCol) ?: continue
                            val name = cursor.getString(nameCol)?.takeIf { it.isNotBlank() } ?: "Unnamed contact"
                            val number = cursor.getString(numberCol).orEmpty()
                            if (result[id] == null) result[id] = LocalPhoneContact(id, name, number)
                        }
                    }
                }
                result.values.toList()
            }
            contacts.clear()
            contacts.addAll(found)
            loadingContacts = false
            notice = if (found.isEmpty()) "No phone contacts were found. You can still connect using a NeaRer ID or Nearby." else "${found.size} phone contacts loaded locally."
        }
    }

    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) loadContacts() else notice = "Contacts access was declined. You can still use NeaRer IDs and Nearby discovery."
    }

    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("nearer_people", Context.MODE_PRIVATE)
        savedIds.addAll(prefs.getStringSet("saved_nearer_ids", emptySet()).orEmpty().sorted())
        runCatching {
            val stored = JSONObject(prefs.getString("linked_contact_ids", "{}").orEmpty())
            stored.keys().forEach { key -> stored.optString(key).takeIf { it.isNotBlank() }?.let { linkedContactIds[key] = it } }
        }
        if (hasContactsPermission) loadContacts()
    }

    fun inviteContact(contact: LocalPhoneContact) {
        val ownId = NeaRerIdentity.normalize(
            context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE).getString("nearer_stable_id", null)
        )
        val identityLine = ownId?.let { "My NeaRer ID is NR-$it." } ?: "I'll share my NeaRer ID with you after setup."
        val message = "Hi ${contact.name}, join me on NeaRer for nearby messaging and file sharing that can work without mobile data. $identityLine"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Invite ${contact.name} to NeaRer")) }
            .onFailure { notice = "No sharing app is available to send this invitation." }
    }

    fun saveId() {
        val normalized = NeaRerIdentity.normalize(idDraft.trim().removePrefix("NR-").removePrefix("nr-"))
        if (normalized == null) {
            notice = "That ID format is not recognised. Check the ID and try again."
            return
        }
        if (normalized.isNotBlank()) {
            if (normalized !in savedIds) savedIds.add(normalized)
            val prefs = context.getSharedPreferences("nearer_people", Context.MODE_PRIVATE)
            val editor = prefs.edit().putStringSet("saved_nearer_ids", savedIds.toSet())
            val linkingContact = selectedContactForLink
            if (linkingContact != null) {
                linkedContactIds[linkingContact.id] = normalized
                val mapping = JSONObject().apply { linkedContactIds.forEach { (contactId, nearerId) -> put(contactId, nearerId) } }
                editor.putString("linked_contact_ids", mapping.toString())
                notice = "Linked ${linkingContact.name} to NeaRer ID NR-$normalized."
                selectedContactForLink = null
            } else {
                notice = "NeaRer ID saved. NeaRer will recognise it when that identity is discovered nearby."
            }
            editor.apply()
            idDraft = ""
        }
    }

    val filteredContacts = contacts.filter {
        search.isBlank() || it.name.contains(search, true) || it.number.contains(search, true)
    }.take(100)

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("YOUR PEOPLE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text("Find your people", color = White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("Connect by NeaRer ID, trusted nearby devices or your phone contacts.", color = Muted, fontSize = 13.sp)
        }

        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("FIND SOMEONE NEARBY", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Discover NeaRer users around you. Previously trusted devices can reconnect when they are nearby and available.", color = White, fontSize = 13.sp, lineHeight = 19.sp)
                Button(onClick = onFindNearby, modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = Midnight),
                    shape = RoundedCornerShape(14.dp)) {
                    Text(if (scanning) "Searching nearby…" else "Find people nearby", fontWeight = FontWeight.Bold)
                }
                if (scanning) Text("NeaRer is looking for nearby devices. Keep Bluetooth and Wi-Fi available.", color = Muted, fontSize = 10.sp)
            }
        }

        if (hybridPeers.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DISCOVERED NEARBY", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                hybridPeers.entries.sortedBy { it.value.lowercase() }.forEach { (endpointId, peerName) ->
                    Surface(color = Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PeerProfileAvatar(hybridPeerStableIds[endpointId], peerName, profileRefreshKey, 38.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(peerName, color = White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(hybridPeerStableIds[endpointId]?.let { "Nearby · NR-$it" } ?: "Nearby · verifying NeaRer ID", color = Muted, fontSize = 10.sp)
                            }
                            Text("Connect", color = NeaRerPalette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { onConnectNearby(endpointId) }.padding(7.dp))
                        }
                    }
                }
            }
        }

        Surface(color = Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(if (selectedContactForLink == null) "ADD BY NEARER ID" else "LINK ID TO ${selectedContactForLink?.name?.uppercase()}", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                OutlinedTextField(
                    value = idDraft,
                    onValueChange = { idDraft = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '-' }.take(15) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("NeaRer ID") },
                    placeholder = { Text("NR-XXXXXXXXXXXX") },
                    shape = RoundedCornerShape(14.dp)
                )
                Button(onClick = ::saveId, enabled = idDraft.isNotBlank(), modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight),
                    shape = RoundedCornerShape(14.dp)) { Text("Save NeaRer ID", fontWeight = FontWeight.Bold) }
                Text("Saving an ID does not create an internet lookup or force a connection. It lets you keep the identity ready for nearby discovery.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }

        if (savedIds.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SAVED NEARER IDS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                savedIds.toList().forEach { id ->
                    val recipient = meshRecipients.firstOrNull { it.peerId.equals(id, true) || NeaRerIdentity.normalize(it.peerId) == id }
                    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Surface(color = NeaRerPalette.AccentBlue, shape = CircleShape, modifier = Modifier.size(38.dp)) {
                                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                    Text(id.takeLast(2), color = White, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("NeaRer ${id.takeLast(4)}", color = White, fontWeight = FontWeight.Bold)
                                Text(if (recipient != null) "Trusted · available nearby" else "Saved · waiting to be discovered", color = Muted, fontSize = 10.sp)
                            }
                            if (recipient != null) {
                                Text("Chat", color = NeaRerPalette.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { onSelectMeshRecipient(recipient.peerId); onOpenChat() }.padding(8.dp))
                            } else {
                                Text("×", color = Muted, fontSize = 20.sp, modifier = Modifier.clickable {
                                    savedIds.remove(id)
                                    context.getSharedPreferences("nearer_people", Context.MODE_PRIVATE).edit()
                                        .putStringSet("saved_nearer_ids", savedIds.toSet()).apply()
                                }.padding(8.dp))
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("PHONE CONTACTS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Your address book", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Text(if (hasContactsPermission) "Refresh" else "Allow access", color = NeaRerPalette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        if (hasContactsPermission) loadContacts() else contactsPermission.launch(Manifest.permission.READ_CONTACTS)
                    }.padding(8.dp))
            }
            if (hasContactsPermission && contacts.isNotEmpty()) {
                OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true, label = { Text("Search phone contacts") }, shape = RoundedCornerShape(14.dp))
                filteredContacts.forEach { contact ->
                    Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(color = NeaRerPalette.RaisedPanel, shape = CircleShape, modifier = Modifier.size(38.dp)) {
                                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                    Text(contact.name.take(1).uppercase(), color = White, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(contact.name, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(contact.number, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            val linkedId = linkedContactIds[contact.id]
                            val linkedRecipient = linkedId?.let { id ->
                                meshRecipients.firstOrNull { it.peerId.equals(id, true) || NeaRerIdentity.normalize(it.peerId) == id }
                            }
                            if (linkedId != null) {
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("ID · ${linkedId.takeLast(4)}", color = Muted, fontSize = 9.sp)
                                    Text(if (linkedRecipient != null) "Nearby · Message" else "ID linked · waiting nearby", color = NeaRerPalette.Gold, fontSize = 10.sp,
                                        modifier = Modifier.clickable {
                                            if (linkedRecipient != null) {
                                                onSelectMeshRecipient(linkedRecipient.peerId)
                                                onOpenChat()
                                            } else {
                                                selectedContactForLink = contact
                                                idDraft = linkedId
                                            }
                                        }.padding(4.dp))
                                }
                            } else {
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("No NeaRer ID linked", color = Muted, fontSize = 9.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Invite", color = NeaRerPalette.Gold, fontSize = 10.sp,
                                            modifier = Modifier.clickable { inviteContact(contact) }.padding(4.dp))
                                        Text("Link ID", color = NeaRerPalette.Gold, fontSize = 10.sp,
                                            modifier = Modifier.clickable {
                                                selectedContactForLink = contact
                                                idDraft = ""
                                                notice = "Enter the NeaRer ID shared by ${contact.name}."
                                            }.padding(4.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (!hasContactsPermission) {
                Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("Allow access to browse your phone contacts. NeaRer will not upload your address book.", color = Muted, fontSize = 12.sp,
                        modifier = Modifier.padding(14.dp))
                }
            } else {
                Text(if (loadingContacts) "Loading contacts…" else "No contacts to show.", color = Muted, fontSize = 12.sp)
            }
        }

        if (meshRecipients.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("TRUSTED NEARBY PEOPLE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                meshRecipients.forEach { person ->
                    val shownName = context.getSharedPreferences("nearer_chat_inbox", Context.MODE_PRIVATE)
                        .getString("profile_name_${person.peerId}", null)?.takeIf { it.isNotBlank() } ?: person.displayName
                    Surface(color = Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()
                        .clickable { onSelectMeshRecipient(person.peerId); onOpenChat() }) {
                        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PeerProfileAvatar(person.peerId, shownName, profileRefreshKey, 40.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(shownName, color = White, fontWeight = FontWeight.Bold)
                                Text("NR-${person.peerId}", color = Muted, fontSize = 9.sp)
                                Text(if (person.isDirect) "Nearby now · Direct connection" else "Reachable through ${person.hopCount} nearby helper(s)", color = Muted, fontSize = 10.sp)
                            }
                            Text("Message  ›", color = NeaRerPalette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Text(notice, color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PeerProfileAvatar(peerId: String?, displayName: String, refreshKey: String, size: androidx.compose.ui.unit.Dp) {
    val context = LocalContext.current
    val image = produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, peerId, refreshKey) {
        value = withContext(Dispatchers.IO) {
            val normalized = NeaRerIdentity.normalize(peerId) ?: return@withContext null
            val path = context.getSharedPreferences("nearer_chat_inbox", Context.MODE_PRIVATE)
                .getString("profile_photo_$normalized", null) ?: return@withContext null
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
    }
    Surface(color = NeaRerPalette.AccentBlue, shape = CircleShape, modifier = Modifier.size(size)) {
        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
            val bitmap = image.value
            if (bitmap != null) Image(bitmap = bitmap, contentDescription = "$displayName profile photo",
                modifier = Modifier.size(size), contentScale = ContentScale.Crop)
            else Text(displayName.take(1).uppercase(), color = White, fontWeight = FontWeight.Bold)
        }
    }
}
