package com.nearer.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private data class LocalPhoneContact(val id: String, val name: String, val number: String)

@Composable
internal fun NeaRerProfileAvatar(avatarId: String?, size: Int = 42) {
    val symbol = when (avatarId) {
        "aurora" -> "🌌"
        "spark" -> "✨"
        "wave" -> "🌊"
        "sun" -> "☀️"
        "bloom" -> "🌸"
        "leaf" -> "🍃"
        "star" -> "⭐"
        else -> "🪐"
    }
    Surface(color = NeaRerPalette.AccentBlue, shape = CircleShape, modifier = Modifier.size(size.dp)) {
        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
            Text(symbol, fontSize = (size * 0.48f).sp)
        }
    }
}

@Composable
internal fun PeopleScreen(
    meshRecipients: List<MeshRecipient>,
    hybridPeers: Map<String, String>,
    hybridPeerStableIds: Map<String, String>,
    hybridPeerAvatarIds: Map<String, String>,
    connectedEndpointIds: Set<String>,
    nearbyDiscoverable: Boolean,
    onNearbyDiscoverableChange: (Boolean) -> Unit,
    verifiedPeerPhoneNumbers: Map<String, String>,
    scanning: Boolean,
    onSelectMeshRecipient: (String) -> Unit,
    onOpenChat: () -> Unit,
    onFindNearby: () -> Unit,
    onConnectNearby: (String) -> Unit,
    onlineMode: Boolean,
    onOpenOnlineChat: (String, String) -> Unit,
    onOpenShare: (String) -> Unit,
    onOpenGames: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val contacts = remember { mutableStateListOf<LocalPhoneContact>() }
    val savedIds = remember { mutableStateListOf<String>() }
    val savedPeople = remember { mutableStateListOf<NeaRerPerson>() }
    val linkedContactIds = remember { mutableStateMapOf<String, String>() }
    var onlinePeople by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var onlineLoading by remember { mutableStateOf(false) }
    var onlineNotice by remember { mutableStateOf("") }
    var selectedContactForLink by remember { mutableStateOf<LocalPhoneContact?>(null) }
    var idDraft by remember { mutableStateOf("") }
    BackHandler(enabled = selectedContactForLink != null) {
        selectedContactForLink = null
        idDraft = ""
    }
    var search by remember { mutableStateOf("") }
    BackHandler(enabled = selectedContactForLink == null && search.isNotBlank()) {
        search = ""
    }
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
        val directoryPeople = NeaRerPeopleDirectory.saved(context)
        savedPeople.clear()
        savedPeople.addAll(directoryPeople)
        val directoryIds = directoryPeople.map { it.peerId }
        val legacyIds = prefs.getStringSet("saved_nearer_ids", emptySet()).orEmpty()
        savedIds.addAll((directoryIds + legacyIds).distinct().sorted())
        runCatching {
            val stored = JSONObject(prefs.getString("linked_contact_ids", "{}").orEmpty())
            stored.keys().forEach { key -> stored.optString(key).takeIf { it.isNotBlank() }?.let { linkedContactIds[key] = it } }
        }
        if (hasContactsPermission) loadContacts()
        // App startup normally has discovery running already; re-check on entry.
        if (!scanning) onFindNearby()
    }

    LaunchedEffect(hybridPeerStableIds, meshRecipients) {
        savedPeople.clear()
        savedPeople.addAll(NeaRerPeopleDirectory.saved(context))
    }

    fun saveId() {
        val normalized = NeaRerIdentity.normalize(idDraft.trim().removePrefix("NR-").removePrefix("nr-"))
        if (normalized == null) {
            notice = "That ID format is not recognised. Check the ID and try again."
            return
        }
        if (normalized.isNotBlank()) {
            if (normalized !in savedIds) savedIds.add(normalized)
            NeaRerPeopleDirectory.savePerson(context, normalized, selectedContactForLink?.name ?: "NeaRer user")
            savedPeople.clear()
            savedPeople.addAll(NeaRerPeopleDirectory.saved(context))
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
    val filteredNearbyPeers = hybridPeers.entries
        .filter { (endpointId, name) -> search.isBlank() || name.contains(search, true) || hybridPeerStableIds[endpointId].orEmpty().contains(search.removePrefix("NR-"), true) }
        .sortedBy { it.value.lowercase() }

    LaunchedEffect(onlineMode, search) {
        if (!onlineMode) {
            onlinePeople = emptyList()
            onlineNotice = "Turn on Online mode on Home to find people far away."
            return@LaunchedEffect
        }
        delay(350)
        val token = NeaRerOnlineSessionStore(context).readToken()
        if (token.isNullOrBlank()) {
            onlinePeople = emptyList()
            onlineNotice = "Sign in to your NeaRer account to find people far away."
            return@LaunchedEffect
        }
        onlineLoading = true
        try {
            val response = GiftRushOnlineApi.getOnlineContacts(token, search)
            onlinePeople = response.optJSONArray("contacts").let { array ->
                if (array == null) emptyList() else (0 until array.length()).mapNotNull { array.optJSONObject(it) }
            }
            onlineNotice = if (onlinePeople.isEmpty()) {
                if (search.isBlank()) "No online members are showing yet." else "No matching members were found."
            } else ""
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            onlineNotice = error.message ?: "Could not load online members."
        } finally {
            onlineLoading = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("PEOPLE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
            Text("Find your people", color = White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("Find someone once. Connect and use that connection across NeaRer.", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }

        OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, label = { Text("Search by name or NeaRer ID") },
            placeholder = { Text("Who are you looking for?") }, shape = RoundedCornerShape(15.dp))

        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Surface(color = if (scanning) NeaRerPalette.Mint.copy(alpha = .14f) else NeaRerPalette.Gold.copy(alpha = .13f), shape = CircleShape, modifier = Modifier.size(42.dp)) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Text(if (scanning) "●" else "◎", color = if (scanning) NeaRerPalette.Mint else Gold, fontSize = 17.sp)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (scanning) "Searching automatically" else "Nearby search is ready", color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(if (scanning) "NeaRer is looking for people around you." else "Turn on Wi-Fi and Bluetooth to find nearby NeaRer phones.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                }
                if (!scanning) Text("Search", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onFindNearby() }.padding(5.dp))
            }
        }

        Surface(color = NeaRerPalette.Midnight, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("WI-FI + BLUETOOTH", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                Text("· No mobile data needed nearby", color = Muted, fontSize = 10.sp)
            }
        }

        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("NEARBY PROFILE VISIBILITY", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(if (nearbyDiscoverable) "Visible to nearby NeaRer phones" else "Hidden from nearby discovery", color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("When visible, your name, NeaRer ID and chosen illustrated avatar are shared. Your personal photo and phone number are not broadcast. You can still search while hidden.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                }
                Switch(checked = nearbyDiscoverable, onCheckedChange = onNearbyDiscoverableChange)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("AVAILABLE NEARBY", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                    Text("${filteredNearbyPeers.size} ${if (filteredNearbyPeers.size == 1) "person" else "people"} found", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Text(if (scanning) "LIVE" else "PAUSED", color = if (scanning) NeaRerPalette.Mint else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            if (filteredNearbyPeers.isEmpty()) {
                Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(17.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(if (scanning) "◎" else "⌁", color = Gold, fontSize = 27.sp)
                        Text(if (scanning) "Looking for NeaRer people…" else "No one nearby yet", color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("People will appear here when their NeaRer profile is discoverable.", color = Muted, fontSize = 10.sp)
                    }
                }
            } else {
                filteredNearbyPeers.forEach { (endpointId, peerName) ->
                    val stableId = hybridPeerStableIds[endpointId].orEmpty()
                    val trustedRoute = meshRecipients.firstOrNull { stableId.isNotBlank() && NeaRerIdentity.normalize(it.peerId) == NeaRerIdentity.normalize(stableId) }
                    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NeaRerProfileAvatar(hybridPeerAvatarIds[endpointId], 43)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(peerName, color = White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (stableId.isNotBlank()) "NR-$stableId" else "Nearby · profile not verified", color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (trustedRoute != null) "Connected · ready to use" else "Available nearby", color = if (trustedRoute != null) NeaRerPalette.Mint else Gold, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(if (trustedRoute != null) "Chat" else "Connect", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                                if (trustedRoute != null) { onSelectMeshRecipient(trustedRoute.peerId); onOpenChat() } else onConnectNearby(endpointId)
                            }.padding(7.dp))
                        }
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("PEOPLE ANYWHERE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                    Text("Find NeaRer members online", color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Text(if (!onlineMode) "OFF" else if (onlineLoading) "SEARCHING" else "ONLINE", color = if (onlineMode) NeaRerPalette.Mint else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            if (onlinePeople.isEmpty()) {
                Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(if (onlineLoading) "Searching NeaRer members…" else onlineNotice.ifBlank { "People you can reach online will appear here." }, color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(14.dp))
                }
            } else {
                onlinePeople.take(30).forEach { person ->
                    val userId = person.optString("id")
                    val name = person.optString("fullName").ifBlank { person.optString("username", "NeaRer member") }
                    Surface(color = Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NeaRerProfileAvatar(null, 40)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(name, color = White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(person.optString("username").takeIf { it.isNotBlank() }?.let { "@$it · NeaRer member" } ?: "NeaRer member", color = Muted, fontSize = 10.sp)
                            }
                            Text("Chat", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(enabled = userId.isNotBlank()) {
                                val token = NeaRerOnlineSessionStore(context).readToken()
                                if (token.isNullOrBlank()) { onlineNotice = "Sign in to start an online chat." } else {
                                    scope.launch {
                                        onlineLoading = true
                                        try {
                                            val response = GiftRushOnlineApi.startConversation(token, userId)
                                            val conversationId = response.optJSONObject("conversation")?.optString("id").orEmpty()
                                            if (conversationId.isNotBlank()) onOpenOnlineChat(conversationId, name)
                                            else onlineNotice = "Could not start that chat. Please try again."
                                        } catch (error: Exception) { onlineNotice = error.message ?: "Could not start that chat." }
                                        finally { onlineLoading = false }
                                    }
                                }
                            }.padding(7.dp))
                        }
                    }
                }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(if (selectedContactForLink == null) "ADD BY NEARER ID" else "ADD ID FOR ${selectedContactForLink?.name?.uppercase()}", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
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
                Text("Saving an ID does not search the internet or connect you to that person. It helps NeaRer find them when they are nearby.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }

        if (savedPeople.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SAVED PEOPLE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                savedPeople.toList().filter { search.isBlank() || it.displayName.contains(search, true) || it.peerId.contains(search.removePrefix("NR-"), true) }.forEach { person ->
                    val recipient = meshRecipients.firstOrNull {
                        it.peerId.equals(person.peerId, true) || NeaRerIdentity.normalize(it.peerId) == person.peerId
                    }
                    val directEndpointId = hybridPeerStableIds.entries.firstOrNull { (endpointId, stableId) ->
                        NeaRerIdentity.normalize(stableId) == person.peerId && endpointId in connectedEndpointIds
                    }?.key
                    // The directory's saved label is canonical across the app; a
                    // transient transport advertisement must not rename this contact.
                    val liveName = person.displayName
                    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            NeaRerProfileAvatar(person.avatarId, 42)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(liveName, color = White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("NR-${person.peerId} · " + when {
                                    recipient != null -> "Nearby · ready to chat"
                                    else -> "Saved · not available now"
                                }, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (recipient != null) {
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("Chat", color = NeaRerPalette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { onSelectMeshRecipient(recipient.peerId); onOpenChat() }.padding(horizontal = 5.dp, vertical = 3.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                        if (directEndpointId != null) {
                                            Text("Share", color = NeaRerPalette.Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                                modifier = Modifier.clickable { onOpenShare(directEndpointId) }.padding(3.dp))
                                        }
                                        Text("Play", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable { onOpenGames() }.padding(3.dp))
                                    }
                                }
                            } else {
                                Text("×", color = Muted, fontSize = 20.sp, modifier = Modifier.clickable {
                                    savedIds.remove(person.peerId)
                                    savedPeople.removeAll { it.peerId == person.peerId }
                                    NeaRerPeopleDirectory.forget(context, person.peerId)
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
                            val matchedPeerId = ContactIdentityDisclosureCodec.findMatchingPeerId(
                                contact.number, verifiedPeerPhoneNumbers
                            )
                            val linkedId = linkedContactIds[contact.id] ?: matchedPeerId
                            val linkedRecipient = linkedId?.let { id ->
                                meshRecipients.firstOrNull { it.peerId.equals(id, true) || NeaRerIdentity.normalize(it.peerId) == id }
                            }
                            if (linkedId != null) {
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        if (matchedPeerId != null) "NeaRer · ${linkedId.takeLast(4)}" else "ID · ${linkedId.takeLast(4)}",
                                        color = if (matchedPeerId != null) Mint else Muted, fontSize = 9.sp
                                    )
                                    Text(
                                        when {
                                            linkedRecipient != null -> "Message"
                                            matchedPeerId != null && linkedContactIds[contact.id] == null -> "Save"
                                            else -> "Change"
                                        },
                                        color = NeaRerPalette.Gold, fontSize = 10.sp,
                                        modifier = Modifier.clickable {
                                            if (linkedRecipient != null) {
                                                onSelectMeshRecipient(linkedRecipient.peerId)
                                                onOpenChat()
                                            } else if (matchedPeerId != null && linkedContactIds[contact.id] == null) {
                                                NeaRerPeopleDirectory.savePerson(context, matchedPeerId, contact.name)
                                                savedPeople.clear()
                                                savedPeople.addAll(NeaRerPeopleDirectory.saved(context))
                                                if (matchedPeerId !in savedIds) savedIds.add(matchedPeerId)
                                                val saved = context.getSharedPreferences("nearer_people", Context.MODE_PRIVATE)
                                                    .getStringSet("saved_nearer_ids", emptySet()).orEmpty() + matchedPeerId
                                                context.getSharedPreferences("nearer_people", Context.MODE_PRIVATE)
                                                    .edit().putStringSet("saved_nearer_ids", saved).apply()
                                                notice = "${contact.name} was saved to your NeaRer people."
                                            } else {
                                                selectedContactForLink = contact
                                                idDraft = linkedId
                                            }
                                        }.padding(4.dp))
                                }
                            } else {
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
            } else if (!hasContactsPermission) {
                Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("Allow NeaRer to show your phone contacts. Your contacts will not be sent online.", color = Muted, fontSize = 12.sp,
                        modifier = Modifier.padding(14.dp))
                }
            } else {
                Text(if (loadingContacts) "Loading contacts…" else "No contacts to show.", color = Muted, fontSize = 12.sp)
            }
        }

        Text(notice, color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
        Spacer(Modifier.height(8.dp))
    }
}
