package com.nearer.app

import android.net.Uri
import androidx.compose.animation.animateContentSize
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
    incomingRateBytesPerSecond: Long,
    incomingAverageRateBytesPerSecond: Long,
    incomingPeakRateBytesPerSecond: Long,
    outgoingRateBytesPerSecond: Long,
    outgoingAverageRateBytesPerSecond: Long,
    outgoingPeakRateBytesPerSecond: Long,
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
    receivedFiles: List<ReceivedFile>,
    onOpenFile: (ReceivedFile) -> Unit,
    transferHistory: List<NearbyTransferRecord>,
    outgoingTransferId: String?,
    outgoingProgress: Float,
    incomingTransferName: String?,
    incomingProgress: Float,
    onCancelTransfer: () -> Unit
) {
    fun formatTransferRate(bytesPerSecond: Long): String {
        val safeRate = bytesPerSecond.coerceAtLeast(0L)
        return when {
            safeRate >= 1_000_000L -> String.format(Locale.US, "%.1f MB/s", safeRate / 1_000_000.0)
            safeRate >= 1_000L -> String.format(Locale.US, "%.0f KB/s", safeRate / 1_000.0)
            else -> "0 KB/s"
        }
    }

    if (selectedMeshRecipientId == null && !chatReady) {
        PremiumChatsInboxScreen(
            meshRecipients = meshRecipients,
            messages = messages,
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
    var chatHeaderMenuExpanded by remember { mutableStateOf(false) }
    var conversationSearchVisible by remember(selectedMeshRecipientId) { mutableStateOf(false) }
    var conversationSearchQuery by remember(selectedMeshRecipientId) { mutableStateOf("") }
    var replyingTo by remember(selectedMeshRecipientId) { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember(selectedMeshRecipientId) { mutableStateOf<ChatMessage?>(null) }
    var expandedMessageActions by remember { mutableStateOf<String?>(null) }
    var reactingToMessageId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var pendingDeleteForEveryone by remember { mutableStateOf<ChatMessage?>(null) }
    val context = LocalContext.current
    val chatPreferences = remember(context) { context.getSharedPreferences("nearer_chat_inbox", Context.MODE_PRIVATE) }
    var savedMessageIds by remember(selectedMeshRecipientId) {
        mutableStateOf(chatPreferences.getStringSet("saved_messages", emptySet()).orEmpty())
    }
    pendingDeleteForEveryone?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteForEveryone = null },
            title = { Text("Delete for everyone?") },
            text = { Text("This removes the message from both phones after the other phone receives the deletion. Only delivered messages can be recalled.") },
            confirmButton = {
                TextButton(onClick = {
                    if (onDeleteMessageForEveryone(target.id) && replyingTo?.id == target.id) replyingTo = null
                    pendingDeleteForEveryone = null
                }) { Text("Delete for everyone", color = Color(0xFFE6A0A0)) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteForEveryone = null }) { Text("Cancel") } }
        )
    }
    pendingDeleteMessage?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMessage = null },
            title = { Text("Delete this message?") },
            text = { Text("This removes the message from this phone only. It will still remain on the other person's phone.") },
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
    val selectedRecipientUnavailable = selectedMeshRecipientId != null && selectedRecipient == null
    val chatAvailable = selectedRecipient != null || (selectedMeshRecipientId == null && chatReady)
    val activeName = selectedRecipient?.displayName
        ?: selectedMeshRecipientId?.let { "NeaRer ${it.takeLast(4)}" }
        ?: connectedDeviceName
    val visibleMessages = selectedMeshRecipientId?.let { conversationId ->
        messages.filter { it.conversationId == conversationId }
    } ?: messages
    val filteredMessages = ChatConversationSearchPolicy.filter(visibleMessages, conversationSearchQuery)
    // File transfer still uses the single active direct endpoint. Never offer it
    // when another direct peer is selected or when the selected peer is remote.
    val directConversation = chatReady && (
        selectedRecipient == null || selectedRecipient.peerId == connectedPeerStableId
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = NeaRerPalette.Midnight,
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "‹",
                    color = NeaRerPalette.Gold,
                    fontSize = 27.sp,
                    modifier = Modifier.clickable(onClick = onBackToInbox).padding(horizontal = 4.dp, vertical = 2.dp)
                )
                Surface(color = NeaRerPalette.Gold, shape = CircleShape, modifier = Modifier.size(43.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(activeName?.take(1)?.uppercase() ?: "N", color = NeaRerPalette.Midnight, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(activeName ?: "Your nearby circle", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            selectedRecipientUnavailable -> "Not connected"
                            selectedRecipient?.isDirect == true -> "Nearby"
                            selectedRecipient != null -> "Reachable through trusted nearby people"
                            chatReady -> "Connected"
                            else -> "Not connected"
                        },
                        color = if (chatAvailable) NeaRerPalette.Mint else NeaRerPalette.TextMuted,
                        fontSize = 11.sp
                    )
                }
                Box {
                    Text(
                        "⋮",
                        color = NeaRerPalette.Gold,
                        fontSize = 23.sp,
                        modifier = Modifier.clickable { chatHeaderMenuExpanded = true }.padding(horizontal = 5.dp, vertical = 4.dp)
                    )
                    DropdownMenu(
                        expanded = chatHeaderMenuExpanded,
                        onDismissRequest = { chatHeaderMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (readReceiptsEnabled) "Turn read receipts off" else "Turn read receipts on") },
                            onClick = {
                                onReadReceiptsEnabledChange(!readReceiptsEnabled)
                                chatHeaderMenuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Search this chat") },
                            onClick = {
                                conversationSearchVisible = true
                                chatHeaderMenuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Message alert settings") },
                            onClick = {
                                onRequestNotifications()
                                chatHeaderMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        if (conversationSearchVisible) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                OutlinedTextField(
                    value = conversationSearchQuery,
                    onValueChange = { conversationSearchQuery = it.take(80) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("Find a message in this chat") },
                    shape = RoundedCornerShape(13.dp)
                )
                Text(
                    "Close",
                    color = NeaRerPalette.Gold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        conversationSearchVisible = false
                        conversationSearchQuery = ""
                    }.padding(5.dp)
                )
            }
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
                        Text("PRIVATE CHAT", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(activeName ?: "Choose a nearby recipient", color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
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
                        Text("SEND TO A TRUSTED RECIPIENT", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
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
                                    Text(activeName ?: "Choose a person", color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        when {
                                            selectedRecipientUnavailable -> "Route unavailable · waiting for a path"
                                            selectedRecipient == null -> "Select someone you have securely paired with"
                                            selectedRecipient.isDirect -> "Direct nearby connection"
                                            else -> "Through ${selectedRecipient.hopCount} trusted nearby helper(s)"
                                        },
                                        color = Muted,
                                        fontSize = 10.sp
                                    )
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
                    if (filteredMessages.isEmpty()) {
                        Surface(shape = RoundedCornerShape(18.dp), color = NeaRerPalette.LightPanel) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text("✦", color = NeaRerPalette.SignatureGold, fontSize = 25.sp)
                                Text(
                                    when {
                                        conversationSearchQuery.isNotBlank() -> "No messages found"
                                        selectedRecipientUnavailable -> "Conversation saved on this phone"
                                        else -> "A fresh conversation"
                                    },
                                    color = NeaRerPalette.LightTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold
                                )
                                Text(
                                    when {
                                        conversationSearchQuery.isNotBlank() -> "Try another word or close search to see all messages."
                                        selectedRecipientUnavailable -> "This person is offline. Your previous messages remain available here; reconnect when they are nearby to continue."
                                        selectedRecipient?.isDirect == false -> "Send a private message through trusted nearby helpers. They cannot read the message; only the person you chose can."
                                        else -> "Say hello. Your messages travel over the secure nearby phone connection."
                                    },
                                    color = NeaRerPalette.LightTextMuted, fontSize = 12.sp, lineHeight = 18.sp
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth().height(360.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            filteredMessages.forEach { message ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = if (message.outgoing) Alignment.End else Alignment.Start
                                ) {
                                    Surface(
                                        color = if (message.outgoing) Color(0xFFFFE9A6) else NeaRerPalette.LightSurface,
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
                                                Surface(color = NeaRerPalette.LightPanel, shape = RoundedCornerShape(9.dp)) {
                                                    Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(message.replyToSender ?: "Reply", color = NeaRerPalette.SignatureBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                        Text(message.replyToPreview.orEmpty(), color = NeaRerPalette.LightTextMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                            Text(
                                                if (message.deletedForEveryone) "This message was deleted" else message.body,
                                                color = if (message.deletedForEveryone) NeaRerPalette.LightTextMuted else NeaRerPalette.LightTextPrimary,
                                                fontSize = 14.sp,
                                                lineHeight = 20.sp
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
                                                        color = if (message.outgoing) NeaRerPalette.SignatureBlue else NeaRerPalette.LightTextMuted,
                                                        fontSize = 9.sp
                                                    )
                                                    if (message.editVersion > 0) Text("Edited", color = NeaRerPalette.SignatureBlue, fontSize = 9.sp)
                                                }
                                                Box {
                                                    Text("More", color = NeaRerPalette.SignatureBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold,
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
                                                        if (!message.deletedForEveryone) DropdownMenuItem(
                                                            text = { Text(if (message.id in savedMessageIds) "Remove saved message" else "Save message") },
                                                            onClick = {
                                                                savedMessageIds = SavedChatMessagePolicy.toggle(savedMessageIds, message.id)
                                                                chatPreferences.edit().putStringSet("saved_messages", savedMessageIds).apply()
                                                                Toast.makeText(
                                                                    context,
                                                                    if (message.id in savedMessageIds) "Message saved" else "Removed from saved messages",
                                                                    Toast.LENGTH_SHORT
                                                                ).show()
                                                                expandedMessageActions = null
                                                            }
                                                        )
                                                        if (ChatDeletePolicy.canDeleteForEveryone(
                                                                message.outgoing, message.delivery, message.readAt, message.deletedForEveryone
                                                            )
                                                        ) {
                                                            DropdownMenuItem(
                                                                text = { Text("Delete for everyone") },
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
                                    if (message.reactions.isNotEmpty()) {
                                        val counts = message.reactions.values.groupingBy { it }.eachCount()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(0.88f),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            counts.forEach { (emoji, count) ->
                                                Surface(
                                                    color = NeaRerPalette.LightPanel,
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier.clickable {
                                                        onReactToMessage(message.id, emoji)
                                                    }
                                                ) {
                                                    Text("$emoji $count", color = NeaRerPalette.LightTextPrimary, fontSize = 11.sp,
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
                                                    color = NeaRerPalette.LightSurface,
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
                                placeholder = { Text("Write a message…", color = Muted, fontSize = 13.sp) },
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
                                modifier = Modifier.height(54.dp),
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

                    if (chatReady && directConversation) incomingTransferName?.let { incomingName ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Receiving $incomingName", color = White, fontSize = 11.sp)
                            Text(
                                "NOW  ${formatTransferRate(incomingRateBytesPerSecond)}   •   AVG  ${formatTransferRate(incomingAverageRateBytesPerSecond)}",
                                color = NeaRerPalette.Mint,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Peak ${formatTransferRate(incomingPeakRateBytesPerSecond)}", color = Muted, fontSize = 10.sp)
                            LinearProgressIndicator(
                                progress = { incomingProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = NeaRerPalette.Mint,
                                trackColor = NeaRerPalette.Border
                            )
                        }
                    }
                    if (chatReady && directConversation && outgoingTransferId != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("Sending file…", color = White, fontSize = 11.sp)
                            Text(
                                "NOW  ${formatTransferRate(outgoingRateBytesPerSecond)}   •   AVG  ${formatTransferRate(outgoingAverageRateBytesPerSecond)}",
                                color = Gold,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Peak ${formatTransferRate(outgoingPeakRateBytesPerSecond)}", color = Muted, fontSize = 10.sp)
                            LinearProgressIndicator(
                                progress = { outgoingProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = Gold,
                                trackColor = NeaRerPalette.Border
                            )
                            Button(
                                onClick = onCancelTransfer,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF633D4B), contentColor = White)
                            ) { Text("Cancel transfer") }
                        }
                    }

                    if (chatReady && directConversation) receivedFiles.take(3).forEach { fileItem ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable { onOpenFile(fileItem) },
                            shape = RoundedCornerShape(13.dp),
                            color = NeaRerPalette.Panel
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("↓", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text(fileItem.displayName, color = White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 9.dp))
                                if (fileItem.file.extension.lowercase() in setOf("m4a", "mp3", "aac", "ogg", "3gp")) {
                                    InlineVoiceNotePlayer(fileItem.file)
                                }
                                Text("Open", color = NeaRerPalette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (chatReady && directConversation && transferHistory.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("RECENT FILE ACTIVITY", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            transferHistory.take(3).forEach { record ->
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (record.direction == "Sent") "↑" else "↓", color = NeaRerPalette.Mint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Column(modifier = Modifier.weight(1f).padding(start = 9.dp)) {
                                        Text(record.fileName, color = White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${formatTransferBytes(record.bytes)} · ${record.status}", color = Muted, fontSize = 9.sp)
                                    }
                                    Text(record.timeLabel, color = Muted, fontSize = 9.sp)
                                }
                            }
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
                        ) { Text("Find people nearby", fontWeight = FontWeight.Bold) }
                        Text(connectionMessage, color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PremiumChatsInboxScreen(
    meshRecipients: List<MeshRecipient>,
    messages: List<ChatMessage>,
    onSelectConversation: (String) -> Unit,
    onFindNearby: () -> Unit
) {
    val latestMessages = messages
        .filter { it.conversationId.isNotBlank() }
        .groupBy { it.conversationId }
        .mapValues { (_, conversation) -> conversation.maxByOrNull { it.timestamp }!! }
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("nearer_chat_inbox", android.content.Context.MODE_PRIVATE) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var pinnedIds by remember { mutableStateOf(preferences.getStringSet("pinned_conversations", emptySet()).orEmpty()) }
    var archivedIds by remember { mutableStateOf(preferences.getStringSet("archived_conversations", emptySet()).orEmpty()) }
    val savedMessageIds = preferences.getStringSet("saved_messages", emptySet()).orEmpty()
    var expandedConversationActions by remember { mutableStateOf<String?>(null) }

    val conversationIds = ChatInboxPolicy.conversationIds(
        messages = messages,
        recipients = meshRecipients,
        query = searchQuery,
        filter = if (selectedFilter == "Archived" || selectedFilter == "Unread" || selectedFilter == "Saved") "All" else selectedFilter,
        pinnedIds = pinnedIds
    ).filter { id ->
        val isArchived = id in archivedIds
        val unread = ChatInboxStatePolicy.unreadCount(
            messages.filter { it.conversationId == id },
            preferences.getLong("read_through_$id", 0L)
        )
        when (selectedFilter) {
            "Archived" -> isArchived
            "Unread" -> !isArchived && unread > 0
            "Saved" -> !isArchived && SavedChatMessagePolicy.hasSavedMessage(id, messages, savedMessageIds)
            else -> !isArchived
        }
    }

    fun togglePinned(id: String) {
        pinnedIds = if (id in pinnedIds) pinnedIds - id else pinnedIds + id
        preferences.edit().putStringSet("pinned_conversations", pinnedIds).apply()
    }

    fun setArchived(id: String, archived: Boolean) {
        archivedIds = if (archived) archivedIds + id else archivedIds - id
        preferences.edit().putStringSet("archived_conversations", archivedIds).apply()
        expandedConversationActions = null
    }

    fun markConversationRead(id: String) {
        val newestTimestamp = messages.filter { it.conversationId == id }.maxOfOrNull { it.timestamp } ?: System.currentTimeMillis()
        preferences.edit().putLong("read_through_$id", newestTimestamp).apply()
    }

    fun markConversationUnread(id: String) {
        preferences.edit().putLong("read_through_$id", 0L).apply()
        expandedConversationActions = null
    }

    val cream = NeaRerPalette.LightCanvas
    val ink = NeaRerPalette.LightTextPrimary
    val mutedInk = NeaRerPalette.LightTextMuted
    val visiblePinnedIds = conversationIds.filter { it in pinnedIds }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = cream,
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // The selected Chats direction: navy title area, warm cream content.
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = NeaRerPalette.Midnight,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("NEARER", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                            Text("Chats", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onFindNearby),
                            color = NeaRerPalette.Gold,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("＋  New chat", color = NeaRerPalette.Midnight, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp))
                        }
                    }
                    Text("Your people, your conversations, all in one place.", color = NeaRerPalette.TextMuted, fontSize = 12.sp)
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(80) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Search chats") },
                    placeholder = { Text("Name, NeaRer ID or a message") },
                    shape = RoundedCornerShape(15.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    listOf("All", "Unread", "Saved", "Nearby", "Via others", "Offline", "Archived").forEach { filter ->
                        val selected = selectedFilter == filter
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable { selectedFilter = filter },
                            shape = RoundedCornerShape(20.dp),
                            color = if (selected) NeaRerPalette.Gold else NeaRerPalette.LightSurface,
                            border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, NeaRerPalette.Border.copy(alpha = 0.35f))
                        ) {
                            Text(
                                filter,
                                color = if (selected) NeaRerPalette.Midnight else mutedInk,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                if (visiblePinnedIds.isNotEmpty() && selectedFilter != "Archived") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("★", color = NeaRerPalette.SignatureGold, fontSize = 14.sp)
                            Text("PINNED CHATS", color = mutedInk, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            visiblePinnedIds.forEach { id ->
                                val recipient = meshRecipients.firstOrNull { it.peerId == id }
                                val latest = latestMessages[id]
                                val name = recipient?.displayName
                                    ?: latest?.conversationName?.takeIf { it.isNotBlank() }
                                    ?: "NeaRer ${id.takeLast(4)}"
                                Surface(
                                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable {
                                        markConversationRead(id)
                                        onSelectConversation(id)
                                    },
                                    color = NeaRerPalette.LightSurface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, NeaRerPalette.SignatureGold.copy(alpha = 0.65f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Surface(color = NeaRerPalette.Midnight, shape = CircleShape, modifier = Modifier.size(30.dp)) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(name.take(1).uppercase(), color = NeaRerPalette.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Text(name, color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(if (selectedFilter == "Archived") "ARCHIVED" else "MESSAGES", color = mutedInk, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Text("${conversationIds.size} ${if (conversationIds.size == 1) "chat" else "chats"}", color = mutedInk, fontSize = 11.sp)
                }

                if (conversationIds.isEmpty()) {
                    Surface(
                        color = NeaRerPalette.LightSurface,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 25.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Surface(color = NeaRerPalette.Midnight, shape = CircleShape, modifier = Modifier.size(58.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("N", color = NeaRerPalette.Gold, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                            Text(
                                when {
                                    selectedFilter == "Archived" -> "No archived chats"
                                    selectedFilter == "Unread" -> "You're all caught up"
                                    selectedFilter == "Saved" -> "No saved messages yet"
                                    searchQuery.isNotBlank() || selectedFilter != "All" -> "No matching chats"
                                    else -> "Your chats start here"
                                },
                                color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold
                            )
                            Text(
                                when {
                                    selectedFilter == "Archived" -> "Chats you archive will be kept here."
                                    selectedFilter == "Unread" -> "New messages will appear here when they arrive."
                                    selectedFilter == "Saved" -> "Save an important message from its message menu and it will appear here."
                                    searchQuery.isNotBlank() || selectedFilter != "All" -> "Try another name or message, or clear your search."
                                    else -> "Find someone nearby or start with a NeaRer ID. Your saved chats stay on this phone."
                                },
                                color = mutedInk, fontSize = 12.sp, lineHeight = 18.sp
                            )
                            if (searchQuery.isNotBlank() || selectedFilter != "All") {
                                Text(
                                    "Clear search and filters",
                                    color = NeaRerPalette.SignatureBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        searchQuery = ""
                                        selectedFilter = "All"
                                    }.padding(8.dp)
                                )
                            } else {
                                Button(
                                    onClick = onFindNearby,
                                    shape = RoundedCornerShape(13.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                                ) { Text("Find people", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        conversationIds.forEach { id ->
                            val recipient = meshRecipients.firstOrNull { it.peerId == id }
                            val latest = latestMessages[id]
                            val displayName = recipient?.displayName
                                ?: latest?.conversationName?.takeIf { it.isNotBlank() }
                                ?: "NeaRer ${id.takeLast(4)}"
                            val unreadCount = ChatInboxStatePolicy.unreadCount(
                                messages.filter { it.conversationId == id },
                                preferences.getLong("read_through_$id", 0L)
                            )
                            val status = when {
                                recipient?.isDirect == true -> "Nearby"
                                recipient != null -> "Via others"
                                else -> "Not connected"
                            }
                            val preview = latest?.body?.takeIf { it.isNotBlank() }
                                ?: if (recipient != null) "You can message this person nearby." else "Your saved conversation is here."
                            Surface(
                                color = NeaRerPalette.LightSurface,
                                shape = RoundedCornerShape(17.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    markConversationRead(id)
                                    onSelectConversation(id)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                                ) {
                                    Surface(color = NeaRerPalette.Midnight, shape = CircleShape, modifier = Modifier.size(48.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(displayName.take(1).uppercase(), color = NeaRerPalette.Gold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Text(displayName, color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                            if (id in pinnedIds) Text("★", color = NeaRerPalette.SignatureGold, fontSize = 12.sp)
                                        }
                                        Text(preview, color = mutedInk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(status, color = if (recipient != null) NeaRerPalette.SignatureBlue else mutedInk, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(
                                            latest?.timestamp?.let { java.text.SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(it)) }.orEmpty(),
                                            color = mutedInk,
                                            fontSize = 10.sp
                                        )
                                        if (unreadCount > 0) {
                                            Surface(color = NeaRerPalette.Gold, shape = CircleShape, modifier = Modifier.size(23.dp)) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(if (unreadCount > 99) "99+" else unreadCount.toString(), color = NeaRerPalette.Midnight, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                                                }
                                            }
                                        }
                                        Box {
                                            Text("⋮", color = mutedInk, fontSize = 20.sp,
                                                modifier = Modifier.clickable { expandedConversationActions = id }.padding(horizontal = 5.dp))
                                            DropdownMenu(
                                                expanded = expandedConversationActions == id,
                                                onDismissRequest = { expandedConversationActions = null }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text(if (id in archivedIds) "Unarchive chat" else "Archive chat") },
                                                    onClick = { setArchived(id, id !in archivedIds) }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(if (unreadCount > 0) "Mark as read" else "Mark as unread") },
                                                    onClick = {
                                                        if (unreadCount > 0) markConversationRead(id) else markConversationUnread(id)
                                                        expandedConversationActions = null
                                                    }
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

                Text(
                    "Your saved chats stay here when you're offline. Messages send when a supported connection is ready.",
                    color = mutedInk,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}