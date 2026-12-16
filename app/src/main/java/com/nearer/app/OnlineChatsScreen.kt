package com.nearer.app

import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject


private data class OnlineChatMessage(
    val id: String,
    val sender: String,
    val senderId: String,
    val text: String,
    val voiceUrl: String?,
    val voiceStoragePath: String?,
    val voiceWaveformData: List<Int>,
    val durationSeconds: Int,
    val mine: Boolean
)

@Composable
internal fun OnlineChatsScreen(
    onOpenHome: () -> Unit,
    onNearbyChats: () -> Unit,
    initialConversationId: String? = null,
    initialConversationTitle: String? = null,
    newChatOnly: Boolean = false,
    draft: String,
    onDraftChange: (String) -> Unit,
    pendingDraftSubmission: String?,
    onPendingDraftSubmissionChange: (String?) -> Unit,
    onBackToInbox: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val token = remember(context) { NeaRerOnlineSessionStore(context).readToken() }
    var conversations by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var contacts by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var messages by remember { mutableStateOf<List<OnlineChatMessage>>(emptyList()) }
    var myUserId by remember { mutableStateOf("") }
    var selectedConversationId by remember(initialConversationId) { mutableStateOf(initialConversationId) }
    var selectedConversationTitle by remember(initialConversationTitle) { mutableStateOf(initialConversationTitle?.takeIf { it.isNotBlank() } ?: "Online chat") }
    var searchText by remember { mutableStateOf("") }
    var messageSearchQuery by remember(selectedConversationId) { mutableStateOf("") }
    var showMessageSearch by remember(selectedConversationId) { mutableStateOf(false) }
    var expandedMessageActions by remember { mutableStateOf<String?>(null) }
    var forwardingMessage by remember { mutableStateOf<OnlineChatMessage?>(null) }
    var activeOnlinePeerId by remember { mutableStateOf("") }
    var activeOnlinePeerPhotoUrl by remember { mutableStateOf<String?>(null) }
    var publicProfile by remember { mutableStateOf<NeaRerChatPublicProfile?>(null) }
    var profileLoading by remember { mutableStateOf(false) }
    var profileError by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var realtimeStatus by remember { mutableStateOf("Connecting") }
    var busy by remember { mutableStateOf(false) }
    // Realtime wake-ups and the foreground reconciliation poll can arrive together.
    // Serialize inbox reads so an older response cannot overwrite a newer conversation list.
    val conversationLoadMutex = remember { Mutex() }
    val messageLoadMutex = remember { Mutex() }
    var pendingVoiceNotes by remember { mutableStateOf<List<PendingOnlineVoiceNote>>(emptyList()) }
    var showCreateGroup by remember { mutableStateOf(false) }
    var newGroupTitle by remember { mutableStateOf("") }
    var selectedGroupMembers by remember { mutableStateOf<Set<String>>(emptySet()) }
    var newRoomType by remember { mutableStateOf("group") }

    suspend fun loadConversations(): Boolean {
        conversationLoadMutex.lock()
        try {
            val activeToken = token ?: return false
            return try {
                val response = NeaRerOnlineApi.getConversations(activeToken)
                conversations = response.optJSONArray("conversations").toObjectList()
                notice = if (conversations.isEmpty()) "No online conversations yet. Search for a member to start one." else ""
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                notice = error.message ?: "Could not load your online conversations."
                false
            }
        } finally {
            conversationLoadMutex.unlock()
        }
    }

    suspend fun loadContacts(query: String) {
        val activeToken = token ?: return
        try {
            val response = NeaRerOnlineApi.getOnlineContacts(activeToken, query)
            contacts = response.optJSONArray("contacts").toObjectList()
            notice = if (contacts.isEmpty()) "No matching members were found." else ""
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            notice = error.message ?: "Could not search online members."
        }
    }

    LaunchedEffect(searchText, selectedConversationId, token) {
        val query = searchText.trim()
        if (query.isBlank() || selectedConversationId != null || token.isNullOrBlank()) {
            contacts = emptyList()
            return@LaunchedEffect
        }
        delay(350L)
        loadContacts(query)
    }

    fun openOnlineProfile(userId: String) {
        val activeToken = token
        if (activeToken.isNullOrBlank() || userId.isBlank()) {
            profileError = "This conversation does not have a verified online profile link yet."
            return
        }
        scope.launch {
            profileLoading = true
            profileError = ""
            publicProfile = null
            try {
                val response = NeaRerOnlineApi.getPublicChatProfile(activeToken, userId)
                publicProfile = NeaRerChatPublicProfilePolicy.parse(response)
                    ?: throw IllegalStateException("This member profile is not available.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                profileError = error.message ?: "Could not load this member's profile."
            } finally {
                profileLoading = false
            }
        }
    }

    suspend fun loadMessages(conversationId: String): Boolean {
        messageLoadMutex.lock()
        try {
            val activeToken = token ?: return false
            if (myUserId.isBlank() || selectedConversationId != conversationId) return false
            return try {
                val response = NeaRerOnlineApi.getConversation(activeToken, conversationId)
                // A slow response for a chat the user has already left must not
                // replace the messages currently shown in the newly selected chat.
                if (selectedConversationId != conversationId) return false
                val conversation = response.optJSONObject("conversation")
                activeOnlinePeerId = conversation?.optString("otherUserId").orEmpty()
                activeOnlinePeerPhotoUrl = conversation?.optString("otherUserAvatar")
                    ?.takeIf { it.startsWith("https://") || it.startsWith("data:image/") }
                val rows = response.optJSONArray("messages").toObjectList()
                messages = rows.mapNotNull { row ->
                    val raw = row.optString("message")
                    val rich = runCatching { JSONObject(raw) }.getOrNull()
                    val voice = rich?.optJSONObject("voiceNote")
                    val plainText = rich?.optString("text").orEmpty().ifBlank {
                        if (voice == null) raw else ""
                    }
                    val voiceStoragePath = voice?.optString("storagePath")?.takeIf { it.isNotBlank() }
                    if (plainText.isBlank() && voice?.optString("url").isNullOrBlank() && voiceStoragePath == null) {
                        return@mapNotNull null
                    }
                    val senderId = row.optString("senderId")
                    val mine = senderId.isNotBlank() && senderId == myUserId
                    OnlineChatMessage(
                        id = row.optString("id"),
                        sender = if (mine) "You" else row.optString("senderName", "Member"),
                        senderId = senderId,
                        text = plainText,
                        voiceUrl = voice?.optString("url")?.takeIf { it.startsWith("https://") },
                        voiceStoragePath = voiceStoragePath,
                        voiceWaveformData = voice?.optJSONArray("waveformData")?.let { values ->
                            (0 until values.length()).map { index -> values.optInt(index).coerceIn(0, 100) }.take(48)
                        }.orEmpty(),
                        durationSeconds = voice?.optInt("duration", 0) ?: 0,
                        mine = mine
                    )
                }
                notice = ""
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                notice = error.message ?: "Could not load this conversation."
                false
            }
        } finally {
            messageLoadMutex.unlock()
        }
    }

    LaunchedEffect(token) {
        myUserId = ""
        pendingVoiceNotes = emptyList()
        if (token != null) {
            try {
                val account = NeaRerOnlineApi.getMyAccount(token)
                myUserId = account.optJSONObject("user")?.optString("id").orEmpty()
                if (myUserId.isNotBlank()) pendingVoiceNotes = OnlineVoiceNoteQueue(context).listForAccount(myUserId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                notice = error.message ?: "Could not verify your online account."
            }
        }
    }
    LaunchedEffect(selectedConversationId) {
        // Never flash the previous conversation's history while a new thread loads.
        messages = emptyList()
        activeOnlinePeerId = ""
        activeOnlinePeerPhotoUrl = null
    }

    // Private Realtime events only wake the authenticated API loader; they are never rendered as messages.
    LaunchedEffect(selectedConversationId, myUserId, token, newChatOnly, lifecycleOwner) {
        val conversationId = selectedConversationId
        val expectedId = conversationId ?: myUserId
        if (token.isNullOrBlank() || expectedId.isBlank() || (newChatOnly && conversationId == null)) {
            realtimeStatus = "Connecting"
            return@LaunchedEffect
        }
        val inboxTopic = conversationId == null
        val topic = if (inboxTopic) "nearer-chat-inbox:$myUserId" else "nearer-chat:$conversationId"
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            coroutineScope {
                val liveScope = this
                val realtime = NeaRerChatRealtimeClient(
                    scope = liveScope,
                    topic = topic,
                    credentialsProvider = { NeaRerOnlineApi.chatRealtimeCredentials() },
                    expectedId = expectedId,
                    inboxTopic = inboxTopic,
                    onMessage = {
                        liveScope.launch {
                            if (conversationId == null) loadConversations()
                            else loadMessages(conversationId)
                        }
                    },
                    onConnected = {
                        liveScope.launch {
                            if (conversationId == null) loadConversations()
                            else loadMessages(conversationId)
                        }
                    },
                    onStatus = { status -> realtimeStatus = status }
                )
                realtime.connect()
                try {
                    awaitCancellation()
                } finally {
                    realtime.close()
                    realtimeStatus = "Connecting"
                }
            }
        }
    }

    // The existing online API is request-based rather than a realtime socket.
    // Poll only while this screen is resumed. Android can keep a composed screen
    // alive while backgrounded; without the lifecycle gate it would continue
    // spending mobile data and waking the CPU after the user leaves NeaRer.
    LaunchedEffect(selectedConversationId, token, newChatOnly, lifecycleOwner, myUserId) {
        val interval = OnlineChatPollingPolicy.intervalMillis(
            hasSession = !token.isNullOrBlank(),
            conversationId = selectedConversationId,
            newChatOnly = newChatOnly,
            hasAccountIdentity = selectedConversationId.isNullOrBlank() || myUserId.isNotBlank()
        ) ?: return@LaunchedEffect

        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var consecutiveFailures = 0
            while (true) {
                val loaded = selectedConversationId?.let { loadMessages(it) } ?: loadConversations()
                consecutiveFailures = if (loaded) 0 else consecutiveFailures + 1
                kotlinx.coroutines.delay(
                    OnlineChatPollingPolicy.nextDelayMillis(interval, consecutiveFailures)
                )
            }
        }
    }

    val messageListState = rememberLazyListState()
    val visibleMessages = remember(messages, messageSearchQuery) {
        val query = messageSearchQuery.trim()
        if (query.isBlank()) messages else messages.filter { it.text.contains(query, ignoreCase = true) }
    }
    if (publicProfile != null) {
        NeaRerChatPublicProfileDialog(profile = publicProfile!!, onDismiss = { publicProfile = null })
    }
    if (profileLoading) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Loading profile", color = NeaRerPalette.TextPrimary) },
            text = { Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                androidx.compose.material3.CircularProgressIndicator(color = NeaRerPalette.Gold, modifier = Modifier.size(22.dp))
                Text("Getting this member's public NeaRer profile…", color = NeaRerPalette.TextMuted)
            } },
            confirmButton = {},
            containerColor = NeaRerPalette.Midnight
        )
    }
    if (profileError.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { profileError = "" },
            title = { Text("Profile unavailable", color = NeaRerPalette.TextPrimary) },
            text = { Text(profileError, color = NeaRerPalette.TextMuted) },
            confirmButton = { TextButton(onClick = { profileError = "" }) { Text("Close", color = NeaRerPalette.Gold) } },
            containerColor = NeaRerPalette.Midnight
        )
    }
    LaunchedEffect(selectedConversationId, visibleMessages.size, messageSearchQuery) {
        if (visibleMessages.isNotEmpty() && messageSearchQuery.isBlank()) {
            messageListState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    fun sendCurrentDraft() {
        val id = selectedConversationId ?: return
        val accessToken = token ?: return
        if (myUserId.isBlank()) {
            notice = "Getting your online account ready. Please try again in a moment."
            return
        }
        val body = draft.trim()
        if (body.isEmpty() || busy) return
        val fingerprint = "$id:$body"
        val savedSubmission = pendingDraftSubmission?.let { raw ->
            runCatching { JSONObject(raw) }.getOrNull()
        }
        val savedFingerprint = savedSubmission?.optString("fingerprint")
        val savedClientId = savedSubmission?.optString("id").orEmpty()
        val clientMessageId = if (savedFingerprint == fingerprint && savedClientId.isNotBlank()) {
            savedClientId
        } else {
            UUID.randomUUID().toString().also {
                onPendingDraftSubmissionChange(
                    JSONObject().put("fingerprint", fingerprint).put("id", it).toString()
                )
            }
        }
        scope.launch {
            busy = true
            try {
                NeaRerOnlineApi.sendMessage(accessToken, id, message = body, clientMessageId = clientMessageId)
                onDraftChange("")
                onPendingDraftSubmissionChange(null)
                loadMessages(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                notice = error.message ?: "Message could not be sent."
            } finally {
                busy = false
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth().fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (selectedConversationId == null) {
            if (newChatOnly) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBackToInbox) { Text("‹", color = NeaRerPalette.Gold, fontSize = 25.sp) }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("New online chat", color = NeaRerPalette.TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Search someone on NeaRer", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("Chats", color = NeaRerPalette.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Your chats", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                    }
                    TextButton(onClick = onNearbyChats) { Text("Nearby", color = NeaRerPalette.Gold, fontSize = 12.sp) }
                }
            }
        }

        if (token.isNullOrBlank()) {
            Surface(
                color = NeaRerPalette.Panel,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Connect your NeaRer account", color = NeaRerPalette.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Online chats use the account you already have. Connect it from Home to see them in this Chats inbox.",
                        color = NeaRerPalette.TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Button(onClick = onOpenHome, colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) {
                        Text("Go to Home")
                    }
                }
            }
            return@Column
        }

        if (selectedConversationId == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Online", color = NeaRerPalette.TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(
                    if (realtimeStatus == "Connected") "Live updates" else "Updating automatically",
                    color = NeaRerPalette.TextMuted,
                    fontSize = 10.sp
                )
                Button(
                    onClick = {
                        scope.launch {
                            busy = true
                            loadContacts("")
                            busy = false
                            selectedGroupMembers = emptySet()
                            newGroupTitle = ""
                            newRoomType = "group"
                            showCreateGroup = true
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                ) { Text("Create group") }
            }
            if (!newChatOnly && conversations.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    conversations.take(30).forEach { conversation ->
                        val id = conversation.optString("id")
                        val title = conversation.optString("otherUserName")
                            .ifBlank { conversation.optString("groupTitle", "Online conversation") }
                        NeaRerChatInboxRow(
                            title = title,
                            // Until the NeaRer API's latest-message contract is verified,
                            // show a neutral label instead of a potentially unrelated gift title.
                            preview = "Online conversation",
                            sourceLabel = "ONLINE"
                        ) {
                            selectedConversationId = id
                            selectedConversationTitle = title
                        }
                    }
                }
            }
            Text(if (searchText.isBlank()) "Start a chat" else "People", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it.take(80) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Text("⌕", color = NeaRerPalette.Gold, fontSize = 21.sp) },
                placeholder = { Text("Search people by name", color = NeaRerPalette.TextMuted) },
                shape = RoundedCornerShape(16.dp),
                textStyle = androidx.compose.ui.text.TextStyle(color = NeaRerPalette.TextPrimary, fontSize = 13.sp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeaRerPalette.Gold,
                    unfocusedBorderColor = NeaRerPalette.Border,
                    focusedContainerColor = NeaRerPalette.Panel,
                    unfocusedContainerColor = NeaRerPalette.Panel,
                    cursorColor = NeaRerPalette.Gold
                )
            )
            contacts.take(20).forEach { person ->
                val userId = person.optString("id")
                val name = person.optString("fullName").ifBlank { person.optString("username", "NeaRer member") }
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) {
                        scope.launch {
                            busy = true
                            try {
                                val response = NeaRerOnlineApi.startConversation(token, userId)
                                val conversation = response.optJSONObject("conversation")
                                val id = conversation?.optString("id").orEmpty()
                                if (id.isNotBlank()) {
                                    selectedConversationTitle = name
                                    selectedConversationId = id
                                    loadConversations()
                                } else notice = "Could not start that conversation."
                            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                                notice = error.message ?: "Could not start that conversation."
                            } finally { busy = false }
                        }
                    },
                    color = NeaRerPalette.Panel,
                    shape = RoundedCornerShape(17.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Border.copy(alpha = 0.8f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = NeaRerPalette.RaisedPanel,
                            border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.28f)),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                                Text(
                                    name.trim().take(1).uppercase(),
                                    color = NeaRerPalette.Gold,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(name, color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                            Text("@${person.optString("username")}", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                        }
                        TextButton(onClick = { openOnlineProfile(userId) }, enabled = !busy) {
                            Text("Profile", color = NeaRerPalette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Message", color = NeaRerPalette.Gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            NeaRerChatConversationHeader(
                title = selectedConversationTitle,
                subtitle = if (realtimeStatus == "Connected") "Online · Live" else "Online",
                avatarLabel = selectedConversationTitle,
                onBack = { selectedConversationId = null; activeOnlinePeerId = ""; activeOnlinePeerPhotoUrl = null; messages = emptyList(); scope.launch { loadConversations() }; onBackToInbox() },
                avatarPhotoUrl = activeOnlinePeerPhotoUrl,
                onAvatarClick = activeOnlinePeerId.takeIf { it.isNotBlank() }?.let { peerId ->
                    { openOnlineProfile(peerId) }
                },
                trailingContent = {
                    TextButton(onClick = { showMessageSearch = !showMessageSearch; if (!showMessageSearch) messageSearchQuery = "" }) {
                        Text("⌕", color = NeaRerPalette.Gold, fontSize = 21.sp)
                    }
                    Text(
                        if (realtimeStatus == "Connected") "Live" else "Auto-updating",
                        color = NeaRerPalette.TextMuted,
                        fontSize = 10.sp
                    )
                }
            )
            val conversationOutbox = pendingVoiceNotes.filter { it.conversationId == selectedConversationId }
            if (conversationOutbox.isNotEmpty()) {
                Surface(
                    color = NeaRerPalette.RaisedPanel,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Voice notes to send", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("These voice notes are saved on this phone. Try again when your internet is working.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                        conversationOutbox.forEach { pending ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Voice note · ${pending.durationSeconds}s", color = NeaRerPalette.TextPrimary, modifier = Modifier.weight(1f), fontSize = 11.sp)
                                TextButton(enabled = !busy, onClick = {
                                    scope.launch {
                                        busy = true
                                        try {
                                            NeaRerOnlineApi.sendVoiceNote(
                                                token, pending.conversationId,
                                                OnlineVoiceNoteQueue(context).fileFor(pending, myUserId),
                                                pending.durationSeconds, clientMessageId = pending.id
                                            )
                                            val cleaned = OnlineVoiceNoteQueue(context).remove(pending.id)
                                            pendingVoiceNotes = OnlineVoiceNoteQueue(context).listForAccount(myUserId)
                                            loadMessages(pending.conversationId)
                                            notice = if (cleaned) "Saved voice note sent." else "The voice note was sent, but NeaRer could not fully clean its local queue. Check the conversation before retrying anything."
                                        } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                                            notice = error.message ?: "Voice note is still saved. Please retry."
                                        } finally { busy = false }
                                    }
                                }) { Text("Retry", color = NeaRerPalette.Gold) }
                                TextButton(enabled = !busy, onClick = {
                                    val deleted = OnlineVoiceNoteQueue(context).remove(pending.id)
                                    pendingVoiceNotes = OnlineVoiceNoteQueue(context).listForAccount(myUserId)
                                    notice = if (deleted) "Saved voice note deleted from this phone." else "NeaRer could not delete that saved recording. Please try again."
                                }) { Text("Delete", color = NeaRerPalette.TextMuted) }
                            }
                        }
                    }
                }
            }
            if (showMessageSearch) {
                OutlinedTextField(
                    value = messageSearchQuery,
                    onValueChange = { messageSearchQuery = it.take(100) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search messages in this chat") },
                    trailingIcon = {
                        if (messageSearchQuery.isNotBlank()) {
                            TextButton(onClick = { messageSearchQuery = "" }) { Text("Clear") }
                        }
                    }
                )
            }
            if (visibleMessages.isEmpty() && messageSearchQuery.isNotBlank()) {
                Text("No messages match this search.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
            }
            LazyColumn(
                state = messageListState,
                modifier = Modifier.weight(1f).padding(horizontal = 2.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(visibleMessages, key = { it.id }) { message ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (message.mine) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(0.86f),
                            color = NeaRerChatBubbleColor(message.mine),
                            shape = NeaRerChatBubbleShape(message.mine),
                            border = BorderStroke(
                                1.dp,
                                if (message.mine) NeaRerPalette.Gold.copy(alpha = 0.20f)
                                else NeaRerPalette.Border.copy(alpha = 0.72f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!message.mine) Text(message.sender, color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                if (message.text.isNotBlank()) Text(NeaRerFormattedMessage(message.text), color = NeaRerPalette.Midnight, fontSize = 14.sp, lineHeight = 19.sp)
                                message.voiceUrl?.let { OnlineVoiceNotePlayer(it, message.durationSeconds) }
                                if (message.text.isNotBlank() || message.voiceStoragePath != null) {
                                    Box {
                                        TextButton(
                                            onClick = { expandedMessageActions = message.id },
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                        ) { Text("More", color = NeaRerPalette.TextMuted, fontSize = 10.sp) }
                                        DropdownMenu(
                                            expanded = expandedMessageActions == message.id,
                                            onDismissRequest = { expandedMessageActions = null }
                                        ) {
                                            if (message.text.isNotBlank()) DropdownMenuItem(
                                                text = { Text("Copy message") },
                                                onClick = {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    clipboard.setPrimaryClip(ClipData.newPlainText("NeaRer message", message.text))
                                                    Toast.makeText(context, "Message copied", Toast.LENGTH_SHORT).show()
                                                    expandedMessageActions = null
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Forward") },
                                                onClick = {
                                                    forwardingMessage = message
                                                    expandedMessageActions = null
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            NeaRerChatComposer(
                value = draft,
                onValueChange = { onDraftChange(it.take(4000)) },
                enabled = !busy && myUserId.isNotBlank(),
                sendEnabled = !busy && myUserId.isNotBlank() && draft.isNotBlank(),
                placeholder = if (myUserId.isBlank()) "Getting your account ready…" else "Write a message…",
                onSend = { sendCurrentDraft() }
            )
            VoiceNoteComposer(
                enabled = !busy && myUserId.isNotBlank(),
                onSend = { uri ->
                    val id = selectedConversationId ?: return@VoiceNoteComposer false
                    scope.launch {
                        busy = true
                        try {
                            val retriever = MediaMetadataRetriever()
                            val duration = try {
                                retriever.setDataSource(context, uri)
                                ((retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 1L) / 1000L)
                                    .toInt().coerceIn(1, 600)
                            } finally { retriever.release() }
                            val queue = OnlineVoiceNoteQueue(context)
                            val pending = queue.enqueue(uri, id, duration, myUserId)
                            pendingVoiceNotes = queue.listForAccount(myUserId)
                            NeaRerOnlineApi.sendVoiceNote(
                                token, id, queue.fileFor(pending, myUserId), duration,
                                clientMessageId = pending.id
                            )
                            val cleaned = queue.remove(pending.id)
                            pendingVoiceNotes = queue.listForAccount(myUserId)
                            loadMessages(id)
                            notice = if (cleaned) "Voice note sent to your online chat." else "The voice note was sent, but NeaRer could not fully clean its local queue. Check the conversation before retrying anything."
                        } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                            pendingVoiceNotes = OnlineVoiceNoteQueue(context).listForAccount(myUserId)
                            notice = error.message ?: "Your recording is saved on this phone. Retry it when your connection is stable."
                        } finally {
                            busy = false
                        }
                    }
                    true
                },
                successMessage = "Sending voice note…"
            )
        }
        forwardingMessage?.let { sourceMessage ->
            AlertDialog(
                onDismissRequest = { if (!busy) forwardingMessage = null },
                title = { Text("Forward message") },
                text = {
                    Column(
                        modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            if (sourceMessage.voiceStoragePath != null) "Choose a direct chat. This voice note will be forwarded without re-uploading the audio."
                            else "Choose another direct chat. The message will be clearly labelled as forwarded.",
                            color = NeaRerPalette.TextMuted, fontSize = 11.sp
                        )
                        conversations
                            .filter { it.optString("id").isNotBlank() && it.optString("id") != selectedConversationId && it.optString("groupTitle").isBlank() }
                            .take(40)
                            .forEach { destination ->
                                val destinationId = destination.optString("id")
                                val destinationName = destination.optString("otherUserName")
                                    .ifBlank { destination.optString("groupTitle", "Online conversation") }
                                TextButton(
                                    enabled = !busy,
                                    onClick = {
                                        val accessToken = token ?: return@TextButton
                                        scope.launch {
                                            busy = true
                                            try {
                                                if (sourceMessage.voiceStoragePath != null) {
                                                    val waveform = JSONArray()
                                                    sourceMessage.voiceWaveformData.forEach { value -> waveform.put(value) }
                                                    val voicePayload = JSONObject()
                                                        .put("storagePath", sourceMessage.voiceStoragePath)
                                                        .put("duration", sourceMessage.durationSeconds.coerceIn(1, 600))
                                                        .put("waveformData", waveform)
                                                    NeaRerOnlineApi.sendMessage(
                                                        accessToken,
                                                        destinationId,
                                                        message = "Forwarded voice note from ${sourceMessage.sender}",
                                                        voiceNote = voicePayload
                                                    )
                                                } else {
                                                    NeaRerOnlineApi.sendMessage(
                                                        accessToken,
                                                        destinationId,
                                                        message = "Forwarded message from ${sourceMessage.sender}:\n${sourceMessage.text}"
                                                    )
                                                }
                                                forwardingMessage = null
                                                notice = if (sourceMessage.voiceStoragePath != null) "Voice note forwarded to $destinationName." else "Message forwarded to $destinationName."
                                            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                                                notice = error.message ?: "Message could not be forwarded."
                                            } finally {
                                                busy = false
                                            }
                                        }
                                    }
                                ) {
                                    Text(destinationName, color = NeaRerPalette.TextPrimary)
                                }
                            }
                        if (conversations.none { it.optString("id").isNotBlank() && it.optString("id") != selectedConversationId && it.optString("groupTitle").isBlank() }) {
                            Text("Start another online conversation before forwarding.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { if (!busy) forwardingMessage = null }) { Text("Cancel") }
                }
            )
        }
        if (showCreateGroup) {
            AlertDialog(
                onDismissRequest = { if (!busy) showCreateGroup = false },
                title = { Text("Create a group") },
                text = {
                    Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Name your group and choose who to add.", color = NeaRerPalette.TextMuted, fontSize = 12.sp)
                        OutlinedTextField(
                            value = newGroupTitle,
                            onValueChange = { newGroupTitle = it.take(100) },
                            singleLine = true,
                            label = { Text("Name") },
                            enabled = !busy
                        )
                        Text("Group type", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("group" to "Group", "channel" to "Channel", "community" to "Community").forEach { (type, label) ->
                                Surface(
                                    modifier = Modifier.weight(1f).clickable(enabled = !busy) { newRoomType = type },
                                    color = if (newRoomType == type) NeaRerPalette.RaisedPanel else NeaRerPalette.Midnight,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (newRoomType == type) NeaRerPalette.Gold else NeaRerPalette.Border)
                                ) {
                                    Text(label, modifier = Modifier.padding(vertical = 9.dp), color = if (newRoomType == type) NeaRerPalette.Gold else NeaRerPalette.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                }
                            }
                        }
                        Text("Add people (optional)", color = NeaRerPalette.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        if (contacts.isEmpty()) {
                            Text("No one is available to add now. You can add people later.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                contacts.take(12).forEach { person ->
                                    val memberId = person.optString("id")
                                    val memberName = person.optString("fullName").ifBlank { person.optString("username", "Member") }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            selectedGroupMembers = if (memberId in selectedGroupMembers) {
                                                selectedGroupMembers - memberId
                                            } else {
                                                selectedGroupMembers + memberId
                                            }
                                        },
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Checkbox(
                                            checked = memberId in selectedGroupMembers,
                                            onCheckedChange = { checked ->
                                                selectedGroupMembers = if (checked) selectedGroupMembers + memberId else selectedGroupMembers - memberId
                                            },
                                            enabled = !busy
                                        )
                                        Column(modifier = Modifier.padding(top = 8.dp)) {
                                            Text(memberName, color = NeaRerPalette.TextPrimary, fontSize = 12.sp)
                                            Text("@${person.optString("username")}", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !busy && newGroupTitle.isNotBlank(),
                        onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val response = NeaRerOnlineApi.createGroup(token, newGroupTitle, selectedGroupMembers.toList(), roomType = newRoomType)
                                    val group = response.optJSONObject("conversation") ?: response.optJSONObject("group")
                                    val id = group?.optString("id").orEmpty()
                                    if (id.isBlank()) throw IllegalStateException("NeaRer online services did not confirm the new room.")
                                    selectedConversationId = id
                                    selectedConversationTitle = group?.optString("groupTitle").orEmpty().ifBlank { newGroupTitle.trim() }
                                    showCreateGroup = false
                                    loadConversations()
                                    loadMessages(id)
                                    notice = "Your online group is ready."
                                } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                                    notice = error.message ?: "Could not create this group."
                                } finally { busy = false }
                            }
                        }
                    ) { Text(if (busy) "Creating…" else "Create group") }
                },
                dismissButton = {
                    TextButton(onClick = { if (!busy) showCreateGroup = false }) { Text("Cancel") }
                }
            )
        }
        if (busy) Text("Sending…", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
        if (notice.isNotBlank()) Text(notice, color = NeaRerPalette.TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun OnlineVoiceNotePlayer(url: String, durationSeconds: Int) {
    var player by remember(url) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(url) { mutableStateOf(false) }
    var loading by remember(url) { mutableStateOf(false) }
    var prepared by remember(url) { mutableStateOf(false) }
    var playbackSpeed by remember(url) { mutableStateOf(1f) }
    var playbackPositionMs by remember(url) { mutableStateOf(0) }
    var playbackDurationMs by remember(url) { mutableStateOf((durationSeconds * 1000).coerceAtLeast(1)) }
    var dragging by remember(url) { mutableStateOf(false) }
    var playbackError by remember(url) { mutableStateOf(false) }
    DisposableEffect(url) {
        onDispose {
            runCatching { player?.release() }
            player = null
        }
    }
    LaunchedEffect(player, playing, prepared, dragging) {
        while (playing && prepared && !dragging) {
            player?.let { active ->
                runCatching {
                    playbackPositionMs = active.currentPosition.coerceIn(0, playbackDurationMs)
                    playbackDurationMs = active.duration.coerceAtLeast(1)
                }
            }
            kotlinx.coroutines.delay(250)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
    Button(
        onClick = {
            if (loading) {
                // Ignore repeated taps while the remote recording is preparing.
            } else if (playing) {
                runCatching { player?.pause() }
                playing = false
            } else if (player != null && prepared) {
                runCatching {
                    player?.let { active ->
                        active.playbackParams = active.playbackParams.setSpeed(playbackSpeed)
                        active.start()
                    }
                    playing = true
                }.onFailure {
                    playing = false
                    prepared = false
                }
            } else {
                loading = true
                playbackError = false
                runCatching {
                    player = MediaPlayer().apply {
                        setDataSource(url)
                        setOnPreparedListener {
                            prepared = true
                            loading = false
                            playbackDurationMs = it.duration.coerceAtLeast(1)
                            playbackPositionMs = it.currentPosition.coerceAtLeast(0)
                            runCatching { it.playbackParams = it.playbackParams.setSpeed(playbackSpeed) }
                            it.start()
                            playing = true
                        }
                        setOnCompletionListener {
                            playing = false
                            playbackPositionMs = 0
                            runCatching { it.seekTo(0) }
                        }
                        setOnErrorListener { failedPlayer, _, _ ->
                            loading = false
                            playing = false
                            prepared = false
                            playbackError = true
                            runCatching { failedPlayer.release() }
                            player = null
                            true
                        }
                        prepareAsync()
                    }
                }.onFailure {
                    loading = false
                    playing = false
                    prepared = false
                    playbackError = true
                    runCatching { player?.release() }
                    player = null
                }
            }
        },
        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.RaisedPanel, contentColor = NeaRerPalette.Mint),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            when { loading -> "Loading voice…"; playing -> "Pause voice note"; else -> "▶ Play · ${durationSeconds}s" },
            fontSize = 11.sp
        )
    }
    TextButton(
        enabled = prepared && !loading,
        onClick = {
            playbackSpeed = when (playbackSpeed) { 1f -> 1.5f; 1.5f -> 2f; else -> 1f }
            player?.let { active -> runCatching { active.playbackParams = active.playbackParams.setSpeed(playbackSpeed) } }
        }
    ) { Text("${playbackSpeed}x", color = NeaRerPalette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
    }
    Slider(
        value = playbackPositionMs.toFloat().coerceIn(0f, playbackDurationMs.toFloat()),
        onValueChange = { next ->
            dragging = true
            playbackPositionMs = next.toInt().coerceIn(0, playbackDurationMs)
        },
        onValueChangeFinished = {
            if (prepared) runCatching { player?.seekTo(playbackPositionMs) }
            dragging = false
        },
        valueRange = 0f..playbackDurationMs.toFloat(),
        enabled = prepared && !loading,
        modifier = Modifier.fillMaxWidth()
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatVoiceTime(playbackPositionMs), color = NeaRerPalette.TextMuted, fontSize = 9.sp)
        Text(formatVoiceTime(playbackDurationMs), color = NeaRerPalette.TextMuted, fontSize = 9.sp)
    }
    if (playbackError) {
        Text("This audio could not be played. Check your connection and try again.", color = Color(0xFFE6A0A0), fontSize = 9.sp)
    }
    }
}

private fun formatVoiceTime(milliseconds: Int): String {
    val seconds = (milliseconds.coerceAtLeast(0) / 1000)
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

private fun JSONArray?.toObjectList(): List<JSONObject> {
    if (this == null) return emptyList()
    return buildList {
        for (index in 0 until length()) optJSONObject(index)?.let(::add)
    }
}

@Composable
internal fun ChatsModeSwitcher(
    onlineSelected: Boolean,
    onSelectNearby: () -> Unit,
    onSelectOnline: () -> Unit
) {
    val nearbySelected = !onlineSelected
    val nearbyFill by androidx.compose.animation.animateColorAsState(
        targetValue = if (nearbySelected) NeaRerPalette.Gold.copy(alpha = 0.15f) else NeaRerPalette.Panel,
        label = "nearby-mode-fill"
    )
    val onlineFill by androidx.compose.animation.animateColorAsState(
        targetValue = if (onlineSelected) NeaRerPalette.Gold.copy(alpha = 0.15f) else NeaRerPalette.Panel,
        label = "online-mode-fill"
    )
    val nearbyText by androidx.compose.animation.animateColorAsState(
        targetValue = if (nearbySelected) NeaRerPalette.Gold else NeaRerPalette.TextMuted,
        label = "nearby-mode-text"
    )
    val onlineText by androidx.compose.animation.animateColorAsState(
        targetValue = if (onlineSelected) NeaRerPalette.Gold else NeaRerPalette.TextMuted,
        label = "online-mode-text"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(17.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f).clickable(onClick = onSelectNearby),
                color = nearbyFill,
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(
                    1.dp,
                    if (nearbySelected) NeaRerPalette.Gold.copy(alpha = 0.48f) else NeaRerPalette.Panel
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text("●", color = if (nearbySelected) NeaRerPalette.Gold else NeaRerPalette.TextMuted, fontSize = 8.sp)
                    Text(
                        "Nearby",
                        modifier = Modifier.padding(start = 7.dp),
                        color = nearbyText,
                        fontSize = 13.sp,
                        fontWeight = if (nearbySelected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
            Surface(
                modifier = Modifier.weight(1f).clickable(onClick = onSelectOnline),
                color = onlineFill,
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(
                    1.dp,
                    if (onlineSelected) NeaRerPalette.Gold.copy(alpha = 0.48f) else NeaRerPalette.Panel
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text("●", color = if (onlineSelected) NeaRerPalette.Gold else NeaRerPalette.TextMuted, fontSize = 8.sp)
                    Text(
                        "Online",
                        modifier = Modifier.padding(start = 7.dp),
                        color = onlineText,
                        fontSize = 13.sp,
                        fontWeight = if (onlineSelected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}

