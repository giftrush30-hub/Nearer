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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import kotlinx.coroutines.delay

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
    onSendMessage: (String, ChatMessage?) -> Unit,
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
    onSendVoiceNote: (Uri) -> Unit,
) {
    BackHandler(enabled = selectedMeshRecipientId != null) {
        onBackToInbox()
    }

    if (selectedMeshRecipientId == null && !chatReady) {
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
            onFindNearby = onFindNearby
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
            title = { Text("Delete for both of you?") },
            text = { Text("This removes the message from both phones after the other phone gets the request. You can only take back messages that were delivered.") },
            confirmButton = {
                TextButton(onClick = {
                    if (onDeleteMessageForEveryone(target.id) && replyingTo?.id == target.id) replyingTo = null
                    pendingDeleteForEveryone = null
                }) { Text("Delete for both of you", color = Color(0xFFE6A0A0)) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteForEveryone = null }) { Text("Cancel") } }
        )
    }
    pendingDeleteMessage?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMessage = null },
            title = { Text("Delete this message?") },
            text = { Text("This removes the message from your phone only. The other person will still have it.") },
            confirmButton = {
                TextButton(onClick = {
                    if (onDeleteMessage(target.id) && replyingTo?.id == target.id) replyingTo = null
                    if (editingMessage?.id == target.id) {
                        editingMessage = null
                        onDraftChange("")
                    }
                    pendingDeleteMessage = null
                }) { Text("Delete from my phone", color = Color(0xFFE6A0A0)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMessage = null }) { Text("Cancel") }
            }
        )
    }

    val selectedRecipient = meshRecipients.firstOrNull { it.peerId == selectedMeshRecipientId }
    val selectedRecipientUnavailable = selectedMeshRecipientId != null && selectedRecipient == null
    val chatAvailable = selectedRecipient != null || (selectedMeshRecipientId == null && chatReady)
    val activeName = selectedRecipient?.displayName
        ?: selectedMeshRecipientId?.let { "NeaRer ${it.takeLast(4)}" }
        ?: connectedDeviceName
    val visibleMessages = selectedMeshRecipientId?.let { conversationId ->
        messages.filter { it.conversationId == conversationId }
    } ?: messages
    var conversationSearchQuery by remember(selectedMeshRecipientId) { mutableStateOf("") }
    val filteredMessages = ChatConversationSearchPolicy.filter(visibleMessages, conversationSearchQuery)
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
    BackHandler(enabled = selectedMeshRecipientId != null && conversationSearchQuery.isNotBlank()) {
        conversationSearchQuery = ""
    }
    // File transfer still uses the single active direct endpoint. Never offer it
    // when another direct peer is selected or when the selected peer is remote.
    val directConversation = chatReady && (
        selectedRecipient == null || selectedRecipient.peerId == connectedPeerStableId
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("‹  All chats", color = NeaRerPalette.Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(onClick = onBackToInbox).padding(vertical = 5.dp))
            Text("Conversation", color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Your messages, together in one place.", color = Muted, fontSize = 13.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Read receipts", color = White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (readReceiptsEnabled) "Show when you have read a message." else "Read receipts are off.",
                        color = Muted, fontSize = 12.sp
                    )
                }
                Switch(checked = readReceiptsEnabled, onCheckedChange = onReadReceiptsEnabledChange)
            }
            Button(
                onClick = onRequestNotifications,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.RaisedPanel, contentColor = NeaRerPalette.Gold)
            ) { Text("Enable private message alerts", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        }

        Surface(
            modifier = Modifier.fillMaxWidth().animateContentSize(),
            shape = RoundedCornerShape(24.dp),
            color = NeaRerPalette.Panel
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(17.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Surface(
                    modifier = Modifier.size(54.dp),
                    shape = CircleShape,
                    color = NeaRerPalette.AccentBlue
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Text(
                            activeName?.take(1)?.uppercase() ?: "N",
                            color = White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        activeName ?: "Your nearby circle",
                        color = White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            modifier = Modifier.size(7.dp),
                            shape = CircleShape,
                            color = if (chatAvailable) NeaRerPalette.Mint else Gold
                        ) {}
                        Text(
                            when {
                                selectedRecipientUnavailable -> "Selected recipient is currently unreachable"
                                selectedRecipient?.isDirect == false -> "Reaching them through ${selectedRecipient.hopCount} nearby helper(s)"
                                chatAvailable -> "Direct nearby · Private chat ready"
                                else -> "Not connected yet"
                            },
                            color = if (chatAvailable) NeaRerPalette.Mint else Muted,
                            fontSize = 11.sp,
                            maxLines = 2
                        )
                    }
                }
                if (!chatAvailable) {
                    Surface(
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onFindNearby),
                        shape = RoundedCornerShape(12.dp),
                        color = NeaRerPalette.Mint
                    ) {
                        Text("Find", color = Midnight, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                    }
                } else {
                    Text("●", color = NeaRerPalette.Mint, fontSize = 12.sp)
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = Panel
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("MESSAGE", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    }
                    Surface(shape = RoundedCornerShape(30.dp), color = if (chatAvailable) Color(0xFF174B43) else NeaRerPalette.Panel) {
                        Text(
                            if (selectedRecipientUnavailable) "ROUTE LOST"
                            else if (selectedRecipient?.isDirect == false) "VIA OTHERS"
                            else if (chatAvailable) "SECURE LINK" else "OFFLINE",
                            color = if (chatAvailable) NeaRerPalette.Mint else Gold,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                if (meshRecipients.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("SWITCH PERSON", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Surface(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                                recipientMenuExpanded = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = NeaRerPalette.Panel
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("Choose another trusted contact", color = White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Your current conversation stays selected until you choose someone else.", color = Muted, fontSize = 10.sp)
                                }
                                Text("⌄", color = NeaRerPalette.Gold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            "Messages can travel through nearby helpers only for people you have already securely paired with.",
                            color = Muted,
                            fontSize = 9.sp,
                            lineHeight = 13.sp
                        )
                        DropdownMenu(
                            expanded = recipientMenuExpanded,
                            onDismissRequest = { recipientMenuExpanded = false }
                        ) {
                            meshRecipients.forEach { recipient ->
                                DropdownMenuItem(
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(recipient.displayName, color = White, fontWeight = FontWeight.Bold)
                                            Text(
                                                if (recipient.isDirect) "Direct nearby" else "Via ${recipient.hopCount} nearby helper(s)",
                                                color = Muted,
                                                fontSize = 10.sp
                                            )
                                        }
                                    },
                                    onClick = {
                                        onSelectMeshRecipient(recipient.peerId)
                                        recipientMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (chatAvailable || selectedRecipientUnavailable) {
                    if (visibleMessages.isNotEmpty()) {
                        OutlinedTextField(
                            value = conversationSearchQuery,
                            onValueChange = { conversationSearchQuery = it.take(80) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Search this conversation") },
                            placeholder = { Text("Find a message or quoted reply") },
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
                                Text(if (selectedRecipientUnavailable) "This chat is saved on your phone" else "Start a new chat", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    when {
                                        selectedRecipientUnavailable -> "This person is offline. Your previous messages remain available here; reconnect when they are nearby to continue."
                                        selectedRecipient?.isDirect == false -> "Send a private message through trusted nearby helpers. They cannot read the message; only the person you chose can."
                                        else -> "Say hello. Your messages travel over the secure nearby phone connection."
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
                        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Color(0xFFFFF8E8)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().height(250.dp).verticalScroll(rememberScrollState()).padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                            filteredMessages.forEach { message ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = if (message.outgoing) Alignment.End else Alignment.Start
                                ) {
                                    Surface(
                                        color = if (message.outgoing) Color(0xFFFFE9A8) else Color.White,
                                        shape = RoundedCornerShape(
                                            topStart = 17.dp,
                                            topEnd = 17.dp,
                                            bottomStart = if (message.outgoing) 17.dp else 5.dp,
                                            bottomEnd = if (message.outgoing) 5.dp else 17.dp
                                        ),
                                        modifier = Modifier.fillMaxWidth(0.88f)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            if (!message.deletedForEveryone && !message.replyToPreview.isNullOrBlank()) {
                                                Surface(color = Color(0xFFFFF0CC), shape = RoundedCornerShape(9.dp)) {
                                                    Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(message.replyToSender ?: "Reply", color = Color(0xFF765500), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                        Text(message.replyToPreview.orEmpty(), color = Color(0xFF536174), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                            Text(
                                                if (message.deletedForEveryone) "This message was deleted" else message.body,
                                                color = if (message.deletedForEveryone) Color(0xFF687386) else Midnight,
                                                fontSize = 14.sp,
                                                lineHeight = 21.sp
                                            )
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(
                                                        when {
                                                            message.deletedForEveryone -> "Deleted"
                                                            message.outgoing && message.readAt > 0L -> "Read"
                                                            message.outgoing -> ChatDeliveryLabelPolicy.label(message.delivery)
                                                            else -> "Received"
                                                        },
                                                        color = Color(0xFF536174),
                                                        fontSize = 10.sp
                                                    )
                                                    if (message.editVersion > 0) Text("Edited", color = Gold, fontSize = 9.sp)
                                                }
                                                Box {
                                                    Text("More", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.clickable { expandedMessageActions = message.id }.padding(start = 12.dp))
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
                                                                text = { Text("Delete for both of you") },
                                                                onClick = {
                                                                    pendingDeleteForEveryone = message
                                                                    expandedMessageActions = null
                                                                }
                                                            )
                                                        }
                                                        DropdownMenuItem(
                                                            text = { Text("Delete from my phone") },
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
                                    if (message.reactions.isNotEmpty()) {
                                        val counts = message.reactions.values.groupingBy { it }.eachCount()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(0.88f),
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
                                            modifier = Modifier.fillMaxWidth(0.88f),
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

                    if (chatAvailable) {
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = draft,
                                onValueChange = onDraftChange,
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("Write a message…", color = Muted, fontSize = 14.sp) },
                                shape = RoundedCornerShape(18.dp),
                                singleLine = true
                            )
                            Button(
                                onClick = {
                                    if (draft.isNotBlank()) {
                                        val target = editingMessage
                                        if (target != null) {
                                            if (onEditMessage(target.id, draft)) {
                                                editingMessage = null
                                                onDraftChange("")
                                            }
                                        } else {
                                            onSendMessage(draft, replyingTo)
                                            replyingTo = null
                                        }
                                    }
                                },
                                enabled = draft.isNotBlank() && (editingMessage == null || draft.trim() != editingMessage?.body),
                                modifier = Modifier.height(56.dp),
                                shape = RoundedCornerShape(17.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = Midnight)
                            ) { Text(if (editingMessage != null) "Save" else "Send", fontWeight = FontWeight.Bold) }
                        }
                    } else {
                        Surface(color = NeaRerPalette.Midnight, shape = RoundedCornerShape(14.dp)) {
                            Text("Offline · reconnect to send a new message", color = Muted, fontSize = 11.sp,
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
                            ) { Text("＋ Share files", fontSize = 12.sp) }
                            VoiceNoteComposer(
                                enabled = true,
                                onSend = onSendVoiceNote,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Text("Voice notes and file sharing need a direct nearby connection.", color = Muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                        }
                        Text(
                            if (selectedRecipient?.isDirect == false) "Via nearby helpers" else if (usingNearbyConnections) "Nearby link" else "Wi-Fi Direct link",
                            color = Muted,
                            fontSize = 10.sp,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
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
                        ) { Text("Find people nearby", fontWeight = FontWeight.Bold) }
                        Text(connectionMessage, color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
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
    onFindNearby: () -> Unit
) {
    val latestMessages = messages
        .filter { it.conversationId.isNotBlank() }
        .groupBy { it.conversationId }
        .mapValues { (_, conversation) -> conversation.maxByOrNull { it.timestamp }!! }
    val context = LocalContext.current
    var phoneDraft by remember(contactPhoneNumber) { mutableStateOf(contactPhoneNumber) }
    var phoneContacts by remember { mutableStateOf<List<ChatsPhoneContact>>(emptyList()) }
    var contactsPermissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
    }
    val contactsPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        contactsPermissionGranted = granted
    }
    LaunchedEffect(contactsPermissionGranted) {
        if (contactsPermissionGranted) {
            phoneContacts = withContext(Dispatchers.IO) {
                val results = mutableListOf<ChatsPhoneContact>()
                runCatching {
                    context.contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER
                        ),
                        null,
                        null,
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE NOCASE ASC"
                    )?.use { cursor ->
                        val nameColumn = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                        val numberColumn = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        while (cursor.moveToNext() && results.size < 500) {
                            val name = if (nameColumn >= 0) cursor.getString(nameColumn).orEmpty().trim() else ""
                            val number = if (numberColumn >= 0) cursor.getString(numberColumn).orEmpty().trim() else ""
                            if (name.isNotBlank() && number.isNotBlank()) results.add(ChatsPhoneContact(name, number))
                        }
                    }
                }
                results.distinctBy { it.number.filter { character -> character in '0'..'9' } }
            }
        } else {
            phoneContacts = emptyList()
        }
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

    // Inbox Back dismisses row actions first, then clears temporary search/filter state.
    BackHandler(enabled = expandedConversationActions != null || searchQuery.isNotBlank() || selectedFilter != "All") {
        if (expandedConversationActions != null) {
            expandedConversationActions = null
        } else {
            searchQuery = ""
            selectedFilter = "All"
        }
    }

    val conversationIds = ChatInboxPolicy.conversationIds(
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
            "Favourites" -> !isArchived && ChatFavouritePolicy.isFavourite(id, favouriteIds)
            else -> !isArchived
        }
    }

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
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Chats", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Text("Your conversations, all in one place.", color = Muted, fontSize = 14.sp)
        }

        if (contactRequests.isNotEmpty()) {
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
                        "Review a first message before adding the person to your chats.",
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
                                }) { Text("Decline", color = Muted, fontSize = 12.sp) }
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

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = NeaRerPalette.Panel,
            shape = RoundedCornerShape(17.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("PHONE CONTACTS", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                        Text(
                            if (contactsPermissionGranted) "${phoneContacts.size} contacts available on this phone" else "Find people you already know",
                            color = NeaRerPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    if (!contactsPermissionGranted) {
                        Button(
                            onClick = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
                            shape = RoundedCornerShape(11.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = Midnight)
                        ) { Text("Allow", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                    }
                }
                Text(
                    if (contactsPermissionGranted) "Your address book is read on this phone only. NeaRer does not upload your contacts."
                    else "Allow contact access to see your phone contacts inside Chats. You can change this permission in Android settings.",
                    color = NeaRerPalette.TextMuted, fontSize = 11.sp, lineHeight = 16.sp
                )
                OutlinedTextField(
                    value = phoneDraft,
                    onValueChange = { phoneDraft = it.take(24) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Your phone number") },
                    placeholder = { Text("+ country code and number") }
                )
                Button(
                    onClick = { onSaveContactPhoneNumber(phoneDraft) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.RaisedPanel, contentColor = NeaRerPalette.Gold)
                ) { Text("Save phone number", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("MATCH VERIFIED NEARER CONTACTS", color = NeaRerPalette.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (contactIdentitySharingEnabled) "Both people have opted in. Only verified matches are highlighted."
                            else "Optional. Both people must opt in before their numbers can be matched.",
                            color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp
                        )
                    }
                    Switch(
                        checked = contactIdentitySharingEnabled,
                        onCheckedChange = onContactIdentitySharingEnabledChange,
                        enabled = contactsPermissionGranted
                    )
                }
                Text(
                    "NeaRer shares only your own phone number with a directly connected, authenticated NeaRer phone when you enable this. Your address book stays on this device.",
                    color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 15.sp
                )
                if (contactsPermissionGranted && phoneContacts.isNotEmpty()) {
                    phoneContacts.filter { it.name.contains(searchQuery, true) || it.number.contains(searchQuery, true) }
                        .take(12).forEach { contact ->
                            val matchedPeerId = if (contactIdentitySharingEnabled) {
                                ContactIdentityDisclosureCodec.findMatchingPeerId(contact.number, verifiedPeerPhoneNumbers)
                            } else null
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .then(if (matchedPeerId != null) Modifier.clickable { onSelectConversation(matchedPeerId) } else Modifier)
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(shape = CircleShape, color = NeaRerPalette.RaisedPanel, modifier = Modifier.size(36.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(contact.name.firstOrNull()?.uppercase() ?: "?", color = NeaRerPalette.Gold, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(contact.name, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(contact.number, color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                                }
                                Text(
                                    if (matchedPeerId != null) "NEARER USER" else "PHONE CONTACT",
                                    color = if (matchedPeerId != null) NeaRerPalette.Mint else NeaRerPalette.TextMuted,
                                    fontSize = 8.sp, fontWeight = FontWeight.Bold
                                )
                            }
                        }
                }
                Button(
                    onClick = onFindNearby,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = Midnight)
                ) { Text("Open Nearby", fontWeight = FontWeight.Bold) }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it.take(80) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search people or messages") },
            shape = RoundedCornerShape(15.dp)
        )

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("All", "Unread", "Favourites", "Nearby", "Via others", "Offline", "Archived").forEach { filter ->
                val selected = selectedFilter == filter
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable { selectedFilter = filter },
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) NeaRerPalette.Gold else NeaRerPalette.Panel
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

        if (conversationIds.isEmpty()) {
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
                        if (selectedFilter == "Archived") "No archived chats" else if (selectedFilter == "Unread") "You're all caught up" else if (selectedFilter == "Favourites") "No favourite chats yet" else if (searchQuery.isNotBlank() || selectedFilter != "All") "No matching conversations" else "Your conversations start here",
                        color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (selectedFilter == "Archived")
                            "Chats you archive will be kept here, separate from your main inbox."
                        else if (selectedFilter == "Unread")
                            "New messages will appear here until you open their conversation."
                        else if (selectedFilter == "Favourites")
                            "Mark important conversations with the heart so they are easy to find here."
                        else if (searchQuery.isNotBlank() || selectedFilter != "All")
                            "Try another name or message, or clear the current search and filter."
                        else
                            "Find someone nearby or add a trusted NeaRer ID. Your conversations will stay here when you disconnect.",
                        color = Muted, fontSize = 12.sp, lineHeight = 18.sp
                    )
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
            conversationIds.forEach { id ->
                val recipient = meshRecipients.firstOrNull { it.peerId == id }
                val latest = latestMessages[id]
                val displayName = recipient?.displayName
                    ?: latest?.conversationName?.takeIf { it.isNotBlank() }
                    ?: "NeaRer ${id.takeLast(4)}"
                Surface(
                    color = Panel,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        markConversationRead(id)
                        onSelectConversation(id)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Surface(color = NeaRerPalette.AccentBlue, shape = CircleShape, modifier = Modifier.size(52.dp)) {
                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                Text(displayName.take(1).uppercase(), color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(displayName, modifier = Modifier.weight(1f, fill = false), color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (id in pinnedIds) {
                                    Text("★", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                if (ChatFavouritePolicy.isFavourite(id, favouriteIds)) {
                                    Text("♥", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                latest?.body?.take(62) ?: if (recipient?.isDirect == true) "Nearby and ready to chat" else if (recipient != null) "Reachable through nearby helpers" else "Previous conversation · reconnect when nearby",
                                color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                latest?.timestamp?.let { ChatInboxPolicy.formatTimestamp(it) }.orEmpty(),
                                color = Muted,
                                fontSize = 9.sp
                            )
                            Text(
                                when {
                                    ChatMutePolicy.isMuted(id, mutedIds) -> "MUTED"
                                    recipient?.isDirect == true -> "NEARBY"
                                    recipient != null -> "VIA OTHERS"
                                    else -> "SAVED"
                                },
                                color = if (ChatMutePolicy.isMuted(id, mutedIds)) Muted else if (recipient != null) NeaRerPalette.Mint else Muted,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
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
                                            text = { Text(if (id in archivedIds) "Unarchive chat" else "Archive chat") },
                                            onClick = { setArchived(id, id !in archivedIds) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (ChatFavouritePolicy.isFavourite(id, favouriteIds)) "Remove from favourites" else "Add to favourites") },
                                            onClick = { toggleFavourite(id) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (ChatMutePolicy.isMuted(id, mutedIds)) "Unmute chat" else "Mute notifications") },
                                            onClick = { toggleMuted(id) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Mark as unread") },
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
        }
        Text("NeaRer reconnects to people you trust when they are nearby and your phone is ready.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
    }
}
