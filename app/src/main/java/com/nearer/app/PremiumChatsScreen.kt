package com.nearer.app

import kotlinx.coroutines.withContext

import kotlinx.coroutines.Dispatchers

import androidx.activity.result.contract.ActivityResultContracts

import androidx.activity.compose.rememberLauncherForActivityResult

import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date
import java.util.Locale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import org.json.JSONArray

@Composable
internal fun PremiumChatsScreen(
    meshRecipients: List<MeshRecipient>,
    selectedMeshRecipientId: String?,
    onSelectMeshRecipient: (String?) -> Unit,
    connectedPeerStableId: String?,
    chatReady: Boolean,
    connectedDeviceName: String?,
    connectionMessage: String,
    usingNearbyConnections: Boolean,
    messages: List<ChatMessage>,
    chatNotice: String,
    contactIdentitySharingEnabled: Boolean,
    contactPhoneNumber: String,
    onSaveContactPhoneNumber: (String) -> Unit,
    verifiedPeerPhoneNumbers: Map<String, String>,
    onContactIdentitySharingEnabledChange: (Boolean) -> Unit,
    draft: String,
    onDraftChange: (String) -> Unit,
    onSendMessage: (String, ChatMessage?) -> Boolean,
    isChatVisible: Boolean,
    onMarkConversationRead: (String?) -> Unit,
    readReceiptsEnabled: Boolean,
    onReadReceiptsEnabledChange: (Boolean) -> Unit,
    onRequestNotifications: () -> Unit,
    typingIndicator: Boolean,
    onTyping: (Boolean) -> Unit,
    onDeleteMessageForEveryone: (String) -> Boolean,
    onDeleteMessage: (String) -> Boolean,
    onEditMessage: (String, String) -> Boolean,
    onReactToMessage: (String, String) -> Unit,
    onFindNearby: () -> Unit,
    onBackToInbox: () -> Unit,
    onChooseFiles: () -> Unit,
    onSendVoiceNote: (Uri) -> Boolean,
    onlineMode: Boolean = false,
    onlineInboxRefreshKey: Int = 0,
    onSelectOnlineConversation: (String, String) -> Unit = { _, _ -> },
    onStartOnlineChat: () -> Unit = {},
    profileDisplayName: String,
    profileAvatarId: String,
    profilePhotoPath: String?,
    nearbyIdentityId: String,
    onSaveProfile: (String, String, Uri?, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = selectedMeshRecipientId != null) {
        onBackToInbox()
    }

    if (selectedMeshRecipientId == null) {
        PremiumChatsInboxScreen(
            meshRecipients = meshRecipients,
            messages = messages,
            chatNotice = chatNotice,
            contactIdentitySharingEnabled = contactIdentitySharingEnabled,
            contactPhoneNumber = contactPhoneNumber,
            onSaveContactPhoneNumber = onSaveContactPhoneNumber,
            verifiedPeerPhoneNumbers = verifiedPeerPhoneNumbers,
            onContactIdentitySharingEnabledChange = onContactIdentitySharingEnabledChange,
            onSelectConversation = onSelectMeshRecipient,
            onlineMode = onlineMode,
            onlineInboxRefreshKey = onlineInboxRefreshKey,
            onSelectOnlineConversation = onSelectOnlineConversation,
            onStartOnlineChat = onStartOnlineChat,
            onFindNearby = onFindNearby,
            readReceiptsEnabled = readReceiptsEnabled,
            onReadReceiptsEnabledChange = onReadReceiptsEnabledChange,
            onRequestNotifications = onRequestNotifications,
            profileDisplayName = profileDisplayName,
            profileAvatarId = profileAvatarId,
            profilePhotoPath = profilePhotoPath,
            nearbyIdentityId = nearbyIdentityId,
            onSaveProfile = onSaveProfile,
            modifier = modifier
        )
        return
    }

    LaunchedEffect(selectedMeshRecipientId, chatReady, messages.size, isChatVisible) {
        if (isChatVisible && (chatReady || selectedMeshRecipientId != null)) {
            onMarkConversationRead(selectedMeshRecipientId)
        }
    }
    var typingSignalActive by remember(selectedMeshRecipientId) { mutableStateOf(false) }
    val latestChatVisibility = androidx.compose.runtime.rememberUpdatedState(isChatVisible)
    val latestChatReady = androidx.compose.runtime.rememberUpdatedState(chatReady)
    LaunchedEffect(draft, selectedMeshRecipientId) {
        if (draft.isBlank() || !latestChatReady.value || !latestChatVisibility.value) {
            if (typingSignalActive) {
                onTyping(false)
                typingSignalActive = false
            }
        } else {
            delay(300)
            if (!latestChatVisibility.value || !latestChatReady.value) return@LaunchedEffect
            onTyping(true)
            typingSignalActive = true
            delay(1_800)
            onTyping(false)
            typingSignalActive = false
        }
    }
    DisposableEffect(selectedMeshRecipientId, isChatVisible, chatReady) {
        if ((!isChatVisible || !chatReady) && typingSignalActive) {
            onTyping(false)
            typingSignalActive = false
        }
        onDispose { if (typingSignalActive) onTyping(false) }
    }

    var recipientMenuExpanded by remember { mutableStateOf(false) }
    var showNearbyPeerProfile by remember { mutableStateOf(false) }
    var replyingTo by remember(selectedMeshRecipientId) { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember(selectedMeshRecipientId) { mutableStateOf<ChatMessage?>(null) }
    var expandedMessageActions by remember { mutableStateOf<String?>(null) }
    var reactingToMessageId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var pendingDeleteForEveryone by remember { mutableStateOf<ChatMessage?>(null) }
    val context = LocalContext.current
    pendingDeleteForEveryone?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteForEveryone = null },
            title = { Text("Delete for both phones?") },
            text = { Text("This deletes the message from both phones once the other person gets the request. You can only delete messages that were sent.") },
            confirmButton = {
                TextButton(onClick = {
                    if (onDeleteMessageForEveryone(target.id) && replyingTo?.id == target.id) replyingTo = null
                    pendingDeleteForEveryone = null
                }) { Text("Delete for both phones", color = Color(0xFFE6A0A0)) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteForEveryone = null }) { Text("Cancel") } }
        )
    }
    pendingDeleteMessage?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMessage = null },
            title = { Text("Delete this message?") },
            text = { Text("This deletes the message from your phone only. The other person will still see it.") },
            confirmButton = {
                TextButton(onClick = {
                    if (onDeleteMessage(target.id) && replyingTo?.id == target.id) replyingTo = null
                    if (editingMessage?.id == target.id) {
                        editingMessage = null
                        onDraftChange("")
                    }
                    pendingDeleteMessage = null
                }) { Text("Delete for me", color = Color(0xFFE6A0A0)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMessage = null }) { Text("Cancel") }
            }
        )
    }

    val selectedRecipient = meshRecipients.firstOrNull { it.peerId == selectedMeshRecipientId }
    val savedSelectedRecipient = selectedMeshRecipientId?.let { NeaRerPeopleDirectory.find(context, it) }
    val connectedSavedRecipient = connectedPeerStableId?.takeIf { selectedMeshRecipientId == null }
        ?.let { NeaRerPeopleDirectory.find(context, it) }
    val activePeerAvatarId = savedSelectedRecipient?.avatarId ?: connectedSavedRecipient?.avatarId
    val selectedRecipientUnavailable = selectedMeshRecipientId != null && selectedRecipient == null
    val chatAvailable = selectedRecipient != null || (selectedMeshRecipientId == null && chatReady)
    val activeName = selectedRecipient?.displayName
        ?: savedSelectedRecipient?.displayName
        ?: selectedMeshRecipientId?.let { "NeaRer ${it.takeLast(4)}" }
        ?: connectedDeviceName
    if (showNearbyPeerProfile) {
        NeaRerNearbyPeerProfileDialog(
            displayName = activeName ?: "NeaRer member",
            avatarId = activePeerAvatarId ?: "orbit",
            identityId = selectedMeshRecipientId ?: connectedPeerStableId.orEmpty(),
            connected = chatAvailable,
            onDismiss = { showNearbyPeerProfile = false }
        )
    }
    val visibleMessages = selectedMeshRecipientId?.let { conversationId ->
        messages.filter { it.conversationId == conversationId }
    } ?: messages
    var conversationSearchQuery by remember(selectedMeshRecipientId) { mutableStateOf("") }
    var showConversationSearch by remember(selectedMeshRecipientId) { mutableStateOf(false) }
    val filteredMessages = ChatConversationSearchPolicy.filter(visibleMessages, conversationSearchQuery)
    val messageScrollState = rememberScrollState()
    LaunchedEffect(selectedMeshRecipientId, filteredMessages.size, conversationSearchQuery) {
        if (conversationSearchQuery.isBlank()) {
            // Follow new messages only when the reader was already near the bottom.
            // This avoids pulling someone away from older messages while they scroll.
            val wasNearBottom = messageScrollState.value >= messageScrollState.maxValue - 120
            if (wasNearBottom) {
                androidx.compose.runtime.withFrameNanos { }
                messageScrollState.animateScrollTo(messageScrollState.maxValue)
            }
        }
    }
    // Dismiss the most local conversation state before leaving the conversation itself.
    BackHandler(enabled = reactingToMessageId != null) {
        reactingToMessageId = null
    }
    BackHandler(enabled = editingMessage != null) {
        editingMessage = null
        onDraftChange("")
    }
    BackHandler(enabled = replyingTo != null) {
        replyingTo = null
    }
    BackHandler(enabled = selectedMeshRecipientId != null && (conversationSearchQuery.isNotBlank() || showConversationSearch)) {
        conversationSearchQuery = ""
        showConversationSearch = false
    }
    // Attachments and voice notes must use the exact selected direct peer.
    // A saved-but-unreachable person must never inherit another phone's route.
    val directConversation = ChatDirectRoutePolicy.canUseConnectedDirectRoute(
        chatReady = chatReady,
        selectedPeerId = selectedMeshRecipientId,
        connectedPeerId = connectedPeerStableId,
        selectedPeerIsDirect = selectedRecipient?.isDirect
    )

    Column(
        modifier = modifier.fillMaxWidth().fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NeaRerChatConversationHeader(
            title = activeName ?: "Chat",
            subtitle = when {
                selectedRecipientUnavailable -> "Offline · your message will send later"
                selectedRecipient?.isDirect == false -> "Available through someone you know"
                chatAvailable -> "Nearby"
                else -> "Not connected"
            },
            avatarLabel = activeName ?: "NeaRer",
            avatarId = activePeerAvatarId,
            subtitleColor = if (chatAvailable) NeaRerPalette.Mint else Muted,
            onBack = onBackToInbox,
            onAvatarClick = {
                if (!selectedMeshRecipientId.isNullOrBlank() || !connectedPeerStableId.isNullOrBlank()) {
                    showNearbyPeerProfile = true
                }
            },
            trailingContent = {
                Text("⌕", color = NeaRerPalette.Gold, fontSize = 23.sp, modifier = Modifier.clickable { showConversationSearch = !showConversationSearch }.padding(9.dp))
                Box {
                    Text("⋮", color = NeaRerPalette.Gold, fontSize = 22.sp, modifier = Modifier.clickable { recipientMenuExpanded = true }.padding(9.dp))
                    DropdownMenu(expanded = recipientMenuExpanded, onDismissRequest = { recipientMenuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(if (readReceiptsEnabled) "Turn read receipts off" else "Turn read receipts on") },
                        onClick = { onReadReceiptsEnabledChange(!readReceiptsEnabled); recipientMenuExpanded = false }
                    )
                    DropdownMenuItem(
                        text = { Text("Turn on message alerts") },
                        onClick = { onRequestNotifications(); recipientMenuExpanded = false }
                    )
                    }
                }
            }
        )

        Surface(
            modifier = Modifier.fillMaxWidth().weight(1f),
            shape = RoundedCornerShape(22.dp),
            color = Panel,
            border = BorderStroke(1.dp, NeaRerPalette.Border.copy(alpha = 0.78f))
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (chatAvailable || selectedRecipientUnavailable) {
                    if (showConversationSearch && visibleMessages.isNotEmpty()) {
                        OutlinedTextField(
                            value = conversationSearchQuery,
                            onValueChange = { conversationSearchQuery = it.take(80) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Search this chat") },
                            placeholder = { Text("Search a message") },
                            trailingIcon = {
                                if (conversationSearchQuery.isNotBlank()) {
                                    TextButton(onClick = { conversationSearchQuery = "" }) { Text("Clear") }
                                }
                            }
                        )
                    }
                    if (visibleMessages.isEmpty()) {
                        Surface(shape = RoundedCornerShape(18.dp), color = NeaRerPalette.Midnight) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text("✦", color = Gold, fontSize = 25.sp)
                                Text(if (selectedRecipientUnavailable) "Chat saved on your phone" else "Start a new chat", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    when {
                                        selectedRecipientUnavailable -> "Write a message. It will send when this person is nearby again."
                                        selectedRecipient?.isDirect == false -> "Your message stays private to the person you chose."
                                        else -> "Say hello."
                                    },
                                    color = Muted, fontSize = 12.sp, lineHeight = 18.sp
                                )
                            }
                        }
                    } else if (filteredMessages.isEmpty()) {
                        Surface(shape = RoundedCornerShape(14.dp), color = NeaRerPalette.Midnight) {
                            Text(
                                "No messages match this search. Try another word or clear the search.",
                                color = Muted,
                                fontSize = 11.sp,
                                modifier = Modifier.fillMaxWidth().padding(14.dp)
                            )
                        }
                    } else {
                        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = NeaRerPalette.Midnight) {
                            Column(
                                modifier = Modifier.fillMaxSize().verticalScroll(messageScrollState).padding(horizontal = 11.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                            filteredMessages.forEach { message ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = if (message.outgoing) Alignment.End else Alignment.Start
                                ) {
                                    Surface(
                                        color = NeaRerChatBubbleColor(message.outgoing),
                                        shape = NeaRerChatBubbleShape(message.outgoing),
                                        modifier = Modifier.fillMaxWidth(0.90f)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (!message.deletedForEveryone && !message.replyToPreview.isNullOrBlank()) {
                                                Surface(color = Color(0xFFFFF0CC), shape = RoundedCornerShape(9.dp)) {
                                                    Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(message.replyToSender ?: "Reply", color = Color(0xFF765500), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                        Text(message.replyToPreview.orEmpty(), color = Color(0xFF536174), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                            Text(
                                                NeaRerFormattedMessage(if (message.deletedForEveryone) "This message was deleted" else message.body),
                                                color = if (message.deletedForEveryone) Color(0xFF687386) else Midnight,
                                                fontSize = 15.sp,
                                                lineHeight = 23.sp
                                            )
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    if (message.outgoing || message.deletedForEveryone) {
                                                        Text(
                                                            when {
                                                                message.deletedForEveryone -> "Deleted"
                                                                message.readAt > 0L -> "Read"
                                                                else -> ChatDeliveryLabelPolicy.label(message.delivery)
                                                            },
                                                            color = Color(0xFF536174),
                                                            fontSize = 10.sp
                                                        )
                                                    }
                                                    if (message.editVersion > 0 && !message.deletedForEveryone) Text("Edited", color = Color(0xFF8A6A19), fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    Text(
                                                        ChatInboxPolicy.formatTimestamp(message.timestamp),
                                                        color = Color(0xFF718096),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Box {
                                                        Text("⋮", color = Color(0xFF8B6A18), fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.clickable { expandedMessageActions = message.id }.padding(start = 4.dp))
                                                        DropdownMenu(
                                                            expanded = expandedMessageActions == message.id,
                                                            onDismissRequest = { expandedMessageActions = null }
                                                        ) {
                                                        if (!message.deletedForEveryone) DropdownMenuItem(
                                                            text = { Text("React") },
                                                            onClick = {
                                                                reactingToMessageId = if (reactingToMessageId == message.id) null else message.id
                                                                expandedMessageActions = null
                                                            }
                                                        )
                                                        if (message.outgoing && !message.deletedForEveryone) {
                                                            DropdownMenuItem(
                                                                text = { Text("Edit") },
                                                                onClick = {
                                                                    editingMessage = message
                                                                    replyingTo = null
                                                                    onDraftChange(message.body)
                                                                    expandedMessageActions = null
                                                                }
                                                            )
                                                        }
                                                        if (!message.deletedForEveryone) DropdownMenuItem(
                                                            text = { Text("Reply") },
                                                            onClick = { replyingTo = message; expandedMessageActions = null }
                                                        )
                                                        if (!message.deletedForEveryone) DropdownMenuItem(
                                                            text = { Text("Copy message") },
                                                            onClick = {
                                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                                clipboard.setPrimaryClip(ClipData.newPlainText("NeaRer message", message.body))
                                                                Toast.makeText(context, "Message copied", Toast.LENGTH_SHORT).show()
                                                                expandedMessageActions = null
                                                            }
                                                        )
                                                        if (ChatDeletePolicy.canDeleteForEveryone(
                                                                message.outgoing, message.delivery, message.readAt, message.deletedForEveryone
                                                            )
                                                        ) {
                                                            DropdownMenuItem(
                                                                text = { Text("Delete for both phones") },
                                                                onClick = {
                                                                    pendingDeleteForEveryone = message
                                                                    expandedMessageActions = null
                                                                }
                                                            )
                                                        }
                                                        DropdownMenuItem(
                                                            text = { Text("Delete for me") },
                                                            onClick = {
                                                                expandedMessageActions = null
                                                                pendingDeleteMessage = message
                                                            }
                                                        )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (message.reactions.isNotEmpty()) {
                                        val counts = message.reactions.values.groupingBy { it }.eachCount()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(0.90f),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            counts.forEach { (emoji, count) ->
                                                Surface(
                                                    color = NeaRerPalette.RaisedPanel,
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier.clickable {
                                                        onReactToMessage(message.id, emoji)
                                                    }
                                                ) {
                                                    Text("$emoji $count", color = Midnight, fontSize = 12.sp,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                                                }
                                            }
                                        }
                                    }
                                    if (reactingToMessageId == message.id) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(0.90f),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { emoji ->
                                                Surface(
                                                    color = NeaRerPalette.RaisedPanel,
                                                    shape = CircleShape,
                                                    modifier = Modifier.clickable {
                                                        onReactToMessage(message.id, emoji)
                                                        reactingToMessageId = null
                                                    }
                                                ) {
                                                    Text(emoji, fontSize = 18.sp, modifier = Modifier.padding(7.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }

                    if (typingIndicator) {
                        Text("Typing…", color = NeaRerPalette.Mint, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                    if (chatNotice.isNotBlank()) {
                        Text(chatNotice, color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    }

                    if (chatAvailable || selectedRecipientUnavailable) {
                        editingMessage?.let { target ->
                            Surface(color = NeaRerPalette.Midnight, shape = RoundedCornerShape(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("Editing your message", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(target.body, color = Muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text("Cancel", color = NeaRerPalette.Mint, fontSize = 11.sp,
                                        modifier = Modifier.clickable { editingMessage = null; onDraftChange("") }.padding(6.dp))
                                }
                            }
                        }
                        replyingTo?.let { target ->
                            Surface(color = NeaRerPalette.Midnight, shape = RoundedCornerShape(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("Replying to " + if (target.outgoing) "your message" else target.conversationName, color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(target.body, color = Muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text("Cancel", color = NeaRerPalette.Mint, fontSize = 11.sp, modifier = Modifier.clickable { replyingTo = null }.padding(6.dp))
                                }
                            }
                        }
                        NeaRerChatComposer(
                            value = draft,
                            onValueChange = onDraftChange,
                            enabled = chatAvailable || selectedRecipientUnavailable,
                            sendEnabled = draft.isNotBlank() && (editingMessage == null || draft.trim() != editingMessage?.body),
                            sendLabel = if (editingMessage != null) "Save" else "Send",
                            placeholder = "Write a message…",
                            onSend = {
                                if (draft.isNotBlank()) {
                                    val target = editingMessage
                                    if (target != null) {
                                        if (onEditMessage(target.id, draft)) {
                                            editingMessage = null
                                            onDraftChange("")
                                        }
                                    } else {
                                        if (onSendMessage(draft, replyingTo)) {
                                            replyingTo = null
                                        }
                                    }
                                }
                            }
                        )
                    } else {
                        Surface(color = NeaRerPalette.Midnight, shape = RoundedCornerShape(14.dp)) {
                            Text("Offline · connect again to send a new message", color = Muted, fontSize = 11.sp,
                                modifier = Modifier.fillMaxWidth().padding(13.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (chatReady && directConversation) {
                            Button(
                                onClick = onChooseFiles,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.RaisedPanel, contentColor = White)
                            ) { Text("＋ File", fontSize = 12.sp) }
                            VoiceNoteComposer(
                                enabled = true,
                                onSend = onSendVoiceNote,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Text("Voice notes and files need a nearby connection.", color = Muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                        }
                    }

                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(
                            when {
                                selectedRecipientUnavailable -> "Your selected person is not reachable right now. NeaRer will not send this message to a different phone."
                                meshRecipients.isNotEmpty() -> "Choose one of your trusted contacts above to send through nearby helpers."
                                else -> "Connect with someone nearby to start a private conversation. NeaRer uses local phone connections; mobile data isn't needed."
                            },
                            color = Muted, fontSize = 12.sp, lineHeight = 19.sp
                        )
                        Button(
                            onClick = onFindNearby,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = Midnight)
                        ) { Text("Search people nearby", fontWeight = FontWeight.Bold) }
                        Text(connectionMessage, color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    }
                }
            }

        }
    }
}

private data class ChatsPhoneContact(val name: String, val number: String)

@Composable
private fun PremiumChatsInboxScreen(
    meshRecipients: List<MeshRecipient>,
    messages: List<ChatMessage>,
    chatNotice: String,
    contactIdentitySharingEnabled: Boolean,
    contactPhoneNumber: String,
    onSaveContactPhoneNumber: (String) -> Unit,
    verifiedPeerPhoneNumbers: Map<String, String>,
    onContactIdentitySharingEnabledChange: (Boolean) -> Unit,
    onSelectConversation: (String) -> Unit,
    onlineMode: Boolean,
    onlineInboxRefreshKey: Int,
    onSelectOnlineConversation: (String, String) -> Unit,
    onStartOnlineChat: () -> Unit,
    onFindNearby: () -> Unit,
    readReceiptsEnabled: Boolean,
    onReadReceiptsEnabledChange: (Boolean) -> Unit,
    onRequestNotifications: () -> Unit,
    profileDisplayName: String,
    profileAvatarId: String,
    profilePhotoPath: String?,
    nearbyIdentityId: String,
    onSaveProfile: (String, String, Uri?, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestMessages = messages
        .filter { it.conversationId.isNotBlank() }
        .groupBy { it.conversationId }
        .mapValues { (_, conversation) -> conversation.maxByOrNull { it.timestamp }!! }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val onlineToken = remember(context) { NeaRerOnlineSessionStore(context).readToken() }
    var onlineConversationPreviews by remember(context, onlineToken) {
        mutableStateOf(if (onlineToken.isNullOrBlank()) emptyList() else UnifiedChatInboxStore.load(context, onlineToken))
    }
    var onlineInboxNotice by remember { mutableStateOf("") }
    var onlineInboxLoading by remember { mutableStateOf(false) }
    var onlineUserId by remember(onlineToken) { mutableStateOf("") }
    var onlineRealtimeStatus by remember { mutableStateOf("Connecting") }
    val onlineInboxRefreshMutex = remember(onlineToken) { Mutex() }

    suspend fun refreshOnlineInbox(): Boolean = onlineInboxRefreshMutex.withLock {
        val activeToken = onlineToken ?: return@withLock false
        onlineInboxLoading = true
        try {
            val response = NeaRerOnlineApi.getConversations(activeToken)
            val rows = response.optJSONArray("conversations") ?: JSONArray()
            onlineConversationPreviews = (0 until rows.length()).mapNotNull { index ->
                val row = rows.optJSONObject(index) ?: return@mapNotNull null
                UnifiedChatInboxPolicy.fromApiFields(
                    conversationId = row.optString("id"),
                    otherUserName = row.optString("otherUserName"),
                    groupTitle = row.optString("groupTitle"),
                    lastMessage = row.optString("lastMessage").takeIf { it.isNotBlank() },
                    unreadCount = row.optInt("unreadCount", 0),
                    lastMessageAt = row.optString("lastMessageAt").takeIf { it.isNotBlank() }
                )
            }
            UnifiedChatInboxStore.save(context, activeToken, onlineConversationPreviews)
            onlineInboxNotice = ""
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            onlineInboxNotice = error.message ?: "Online conversations could not be loaded."
            false
        } finally {
            onlineInboxLoading = false
        }
    }

    LaunchedEffect(onlineMode, onlineToken) {
        onlineUserId = ""
        // Offline mode must not make even an account-identity request.
        if (onlineMode && !onlineToken.isNullOrBlank()) {
            try {
                val account = NeaRerOnlineApi.getMyAccount(onlineToken)
                onlineUserId = account.optJSONObject("user")?.optString("id").orEmpty()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onlineInboxNotice = error.message ?: "Could not verify your online account."
            }
        }
    }

    LaunchedEffect(onlineMode, onlineToken, onlineUserId, lifecycleOwner) {
        if (!onlineMode || onlineToken.isNullOrBlank() || onlineUserId.isBlank()) {
            onlineRealtimeStatus = "Connecting"
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            coroutineScope {
                val liveScope = this
                val realtime = NeaRerChatRealtimeClient(
                    scope = liveScope,
                    topic = "nearer-chat-inbox:$onlineUserId",
                    credentialsProvider = { NeaRerOnlineApi.chatRealtimeCredentials() },
                    expectedId = onlineUserId,
                    inboxTopic = true,
                    onMessage = { liveScope.launch { refreshOnlineInbox() } },
                    onConnected = { liveScope.launch { refreshOnlineInbox() } },
                    onStatus = { status -> onlineRealtimeStatus = status }
                )
                realtime.connect()
                try {
                    awaitCancellation()
                } finally {
                    realtime.close()
                    onlineRealtimeStatus = "Connecting"
                }
            }
        }
    }

    LaunchedEffect(onlineMode, onlineToken, onlineInboxRefreshKey, lifecycleOwner) {
        if (onlineToken.isNullOrBlank()) {
            onlineConversationPreviews = emptyList()
            onlineInboxNotice = ""
            onlineInboxLoading = false
        } else if (!onlineMode) {
            onlineInboxLoading = false
        } else {
            val interval = OnlineChatPollingPolicy.intervalMillis(
                hasSession = true,
                conversationId = null,
                newChatOnly = false
            ) ?: return@LaunchedEffect
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                var consecutiveFailures = 0
                while (true) {
                    val loaded = refreshOnlineInbox()
                    consecutiveFailures = if (loaded) 0 else consecutiveFailures + 1
                    delay(OnlineChatPollingPolicy.nextDelayMillis(interval, consecutiveFailures))
                }
            }
        }
    }
    var savedPeople by remember(context) { mutableStateOf(NeaRerPeopleDirectory.saved(context)) }
    LaunchedEffect(meshRecipients, messages.size, chatNotice) {
        savedPeople = NeaRerPeopleDirectory.saved(context)
    }
    var contactRequests by remember { mutableStateOf(ChatContactRequestStore.pending(context)) }
    LaunchedEffect(chatNotice) {
        contactRequests = ChatContactRequestStore.pending(context)
    }
    val inboxPreferences = remember(context) { ChatInboxPreferences(context) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var pinnedIds by remember { mutableStateOf(inboxPreferences.pinnedIds()) }
    var archivedIds by remember { mutableStateOf(inboxPreferences.archivedIds()) }
    var favouriteIds by remember { mutableStateOf(inboxPreferences.favouriteIds()) }
    var mutedIds by remember { mutableStateOf(inboxPreferences.mutedConversationIds()) }
    var expandedConversationActions by remember { mutableStateOf<String?>(null) }
    var showContactRequests by remember { mutableStateOf(false) }
    var showNewChatMenu by remember { mutableStateOf(false) }
    var showChatsSettings by remember { mutableStateOf(false) }
    var showChatsProfile by remember { mutableStateOf(false) }
    var showChatsProfileEditor by remember { mutableStateOf(false) }

    // Inbox Back dismisses row actions first, then clears temporary search/filter state.
    BackHandler(enabled = expandedConversationActions != null || searchQuery.isNotBlank() || selectedFilter != "All") {
        if (expandedConversationActions != null) {
            expandedConversationActions = null
        } else {
            searchQuery = ""
            selectedFilter = "All"
        }
    }

    val baseConversationIds = ChatInboxPolicy.conversationIds(
        messages = messages,
        recipients = meshRecipients,
        query = searchQuery,
        filter = if (selectedFilter == "Archived" || selectedFilter == "Unread") "All" else selectedFilter,
        pinnedIds = pinnedIds
    ).filter { id ->
        val isArchived = id in archivedIds
        val unread = ChatInboxStatePolicy.unreadCount(
            messages.filter { it.conversationId == id },
            inboxPreferences.readThroughTimestamp(id)
        )
        when (selectedFilter) {
            "Archived" -> isArchived
            "Unread" -> !isArchived && unread > 0
            "Starred" -> !isArchived && ChatFavouritePolicy.isFavourite(id, favouriteIds)
            else -> !isArchived
        }
    }
    // Saved people without previous messages appear in the same inbox list,
    // rather than creating a second contacts wall that users must scroll past.
    val savedOnlyIds = savedPeople.filter { person ->
        person.peerId !in baseConversationIds &&
            (searchQuery.isBlank() || person.displayName.contains(searchQuery, true) || person.peerId.contains(searchQuery, true)) &&
            when (selectedFilter) {
                "All" -> true
                "Starred" -> ChatFavouritePolicy.isFavourite(person.peerId, favouriteIds)
                else -> false
            }
    }.map { it.peerId }
    val conversationIds = (baseConversationIds + savedOnlyIds).distinct()
    val visibleOnlineConversations = UnifiedChatInboxPolicy.filterOnline(onlineConversationPreviews, searchQuery)
        .filter { selectedFilter != "Unread" || it.unreadCount > 0 }

    fun togglePinned(id: String) {
        pinnedIds = if (id in pinnedIds) pinnedIds - id else pinnedIds + id
        inboxPreferences.savePinnedIds(pinnedIds)
    }

    fun toggleFavourite(id: String) {
        favouriteIds = ChatFavouritePolicy.toggle(favouriteIds, id)
        inboxPreferences.saveFavouriteIds(favouriteIds)
        expandedConversationActions = null
    }

    fun toggleMuted(id: String) {
        mutedIds = ChatMutePolicy.toggle(mutedIds, id)
        inboxPreferences.saveMutedConversationIds(mutedIds)
        expandedConversationActions = null
    }

    fun setArchived(id: String, archived: Boolean) {
        archivedIds = if (archived) archivedIds + id else archivedIds - id
        inboxPreferences.saveArchivedIds(archivedIds)
        expandedConversationActions = null
    }

    fun markConversationRead(id: String) {
        val newestTimestamp = messages.filter { it.conversationId == id }.maxOfOrNull { it.timestamp } ?: System.currentTimeMillis()
        inboxPreferences.saveReadThroughTimestamp(id, newestTimestamp)
    }

    fun markConversationUnread(id: String) {
        inboxPreferences.saveReadThroughTimestamp(id, 0L)
        expandedConversationActions = null
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Surface(
                modifier = Modifier.size(52.dp).clickable { showChatsProfile = true },
                shape = CircleShape,
                color = NeaRerPalette.RaisedPanel,
                border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.48f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ChatsProfileAvatar(profileAvatarId, profilePhotoPath, Modifier.size(50.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("NeaRer Chats", color = White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Your conversations, all in one place", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                    if (onlineMode && onlineRealtimeStatus == "Connected") {
                        Text("LIVE", color = NeaRerPalette.Mint, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Surface(
                modifier = Modifier.size(42.dp).clickable { showChatsSettings = true },
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF202F45),
                border = BorderStroke(1.dp, NeaRerPalette.Border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("⚙", color = NeaRerPalette.Gold, fontSize = 20.sp)
                }
            }
            Box {
                Surface(
                    color = NeaRerPalette.Gold,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { showNewChatMenu = true }
                ) {
                    Text("＋", color = NeaRerPalette.Midnight, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp))
                }
                DropdownMenu(expanded = showNewChatMenu, onDismissRequest = { showNewChatMenu = false }) {
                    DropdownMenuItem(text = { Text("Find someone in People") }, onClick = { showNewChatMenu = false; onFindNearby() })
                    if (onlineMode) {
                        DropdownMenuItem(text = { Text("Search someone online") }, onClick = { showNewChatMenu = false; onStartOnlineChat() })
                    }
                }
            }
        }

        if (showChatsProfile) {
            NeaRerChatsProfileDialog(
                displayName = profileDisplayName,
                avatarId = profileAvatarId,
                photoPath = profilePhotoPath,
                identityId = nearbyIdentityId,
                onEdit = { showChatsProfile = false; showChatsProfileEditor = true },
                onCopyId = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("NeaRer ID", nearbyIdentityId))
                    Toast.makeText(context, "NeaRer ID copied", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { showChatsProfile = false }
            )
        }

        if (showChatsProfileEditor) {
            NeaRerChatsProfileEditorDialog(
                currentName = profileDisplayName,
                currentAvatarId = profileAvatarId,
                currentPhotoPath = profilePhotoPath,
                onSave = { name, avatar, photo, remove ->
                    onSaveProfile(name, avatar, photo, remove)
                    showChatsProfileEditor = false
                },
                onDismiss = { showChatsProfileEditor = false }
            )
        }

        if (showChatsSettings) {
            NeaRerChatsSettingsDialog(
                onlineMode = onlineMode,
                readReceiptsEnabled = readReceiptsEnabled,
                onReadReceiptsEnabledChange = onReadReceiptsEnabledChange,
                contactIdentitySharingEnabled = contactIdentitySharingEnabled,
                onContactIdentitySharingEnabledChange = onContactIdentitySharingEnabledChange,
                onRequestNotifications = onRequestNotifications,
                profileDisplayName = profileDisplayName,
                profileAvatarId = profileAvatarId,
                profilePhotoPath = profilePhotoPath,
                nearbyIdentityId = nearbyIdentityId,
                onSaveProfile = onSaveProfile,
                onDismiss = { showChatsSettings = false }
            )
        }

        if (contactRequests.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable { showContactRequests = !showContactRequests },
                color = NeaRerPalette.Panel,
                shape = RoundedCornerShape(13.dp)
            ) {
                Row(Modifier.padding(horizontal = 13.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("New chat requests · ${contactRequests.size}", color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(if (showContactRequests) "Hide" else "Review", color = NeaRerPalette.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (showContactRequests) {
                Surface(
                    color = Panel,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Text("Contact requests", color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Check the message before adding this person to your chats.",
                            color = Muted, fontSize = 12.sp
                        )
                        contactRequests.forEach { request ->
                            Column(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
                                    .background(NeaRerPalette.RaisedPanel).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(request.displayName, color = White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("NeaRer ID · NR-${request.peerId.takeLast(4)}", color = Muted, fontSize = 11.sp)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            (context as? MainActivity)?.acceptChatContactRequest(request.peerId)
                                            contactRequests = ChatContactRequestStore.pending(context)
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = NeaRerPalette.Gold,
                                            contentColor = Midnight
                                        ),
                                        shape = RoundedCornerShape(10.dp)
                                    ) { Text("Accept", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                    TextButton(onClick = {
                                        (context as? MainActivity)?.declineChatContactRequest(request.peerId)
                                        contactRequests = ChatContactRequestStore.pending(context)
                                    }) { Text("Not now", color = Muted, fontSize = 12.sp) }
                                    TextButton(onClick = {
                                        (context as? MainActivity)?.blockChatContactRequest(request.peerId)
                                        contactRequests = ChatContactRequestStore.pending(context)
                                    }) { Text("Block", color = Color(0xFFE6A0A0), fontSize = 12.sp) }
                                }
                            }
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it.take(80) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Text("⌕", color = NeaRerPalette.Gold, fontSize = 22.sp) },
            placeholder = { Text("Search names or messages", color = Color(0xFF9BA9BA), fontSize = 14.sp) },
            shape = RoundedCornerShape(18.dp),
            textStyle = androidx.compose.ui.text.TextStyle(color = White, fontSize = 14.sp, fontWeight = FontWeight.Medium),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NeaRerPalette.Gold,
                unfocusedBorderColor = Color(0xFF34445B),
                focusedContainerColor = Color(0xFF17243A),
                unfocusedContainerColor = Color(0xFF17243A),
                cursorColor = NeaRerPalette.Gold
            )
        )

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("All", "Unread", "Starred", "Archived").forEach { filter ->
                val selected = selectedFilter == filter
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable { selectedFilter = filter },
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) NeaRerPalette.Gold else Color(0xFF202F45)
                ) {
                    Text(
                        filter,
                        color = if (selected) Midnight else Muted,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp)
                    )
                }
            }
        }

        if (conversationIds.isNotEmpty() || visibleOnlineConversations.isNotEmpty()) {
            Text(
                "CONVERSATIONS",
                color = NeaRerPalette.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(start = 3.dp, top = 2.dp)
            )
        }

        if (conversationIds.isEmpty() && visibleOnlineConversations.isEmpty() && !onlineInboxLoading) {
            Surface(color = Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(color = NeaRerPalette.RaisedPanel, shape = CircleShape, modifier = Modifier.size(58.dp)) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text("✦", color = Gold, fontSize = 27.sp)
                        }
                    }
                    Text(
                        if (selectedFilter == "Archived") "No archived chats" else if (selectedFilter == "Unread") "You're all caught up" else if (selectedFilter == "Starred") "No starred chats yet" else if (searchQuery.isNotBlank() || selectedFilter != "All") "No matching conversations" else "Your chats start here",
                        color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (selectedFilter == "Archived")
                            "Chats you hide will be kept here."
                        else if (selectedFilter == "Unread")
                            "New messages will appear here until you open their conversation."
                        else if (selectedFilter == "Starred")
                            "Star chats you want to find quickly."
                        else if (searchQuery.isNotBlank() || selectedFilter != "All")
                            "Try another name or message, or clear the current search and filter."
                        else
                            "Find someone in People. Your chats stay here when they are offline.",
                        color = Muted, fontSize = 12.sp, lineHeight = 18.sp
                    )
                    if (onlineMode && onlineToken.isNullOrBlank()) {
                        Text("Connect your NeaRer online account from Home to see online chats here.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                    if (selectedFilter == "All" && searchQuery.isBlank()) {
                        NeaRerInvitationCard(compact = true)
                    }
                    if (searchQuery.isNotBlank() || selectedFilter != "All") {
                        Text(
                            "Clear search and filters",
                            color = NeaRerPalette.Mint,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                searchQuery = ""
                                selectedFilter = "All"
                            }.padding(6.dp)
                        )
                    }
                }
            }
        } else {
            if (onlineInboxLoading && conversationIds.isEmpty() && visibleOnlineConversations.isEmpty()) {
                Text("Loading online chats…", color = Muted, fontSize = 12.sp)
            }
            conversationIds.forEach { id ->
                val recipient = meshRecipients.firstOrNull { it.peerId == id }
                val savedPerson = savedPeople.firstOrNull { it.peerId == id }
                val latest = latestMessages[id]
                val displayName = recipient?.displayName
                    ?: savedPerson?.displayName
                    ?: latest?.conversationName?.takeIf { it.isNotBlank() }
                    ?: "NeaRer ${id.takeLast(4)}"
                Surface(
                    color = NeaRerPalette.Panel,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, NeaRerPalette.Border.copy(alpha = 0.72f)),
                    modifier = Modifier.fillMaxWidth().clickable {
                        markConversationRead(id)
                        onSelectConversation(id)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = NeaRerPalette.RaisedPanel,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.28f)),
                            modifier = Modifier.size(52.dp)
                        ) {
                            ChatsProfileAvatar(
                                savedPerson?.avatarId ?: "orbit",
                                null,
                                Modifier.size(50.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(displayName, modifier = Modifier.weight(1f, fill = false), color = Color(0xFFF7F8FC), fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (id in pinnedIds) {
                                    Text("★", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                if (ChatFavouritePolicy.isFavourite(id, favouriteIds)) {
                                    Text("♥", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                latest?.body?.take(62) ?: if (recipient?.isDirect == true) "Nearby and ready to chat" else if (recipient != null) "Ready to chat" else if (savedPerson != null) "Saved · ready to message" else "Previous conversation",
                                color = Color(0xFFB2BDCC), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                latest?.timestamp?.let { ChatInboxPolicy.formatTimestamp(it) }.orEmpty(),
                                color = Muted,
                                fontSize = 9.sp
                            )
                            if (ChatMutePolicy.isMuted(id, mutedIds)) {
                                Text("ALERTS OFF", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                            val unreadCount = ChatInboxStatePolicy.unreadCount(
                                messages.filter { it.conversationId == id },
                                inboxPreferences.readThroughTimestamp(id)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (unreadCount > 0) {
                                    Surface(color = Gold, shape = CircleShape, modifier = Modifier.size(21.dp)) {
                                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                            Text(if (unreadCount > 99) "99+" else unreadCount.toString(), color = Midnight, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                                Box {
                                    Text(
                                        "⋮",
                                        color = NeaRerPalette.Mint,
                                        fontSize = 20.sp,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { expandedConversationActions = id }
                                            .padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                    DropdownMenu(
                                        expanded = expandedConversationActions == id,
                                        onDismissRequest = { expandedConversationActions = null }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(if (id in archivedIds) "Show chat" else "Hide chat") },
                                            onClick = { setArchived(id, id !in archivedIds) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (ChatFavouritePolicy.isFavourite(id, favouriteIds)) "Remove star" else "Star chat") },
                                            onClick = { toggleFavourite(id) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (ChatMutePolicy.isMuted(id, mutedIds)) "Turn on alerts" else "Turn off alerts") },
                                            onClick = { toggleMuted(id) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Mark as new") },
                                            onClick = { markConversationUnread(id) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (id in pinnedIds) "Unpin chat" else "Pin chat") },
                                            onClick = { togglePinned(id); expandedConversationActions = null }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            visibleOnlineConversations.forEach { conversation ->
                NeaRerChatInboxRow(
                    title = conversation.displayName,
                    preview = conversation.preview,
                    sourceLabel = "ONLINE",
                    unreadCount = conversation.unreadCount,
                    enabled = onlineMode
                ) {
                    onSelectOnlineConversation(conversation.conversationId, conversation.displayName)
                }
            }
            if (!onlineMode && visibleOnlineConversations.isNotEmpty()) {
                Text("Online chats stay here. Switch to Online to open them.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            }
            if (onlineMode && onlineToken.isNullOrBlank()) {
                Text("Connect your NeaRer online account from Home to see online chats here.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            }
            if (onlineInboxNotice.isNotBlank()) {
                Text(onlineInboxNotice, color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
    }
}
