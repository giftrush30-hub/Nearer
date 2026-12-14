package com.nearer.app

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val roomsSections = listOf("Discover", "Places", "Churches", "Organisations", "My Organisations", "Live", "Events", "Opportunities", "My Rooms")

@Composable
internal fun NeaRerRoomsScreen(
    onlineMode: Boolean,
    onBack: () -> Unit,
    onOpenChats: () -> Unit,
    onOpenShare: () -> Unit,
    onOpenGames: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var section by remember { mutableStateOf("Discover") }
    var searchDraft by remember { mutableStateOf("") }
    var appliedSearch by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("") }
    var selectedLocationId by remember { mutableStateOf("") }
    var locationSearch by remember { mutableStateOf("") }
    var selectedRoom by remember { mutableStateOf<JSONObject?>(null) }
    var messageDraft by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var realtimeStatus by remember { mutableStateOf("") }
    val lifecycleOwner = LocalLifecycleOwner.current
    var lifecycleStarted by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) lifecycleStarted = true
            if (event == Lifecycle.Event.ON_STOP) lifecycleStarted = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var showCreateRoom by remember { mutableStateOf(false) }
    var createRoomName by remember { mutableStateOf("") }
    var createRoomDescription by remember { mutableStateOf("") }
    var createRoomCategory by remember { mutableStateOf("Education") }
    var createRoomScope by remember { mutableStateOf("GLOBAL") }
    var createRoomLocationSearch by remember { mutableStateOf("") }
    var createRoomLocationId by remember { mutableStateOf("") }
    var createRoomLocationLabel by remember { mutableStateOf("") }
    val createRoomLocations = remember { mutableStateListOf<JSONObject>() }
    val roomEntitlements = remember { mutableStateListOf<JSONObject>() }
    val roomProducts = remember { mutableStateListOf<JSONObject>() }
    var pendingRoomPaymentReference by remember { mutableStateOf("") }
    var showOrganisationForm by remember { mutableStateOf(false) }
    var showDocumentUpload by remember { mutableStateOf(false) }
    var selectedOrganisationId by remember { mutableStateOf("") }
    var selectedDocumentType by remember { mutableStateOf("CAC Certificate") }
    var documentUploadStatus by remember { mutableStateOf("") }
    var organisationName by remember { mutableStateOf("") }
    var organisationLegalName by remember { mutableStateOf("") }
    var organisationCountry by remember { mutableStateOf("Nigeria") }
    var organisationState by remember { mutableStateOf("") }
    var organisationCity by remember { mutableStateOf("") }
    var organisationWebsite by remember { mutableStateOf("") }
    var organisationEmail by remember { mutableStateOf("") }
    var organisationType by remember { mutableStateOf("CHURCH") }
    val rooms = remember { mutableStateListOf<JSONObject>() }
    val locations = remember { mutableStateListOf<JSONObject>() }
    val locationTrail = remember { mutableStateListOf<JSONObject>() }
    val organisations = remember { mutableStateListOf<JSONObject>() }
    val liveSessions = remember { mutableStateListOf<JSONObject>() }
    val events = remember { mutableStateListOf<JSONObject>() }
    val opportunities = remember { mutableStateListOf<JSONObject>() }
    val myRooms = remember { mutableStateListOf<JSONObject>() }
    val myOrganisations = remember { mutableStateListOf<JSONObject>() }
    val pendingOrganisations = remember { mutableStateListOf<JSONObject>() }
    var isRoomsFounder by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<JSONObject>() }
    val context = LocalContext.current
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && selectedOrganisationId.isNotBlank()) {
            scope.launch {
                loading = true
                documentUploadStatus = "Preparing secure upload…"
                var createdDocumentId = ""
                try {
                    val mimeType = context.contentResolver.getType(uri)
                        ?: throw IllegalArgumentException("NeaRer could not identify this document type.")
                    if (mimeType !in setOf("application/pdf", "image/jpeg", "image/png")) {
                        throw IllegalArgumentException("Please choose a PDF, JPG or PNG document.")
                    }
                    val fileName = withContext(Dispatchers.IO) {
                        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        } ?: "registration-document"
                    }
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: throw IllegalStateException("NeaRer could not read the selected document.")
                    }
                    if (bytes.size > 10 * 1024 * 1024) throw IllegalArgumentException("The document must be 10 MB or smaller.")
                    val created = NeaRerOnlineApi.roomsPost(
                        JSONObject().put("action", "create_verification_upload")
                            .put("organisation_id", selectedOrganisationId)
                            .put("document_type", selectedDocumentType)
                            .put("file_name", fileName)
                            .put("mime_type", mimeType)
                    )
                    val document = created.optJSONObject("document")
                        ?: throw IllegalStateException("NeaRer could not create the secure document record.")
                    val upload = created.optJSONObject("upload")
                        ?: throw IllegalStateException("NeaRer did not return a secure upload link.")
                    createdDocumentId = document.optString("id")
                    NeaRerOnlineApi.uploadVerificationDocument(
                        upload.optString("bucket"), upload.optString("path"),
                        upload.optString("token"), mimeType, bytes
                    )
                    NeaRerOnlineApi.roomsPost(
                        JSONObject().put("action", "confirm_verification_upload")
                            .put("document_id", createdDocumentId)
                    )
                    documentUploadStatus = "Document uploaded securely. NeaRer will review it before registration payment is enabled."
                    notice = documentUploadStatus
                    showDocumentUpload = false
                    runCatching {
                        val response = NeaRerOnlineApi.roomsGet("my_organisations")
                        val refreshed = response.optJSONArray("organisations")
                        myOrganisations.clear()
                        if (refreshed != null) for (index in 0 until refreshed.length()) {
                            refreshed.optJSONObject(index)?.let { myOrganisations.add(JSONObject(it.toString())) }
                        }
                    }
                } catch (error: Exception) {
                    if (createdDocumentId.isNotBlank()) {
                        runCatching {
                            NeaRerOnlineApi.roomsPost(JSONObject().put("action", "delete_verification_document").put("document_id", createdDocumentId))
                        }
                    }
                    documentUploadStatus = error.message ?: "The document could not be uploaded."
                    notice = documentUploadStatus
                } finally {
                    loading = false
                }
            }
        }
    }

    fun replaceRows(target: MutableList<JSONObject>, source: JSONArray?) {
        target.clear()
        if (source != null) for (index in 0 until source.length()) {
            source.optJSONObject(index)?.let { target.add(JSONObject(it.toString())) }
        }
    }

    suspend fun loadDirectory() {
        val params = buildMap {
            if (appliedSearch.isNotBlank()) put("q", appliedSearch)
            if (selectedCategory.isNotBlank()) put("category", selectedCategory)
            if (selectedLocationId.isNotBlank()) put("location_id", selectedLocationId)
        }
        val response = NeaRerOnlineApi.roomsGet("directory", params)
        replaceRows(rooms, response.optJSONArray("rooms"))
    }

    LaunchedEffect(onlineMode) {
        if (onlineMode) {
            runCatching { NeaRerOnlineApi.roomsGet("founder_access") }
                .onSuccess { isRoomsFounder = it.optBoolean("is_founder") }
                .onFailure { isRoomsFounder = false }
        } else isRoomsFounder = false
    }

    val activeRoomId = selectedRoom?.optString("id").orEmpty()
    DisposableEffect(onlineMode, activeRoomId, lifecycleStarted) {
        if (onlineMode && activeRoomId.isNotBlank() && lifecycleStarted) {
            val realtime = NeaRerRoomsRealtimeClient(
                scope = scope,
                onMessage = { incoming ->
                    scope.launch(Dispatchers.Main) {
                        val messageId = incoming.optString("id")
                        if (messageId.isNotBlank() && messages.none { it.optString("id") == messageId }) {
                            messages.add(JSONObject(incoming.toString()))
                        }
                    }
                },
                onStatus = { status ->
                    scope.launch(Dispatchers.Main) {
                        realtimeStatus = status
                        if (status == "Connected") {
                            runCatching {
                                val refreshed = NeaRerOnlineApi.roomsGet("messages", mapOf("room_id" to activeRoomId))
                                replaceRows(messages, refreshed.optJSONArray("messages"))
                            }
                        }
                    }
                }
            )
            realtime.connect(activeRoomId)
            onDispose { realtime.close() }
        } else {
            realtimeStatus = if (onlineMode && activeRoomId.isNotBlank()) "Paused while app is in background" else ""
            onDispose { }
        }
    }

    LaunchedEffect(onlineMode, section, appliedSearch, selectedCategory, selectedLocationId, locationSearch, selectedRoom?.optString("id"), locationTrail.size) {
        if (!onlineMode) {
            notice = "Turn on Online mode from Home to explore Rooms. Nearby Chats and Share remain separate."
            return@LaunchedEffect
        }
        loading = true
        notice = ""
        try {
            when {
                selectedRoom != null -> {
                    val response = NeaRerOnlineApi.roomsGet("messages", mapOf("room_id" to selectedRoom!!.optString("id")))
                    replaceRows(messages, response.optJSONArray("messages"))
                }
                section == "Discover" -> loadDirectory()
                section == "Places" -> {
                    val response = if (locationSearch.trim().length >= 2) {
                        NeaRerOnlineApi.roomsGet("location_search", mapOf("q" to locationSearch.trim()))
                    } else {
                        val parentId = locationTrail.lastOrNull()?.optString("id").orEmpty()
                        val params = if (parentId.isBlank()) mapOf("level" to "COUNTRY") else mapOf("parent_id" to parentId)
                        NeaRerOnlineApi.roomsGet("locations", params)
                    }
                    replaceRows(locations, response.optJSONArray("locations"))
                }
                section == "Churches" -> {
                    val response = NeaRerOnlineApi.roomsGet("organisations", mapOf("type" to "CHURCH"))
                    replaceRows(organisations, response.optJSONArray("organisations"))
                }
                section == "Organisations" -> {
                    val response = NeaRerOnlineApi.roomsGet("organisations")
                    replaceRows(organisations, response.optJSONArray("organisations"))
                }
                section == "Live" -> {
                    val response = NeaRerOnlineApi.roomsGet("live")
                    replaceRows(liveSessions, response.optJSONArray("sessions"))
                }
                section == "Events" -> {
                    val response = NeaRerOnlineApi.roomsGet("events")
                    replaceRows(events, response.optJSONArray("events"))
                }
                section == "Opportunities" -> {
                    val response = NeaRerOnlineApi.roomsGet("opportunities")
                    replaceRows(opportunities, response.optJSONArray("opportunities"))
                }
                section == "My Rooms" -> {
                    val response = NeaRerOnlineApi.roomsGet("my_rooms")
                    replaceRows(myRooms, response.optJSONArray("rooms"))
                    val entitlementsResponse = NeaRerOnlineApi.roomsGet("my_entitlements")
                    replaceRows(roomEntitlements, entitlementsResponse.optJSONArray("entitlements"))
                    val productsResponse = NeaRerOnlineApi.roomsGet("products")
                    replaceRows(roomProducts, productsResponse.optJSONArray("products"))
                }
                section == "My Organisations" -> {
                    val response = NeaRerOnlineApi.roomsGet("my_organisations")
                    replaceRows(myOrganisations, response.optJSONArray("organisations"))
                }
                section == "Verification Desk" && isRoomsFounder -> {
                    val response = NeaRerOnlineApi.roomsGet("admin_pending_organisations")
                    replaceRows(pendingOrganisations, response.optJSONArray("organisations"))
                }
            }
        } catch (error: Exception) {
            notice = error.message ?: "NeaRer could not load Rooms right now."
        } finally { loading = false }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("NEARER LIVE COMMUNITIES", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                Text("Rooms", color = NeaRerPalette.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                Text("Find your people. Join the conversation.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
            }
            TextButton(onClick = onBack) { Text("Back", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold) }
        }
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(23.dp), border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.28f)), color = NeaRerPalette.Panel) {
            Column(modifier = Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("YOUR WORLD, CLOSER", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                Text("Discover communities everywhere.", color = NeaRerPalette.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Join public rooms freely. Meet people around your interests and neighbourhood, then continue privately in Chats.", color = NeaRerPalette.TextMuted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoomsQuickAction("Chats", onOpenChats)
                    RoomsQuickAction("Share", onOpenShare)
                    RoomsQuickAction("Play", onOpenGames)
                }
            }
        }
        if (!onlineMode) {
            RoomsInfoCard("Rooms needs Online mode", "Turn on Online mode from Home. Your offline Chats and file sharing are not changed.")
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                (if (isRoomsFounder) roomsSections + "Verification Desk" else roomsSections).forEach { item ->
                    val selected = section == item
                    Surface(modifier = Modifier.clickable { selectedRoom = null; section = item; notice = "" }, shape = RoundedCornerShape(13.dp),
                        color = if (selected) NeaRerPalette.Gold.copy(alpha = 0.16f) else NeaRerPalette.Panel,
                        border = BorderStroke(1.dp, if (selected) NeaRerPalette.Gold.copy(alpha = 0.45f) else NeaRerPalette.Border)) {
                        Text(item, modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp), color = if (selected) NeaRerPalette.Gold else NeaRerPalette.TextMuted, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
            if (selectedRoom == null && section == "Discover") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = searchDraft, onValueChange = { searchDraft = it.take(80) }, modifier = Modifier.weight(1f), singleLine = true, placeholder = { Text("Search rooms and communities") }, shape = RoundedCornerShape(14.dp))
                    Button(onClick = { appliedSearch = searchDraft.trim() }, shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("Find") }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    RoomsCategoryChip("All", selectedCategory.isBlank()) { selectedCategory = "" }
                    NearerRoomsCatalogue.categories.forEach { category -> RoomsCategoryChip(category, selectedCategory == category) { selectedCategory = category } }
                }
                Text("Public communities", color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (rooms.isEmpty() && !loading) RoomsInfoCard("Your community directory is opening", "NeaRer will show real rooms and real activity only. No invented members or fake live counts.")
                rooms.forEach { room -> RoomsDirectoryCard(room) {
                    scope.launch {
                        loading = true
                        try { NeaRerOnlineApi.roomsPost(JSONObject().put("action","join_room").put("room_id",room.optString("id"))); selectedRoom = room; notice = "You joined " + room.optString("name") + "." }
                        catch (error: Exception) { notice = error.message ?: "Could not join this room." }
                        finally { loading = false }
                    }
                } }
            }
            if (selectedRoom != null) {
                val room = selectedRoom!!
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(room.optString("category").uppercase(), color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(room.optString("name"), color = NeaRerPalette.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(room.optString("audience_scope") + " • " + room.optLong("member_count") + " members", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                        if (realtimeStatus.isNotBlank()) Text("Live updates • " + realtimeStatus, color = if (realtimeStatus == "Connected") NeaRerPalette.Mint else NeaRerPalette.TextMuted, fontSize = 9.sp)
                    }
                    TextButton(onClick = { selectedRoom = null }) { Text("Back", color = NeaRerPalette.Gold) }
                }
                RoomsInfoCard("Open community conversation", "The voice provider is not connected yet. Ordinary public rooms are designed for open speaking without host approval; text chat is available first.")
                messages.takeLast(30).forEach { message ->
                    Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(message.optString("sender_user_id").take(8), color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(message.optString("body"), color = NeaRerPalette.TextPrimary, fontSize = 12.sp)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = messageDraft, onValueChange = { messageDraft = it.take(10000) }, modifier = Modifier.weight(1f), placeholder = { Text("Write a message") }, maxLines = 3, shape = RoundedCornerShape(14.dp))
                    Button(enabled = messageDraft.isNotBlank() && !loading, onClick = {
                        val clean = messageDraft.trim()
                        scope.launch {
                            loading = true
                            try {
                                NeaRerOnlineApi.roomsPost(JSONObject().put("action","send_message").put("room_id",room.optString("id")).put("body",clean))
                                messageDraft = ""
                                val response = NeaRerOnlineApi.roomsGet("messages", mapOf("room_id" to room.optString("id")))
                                replaceRows(messages,response.optJSONArray("messages"))
                            } catch (error: Exception) {
                                notice = if (error.message?.contains("ROOM_MEMBER_MUTED", ignoreCase = true) == true) {
                                    "You are muted in this room. You can still read the conversation, but sending is paused."
                                } else error.message ?: "Message could not be sent."
                            }
                            finally { loading = false }
                        }
                    }, shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("Send") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoomsQuickAction("Private chat", onOpenChats)
                    RoomsQuickAction("Share resource", onOpenShare)
                    RoomsQuickAction("Play Ludo", onOpenGames)
                }
            }
            if (section == "Places" && selectedRoom == null) {
                Text("Explore by place", color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Country or area → State / region → Local Government → Neighbourhood → Campus", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                OutlinedTextField(value = locationSearch, onValueChange = { locationSearch = it.take(80) }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Search any country, state, LGA or neighbourhood") }, shape = RoundedCornerShape(14.dp))
                Text(if (locationSearch.trim().length >= 2) "Matching places worldwide" else "236 country/area entries. Nigeria: 37 first-level units, 774 LGAs and 111 curated Lagos neighbourhoods.", color = NeaRerPalette.Mint, fontSize = 10.sp)
                if (locationTrail.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { locationTrail.removeAt(locationTrail.lastIndex) }) { Text("‹ Back", color = NeaRerPalette.Gold) }
                        Text(locationTrail.joinToString("  ›  ") { it.optString("name") }, color = NeaRerPalette.TextMuted, fontSize = 10.sp, maxLines = 1)
                    }
                }
                if (locations.isEmpty() && !loading) RoomsInfoCard("No smaller areas listed here", "You can still view public rooms for the selected country or region. More neighbourhood and campus records will be added from validated local sources.")
                locations.forEach { location ->
                    Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(15.dp), border = BorderStroke(1.dp,NeaRerPalette.Border), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(location.optString("name"), color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(location.optString("level").replace("_"," "), color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            }
                            TextButton(onClick = {
                                selectedLocationId = location.optString("id")
                                selectedCategory = ""
                                appliedSearch = ""
                                locationSearch = ""
                                locationTrail.clear()
                                section = "Discover"
                            }) { Text("View rooms", color = NeaRerPalette.Gold, fontSize = 10.sp) }
                            TextButton(onClick = { locationTrail.add(JSONObject(location.toString())); locationSearch = "" }) { Text("Open ›", color = NeaRerPalette.Mint, fontSize = 10.sp) }
                        }
                    }
                }
            }
            if (section == "Churches" || section == "Organisations") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (section == "Churches") "Verified churches" else "Verified organisations", color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showOrganisationForm = true }) { Text("Register", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold) }
                }
                if (organisations.isEmpty() && !loading) RoomsInfoCard("Official directory", "Only organisations approved after document checks and registration payment will appear here. Payment alone never creates a verified badge.")
                organisations.forEach { org ->
                    Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(org.optString("public_name"), color = NeaRerPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(org.optString("organisation_type") + " • " + org.optString("city") + " " + org.optString("state_or_region"), color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            Text("✓ Verified official organisation", color = NeaRerPalette.Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (section == "Live") {
                Text("Live across NeaRer", color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (liveSessions.isEmpty() && !loading) RoomsInfoCard("No public programmes are live yet", "Church and brand video broadcasting will appear after the streaming provider and verified organisation dashboard are connected.")
                liveSessions.forEach { session -> RoomsInfoCard("Live programme", session.optString("mode") + " • " + session.optLong("audience_count") + " watching") }
            }
            if (section == "Events") {
                Text("Community events", color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (events.isEmpty() && !loading) RoomsInfoCard("No scheduled events yet", "Church services, conventions, campus programmes, product launches and community events will appear here.")
                events.forEach { event -> RoomsInfoCard(event.optString("title"), event.optString("event_type") + " • " + event.optString("starts_at")) }
            }
            if (section == "Opportunities") {
                Text("Opportunities", color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (opportunities.isEmpty() && !loading) RoomsInfoCard("No published opportunities yet", "Jobs, internships, scholarships, training and volunteer opportunities will appear after review.")
                opportunities.forEach { item -> RoomsInfoCard(item.optString("title"), item.optString("opportunity_type")) }
            }
            if (section == "Verification Desk" && isRoomsFounder) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Official verification desk", color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { scope.launch { runCatching { NeaRerOnlineApi.roomsGet("admin_pending_organisations") }.onSuccess { replaceRows(pendingOrganisations,it.optJSONArray("organisations")) }.onFailure { notice=it.message ?: "Could not refresh verification queue." } } }) { Text("Refresh", color = NeaRerPalette.Gold) }
                }
                Text("Only verified NeaRer founders can access legal details and temporary private document links.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                if (pendingOrganisations.isEmpty() && !loading) RoomsInfoCard("No applications awaiting review", "New church, brand, school and organisation applications will appear here.")
                pendingOrganisations.forEach { org ->
                    Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp,NeaRerPalette.Border), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(org.optString("public_name"), color = NeaRerPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(org.optString("organisation_type") + " • " + org.optString("country") + " • " + org.optString("state_or_region"), color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            Text("Legal name: " + org.optString("legal_name"), color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            Text("Registration payment: " + org.optString("registration_payment_status"), color = NeaRerPalette.Gold, fontSize = 10.sp)
                            val owner = org.optJSONObject("owner")
                            if (owner != null) Text("Applicant: " + owner.optString("full_name") + " • @" + owner.optString("username"), color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            val docs = org.optJSONArray("documents")
                            if (docs != null) for (index in 0 until docs.length()) {
                                val doc = docs.optJSONObject(index) ?: continue
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(doc.optString("document_type"), color = NeaRerPalette.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        Text(doc.optString("review_status"), color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                                    }
                                    TextButton(enabled = doc.optString("review_url").isNotBlank(), onClick = {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(doc.optString("review_url")))) }
                                            .onFailure { notice = "No document viewer is available on this phone." }
                                    }) { Text("View", color = NeaRerPalette.Gold, fontSize = 10.sp) }
                                    TextButton(enabled = doc.optString("review_status") == "PENDING", onClick = {
                                        scope.launch {
                                            runCatching {
                                                NeaRerOnlineApi.roomsPost(JSONObject().put("action","admin_review_document").put("document_id",doc.optString("id")).put("decision","APPROVE"))
                                                val refreshed=NeaRerOnlineApi.roomsGet("admin_pending_organisations")
                                                replaceRows(pendingOrganisations,refreshed.optJSONArray("organisations"))
                                            }.onFailure { notice=it.message ?: "Document approval failed." }
                                        }
                                    }) { Text("Approve", color = NeaRerPalette.Mint, fontSize = 10.sp) }
                                    TextButton(enabled = doc.optString("review_status") == "PENDING", onClick = {
                                        scope.launch {
                                            runCatching {
                                                NeaRerOnlineApi.roomsPost(JSONObject().put("action","admin_review_document").put("document_id",doc.optString("id")).put("decision","REJECT").put("private_note","Document could not be verified. Please submit a clearer valid document."))
                                                val refreshed=NeaRerOnlineApi.roomsGet("admin_pending_organisations")
                                                replaceRows(pendingOrganisations,refreshed.optJSONArray("organisations"))
                                            }.onFailure { notice=it.message ?: "Document rejection failed." }
                                        }
                                    }) { Text("Reject", color = NeaRerPalette.TextMuted, fontSize = 10.sp) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    scope.launch {
                                        runCatching {
                                            NeaRerOnlineApi.roomsPost(JSONObject().put("action","admin_review_organisation").put("organisation_id",org.optString("id")).put("decision","APPROVE"))
                                            val refreshed=NeaRerOnlineApi.roomsGet("admin_pending_organisations")
                                            replaceRows(pendingOrganisations,refreshed.optJSONArray("organisations"))
                                        }.onFailure { notice=it.message ?: "Organisation approval failed. Check document review and registration payment." }
                                    }
                                }, shape=RoundedCornerShape(12.dp), colors=ButtonDefaults.buttonColors(containerColor=NeaRerPalette.Mint,contentColor=NeaRerPalette.Midnight)) { Text("Approve official room",fontSize=10.sp,fontWeight=FontWeight.Bold) }
                                TextButton(onClick = {
                                    scope.launch {
                                        runCatching {
                                            NeaRerOnlineApi.roomsPost(JSONObject().put("action","admin_review_organisation").put("organisation_id",org.optString("id")).put("decision","REJECT").put("private_note","Organisation identity could not be verified from the submitted documents."))
                                            val refreshed=NeaRerOnlineApi.roomsGet("admin_pending_organisations")
                                            replaceRows(pendingOrganisations,refreshed.optJSONArray("organisations"))
                                        }.onFailure { notice=it.message ?: "Organisation rejection failed." }
                                    }
                                }) { Text("Reject application",color=Color(0xFFE57373),fontSize=10.sp) }
                            }
                        }
                    }
                }
            }
            if (section == "My Organisations") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Your organisation applications", color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showOrganisationForm = true }) { Text("Register", color = NeaRerPalette.Gold) }
                }
                if (myOrganisations.isEmpty() && !loading) RoomsInfoCard("No organisation applications yet", "Register a church, brand, school or institution. Upload supporting documents for review before registration payment.")
                myOrganisations.forEach { org ->
                    Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, NeaRerPalette.Border), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(org.optString("public_name"), color = NeaRerPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(org.optString("organisation_type") + " • " + org.optString("country"), color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            Text("Verification: " + org.optString("verification_status") + " • Registration: " + org.optString("registration_payment_status"), color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            val documents = org.optJSONArray("documents")
                            if (documents == null || documents.length() == 0) {
                                Text("No supporting documents uploaded yet.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            } else {
                                for (index in 0 until documents.length()) {
                                    val document = documents.optJSONObject(index) ?: continue
                                    Text(document.optString("document_type") + " • " + document.optString("review_status"), color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                                }
                            }
                            if (org.optString("verification_status") != "APPROVED") {
                                Button(onClick = {
                                    selectedOrganisationId = org.optString("id")
                                    showDocumentUpload = true
                                    documentUploadStatus = ""
                                }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) {
                                    Text("Upload supporting document", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text("✓ Official organisation approved", color = NeaRerPalette.Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            if (section == "My Rooms") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Your rooms", color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showCreateRoom = true }) { Text("+ Create room", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold) }
                }
                val creationEntitlements = roomEntitlements.filter { it.optBoolean("room_creation_active") }
                val allowedRooms = creationEntitlements.sumOf { it.optInt("max_rooms", 0) }.coerceAtLeast(0)
                val ownedRoomCount = myRooms.count { it.optString("my_role") == "OWNER" }
                if (creationEntitlements.isNotEmpty()) {
                    RoomsInfoCard("Room Creator active", "$ownedRoomCount of $allowedRooms rooms used on your current creator entitlements.")
                } else {
                    RoomsInfoCard("Create your own public room", "NeaRer's permanent rooms are already here. You can also pay to create additional public rooms, own and manage them, and invite co-administrators. Everyone can join and speak freely.")
                }
                val creatorProducts = roomProducts.filter { it.optString("purpose") == "ROOM_CREATION" || it.optString("purpose") == "MULTI_ROOM_LICENSE" }
                creatorProducts.forEach { product ->
                    Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(15.dp), border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.25f)), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(product.optString("title"), color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(product.optString("description"), color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            Text(product.optString("currency") + " " + product.optString("amount"), color = NeaRerPalette.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Button(enabled = !loading, onClick = {
                                scope.launch {
                                    loading = true
                                    try {
                                        val payment = NeaRerOnlineApi.roomsPost(JSONObject().put("action","payment_initialize").put("product_key",product.optString("product_key")))
                                        pendingRoomPaymentReference = payment.optJSONObject("payment")?.optString("reference").orEmpty()
                                        val checkout = payment.optString("authorization_url")
                                        if (checkout.isBlank()) throw IllegalStateException("Paystack did not return a checkout link.")
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(checkout)))
                                        notice = "Complete secure checkout, return here and verify payment to activate your Room Creator entitlement."
                                    } catch (error: Exception) { notice = error.message ?: "Room Creator checkout could not be opened." }
                                    finally { loading = false }
                                }
                            }, shape = RoundedCornerShape(11.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("Get this plan", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                if (creatorProducts.isEmpty() && creationEntitlements.isEmpty()) {
                    RoomsInfoCard("Room Creator plans are being prepared", "Plan prices and checkout remain disabled until NeaRer approves and activates them. Existing public rooms remain free to join.")
                }
                if (pendingRoomPaymentReference.isNotBlank()) {
                    Button(enabled = !loading, onClick = {
                        scope.launch {
                            loading = true
                            try {
                                NeaRerOnlineApi.roomsPost(JSONObject().put("action","payment_verify").put("reference",pendingRoomPaymentReference))
                                pendingRoomPaymentReference = ""
                                val refreshed = NeaRerOnlineApi.roomsGet("my_entitlements")
                                replaceRows(roomEntitlements, refreshed.optJSONArray("entitlements"))
                                notice = "Payment verified. Your Room Creator entitlement is active."
                            } catch (error: Exception) { notice = error.message ?: "Payment verification could not be completed yet." }
                            finally { loading = false }
                        }
                    }, shape = RoundedCornerShape(11.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Mint, contentColor = NeaRerPalette.Midnight)) { Text("I've paid — verify entitlement", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
                if (myRooms.isEmpty() && !loading) RoomsInfoCard("Your created rooms will appear here", "Rooms you own or administer will be listed here. NeaRer-managed permanent communities remain in Discover and Places.")
                myRooms.forEach { room -> RoomsDirectoryCard(room) { selectedRoom = room } }
            }
            if (loading) Text("Loading NeaRer Rooms…", color = NeaRerPalette.Mint, fontSize = 11.sp)
            if (notice.isNotBlank()) RoomsInfoCard("NeaRer Rooms", notice)
        }
    }

    if (showCreateRoom) {
        AlertDialog(
            onDismissRequest = { if (!loading) showCreateRoom = false },
            containerColor = NeaRerPalette.Panel,
            title = { Text("Create a public room", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Create an additional community with your active Room Creator entitlement. You become its owner. Public joining and speaking stay free for everyone.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                    OutlinedTextField(value = createRoomName, onValueChange = { createRoomName = it.take(48) }, label = { Text("Room name") }, singleLine = true)
                    OutlinedTextField(value = createRoomDescription, onValueChange = { createRoomDescription = it.take(500) }, label = { Text("Description") }, minLines = 2, maxLines = 3)
                    Text("Category", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NearerRoomsCatalogue.categories.forEach { category -> RoomsCategoryChip(category, createRoomCategory == category) { createRoomCategory = category } }
                    }
                    Text("Audience", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("GLOBAL","INTERNATIONAL","COUNTRY","STATE","CITY","LOCAL_GOVERNMENT","NEIGHBOURHOOD").forEach { scopeName ->
                            RoomsCategoryChip(scopeName.replace("_"," "), createRoomScope == scopeName) {
                                createRoomScope = scopeName
                                createRoomLocationId = ""
                                createRoomLocationLabel = ""
                            }
                        }
                    }
                    if (createRoomScope in setOf("COUNTRY","STATE","CITY","LOCAL_GOVERNMENT","NEIGHBOURHOOD")) {
                        OutlinedTextField(value = createRoomLocationSearch, onValueChange = { value ->
                            createRoomLocationSearch = value.take(80)
                            createRoomLocationId = ""
                            createRoomLocationLabel = ""
                            if (value.trim().length >= 2) scope.launch {
                                runCatching { NeaRerOnlineApi.roomsGet("location_search", mapOf("q" to value.trim())) }
                                    .onSuccess { replaceRows(createRoomLocations, it.optJSONArray("locations")) }
                            } else createRoomLocations.clear()
                        }, label = { Text("Find the room's location") }, singleLine = true)
                        if (createRoomLocationLabel.isNotBlank()) Text("Selected: $createRoomLocationLabel", color = NeaRerPalette.Mint, fontSize = 10.sp)
                        createRoomLocations.take(8).forEach { location ->
                            TextButton(onClick = {
                                createRoomLocationId = location.optString("id")
                                createRoomLocationLabel = location.optString("name") + " • " + location.optString("level")
                                createRoomLocationSearch = location.optString("name")
                                createRoomLocations.clear()
                            }) { Text(location.optString("name") + " • " + location.optString("level"), color = NeaRerPalette.TextPrimary, fontSize = 10.sp) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !loading && createRoomName.trim().length >= 3 &&
                    roomEntitlements.filter { it.optBoolean("room_creation_active") }.sumOf { it.optInt("max_rooms", 0) } >
                        myRooms.count { it.optString("my_role") == "OWNER" } &&
                    (createRoomScope !in setOf("COUNTRY","STATE","CITY","LOCAL_GOVERNMENT","NEIGHBOURHOOD") || createRoomLocationId.isNotBlank()),
                    onClick = {
                        scope.launch {
                            loading = true
                            try {
                                val result = NeaRerOnlineApi.roomsPost(JSONObject().put("action","create_room")
                                    .put("name",createRoomName.trim()).put("description",createRoomDescription.trim())
                                    .put("category",createRoomCategory).put("audience_scope",createRoomScope)
                                    .put("location_id",createRoomLocationId.takeIf { it.isNotBlank() }))
                                val created = result.optJSONObject("room")
                                if (created != null) myRooms.add(0, created.put("my_role","OWNER"))
                                createRoomName = ""
                                createRoomDescription = ""
                                createRoomScope = "GLOBAL"
                                createRoomLocationId = ""
                                createRoomLocationLabel = ""
                                createRoomLocationSearch = ""
                                showCreateRoom = false
                                notice = "Your room is live. You are its owner; everyone can join and speak freely."
                            } catch (error: Exception) { notice = error.message ?: "Room could not be created. Check your Room Creator entitlement." }
                            finally { loading = false }
                        }
                    }) { Text("Create room", color = NeaRerPalette.Gold) }
            },
            dismissButton = { TextButton(onClick = { showCreateRoom = false }) { Text("Cancel", color = NeaRerPalette.TextMuted) } }
        )
    }

    if (showDocumentUpload) {
        AlertDialog(
            onDismissRequest = { if (!loading) showDocumentUpload = false },
            containerColor = NeaRerPalette.Panel,
            title = { Text("Upload verification document", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your document is stored privately. Only authorised NeaRer verification staff can review it. PDF, JPG or PNG up to 10 MB.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                    Text("Document type", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CAC Certificate","Certificate of Incorporation","Church Registration","Trademark Certificate","Authorisation Letter","Other").forEach { type ->
                            RoomsCategoryChip(type, selectedDocumentType == type) { selectedDocumentType = type }
                        }
                    }
                    if (documentUploadStatus.isNotBlank()) Text(documentUploadStatus, color = NeaRerPalette.Mint, fontSize = 10.sp)
                    Button(enabled = !loading && selectedOrganisationId.isNotBlank(), onClick = {
                        documentPicker.launch(arrayOf("application/pdf","image/jpeg","image/png"))
                    }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) {
                        Text(if (loading) "Uploading…" else "Choose document", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDocumentUpload = false }) { Text("Close", color = NeaRerPalette.Gold) } }
        )
    }

    if (showOrganisationForm) {
        AlertDialog(onDismissRequest = { showOrganisationForm = false }, containerColor = NeaRerPalette.Panel,
            title = { Text("Register an official organisation", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Official names appear only after valid documents are checked and registration payment is confirmed.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                    OutlinedTextField(value = organisationName, onValueChange = { organisationName = it.take(120) }, label = { Text("Public organisation name") }, singleLine = true)
                    OutlinedTextField(value = organisationLegalName, onValueChange = { organisationLegalName = it.take(180) }, label = { Text("Registered legal name") }, singleLine = true)
                    OutlinedTextField(value = organisationCountry, onValueChange = { organisationCountry = it.take(80) }, label = { Text("Country") }, singleLine = true)
                    OutlinedTextField(value = organisationState, onValueChange = { organisationState = it.take(80) }, label = { Text("State / region") }, singleLine = true)
                    OutlinedTextField(value = organisationCity, onValueChange = { organisationCity = it.take(80) }, label = { Text("City") }, singleLine = true)
                    OutlinedTextField(value = organisationWebsite, onValueChange = { organisationWebsite = it.take(300) }, label = { Text("Official website (optional)") }, singleLine = true)
                    OutlinedTextField(value = organisationEmail, onValueChange = { organisationEmail = it.take(254) }, label = { Text("Official contact email (optional)") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CHURCH","BRAND","SCHOOL","UNIVERSITY","BUSINESS","NGO","INSTITUTION","OTHER").forEach { type -> RoomsCategoryChip(type, organisationType == type) { organisationType = type } }
                    }
                }
            },
            confirmButton = { TextButton(enabled = organisationName.isNotBlank() && organisationLegalName.isNotBlank() && organisationCountry.isNotBlank(), onClick = {
                scope.launch {
                    loading = true
                    try {
                        val result = NeaRerOnlineApi.roomsPost(JSONObject().put("action","apply_organisation")
                            .put("organisation_type",organisationType).put("public_name",organisationName)
                            .put("legal_name",organisationLegalName).put("country",organisationCountry)
                            .put("state_or_region",organisationState).put("city",organisationCity)
                            .put("website_url",organisationWebsite).put("private_contact_email",organisationEmail))
                        selectedOrganisationId = result.optJSONObject("application")?.optString("id").orEmpty()
                        notice = "Application received. Upload the organisation's supporting registration document for verification."
                        showOrganisationForm = false
                        showDocumentUpload = selectedOrganisationId.isNotBlank()
                        organisationName = ""; organisationLegalName = ""; organisationState = ""; organisationCity = ""; organisationWebsite = ""; organisationEmail = ""
                    } catch (error: Exception) { notice = error.message ?: "Organisation application could not be submitted." }
                    finally { loading = false }
                }
            }) { Text("Submit application", color = NeaRerPalette.Gold) } },
            dismissButton = { TextButton(onClick = { showOrganisationForm = false }) { Text("Cancel", color = NeaRerPalette.TextMuted) } }
        )
    }
}

@Composable
private fun RoomsQuickAction(label: String, onClick: () -> Unit) {
    Surface(modifier = Modifier.clickable(onClick = onClick), color = NeaRerPalette.Gold.copy(alpha = 0.12f), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.25f))) {
        Text(label, color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp))
    }
}

@Composable
private fun RoomsCategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(modifier = Modifier.clickable(onClick = onClick), color = if (selected) NeaRerPalette.Gold.copy(alpha = 0.15f) else NeaRerPalette.Panel, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, if (selected) NeaRerPalette.Gold.copy(alpha = 0.4f) else NeaRerPalette.Border)) {
        Text(label, color = if (selected) NeaRerPalette.Gold else NeaRerPalette.TextMuted, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), maxLines = 1)
    }
}

@Composable
private fun RoomsDirectoryCard(room: JSONObject, onJoin: () -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth(), color = NeaRerPalette.Panel, shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, NeaRerPalette.Border)) {
        Row(modifier = Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(modifier = Modifier.size(43.dp), color = NeaRerPalette.Gold.copy(alpha = 0.12f), shape = RoundedCornerShape(14.dp)) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) { Text("◉", color = NeaRerPalette.Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(room.optString("name"), color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(room.optString("category") + " • " + room.optString("audience_scope"), color = NeaRerPalette.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(room.optLong("member_count").toString() + " members", color = NeaRerPalette.Mint, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(onClick = onJoin, shape = RoundedCornerShape(11.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("Join", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun RoomsInfoCard(title: String, message: String) {
    Surface(modifier = Modifier.fillMaxWidth(), color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, NeaRerPalette.Border)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(message, color = NeaRerPalette.TextMuted, fontSize = 11.sp)
        }
    }
}
