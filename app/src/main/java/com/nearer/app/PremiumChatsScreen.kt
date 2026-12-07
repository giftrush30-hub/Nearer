package com.nearer.app

import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    groups: List<CommunityGroup>,
    groupMessages: List<CommunityChatMessage>,
    communityTools: List<CommunityGroupTool>,
    pendingCommunityInvites: List<PendingCommunityInvite>,
    selectedGroupCode: String?,
    communityNotice: String,
    localPeerId: String,
    profileAbout: String = "",
    profileVisibility: ChatPrivacyPolicy.ProfileVisibility = ChatPrivacyPolicy.ProfileVisibility(),
    onSaveProfileAbout: (String) -> Boolean = { false },
    onSaveProfileVisibility: (ChatPrivacyPolicy.ProfileVisibility) -> Boolean = { false },
    onRemoveGroupMember: (String, String) -> Unit,
    onChangeGroupAdminRole: (String, String, Boolean) -> Unit,
    onInviteGroupMember: (String, String) -> Unit,
    onAcceptCommunityInvite: (String) -> Unit,
    onDeclineCommunityInvite: (String) -> Unit,
    onCreateCommunityPoll: (String, String, String) -> Unit,
    onCreateCommunityEvent: (String, String, Long) -> Unit,
    onVoteCommunityPoll: (String, String, Int) -> Unit,
    onRsvpCommunityEvent: (String, String, String) -> Unit,
    onCloseCommunityTool: (String, String) -> Unit,
    onModerateGroupMessage: (String, String) -> Unit,
    onCreateGroup: (String) -> Unit,
    onJoinGroup: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onSendGroupMessage: (String) -> Unit,
    onBroadcast: (String) -> Unit,
    onMarkGroupRead: (String) -> Unit,
    connectionEpoch: Int,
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
    onChooseFiles: (Array<String>) -> Unit,
    onSendFiles: (List<Uri>) -> Unit,
    onSendVoiceNote: (Uri) -> Unit,
    receivedFiles: List<ReceivedFile>,
    sentMedia: List<SentMediaEntry>,
    onOpenSentMedia: (SentMediaEntry) -> Unit,
    onOpenFile: (ReceivedFile) -> Unit,
    transferHistory: List<NearbyTransferRecord>,
    outgoingTransferId: String?,
    outgoingProgress: Float,
    incomingTransferName: String?,
    incomingProgress: Float,
    onCancelTransfer: () -> Unit,
    transferPaused: Boolean = false,
    canPauseTransfer: Boolean = false,
    canResumeTransfer: Boolean = false,
    onPauseTransfer: () -> Unit = {},
    onResumeTransfer: () -> Unit = {}
) {
    var mediaConversationId by remember { mutableStateOf<String?>(null) }
    fun formatTransferRate(bytesPerSecond: Long): String {
        val safeRate = bytesPerSecond.coerceAtLeast(0L)
        return when {
            safeRate >= 1_000_000L -> String.format(Locale.US, "%.1f MB/s", safeRate / 1_000_000.0)
            safeRate >= 1_000L -> String.format(Locale.US, "%.0f KB/s", safeRate / 1_000.0)
            else -> "0 KB/s"
        }
    }

    if (selectedMeshRecipientId == null) {
        PremiumChatsInboxScreen(
            meshRecipients = meshRecipients,
            messages = messages,
            localPeerId = localPeerId,
            profileAbout = profileAbout,
            profileVisibility = profileVisibility,
            onSaveProfileAbout = onSaveProfileAbout,
            onSaveProfileVisibility = onSaveProfileVisibility,
            onRemoveGroupMember = onRemoveGroupMember,
            onChangeGroupAdminRole = onChangeGroupAdminRole,
            onInviteGroupMember = onInviteGroupMember,
            onAcceptCommunityInvite = onAcceptCommunityInvite,
            onDeclineCommunityInvite = onDeclineCommunityInvite,
            onCreateCommunityPoll = onCreateCommunityPoll,
            onCreateCommunityEvent = onCreateCommunityEvent,
            onVoteCommunityPoll = onVoteCommunityPoll,
            onRsvpCommunityEvent = onRsvpCommunityEvent,
            onCloseCommunityTool = onCloseCommunityTool,
            onModerateGroupMessage = onModerateGroupMessage,
            groups = groups,
            groupMessages = groupMessages,
            communityTools = communityTools,
            pendingCommunityInvites = pendingCommunityInvites,
            selectedGroupCode = selectedGroupCode,
            communityNotice = communityNotice,
            onCreateGroup = onCreateGroup,
            onJoinGroup = onJoinGroup,
            onSelectGroup = onSelectGroup,
            onSendGroupMessage = onSendGroupMessage,
            onBroadcast = onBroadcast,
            onMarkGroupRead = onMarkGroupRead,
            isChatVisible = isChatVisible,
            connectionEpoch = connectionEpoch,
            readReceiptsEnabled = readReceiptsEnabled,
            chatNotice = chatNotice,
            onSelectConversation = onSelectMeshRecipient,
            onFindNearby = onFindNearby,
            receivedFiles = receivedFiles,
            sentMedia = sentMedia,
            onOpenSentMedia = onOpenSentMedia,
            transferHistory = transferHistory,
            onOpenFile = onOpenFile
        )
        return
    }

    if (mediaConversationId != null && mediaConversationId == selectedMeshRecipientId) {
        PremiumSharedMediaScreen(
            files = receivedFiles,
            sentMedia = sentMedia,
            conversations = meshRecipients,
            transferHistory = transferHistory,
            onBack = { mediaConversationId = null },
            onOpenFile = onOpenFile,
            onOpenSentMedia = onOpenSentMedia,
            initialConversationId = selectedMeshRecipientId
        )
        return
    }

    LaunchedEffect(selectedMeshRecipientId, chatReady, messages.size, isChatVisible) {
        if (isChatVisible && (chatReady || selectedMeshRecipientId != null)) {
            onMarkConversationRead(selectedMeshRecipientId)
        }
    }
    val context = LocalContext.current
    val chatPreferences = remember(context) { context.getSharedPreferences("nearer_chat_inbox", Context.MODE_PRIVATE) }
    var remoteAbout by remember(selectedMeshRecipientId) { mutableStateOf("") }
    var remoteProfileName by remember(selectedMeshRecipientId) { mutableStateOf("") }
    var remotePhotoBitmap by remember(selectedMeshRecipientId) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(selectedMeshRecipientId, chatNotice) {
        val peer = selectedMeshRecipientId
        if (peer == null) {
            remoteAbout = ""
            remoteProfileName = ""
            remotePhotoBitmap = null
        } else {
            val peerKey = ChatPrivacyPolicy.normalizePeerId(peer) ?: peer
            remoteAbout = chatPreferences.getString("profile_about_$peerKey", "").orEmpty()
            remoteProfileName = chatPreferences.getString("profile_name_$peerKey", "").orEmpty()
            val path = chatPreferences.getString("profile_photo_$peerKey", null)
            val bitmap = withContext(Dispatchers.IO) { path?.let { BitmapFactory.decodeFile(it) } }
            remotePhotoBitmap = bitmap?.asImageBitmap()
        }
    }
    var shareTyping by remember { mutableStateOf(chatPreferences.getBoolean("share_typing_indicators", true)) }
    var mutedConversationIds by remember(selectedMeshRecipientId) { mutableStateOf(chatPreferences.getStringSet("muted_conversations", emptySet()).orEmpty()) }
    var blockedPeerIds by remember(selectedMeshRecipientId) { mutableStateOf(chatPreferences.getStringSet("blocked_peer_ids", emptySet()).orEmpty()) }
    var typingSignalActive by remember(selectedMeshRecipientId) { mutableStateOf(false) }
    val latestShareTyping = androidx.compose.runtime.rememberUpdatedState(shareTyping)
    val latestChatVisibility = androidx.compose.runtime.rememberUpdatedState(isChatVisible)
    val latestChatReady = androidx.compose.runtime.rememberUpdatedState(chatReady)
    LaunchedEffect(draft, selectedMeshRecipientId, shareTyping) {
        if (!latestShareTyping.value || draft.isBlank() || !latestChatReady.value || !latestChatVisibility.value) {
            if (typingSignalActive) {
                onTyping(false)
                typingSignalActive = false
            }
        } else {
            delay(300)
            if (!latestShareTyping.value || !latestChatVisibility.value || !latestChatReady.value) return@LaunchedEffect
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

    var attachmentMenuExpanded by remember { mutableStateOf(false) }
    var showInstalledAppPicker by remember { mutableStateOf(false) }
    var appSearchQuery by remember { mutableStateOf("") }
    val appPickerScope = rememberCoroutineScope()
    val installedApps = remember(context) { AndroidFileCatalog.installedApps(context) }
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
    var pendingForwardMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var savedMessageIds by remember(selectedMeshRecipientId) {
        mutableStateOf(chatPreferences.getStringSet("saved_messages", emptySet()).orEmpty())
    }
    if (showInstalledAppPicker) {
        val filteredApps = installedApps.filter { it.name.contains(appSearchQuery, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { showInstalledAppPicker = false },
            title = { Text("Choose an app") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("NeaRer packages the selected app's APK parts for sharing. Private app data and accounts are not included.", color = NeaRerPalette.LightTextMuted, fontSize = 12.sp)
                    OutlinedTextField(value = appSearchQuery, onValueChange = { appSearchQuery = it },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Find an app") })
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(300.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(filteredApps, key = { it.id }) { app ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    showInstalledAppPicker = false
                                    Toast.makeText(context, "Preparing ${app.name}…", Toast.LENGTH_SHORT).show()
                                    appPickerScope.launch {
                                        val result = runCatching {
                                            withContext(Dispatchers.IO) { AndroidFileCatalog.exportAppBundle(context, app) }
                                        }
                                        result.onSuccess { bundle ->
                                            bundle.uri?.let { uri ->
                                                onSendFiles(listOf(uri))
                                                Toast.makeText(context, "${app.name} is ready to send.", Toast.LENGTH_SHORT).show()
                                            } ?: Toast.makeText(context, "Could not prepare this app.", Toast.LENGTH_LONG).show()
                                        }.onFailure { error ->
                                            Toast.makeText(context, "Could not prepare ${app.name}: ${error.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                color = NeaRerPalette.LightSurface,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(app.name, color = NeaRerPalette.LightTextPrimary, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.fillMaxWidth().padding(12.dp))
                            }
                        }
                    }
                    if (filteredApps.isEmpty()) Text("No matching installed apps.", color = NeaRerPalette.LightTextMuted, fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showInstalledAppPicker = false }) { Text("Close") } }
        )
    }

    pendingForwardMessage?.let { source ->
        AlertDialog(
            onDismissRequest = { pendingForwardMessage = null },
            title = { Text("Forward to…") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(source.body, color = NeaRerPalette.LightTextMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text("Choose a saved NeaRer conversation. The message will be prepared for you to review before sending.", color = NeaRerPalette.LightTextMuted, fontSize = 12.sp)
                    meshRecipients.filter { it.peerId != source.conversationId && !BlockedPeerPolicy.isBlocked(it.peerId, blockedPeerIds) }.forEach { recipient ->
                        Surface(
                            color = NeaRerPalette.LightPanel,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().clickable {
                                val draft = ChatForwardPolicy.create(
                                    source = source,
                                    targetConversationId = recipient.peerId,
                                    now = System.currentTimeMillis()
                                )
                                if (draft != null) {
                                    onSelectMeshRecipient(recipient.peerId)
                                    onDraftChange(draft.body)
                                    Toast.makeText(context, "Forward ready. Review it and tap Send.", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "This message cannot be forwarded.", Toast.LENGTH_SHORT).show()
                                }
                                pendingForwardMessage = null
                            }
                        ) {
                            Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(recipient.displayName, color = NeaRerPalette.LightTextPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(if (recipient.isDirect) "Nearby" else "Via helpers", color = NeaRerPalette.SignatureBlue, fontSize = 10.sp)
                            }
                        }
                    }
                    if (meshRecipients.none { it.peerId != source.conversationId }) {
                        Text("No other saved conversation is available yet.", color = NeaRerPalette.LightTextMuted, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pendingForwardMessage = null }) { Text("Close") } }
        )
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
    val selectedPeerBlocked = BlockedPeerPolicy.isBlocked(selectedMeshRecipientId, blockedPeerIds)
    val selectedRecipientUnavailable = selectedMeshRecipientId != null && selectedRecipient == null
    val chatAvailable = selectedRecipient != null || (selectedMeshRecipientId == null && chatReady)
    val activeName = remoteProfileName.takeIf { it.isNotBlank() }
        ?: selectedRecipient?.displayName
        ?: selectedMeshRecipientId?.let { "NeaRer ${it.takeLast(4)}" }
        ?: connectedDeviceName
    val visibleMessages = selectedMeshRecipientId?.let { conversationId ->
        messages.filter { it.conversationId == conversationId }
    } ?: messages
    val filteredMessages = ChatConversationSearchPolicy.filter(visibleMessages, conversationSearchQuery)
    // File transfer still uses the single active direct endpoint. Never offer it
    // when another direct peer is selected or when the selected peer is remote.
    val directConversation = chatReady && !selectedPeerBlocked && (
        selectedRecipient == null || selectedRecipient.peerId == connectedPeerStableId
    )

    Column(
        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                if (remotePhotoBitmap != null) {
                    Image(bitmap = remotePhotoBitmap!!, contentDescription = "Contact profile photo",
                        modifier = Modifier.size(36.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                } else {
                    Surface(color = NeaRerPalette.Gold, shape = CircleShape, modifier = Modifier.size(36.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(activeName?.take(1)?.uppercase().orEmpty(), color = NeaRerPalette.Midnight, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(activeName ?: "Your nearby circle", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            selectedPeerBlocked -> "Blocked on this phone"
                            selectedRecipientUnavailable -> "Not connected"
                            selectedRecipient?.isDirect == true -> "Nearby"
                            selectedRecipient != null -> "Reachable through trusted nearby people"
                            chatReady -> "Connected"
                            else -> "Not connected"
                        },
                        color = if (selectedPeerBlocked) Color(0xFFE6A0A0) else if (chatAvailable) NeaRerPalette.Mint else NeaRerPalette.TextMuted,
                        fontSize = 11.sp
                    )
                    if (remoteAbout.isNotBlank()) {
                        Text(remoteAbout, color = NeaRerPalette.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                TextButton(onClick = { mediaConversationId = selectedMeshRecipientId }) {
                    Text("Media", color = NeaRerPalette.Gold, fontSize = 11.sp)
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
                            text = { Text(if (shareTyping) "Stop sharing typing status" else "Share typing status") },
                            onClick = {
                                shareTyping = !shareTyping
                                chatPreferences.edit().putBoolean("share_typing_indicators", shareTyping).apply()
                                if (!shareTyping && typingSignalActive) {
                                    onTyping(false)
                                    typingSignalActive = false
                                }
                                chatHeaderMenuExpanded = false
                            }
                        )
                        if (selectedMeshRecipientId != null) {
                            DropdownMenuItem(
                                text = { Text(if (ChatMutePolicy.isMuted(selectedMeshRecipientId, mutedConversationIds)) "Unmute this chat" else "Mute this chat") },
                                onClick = {
                                    mutedConversationIds = ChatMutePolicy.toggle(mutedConversationIds, selectedMeshRecipientId)
                                    chatPreferences.edit().putStringSet("muted_conversations", mutedConversationIds).apply()
                                    chatHeaderMenuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (BlockedPeerPolicy.isBlocked(selectedMeshRecipientId, blockedPeerIds)) "Unblock this person" else "Block this person") },
                                onClick = {
                                    blockedPeerIds = if (BlockedPeerPolicy.isBlocked(selectedMeshRecipientId, blockedPeerIds)) {
                                        BlockedPeerPolicy.remove(selectedMeshRecipientId, blockedPeerIds)
                                    } else {
                                        BlockedPeerPolicy.add(selectedMeshRecipientId, blockedPeerIds)
                                    }
                                    chatPreferences.edit().putStringSet("blocked_peer_ids", blockedPeerIds).apply()
                                    chatHeaderMenuExpanded = false
                                    Toast.makeText(context, if (BlockedPeerPolicy.isBlocked(selectedMeshRecipientId, blockedPeerIds)) "Person blocked on this phone." else "Person unblocked.", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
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
            modifier = Modifier.fillMaxWidth().weight(1f),
            shape = RoundedCornerShape(24.dp),
            color = Panel
        ) {
            Column(
                modifier = Modifier.fillMaxHeight().padding(16.dp),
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
                        Surface(modifier = Modifier.fillMaxWidth().weight(1f), shape = RoundedCornerShape(18.dp), color = NeaRerPalette.LightPanel) {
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
                            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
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
                                                            message.deletedForEveryone && message.outgoing && message.deleteAcknowledgedAt <= 0L -> "Delete pending"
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
                                                            text = { Text("Forward") },
                                                            onClick = {
                                                                pendingForwardMessage = message
                                                                expandedMessageActions = null
                                                            }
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
                            Box(modifier = Modifier.weight(1f)) {
                                Button(
                                    onClick = { attachmentMenuExpanded = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.RaisedPanel, contentColor = White)
                                ) { Text("＋ Attach", fontSize = 12.sp) }
                                DropdownMenu(
                                    expanded = attachmentMenuExpanded,
                                    onDismissRequest = { attachmentMenuExpanded = false }
                                ) {
                                    listOf(
                                        "Photos" to arrayOf("image/*"),
                                        "Videos" to arrayOf("video/*"),
                                        "Documents" to arrayOf("application/pdf", "text/*", "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
                                        "Music and audio" to arrayOf("audio/*"),
                                        "Other files" to arrayOf("*/*")
                                    ).forEach { (label, mimeTypes) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                attachmentMenuExpanded = false
                                                onChooseFiles(mimeTypes)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Apps") },
                                        onClick = {
                                            attachmentMenuExpanded = false
                                            appSearchQuery = ""
                                            showInstalledAppPicker = true
                                        }
                                    )
                                }
                            }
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
                            if (transferPaused) {
                                Text("Paused safely. Your saved progress is kept.", color = NeaRerPalette.Gold, fontSize = 10.sp)
                            }
                            if (canPauseTransfer || canResumeTransfer) {
                                Button(
                                    onClick = if (canResumeTransfer) onResumeTransfer else onPauseTransfer,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (canResumeTransfer) Gold else NeaRerPalette.Midnight,
                                        contentColor = if (canResumeTransfer) NeaRerPalette.Midnight else White
                                    )
                                ) { Text(if (canResumeTransfer) "Continue transfer" else "Pause transfer") }
                            }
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
                                ReceivedMediaPreview(fileItem.file)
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
private fun ReceivedMediaPreview(file: java.io.File) {
    val extension = file.extension.lowercase(Locale.ROOT)
    val isImage = extension in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
    val fallback = when (extension) {
        "mp4", "m4v", "3gp", "mkv", "webm", "mov" -> "▶"
        "mp3", "m4a", "aac", "ogg", "wav", "flac" -> "♫"
        else -> "▤"
    }
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = file.absolutePath) {
        value = if (isImage && file.isFile) withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    null
                } else {
                    var sampleSize = 1
                    while (bounds.outWidth / sampleSize > 256 || bounds.outHeight / sampleSize > 256) {
                        sampleSize *= 2
                    }
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    BitmapFactory.decodeFile(file.absolutePath, options)
                }
            }.getOrNull()
        } else null
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Preview of " + file.name,
            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(9.dp)),
            contentScale = ContentScale.Crop
        )
    } else {
        Surface(
            modifier = Modifier.size(54.dp),
            shape = RoundedCornerShape(9.dp),
            color = NeaRerPalette.RaisedPanel
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(fallback, color = Gold, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PremiumChatsInboxScreen(
    meshRecipients: List<MeshRecipient>,
    messages: List<ChatMessage>,
    localPeerId: String,
    profileAbout: String,
    profileVisibility: ChatPrivacyPolicy.ProfileVisibility,
    onSaveProfileAbout: (String) -> Boolean,
    onSaveProfileVisibility: (ChatPrivacyPolicy.ProfileVisibility) -> Boolean,
    onRemoveGroupMember: (String, String) -> Unit,
    onChangeGroupAdminRole: (String, String, Boolean) -> Unit,
    onInviteGroupMember: (String, String) -> Unit,
    onAcceptCommunityInvite: (String) -> Unit,
    onDeclineCommunityInvite: (String) -> Unit,
    onCreateCommunityPoll: (String, String, String) -> Unit,
    onCreateCommunityEvent: (String, String, Long) -> Unit,
    onVoteCommunityPoll: (String, String, Int) -> Unit,
    onRsvpCommunityEvent: (String, String, String) -> Unit,
    onCloseCommunityTool: (String, String) -> Unit,
    onModerateGroupMessage: (String, String) -> Unit,
    groups: List<CommunityGroup>,
    groupMessages: List<CommunityChatMessage>,
    communityTools: List<CommunityGroupTool>,
    pendingCommunityInvites: List<PendingCommunityInvite>,
    selectedGroupCode: String?,
    communityNotice: String,
    onCreateGroup: (String) -> Unit,
    onJoinGroup: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onSendGroupMessage: (String) -> Unit,
    onBroadcast: (String) -> Unit,
    onMarkGroupRead: (String) -> Unit,
    isChatVisible: Boolean,
    connectionEpoch: Int,
    readReceiptsEnabled: Boolean,
    chatNotice: String,
    onSelectConversation: (String) -> Unit,
    onFindNearby: () -> Unit,
    receivedFiles: List<ReceivedFile>,
    sentMedia: List<SentMediaEntry>,
    onOpenSentMedia: (SentMediaEntry) -> Unit,
    transferHistory: List<NearbyTransferRecord>,
    onOpenFile: (ReceivedFile) -> Unit
) {
    val latestMessages = messages
        .filter { it.conversationId.isNotBlank() }
        .groupBy { it.conversationId }
        .mapValues { (_, conversation) -> conversation.maxByOrNull { it.timestamp }!! }
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("nearer_chat_inbox", android.content.Context.MODE_PRIVATE) }
    var contactRequests by remember { mutableStateOf(ChatContactRequestStore.pending(context)) }
    var showContactRequests by remember { mutableStateOf(false) }
    var showPrivacySettings by remember { mutableStateOf(false) }
    var showSharedMedia by remember { mutableStateOf(false) }
    LaunchedEffect(chatNotice, showContactRequests) {
        contactRequests = ChatContactRequestStore.pending(context)
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var pinnedIds by remember { mutableStateOf(preferences.getStringSet("pinned_conversations", emptySet()).orEmpty()) }
    var archivedIds by remember { mutableStateOf(preferences.getStringSet("archived_conversations", emptySet()).orEmpty()) }
    var favouriteIds by remember { mutableStateOf(preferences.getStringSet("favourite_conversations", emptySet()).orEmpty()) }
    var savedMessageIds by remember { mutableStateOf(preferences.getStringSet("saved_messages", emptySet()).orEmpty()) }
    var showSavedMessages by remember { mutableStateOf(false) }
    var expandedConversationActions by remember { mutableStateOf<String?>(null) }
    var activeInboxTab by remember { mutableStateOf("Messages") }

    val conversationIds = ChatInboxPolicy.conversationIds(
        messages = messages,
        recipients = meshRecipients,
        query = searchQuery,
        filter = if (selectedFilter in setOf("Archived", "Unread", "Favourites")) "All" else selectedFilter,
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
            "Favourites" -> !isArchived && ChatFavouritePolicy.isFavourite(id, favouriteIds)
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

    fun toggleFavourite(id: String) {
        favouriteIds = ChatFavouritePolicy.toggle(favouriteIds, id)
        preferences.edit().putStringSet("favourite_conversations", favouriteIds).apply()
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

    if (showSharedMedia) {
        PremiumSharedMediaScreen(
            files = receivedFiles,
            sentMedia = sentMedia,
            conversations = meshRecipients,
            transferHistory = transferHistory,
            onBack = { showSharedMedia = false },
            onOpenFile = onOpenFile,
            onOpenSentMedia = onOpenSentMedia
        )
        return
    }

    if (showPrivacySettings) {
        PremiumChatPrivacySettingsScreen(
            onBack = { showPrivacySettings = false },
            onSaved = { showPrivacySettings = false },
            initialAbout = profileAbout,
            initialVisibility = profileVisibility,
            onSaveAbout = onSaveProfileAbout,
            onSaveVisibility = onSaveProfileVisibility
        )
        return
    }

    if (showContactRequests) {
        val activity = context as? MainActivity
        PremiumContactRequestsScreen(
            requests = contactRequests,
            onBack = { showContactRequests = false },
            onAccept = { peerId ->
                activity?.acceptChatContactRequest(peerId)
                contactRequests = ChatContactRequestStore.pending(context)
            },
            onDecline = { peerId ->
                activity?.declineChatContactRequest(peerId)
                contactRequests = ChatContactRequestStore.pending(context)
            },
            onBlock = { peerId ->
                activity?.blockChatContactRequest(peerId)
                contactRequests = ChatContactRequestStore.pending(context)
            },
            onReport = { peerId, reason ->
                val saved = ChatReportStore.submit(context, peerId, reason)
                Toast.makeText(
                    context,
                    if (saved) "Report saved on this phone. Block the person too if you do not want more messages."
                    else "Could not save this report.",
                    Toast.LENGTH_LONG
                ).show()
            }
        )
        return
    }

    if (activeInboxTab == "Groups") {
        PremiumChatsGroupsScreen(
            groups = groups,
            messages = groupMessages,
            tools = communityTools,
            pendingInvites = pendingCommunityInvites,
            meshRecipients = meshRecipients,
            selectedGroupCode = selectedGroupCode,
            notice = communityNotice,
            localPeerId = localPeerId,
            onRemoveGroupMember = onRemoveGroupMember,
            onChangeGroupAdminRole = onChangeGroupAdminRole,
            onInviteGroupMember = onInviteGroupMember,
            onAcceptInvite = onAcceptCommunityInvite,
            onDeclineInvite = onDeclineCommunityInvite,
            onCreatePoll = onCreateCommunityPoll,
            onCreateEvent = onCreateCommunityEvent,
            onVotePoll = onVoteCommunityPoll,
            onRsvpEvent = onRsvpCommunityEvent,
            onCloseTool = onCloseCommunityTool,
            onModerateMessage = onModerateGroupMessage,
            onCreateGroup = onCreateGroup,
            onJoinGroup = onJoinGroup,
            onSelectGroup = onSelectGroup,
            onSendGroupMessage = onSendGroupMessage,
            onBroadcast = onBroadcast,
            onMarkGroupRead = onMarkGroupRead,
            isChatVisible = isChatVisible,
            connectionEpoch = connectionEpoch,
            readReceiptsEnabled = readReceiptsEnabled,
            onBackToMessages = { activeInboxTab = "Messages" }
        )
        return
    }

    if (showSavedMessages) {
        PremiumSavedMessagesScreen(
            messages = messages,
            meshRecipients = meshRecipients,
            savedMessageIds = savedMessageIds,
            onBack = { showSavedMessages = false },
            onOpenConversation = { conversationId ->
                showSavedMessages = false
                markConversationRead(conversationId)
                onSelectConversation(conversationId)
            },
            onRemoveSaved = { messageId ->
                savedMessageIds = SavedChatMessagePolicy.toggle(savedMessageIds, messageId)
                preferences.edit().putStringSet("saved_messages", savedMessageIds).apply()
            }
        )
        return
    }

    val cream = NeaRerPalette.LightCanvas
    val ink = NeaRerPalette.LightTextPrimary
    val mutedInk = NeaRerPalette.LightTextMuted
    val visiblePinnedIds = conversationIds.filter { it in pinnedIds }

    Surface(
        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
        color = cream,
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(bottom = 12.dp),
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
                modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = NeaRerPalette.LightSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("◎", color = NeaRerPalette.SignatureBlue, fontSize = 22.sp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Online Mode", color = NeaRerPalette.LightTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Chat with people anywhere using the internet.", color = NeaRerPalette.LightTextMuted, fontSize = 11.sp)
                        }
                        Surface(color = NeaRerPalette.Midnight, shape = RoundedCornerShape(20.dp)) {
                            Text("COMING SOON", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Messages", "Groups").forEach { tab ->
                        val selected = activeInboxTab == tab
                        Surface(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(13.dp)).clickable { activeInboxTab = tab },
                            color = if (selected) NeaRerPalette.Midnight else NeaRerPalette.LightSurface,
                            shape = RoundedCornerShape(13.dp)
                        ) {
                            Text(
                                tab,
                                color = if (selected) NeaRerPalette.Gold else NeaRerPalette.LightTextMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(vertical = 11.dp)
                            )
                        }
                    }
                }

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
                    listOf("All", "Unread", "Favourites", "Nearby", "Via others", "Offline", "Archived").forEach { filter ->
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

                Surface(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable { showSavedMessages = true },
                    color = NeaRerPalette.LightSurface,
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Saved messages", color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Keep important messages together on this phone", color = mutedInk, fontSize = 10.sp)
                        }
                        Text(savedMessageIds.size.toString(), color = NeaRerPalette.SignatureBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("›", color = NeaRerPalette.SignatureBlue, fontSize = 21.sp)
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable { showSharedMedia = true },
                    color = NeaRerPalette.LightSurface,
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Shared media and files", color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Open files saved on this phone", color = mutedInk, fontSize = 10.sp)
                        }
                        Text(receivedFiles.size.toString(), color = NeaRerPalette.SignatureBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("›", color = NeaRerPalette.SignatureBlue, fontSize = 21.sp)
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable { showPrivacySettings = true },
                    color = NeaRerPalette.LightSurface,
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Privacy and message expiry", color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Choose who can see your profile and when new messages expire", color = mutedInk, fontSize = 10.sp)
                        }
                        Text("›", color = NeaRerPalette.SignatureBlue, fontSize = 21.sp)
                    }
                }

                if (contactRequests.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable { showContactRequests = true },
                        color = NeaRerPalette.LightSurface,
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Contact requests", color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("Review messages from people not in your People list", color = mutedInk, fontSize = 10.sp)
                            }
                            Text(contactRequests.size.toString(), color = NeaRerPalette.SignatureBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("›", color = NeaRerPalette.SignatureBlue, fontSize = 21.sp)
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
                                    selectedFilter == "Favourites" -> "No favourite chats yet"
                                    searchQuery.isNotBlank() || selectedFilter != "All" -> "No matching chats"
                                    else -> "Your chats start here"
                                },
                                color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold
                            )
                            Text(
                                when {
                                    selectedFilter == "Archived" -> "Chats you archive will be kept here."
                                    selectedFilter == "Unread" -> "New messages will appear here when they arrive."
                                    selectedFilter == "Favourites" -> "Mark a chat as a favourite from its menu and it will appear here."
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
                                             if (ChatFavouritePolicy.isFavourite(id, favouriteIds)) Text("♥", color = NeaRerPalette.SignatureGold, fontSize = 12.sp)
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
                                                    text = { Text(if (ChatFavouritePolicy.isFavourite(id, favouriteIds)) "Remove from favourites" else "Add to favourites") },
                                                     onClick = { toggleFavourite(id) }
                                                 )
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

@Composable
private fun PremiumChatsGroupsScreen(
    groups: List<CommunityGroup>,
    messages: List<CommunityChatMessage>,
    tools: List<CommunityGroupTool>,
    pendingInvites: List<PendingCommunityInvite>,
    meshRecipients: List<MeshRecipient>,
    selectedGroupCode: String?,
    notice: String,
    localPeerId: String,
    onRemoveGroupMember: (String, String) -> Unit,
    onChangeGroupAdminRole: (String, String, Boolean) -> Unit,
    onInviteGroupMember: (String, String) -> Unit,
    onAcceptInvite: (String) -> Unit,
    onDeclineInvite: (String) -> Unit,
    onCreatePoll: (String, String, String) -> Unit,
    onCreateEvent: (String, String, Long) -> Unit,
    onVotePoll: (String, String, Int) -> Unit,
    onRsvpEvent: (String, String, String) -> Unit,
    onCloseTool: (String, String) -> Unit,
    onModerateMessage: (String, String) -> Unit,
    onCreateGroup: (String) -> Unit,
    onJoinGroup: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onSendGroupMessage: (String) -> Unit,
    onBroadcast: (String) -> Unit,
    onMarkGroupRead: (String) -> Unit,
    isChatVisible: Boolean,
    connectionEpoch: Int,
    readReceiptsEnabled: Boolean,
    onBackToMessages: () -> Unit
) {
    val context = LocalContext.current
    val groupPreferences = remember(context) { context.getSharedPreferences("nearer_chat_inbox", Context.MODE_PRIVATE) }
    var mutedGroupIds by remember(selectedGroupCode) {
        mutableStateOf(groupPreferences.getStringSet("muted_conversations", emptySet()).orEmpty())
    }
    var groupName by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }
    var messageDraft by remember(selectedGroupCode) { mutableStateOf("") }
    var broadcastDraft by remember { mutableStateOf("") }
    var groupSearchQuery by remember(selectedGroupCode) { mutableStateOf("") }
    var showPollDialog by remember { mutableStateOf(false) }
    var showEventDialog by remember { mutableStateOf(false) }
    var inviteMenuExpanded by remember { mutableStateOf(false) }
    var pollTitle by remember { mutableStateOf("") }
    var pollOptionsDraft by remember { mutableStateOf("") }
    var eventTitle by remember { mutableStateOf("") }
    var eventStartsAt by remember { mutableStateOf(System.currentTimeMillis() + 24L * 60L * 60L * 1000L) }
    val selected = groups.firstOrNull { it.code == selectedGroupCode }

    LaunchedEffect(selectedGroupCode, messages.size, selected?.memberPeerIds, isChatVisible, connectionEpoch, readReceiptsEnabled) {
        if (isChatVisible && readReceiptsEnabled && selected != null) onMarkGroupRead(selected.code)
    }

    if (showPollDialog && selected != null) {
        AlertDialog(
            onDismissRequest = { showPollDialog = false },
            title = { Text("Create a group poll") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pollTitle, onValueChange = { pollTitle = it.take(80) },
                        label = { Text("What are you asking?") }, singleLine = true)
                    OutlinedTextField(value = pollOptionsDraft, onValueChange = { pollOptionsDraft = it.take(400) },
                        label = { Text("Options · one per line") }, minLines = 3, maxLines = 6)
                    Text("Add 2–6 different options. Group members can vote and change their vote until the poll is closed.",
                        color = NeaRerPalette.LightTextMuted, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreatePoll(selected.code, pollTitle, pollOptionsDraft)
                    pollTitle = ""
                    pollOptionsDraft = ""
                    showPollDialog = false
                }) { Text("Share poll") }
            },
            dismissButton = { TextButton(onClick = { showPollDialog = false }) { Text("Cancel") } }
        )
    }
    if (showEventDialog && selected != null) {
        AlertDialog(
            onDismissRequest = { showEventDialog = false },
            title = { Text("Create a group event") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedTextField(value = eventTitle, onValueChange = { eventTitle = it.take(80) },
                        label = { Text("Event name") }, singleLine = true)
                    Text("Starts · " + java.text.SimpleDateFormat("EEE, d MMM · h:mm a", Locale.getDefault()).format(Date(eventStartsAt)),
                        color = NeaRerPalette.LightTextPrimary, fontSize = 12.sp)
                    TextButton(onClick = {
                        val current = java.util.Calendar.getInstance().apply { timeInMillis = eventStartsAt }
                        android.app.DatePickerDialog(context, { _, year, month, day ->
                            val chosen = java.util.Calendar.getInstance().apply {
                                timeInMillis = eventStartsAt
                                set(java.util.Calendar.YEAR, year)
                                set(java.util.Calendar.MONTH, month)
                                set(java.util.Calendar.DAY_OF_MONTH, day)
                            }
                            android.app.TimePickerDialog(context, { _, hour, minute ->
                                chosen.set(java.util.Calendar.HOUR_OF_DAY, hour)
                                chosen.set(java.util.Calendar.MINUTE, minute)
                                chosen.set(java.util.Calendar.SECOND, 0)
                                eventStartsAt = chosen.timeInMillis
                            }, current.get(java.util.Calendar.HOUR_OF_DAY), current.get(java.util.Calendar.MINUTE), false).show()
                        }, current.get(java.util.Calendar.YEAR), current.get(java.util.Calendar.MONTH),
                            current.get(java.util.Calendar.DAY_OF_MONTH)).show()
                    }) { Text("Choose date and time") }
                    Text("Invited group members can reply Yes, Maybe or No.",
                        color = NeaRerPalette.LightTextMuted, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreateEvent(selected.code, eventTitle, eventStartsAt)
                    eventTitle = ""
                    showEventDialog = false
                }) { Text("Share event") }
            },
            dismissButton = { TextButton(onClick = { showEventDialog = false }) { Text("Cancel") } }
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
        color = NeaRerPalette.LightCanvas,
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = NeaRerPalette.Midnight,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "‹",
                        color = NeaRerPalette.Gold,
                        fontSize = 26.sp,
                        modifier = Modifier.clickable {
                            if (selected != null) onSelectGroup("") else onBackToMessages()
                        }.padding(horizontal = 4.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("GROUP CHATS", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(selected?.name ?: "Your groups", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (selected != null) "${selected.members.size} members · Code ${selected.code}" else "${groups.size} ${if (groups.size == 1) "group" else "groups"}",
                            color = NeaRerPalette.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp).then(if (selected == null) Modifier.verticalScroll(rememberScrollState()) else Modifier), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                if (selected == null) {
                    Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("CREATE A GROUP", color = NeaRerPalette.SignatureBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            OutlinedTextField(
                                value = groupName,
                                onValueChange = { groupName = it.take(32) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("Group name") },
                                placeholder = { Text("e.g. Family, Class or Church") },
                                shape = RoundedCornerShape(13.dp)
                            )
                            Button(
                                onClick = {
                                    CommunityGroupPolicy.normalizeName(groupName)?.let(onCreateGroup)
                                    groupName = ""
                                },
                                enabled = CommunityGroupPolicy.normalizeName(groupName) != null,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(13.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                            ) { Text("Create group", fontWeight = FontWeight.Bold) }
                        }
                    }

                    Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("JOIN A GROUP", color = NeaRerPalette.SignatureBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = inviteCode,
                                    onValueChange = { inviteCode = it.filter(Char::isDigit).take(6) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    label = { Text("6-digit group code") },
                                    shape = RoundedCornerShape(13.dp)
                                )
                                Button(
                                    onClick = {
                                        CommunityGroupPolicy.normalizeInviteCode(inviteCode)?.let(onJoinGroup)
                                        inviteCode = ""
                                    },
                                    enabled = CommunityGroupPolicy.normalizeInviteCode(inviteCode) != null,
                                    shape = RoundedCornerShape(13.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Midnight, contentColor = NeaRerPalette.Gold)
                                ) { Text("Join") }
                            }
                        }
                    }

                    if (pendingInvites.isNotEmpty()) {
                        Text("GROUP INVITATIONS", color = NeaRerPalette.LightTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        pendingInvites.forEach { invite ->
                            Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Text(invite.groupName, color = NeaRerPalette.LightTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text("Invitation from a verified NeaRer contact · Code ${invite.code}",
                                        color = NeaRerPalette.LightTextMuted, fontSize = 11.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { onAcceptInvite(invite.code) }, shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) {
                                            Text("Accept", fontWeight = FontWeight.Bold)
                                        }
                                        TextButton(onClick = { onDeclineInvite(invite.code) }) { Text("Decline", color = NeaRerPalette.LightTextMuted) }
                                    }
                                }
                            }
                        }
                    }
                    Text("YOUR GROUPS", color = NeaRerPalette.LightTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    if (groups.isEmpty()) {
                        Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("No groups yet", color = NeaRerPalette.LightTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text("Create a group or join one with a code shared by someone you know.", color = NeaRerPalette.LightTextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                            }
                        }
                    } else {
                        groups.forEach { group ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onSelectGroup(group.code) },
                                color = NeaRerPalette.LightSurface,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(modifier = Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Surface(color = NeaRerPalette.Midnight, shape = CircleShape, modifier = Modifier.size(43.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(group.name.take(1).uppercase(), color = NeaRerPalette.Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(group.name, color = NeaRerPalette.LightTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        Text("${group.members.size} members", color = NeaRerPalette.LightTextMuted, fontSize = 11.sp)
                                    }
                                    Text("›", color = NeaRerPalette.SignatureBlue, fontSize = 23.sp)
                                }
                            }
                        }
                    }

                    Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("QUICK MESSAGE NEARBY", color = NeaRerPalette.SignatureBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            OutlinedTextField(
                                value = broadcastDraft,
                                onValueChange = { broadcastDraft = it.take(500) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                placeholder = { Text("Send a short message to connected people") },
                                shape = RoundedCornerShape(13.dp)
                            )
                            Button(
                                onClick = {
                                    if (broadcastDraft.isNotBlank()) {
                                        onBroadcast(broadcastDraft.trim())
                                        broadcastDraft = ""
                                    }
                                },
                                enabled = broadcastDraft.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(13.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Midnight, contentColor = NeaRerPalette.Gold)
                            ) { Text("Send nearby message", fontWeight = FontWeight.Bold) }
                            Text("Only NeaRer phones connected right now receive this message.", color = NeaRerPalette.LightTextMuted, fontSize = 10.sp, lineHeight = 15.sp)
                        }
                    }
                } else {
                    Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("GROUP INFORMATION", color = NeaRerPalette.LightTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(selected.name, color = NeaRerPalette.LightTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Text("Invite code · " + selected.code, color = NeaRerPalette.SignatureBlue, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                                }
                                Button(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("NeaRer group code", selected.code))
                                        Toast.makeText(context, "Group code copied", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(11.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Midnight, contentColor = NeaRerPalette.Gold)
                                ) { Text("Copy code", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                            Text("Share this six-digit code with people you want to invite.", color = NeaRerPalette.LightTextMuted, fontSize = 11.sp)
                            Button(
                                onClick = {
                                    val groupId = "group:${selected.code}"
                                    mutedGroupIds = ChatMutePolicy.toggle(mutedGroupIds, groupId)
                                    groupPreferences.edit().putStringSet("muted_conversations", mutedGroupIds).apply()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Midnight, contentColor = NeaRerPalette.Gold)
                            ) {
                                Text(
                                    if (ChatMutePolicy.isMuted("group:${selected.code}", mutedGroupIds)) "Turn group alerts on" else "Mute group alerts",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text("MEMBERS · " + selected.members.size, color = NeaRerPalette.LightTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            val localRole = CommunityAdminPolicy.roleFor(localPeerId, selected.ownerPeerId, selected.adminPeerIds.toSet())
                            selected.members.forEachIndexed { memberIndex, member ->
                                val memberId = selected.memberPeerIds.getOrNull(memberIndex).orEmpty()
                                val memberRole = CommunityAdminPolicy.roleFor(memberId, selected.ownerPeerId, selected.adminPeerIds.toSet())
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Surface(color = NeaRerPalette.Midnight, shape = CircleShape, modifier = Modifier.size(25.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(member.take(1).uppercase(), color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Text(member, color = NeaRerPalette.LightTextPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                    if (memberId == selected.ownerPeerId) {
                                        Text("Owner", color = NeaRerPalette.SignatureBlue, fontSize = 9.sp)
                                    } else if (memberRole == CommunityAdminPolicy.Role.ADMIN) {
                                        Text("Admin", color = NeaRerPalette.SignatureBlue, fontSize = 9.sp)
                                    }
                                    if (localRole == CommunityAdminPolicy.Role.OWNER && memberId.isNotBlank() && memberId != selected.ownerPeerId) {
                                        TextButton(onClick = {
                                            onChangeGroupAdminRole(selected.code, memberId, memberRole != CommunityAdminPolicy.Role.ADMIN)
                                        }) {
                                            Text(if (memberRole == CommunityAdminPolicy.Role.ADMIN) "Remove admin" else "Make admin",
                                                color = NeaRerPalette.SignatureBlue, fontSize = 9.sp)
                                        }
                                    }
                                    if (CommunityGroupPolicy.canManageGroup(selected, localPeerId) && memberId.isNotBlank() && memberId != selected.ownerPeerId) {
                                        TextButton(onClick = { onRemoveGroupMember(selected.code, memberId) }) {
                                            Text("Remove", color = Color(0xFFB64242), fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            val localRole = CommunityAdminPolicy.roleFor(localPeerId, selected.ownerPeerId, selected.adminPeerIds.toSet())
                            Text("GROUP TOOLS", color = NeaRerPalette.LightTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            if (localRole == CommunityAdminPolicy.Role.OWNER || localRole == CommunityAdminPolicy.Role.ADMIN) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { showPollDialog = true }) { Text("+ Poll", color = NeaRerPalette.SignatureBlue, fontSize = 11.sp) }
                                    TextButton(onClick = { showEventDialog = true }) { Text("+ Event", color = NeaRerPalette.SignatureBlue, fontSize = 11.sp) }
                                    if (localRole == CommunityAdminPolicy.Role.OWNER) {
                                        Box {
                                            TextButton(onClick = { inviteMenuExpanded = true }) { Text("Invite", color = NeaRerPalette.SignatureBlue, fontSize = 11.sp) }
                                            DropdownMenu(expanded = inviteMenuExpanded, onDismissRequest = { inviteMenuExpanded = false }) {
                                                meshRecipients.filter { peer ->
                                                    selected.memberPeerIds.none { ChatPrivacyPolicy.normalizePeerId(it) == ChatPrivacyPolicy.normalizePeerId(peer.peerId) }
                                                }.forEach { peer ->
                                                    DropdownMenuItem(text = { Text(peer.displayName) }, onClick = {
                                                        onInviteGroupMember(selected.code, peer.peerId)
                                                        inviteMenuExpanded = false
                                                    })
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            val groupTools = tools.filter { it.groupCode == selected.code }.sortedByDescending { it.createdAtMillis }
                            if (groupTools.isEmpty()) {
                                Text("No polls or events yet. The group owner or an admin can add one.", color = NeaRerPalette.LightTextMuted, fontSize = 11.sp)
                            }
                            groupTools.forEach { tool ->
                                Surface(color = Color(0xFFF2F4F8), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(if (tool.kind == "POLL") "POLL" else "EVENT",
                                            color = NeaRerPalette.SignatureBlue, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        Text(tool.title, color = NeaRerPalette.LightTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        if (tool.kind == "POLL") {
                                            tool.options.forEachIndexed { optionIndex, option ->
                                                val votes = tool.votes.values.count { it == optionIndex }
                                                val myVote = ChatPrivacyPolicy.normalizePeerId(localPeerId)?.let { tool.votes[it] }
                                                TextButton(onClick = { onVotePoll(selected.code, tool.id, optionIndex) }, enabled = !tool.closed) {
                                                    Text((if (myVote == optionIndex) "✓ " else "") + option + " · " + votes,
                                                        color = if (myVote == optionIndex) NeaRerPalette.SignatureBlue else NeaRerPalette.LightTextPrimary,
                                                        fontSize = 11.sp)
                                                }
                                            }
                                            Text("${tool.votes.size} votes · ${if (tool.closed) "Closed" else "Open"}",
                                                color = NeaRerPalette.LightTextMuted, fontSize = 10.sp)
                                        } else {
                                            Text("Starts · " + tool.startsAtMillis?.let {
                                                java.text.SimpleDateFormat("EEE, d MMM · h:mm a", Locale.getDefault()).format(Date(it))
                                            }.orEmpty(), color = NeaRerPalette.LightTextMuted, fontSize = 10.sp)
                                            val myRsvp = ChatPrivacyPolicy.normalizePeerId(localPeerId)?.let { tool.rsvps[it] }
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                listOf("yes", "maybe", "no").forEach { answer ->
                                                    TextButton(onClick = { onRsvpEvent(selected.code, tool.id, answer) }, enabled = !tool.closed) {
                                                        Text((if (myRsvp == answer) "✓ " else "") + answer.replaceFirstChar { it.uppercase() },
                                                            color = if (myRsvp == answer) NeaRerPalette.SignatureBlue else NeaRerPalette.LightTextPrimary,
                                                            fontSize = 10.sp)
                                                    }
                                                }
                                            }
                                            Text("${tool.rsvps.size} responses · ${if (tool.closed) "Closed" else "Open"}",
                                                color = NeaRerPalette.LightTextMuted, fontSize = 10.sp)
                                        }
                                        if (!tool.closed && (localRole == CommunityAdminPolicy.Role.OWNER || localRole == CommunityAdminPolicy.Role.ADMIN)) {
                                            TextButton(onClick = { onCloseTool(selected.code, tool.id) }) {
                                                Text("Close", color = Color(0xFFB64242), fontSize = 10.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = groupSearchQuery,
                        onValueChange = { groupSearchQuery = it.take(80) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Find a message in this group") },
                        shape = RoundedCornerShape(13.dp)
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val groupHistory = messages
                            .filter { it.groupCode == selected.code }
                            .filter { groupSearchQuery.isBlank() || it.body.contains(groupSearchQuery, ignoreCase = true) || it.sender.contains(groupSearchQuery, ignoreCase = true) }
                            .sortedBy { it.time }
                            .takeLast(80)
                        if (groupHistory.isEmpty()) {
                            Text(
                                if (groupSearchQuery.isBlank()) "Start the conversation. Your group messages will appear here."
                                else "No group messages match that search.",
                                color = NeaRerPalette.LightTextMuted,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )
                        }
                        groupHistory.forEach { message ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = NeaRerPalette.LightSurface,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(message.sender, color = NeaRerPalette.SignatureBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(message.body, color = NeaRerPalette.LightTextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(java.text.SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(message.time)), color = NeaRerPalette.LightTextMuted, fontSize = 9.sp)
                                        val actorRole = CommunityAdminPolicy.roleFor(localPeerId, selected.ownerPeerId, selected.adminPeerIds.toSet())
                                        val targetRole = CommunityAdminPolicy.roleFor(message.senderPeerId, selected.ownerPeerId, selected.adminPeerIds.toSet())
                                        if (CommunityAdminPolicy.mayPerform(actorRole, CommunityAdminPolicy.Action.MODERATE_MESSAGE, targetRole)) {
                                            TextButton(onClick = { onModerateMessage(selected.code, message.id) }) {
                                                Text("Remove", color = Color(0xFFB64242), fontSize = 9.sp)
                                            }
                                        }
                                        if (message.readByPeerId.isNotEmpty()) {
                                            Text("Read by ${message.readByPeerId.size}", color = NeaRerPalette.SignatureBlue, fontSize = 9.sp)
                                        }
                                    }
                                    if (message.deliveryByPeerId.isNotEmpty()) {
                                        val summary = CommunityDeliveryPolicy.summarize(message.deliveryByPeerId)
                                        val deliveryText = buildList {
                                            add("${summary.delivered}/${summary.total} delivered")
                                            if (summary.queued > 0) add("${summary.queued} waiting")
                                            if (summary.notVerified > 0) add("${summary.notVerified} not verified")
                                        }.joinToString(" · ")
                                        Text(deliveryText, color = NeaRerPalette.LightTextMuted, fontSize = 9.sp)
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = messageDraft,
                        onValueChange = { messageDraft = it.take(1500) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Write to the group…") },
                        shape = RoundedCornerShape(14.dp)
                    )
                    Button(
                        onClick = {
                            if (messageDraft.isNotBlank()) {
                                onSendGroupMessage(messageDraft.trim())
                                messageDraft = ""
                            }
                        },
                        enabled = messageDraft.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                    ) { Text("Send group message", fontWeight = FontWeight.Bold) }
                    Text("Delivery may still be waiting for some group members who are not reachable yet.", color = NeaRerPalette.LightTextMuted, fontSize = 10.sp, lineHeight = 15.sp)
                }

                if (notice.isNotBlank()) {
                    Text(notice, color = NeaRerPalette.SignatureBlue, fontSize = 11.sp, lineHeight = 16.sp)
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}


@Composable
private fun PremiumSavedMessagesScreen(
    messages: List<ChatMessage>,
    meshRecipients: List<MeshRecipient>,
    savedMessageIds: Set<String>,
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onRemoveSaved: (String) -> Unit
) {
    val savedMessages = messages
        .filter { it.id in savedMessageIds }
        .sortedByDescending { it.timestamp }

    Surface(
        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
        color = NeaRerPalette.LightCanvas,
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = NeaRerPalette.Midnight,
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "‹",
                        color = NeaRerPalette.Gold,
                        fontSize = 26.sp,
                        modifier = Modifier.clickable(onClick = onBack).padding(horizontal = 4.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("SAVED MESSAGES", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text("Your important messages", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (savedMessages.isEmpty()) {
                    Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Nothing saved yet", color = NeaRerPalette.LightTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("Open a chat, press and hold an important message, then choose Save.", color = NeaRerPalette.LightTextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                } else {
                    savedMessages.forEach { message ->
                        val recipient = meshRecipients.firstOrNull { it.peerId == message.conversationId }
                        val name = recipient?.displayName ?: message.conversationName.ifBlank { "NeaRer chat" }
                        Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(name, color = NeaRerPalette.LightTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text(
                                        java.text.SimpleDateFormat("d MMM · h:mm a", Locale.getDefault()).format(Date(message.timestamp)),
                                        color = NeaRerPalette.LightTextMuted,
                                        fontSize = 9.sp
                                    )
                                }
                                Text(message.body, color = NeaRerPalette.LightTextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Remove saved",
                                        color = NeaRerPalette.LightTextMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable { onRemoveSaved(message.id) }.padding(vertical = 7.dp, horizontal = 3.dp)
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    Button(
                                        onClick = { onOpenConversation(message.conversationId) },
                                        shape = RoundedCornerShape(11.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                                    ) { Text("Open chat", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun PremiumSharedMediaScreen(
    files: List<ReceivedFile>,
    sentMedia: List<SentMediaEntry>,
    conversations: List<MeshRecipient>,
    transferHistory: List<NearbyTransferRecord>,
    onBack: () -> Unit,
    onOpenFile: (ReceivedFile) -> Unit,
    onOpenSentMedia: (SentMediaEntry) -> Unit,
    initialConversationId: String? = null
) {
    var selectedType by remember { mutableStateOf("All") }
    var selectedConversationId by remember(initialConversationId) { mutableStateOf(initialConversationId) }
    fun category(file: ReceivedFile): String {
        val ext = file.file.extension.lowercase()
        return when (ext) {
            "jpg", "jpeg", "png", "gif", "webp", "bmp" -> "Photos"
            "mp4", "mkv", "mov", "webm", "3gp" -> "Videos"
            "mp3", "m4a", "aac", "wav", "ogg", "flac" -> "Audio"
            else -> "Files"
        }
    }
    fun sentCategory(entry: SentMediaEntry): String {
        val mime = entry.mimeType.orEmpty().lowercase()
        val ext = entry.displayName.substringAfterLast('.', "").lowercase()
        return when {
            mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp") -> "Photos"
            mime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "webm", "3gp") -> "Videos"
            mime.startsWith("audio/") || ext in setOf("mp3", "m4a", "aac", "wav", "ogg", "flac") -> "Audio"
            else -> "Files"
        }
    }
    val conversationFiles = files.filter { selectedConversationId == null || it.conversationId == selectedConversationId }
    val visible = conversationFiles.filter { selectedType == "All" || category(it) == selectedType }.sortedBy { it.displayName.lowercase() }
    val conversationSent = sentMedia.filter { selectedConversationId == null || it.conversationId == selectedConversationId }
    val visibleSent = conversationSent.filter { selectedType == "All" || sentCategory(it) == selectedType }.sortedByDescending { it.timestamp }
    Surface(modifier = Modifier.fillMaxWidth().fillMaxHeight(), color = NeaRerPalette.LightCanvas, shape = RoundedCornerShape(22.dp)) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = onBack) { Text("‹ Back", color = NeaRerPalette.SignatureBlue) }
            Text("Shared media and files", color = NeaRerPalette.LightTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Browse originals you shared and files received from nearby chats. NeaRer does not compress or alter your originals.", color = NeaRerPalette.LightTextMuted, fontSize = 11.sp)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("All", "Photos", "Videos", "Audio", "Files").forEach { type ->
                    TextButton(onClick = { selectedType = type }) { Text((if (selectedType == type) "✓ " else "") + type, color = if (selectedType == type) NeaRerPalette.SignatureBlue else NeaRerPalette.LightTextMuted, fontSize = 11.sp) }
                }
            }
            Text("Conversation", color = NeaRerPalette.LightTextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { selectedConversationId = null }) {
                    Text((if (selectedConversationId == null) "✓ " else "") + "All chats", color = if (selectedConversationId == null) NeaRerPalette.SignatureBlue else NeaRerPalette.LightTextMuted, fontSize = 11.sp)
                }
                conversations.forEach { peer ->
                    TextButton(onClick = { selectedConversationId = peer.peerId }) {
                        Text((if (selectedConversationId == peer.peerId) "✓ " else "") + peer.displayName, color = if (selectedConversationId == peer.peerId) NeaRerPalette.SignatureBlue else NeaRerPalette.LightTextMuted, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }

            if (transferHistory.isNotEmpty()) {
                Text("RECENT TRANSFER ACTIVITY · ALL CHATS", color = NeaRerPalette.LightTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Column(
                    modifier = Modifier.fillMaxWidth().height(116.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    transferHistory.take(8).forEach { record ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(if (record.direction == "Sent") "↑" else "↓", color = NeaRerPalette.SignatureBlue, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(record.fileName, color = NeaRerPalette.LightTextPrimary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${record.direction} · ${formatTransferBytes(record.bytes)} · ${record.status} · ${record.timeLabel}", color = NeaRerPalette.LightTextMuted, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
            if (visible.isEmpty() && visibleSent.isEmpty()) {
                Text(
                    if (selectedConversationId != null) "No sent or received files from this conversation match this filter yet."
                    else "Nothing here yet. Files you share or receive will appear here.",
                    color = NeaRerPalette.LightTextMuted,
                    fontSize = 13.sp
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (visibleSent.isNotEmpty()) {
                        Text("OUTGOING ORIGINALS", color = NeaRerPalette.LightTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        visibleSent.forEach { entry ->
                            Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth().clickable { onOpenSentMedia(entry) }) {
                                Row(modifier = Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text(when (sentCategory(entry)) { "Photos" -> "▧"; "Videos" -> "▶"; "Audio" -> "♫"; else -> "▤" }, color = NeaRerPalette.SignatureBlue, fontSize = 19.sp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(entry.displayName, color = NeaRerPalette.LightTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Original · ${sentCategory(entry)} · ${android.text.format.Formatter.formatShortFileSize(LocalContext.current, entry.sizeBytes)}", color = NeaRerPalette.LightTextMuted, fontSize = 10.sp)
                                    }
                                    Text("Open original", color = NeaRerPalette.SignatureBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    if (visible.isNotEmpty()) {
                        Text("RECEIVED ON THIS PHONE", color = NeaRerPalette.LightTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        visible.forEach { file ->
                            Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth().clickable { onOpenFile(file) }) {
                                Row(modifier = Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text(when (category(file)) { "Photos" -> "▧"; "Videos" -> "▶"; "Audio" -> "♫"; else -> "▤" }, color = NeaRerPalette.SignatureBlue, fontSize = 19.sp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(file.displayName, color = NeaRerPalette.LightTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val details = buildString {
                                            append(category(file))
                                            append(" · ")
                                            append(android.text.format.Formatter.formatShortFileSize(LocalContext.current, file.file.length()))
                                            file.voiceNoteDurationMillis?.let { append(" · Voice note · "); append(VoiceNoteWaveformPolicy.formatDuration(it)) }
                                        }
                                        Text(details, color = NeaRerPalette.LightTextMuted, fontSize = 10.sp)
                                        file.voiceNoteWaveform?.let { samples -> VoiceNoteWaveform(samples) }
                                    }
                                    Text("Open", color = NeaRerPalette.SignatureBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun PremiumChatPrivacySettingsScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    initialAbout: String,
    initialVisibility: ChatPrivacyPolicy.ProfileVisibility,
    onSaveAbout: (String) -> Boolean,
    onSaveVisibility: (ChatPrivacyPolicy.ProfileVisibility) -> Boolean
) {
    val context = LocalContext.current
    var photo by remember { mutableStateOf(initialVisibility.photo) }
    var about by remember { mutableStateOf(initialVisibility.about) }
    var aboutText by remember { mutableStateOf(initialAbout) }
    var expiry by remember { mutableStateOf(ChatLocalPrivacyStore.expiryDuration(context)) }
    val visibilityOptions = ChatPrivacyPolicy.Visibility.values().toList()
    val expiryOptions = ChatPrivacyPolicy.ExpiryDuration.values().toList()
    Surface(modifier = Modifier.fillMaxWidth().fillMaxHeight(), color = NeaRerPalette.LightCanvas, shape = RoundedCornerShape(22.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onBack) { Text("‹ Back", color = NeaRerPalette.SignatureBlue) }
            Text("Privacy and message expiry", color = NeaRerPalette.LightTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Everyone means any securely connected nearby person. Contacts means people you have approved. Nobody shares nothing. Blocking stops future updates; information already shared may remain on the other phone.", color = NeaRerPalette.LightTextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            Text("Profile photo", color = NeaRerPalette.LightTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                visibilityOptions.forEach { option ->
                    TextButton(onClick = { photo = option }) { Text((if (photo == option) "✓ " else "") + option.name.lowercase().replace('_', ' '), color = if (photo == option) NeaRerPalette.SignatureBlue else NeaRerPalette.LightTextMuted, fontSize = 10.sp) }
                }
            }
            Text("About", color = NeaRerPalette.LightTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = aboutText,
                onValueChange = { aboutText = ChatPrivacyPolicy.normalizeAbout(it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Your short profile description") },
                supportingText = { Text("${aboutText.length}/${ChatPrivacyPolicy.MAX_ABOUT_LENGTH} characters · Saved on this phone") },
                maxLines = 3
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                visibilityOptions.forEach { option ->
                    TextButton(onClick = { about = option }) { Text((if (about == option) "✓ " else "") + option.name.lowercase().replace('_', ' '), color = if (about == option) NeaRerPalette.SignatureBlue else NeaRerPalette.LightTextMuted, fontSize = 10.sp) }
                }
            }
            Text("Default expiry for new messages", color = NeaRerPalette.LightTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            expiryOptions.forEach { option ->
                val label = when (option) {
                    ChatPrivacyPolicy.ExpiryDuration.OFF -> "Off"
                    ChatPrivacyPolicy.ExpiryDuration.AFTER_24_HOURS -> "After 24 hours"
                    ChatPrivacyPolicy.ExpiryDuration.AFTER_7_DAYS -> "After 7 days"
                    ChatPrivacyPolicy.ExpiryDuration.AFTER_90_DAYS -> "After 90 days"
                }
                TextButton(onClick = { expiry = option }) { Text((if (expiry == option) "✓ " else "") + label, color = if (expiry == option) NeaRerPalette.SignatureBlue else NeaRerPalette.LightTextMuted) }
            }
            Text("The sender's expiry choice travels with each new message. Both phones remove their own copy at expiry; a phone that is offline removes it when it reconnects or opens NeaRer.", color = NeaRerPalette.LightTextMuted, fontSize = 11.sp, lineHeight = 16.sp)
            Button(onClick = {
                val profileSaved = onSaveVisibility(ChatPrivacyPolicy.ProfileVisibility(photo, about))
                val aboutSaved = onSaveAbout(aboutText)
                val expirySaved = ChatLocalPrivacyStore.saveExpiryDuration(context, expiry)
                Toast.makeText(context, if (profileSaved && aboutSaved && expirySaved) "Privacy choices saved on this phone" else "Some choices could not be saved", Toast.LENGTH_SHORT).show()
                if (profileSaved && aboutSaved && expirySaved) onSaved()
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight), shape = RoundedCornerShape(12.dp)) { Text("Save choices", fontWeight = FontWeight.Bold) }
        }
    }
}
@Composable
private fun PremiumContactRequestsScreen(
    requests: List<ChatPrivacyPolicy.ContactRequest>,
    onBack: () -> Unit,
    onAccept: (String) -> Unit,
    onDecline: (String) -> Unit,
    onBlock: (String) -> Unit,
    onReport: (String, ChatReportStore.Reason) -> Unit
) {
    var reportTarget by remember { mutableStateOf<String?>(null) }
    Surface(
        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
        color = NeaRerPalette.LightCanvas,
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = NeaRerPalette.Midnight,
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "‹",
                        color = NeaRerPalette.Gold,
                        fontSize = 26.sp,
                        modifier = Modifier.clickable(onClick = onBack).padding(horizontal = 4.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("PEOPLE YOU DON'T KNOW YET", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("Contact requests", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (requests.isEmpty()) {
                    Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("No contact requests", color = NeaRerPalette.LightTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("Messages from new people will wait here until you choose what to do.", color = NeaRerPalette.LightTextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                } else {
                    requests.forEach { request ->
                        Surface(color = NeaRerPalette.LightSurface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(request.displayName, color = NeaRerPalette.LightTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text("NeaRer ID · NR-" + request.peerId.takeLast(4), color = NeaRerPalette.LightTextMuted, fontSize = 10.sp)
                                Text(
                                    "Their message is being kept safely on this phone. Accept to open the chat and read it.",
                                    color = NeaRerPalette.LightTextPrimary,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp
                                )
                                Text(
                                    java.text.SimpleDateFormat("d MMM · h:mm a", Locale.getDefault()).format(Date(request.createdAtMillis)),
                                    color = NeaRerPalette.LightTextMuted,
                                    fontSize = 9.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(
                                        onClick = { onAccept(request.peerId) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                                    ) { Text("Accept", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    TextButton(onClick = { onDecline(request.peerId) }) {
                                        Text("Decline", color = NeaRerPalette.LightTextMuted, fontSize = 11.sp)
                                    }
                                    TextButton(onClick = { onBlock(request.peerId) }) {
                                        Text("Block", color = Color(0xFFB64242), fontSize = 11.sp)
                                    }
                                    TextButton(onClick = { reportTarget = request.peerId }) {
                                        Text("Report", color = Color(0xFFB64242), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

    if (reportTarget != null) {
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            title = { Text("Report this person") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Choose the reason. This report is saved on this phone; it is not sent to NeaRer or the other person.")
                    ChatReportStore.Reason.values().forEach { reason ->
                        TextButton(onClick = {
                            reportTarget?.let { onReport(it, reason) }
                            reportTarget = null
                        }) { Text(reason.label) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { reportTarget = null }) { Text("Cancel") }
            }
        )
    }
            }
        }
    }
}
