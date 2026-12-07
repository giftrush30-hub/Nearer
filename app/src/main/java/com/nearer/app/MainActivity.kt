package com.nearer.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ServiceConnection
import android.content.ClipData
import android.content.Context
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.PackageInstaller
import android.net.wifi.WpsInfo
import android.bluetooth.BluetoothManager
import android.net.wifi.WifiManager
import android.location.LocationManager
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.net.Uri
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.provider.OpenableColumns
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import android.os.Environment
import android.webkit.MimeTypeMap
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.Handler
import android.os.IBinder
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.Base64
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider

// Original NeaRer palette: midnight navy, deep panel, mint, soft white and gold.
internal val Midnight = Color(0xFF101A2B)
internal val Panel = Color(0xFF1A2940)
internal val Mint = Color(0xFF69E0C0)
internal val Muted = Color(0xFFA8B6C9)
internal val White = Color(0xFFF6F8FC)
internal val BrandBlue = Color(0xFF2563EB)
internal val Gold = Color(0xFFFFD12D)

private data class PendingHyperTransferOfferUi(
    val endpointId: String,
    val peerId: String,
    val offer: HyperTransferTcpOfferCodec.Offer
)

private data class InitialPreferences(
    val ultraSpeedMode: Boolean,
    val readReceiptsEnabled: Boolean,
    val displayName: String,
    val onboardingComplete: Boolean,
    val profileAvatarId: String,
    val profilePhotoPath: String?
)

@Composable
private fun StartupCrashRecoveryScreen(
    report: String,
    onShare: () -> Unit,
    onRetry: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = Midnight) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("NeaRer found a startup error", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text("The previous launch crashed. This report records the real error so it can be repaired.", color = White)
            Text(report.take(12000), color = Muted, fontSize = 12.sp)
            Button(onClick = onShare, modifier = Modifier.fillMaxWidth()) { Text("Share crash report") }
            Button(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
            ) { Text("Try opening NeaRer again") }
        }
    }
}

@androidx.media3.common.util.UnstableApi
@androidx.media3.common.util.ExperimentalApi
@Composable
private fun StudioWorkspaceEntry(onBack: () -> Unit) {
    StudioWorkspaceScreen(onBack = onBack)
}

@androidx.media3.common.util.UnstableApi
@androidx.media3.common.util.ExperimentalApi
@Composable
private fun MoviesWorkspaceEntry(onBack: () -> Unit) {
    MoviesWorkspaceScreen(onBack = onBack)
}

@androidx.media3.common.util.UnstableApi
@androidx.media3.common.util.ExperimentalApi
class MainActivity : ComponentActivity() {
    private var scanning by mutableStateOf(false)
    private var nearbyTransport: NearbyConnectionsTransport? = null
    private var nearbyServiceBinder: NearbyTransportService.LocalBinder? = null
    private var nearbyServiceBound = false
    private var nearbyServiceBinding = false
    private var nearbyServiceStarted = false
    private val nearbyServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val local = service as? NearbyTransportService.LocalBinder
            if (local == null) {
                nearbyServiceBinding = false
                statusMessage = "NeaRer could not attach to its nearby connection service."
                return
            }
            nearbyServiceBinder = local
            nearbyServiceBound = true
            nearbyServiceBinding = false
            nearbyTransport = local.transport()
            local.attachUiListener(nearbyListener)
            local.attachWifiDirectUiListener(wifiDirectUiListener)
            local.startWifiDirect()
            runCatching { nearbyTransport?.setDisplayName(displayName) }
            runCatching { nearbyTransport?.setMeshTransitEnabled(false) }
            runCatching { restoreReceivedFiles() }
            reconcileNearbyStateAfterServiceAttach()
            startAlwaysReadyDiscovery()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            nearbyServiceBinder = null
            nearbyServiceBound = false
            nearbyServiceBinding = false
            nearbyServiceStarted = false
            nearbyTransport = null
            hybridSearching = false
            hybridConnected = false
            hybridConnectedEndpoint = null
            hybridConnectedStableId = null
            chatReady = false
            connectionMessage = "Nearby service is restarting. NeaRer will reconnect automatically."
            statusMessage = connectionMessage
        }

        override fun onBindingDied(name: ComponentName?) {
            nearbyServiceBinder = null
            nearbyServiceBound = false
            nearbyServiceBinding = false
            nearbyServiceStarted = false
            nearbyTransport = null
            hybridSearching = false
            runCatching { unbindService(this) }
            ensureNearbyServiceBound()
        }

        override fun onNullBinding(name: ComponentName?) {
            nearbyServiceBinding = false
            nearbyServiceStarted = false
            statusMessage = "Android did not provide the nearby service. Reopen NeaRer and try again."
        }
    }

    private var ultraSpeedMode by mutableStateOf(false)
    private var ultraSpeedRestartRequired by mutableStateOf(false)
    private val hybridPeers = mutableStateMapOf<String, String>()
    private val connectedNearbyPeers = mutableStateMapOf<String, String>()
    private var pendingGroupShareEndpoints by mutableStateOf<List<String>>(emptyList())
    private val groupShareProgress = mutableStateMapOf<String, SharePeerProgress>()
    private val meshRecipients = mutableStateMapOf<String, MeshRecipient>()
    private var selectedMeshRecipientId by mutableStateOf<String?>(null)
    private val recentlySeenPeers = mutableStateMapOf<String, NearbyPerson>()
    // Serialize recently-seen read/modify/write operations away from the UI thread.
    private val recentlySeenPersistenceLock = Any()
    // Endpoint IDs are temporary; the tracker prevents duplicate reconnects
    // without ever treating a transient endpoint as a person's identity.
    private val trustedPeerReconnectTracker = TrustedPeerReconnectTracker()

    private val nearbyListener = object : NearbyConnectionsTransport.Listener {
            override fun onStatus(message: String) {
                runOnUiThread {
                    statusMessage = message
                    if (message.startsWith("Nearby advertising could not start") ||
                        message.startsWith("Nearby discovery could not start")) {
                        hybridSearching = false
                    }
                }
            }
            override fun onMeshRoutesChanged(recipients: List<MeshRecipient>) {
                runOnUiThread {
                    meshRecipients.clear()
                    recipients.forEach { meshRecipients[it.peerId] = it }
                    // Keep an unreachable selection as an explicit target. Never silently
                    // switch the recipient to another nearby person after route loss.
                    if (selectedMeshRecipientId == null) {
                        selectedMeshRecipientId = hybridConnectedStableId?.takeIf { it in meshRecipients.keys }
                    }
                }
            }
            override fun onFound(id: String, name: String, stableId: String) { runOnUiThread {
                hybridPeers[id] = name
                if (stableId.isNotBlank()) {
                    recentlySeenPeers.remove(stableId)
                    // Only identities whose cryptographic key was trusted in an
                    // earlier in-person pairing are reconnected automatically.
                    // First-time peers still require the existing comparison/approval.
                    val alreadyTrusted = TrustedPeerKeyStore.hasPinnedPeer(this@MainActivity, stableId)
                    if (trustedPeerReconnectTracker.shouldRequest(id, stableId, alreadyTrusted, hybridConnected)) {
                        statusMessage = "Reconnecting securely to $name…"
                        val transport = nearbyTransport
                        if (transport != null) {
                            transport.request(id) { trustedPeerReconnectTracker.clear(id) }
                        } else {
                            trustedPeerReconnectTracker.clear(id)
                        }
                    }
                }
            } }
            override fun onLost(id: String, stableId: String) { runOnUiThread {
                trustedPeerReconnectTracker.clear(id)
                val name = hybridPeers.remove(id)
                if (name != null) recordRecentlySeen(stableId.ifBlank { id }, name)
                if (hybridConnectedEndpoint == id) {
                    hybridConnected = false
                    hybridConnectedEndpoint = null
                    hybridConnectedStableId = null
                    chatReady = false
                    connectedDeviceName = null
                    connectionMessage = "Direct link lost. Checking available mesh routes…"
                }
            } }
            override fun onRequest(id: String, name: String, token: String) {
                runOnUiThread {
                    val advertisedStableId = nearbyTransport?.stableIdentityForEndpoint(id).orEmpty()
                    // Returning peers with both pinned keys reconnect without
                    // repeating first-contact approval. The handshake still verifies
                    // key continuity before accepting application data.
                    if (TrustedPeerKeyStore.hasPinnedPeer(this@MainActivity, advertisedStableId)) {
                        nearbyTransport?.accept(id)
                        statusMessage = "Reconnecting securely to $name…"
                        return@runOnUiThread
                    }
                    pendingHybridEndpoint = id
                    incomingRequesterName = name
                    pairingCode = token
                    approvalMessage = "Check that the same code appears on both phones. Only accept if it matches and you know this person."
                    statusMessage = "$name is requesting a first-time nearby connection."
                }
            }
            override fun onConnected(id: String, name: String, stableId: String) {
                runOnUiThread {
                    trustedPeerReconnectTracker.clear(id)
                    hybridSearching = false
                    connectedNearbyPeers[id] = name
                    hybridConnected = true
                    hybridConnectedEndpoint = id
                    hybridConnectedStableId = stableId.ifBlank { null }
                    purgeExpiredChatMessages()
                    syncChatProfileToTrustedPeers()
                    if (selectedMeshRecipientId == null) {
                        selectedMeshRecipientId = stableId.takeIf { it.isNotBlank() }
                    }
                    val requestedIncomingResume = nearbyTransport?.requestPendingIncomingFilesForPeer(stableId, id) == true
                    val hasQueuedOutgoingFile = currentNearbyQueuedFile != null || pendingNearbyFileQueue.isNotEmpty()
                    if (hasQueuedOutgoingFile) {
                        // Schedule the sender-side fallback independently of incoming resume requests.
                        // A phone can have a queued outgoing file and a partial incoming file at once.
                        // Wait for any matching resume response before restarting from byte zero.
                        discoveryHandler.postDelayed({
                            if (hybridConnected && hybridConnectedStableId == stableId &&
                                outgoingTransferId == null &&
                                (currentNearbyQueuedFile != null || pendingNearbyFileQueue.isNotEmpty())) {
                                chatNotice = "No matching partial transfer was found. Restarting this file safely from the beginning…"
                                startNextNearbyQueuedFile()
                            }
                        }, 5000L)
                    }
                    pendingHybridEndpoint = null
                    incomingRequesterName = null
                    connectedDeviceName = name
                    chatReady = true
                    nearbyConnectionEpoch += 1
                    sendPendingReadReceipts(stableId)
                    resumeLudoAfterReconnect(name, stableId)
                    connectionMessage = "Connected securely nearby."
                    approvalMessage = "You are connected."
                    chatNotice = when {
                        requestedIncomingResume -> "Connection restored. Requesting the saved receive position…"
                        hasQueuedOutgoingFile -> "Connection restored. Checking for a saved transfer position…"
                        else -> "Connected to $name. Offline chat is ready."
                    }
                    statusMessage = "Connected to $name using Bluetooth / nearby Wi-Fi."
                    syncCommunityRostersForPeer(stableId)
                }
            }
            override fun onDisconnected(id: String, stableId: String, name: String) {
                runOnUiThread {
                    groupShareProgress[id]?.let { progress ->
                        if (!progress.status.contains("saved", ignoreCase = true) &&
                            !progress.status.startsWith("Not sent:", ignoreCase = true)
                        ) {
                            groupShareProgress[id] = progress.copy(
                                status = "Connection lost. Waiting to reconnect…",
                                paused = false,
                                canPause = false
                            )
                        }
                    }
                    connectedNearbyPeers.remove(id)
                    hybridConnected = false
                    hybridConnectedEndpoint = null
                    hybridConnectedStableId = null
                    if (outgoingTransferId?.startsWith("nearby:") == true) {
                        outgoingTransferPaused = true
                        chatNotice = "Connection ended. Your saved transfer can continue when the same phone reconnects."
                    }
                    activeGame = activeGame?.let { it.copy(ready = false) }
                    incomingGameInvite = null
                    val lastName = hybridPeers.remove(id) ?: name
                    recordRecentlySeen(stableId.ifBlank { id }, lastName)
                    pendingHybridEndpoint = null
                    connectedDeviceName = null
                    chatReady = false
                    connectionMessage = "Not connected"
                    chatNotice = if (activeGame != null) "Connection paused. Your Ludo match is saved here; reconnect to $lastName to continue." else "Nearby connection ended. Search again to reconnect."
                    if (activeGame != null) communityNotice = "Ludo paused — waiting for $lastName to reconnect."
                }
            }
            override fun onMessage(id: String, senderName: String, messageId: String, body: String, acknowledge: () -> Boolean) {
                onMessageWithReply(id, senderName, messageId, body, null, null, null, acknowledge)
            }
            override fun onMessageWithReply(
                id: String, senderName: String, messageId: String, body: String,
                replyToMessageId: String?, replyToPreview: String?, replyToSender: String?,
                acknowledge: () -> Boolean
            ) {
                runOnUiThread {
                    val decodedExpiry = ChatExpiryEnvelope.decode(body, System.currentTimeMillis())
                    if (decodedExpiry == null) {
                        chatNotice = "A message with invalid expiry information was rejected."
                        acknowledge()
                        return@runOnUiThread
                    }
                    val contentBody = decodedExpiry.body
                    val stableSenderId = nearbyTransport?.stableIdentityForEndpoint(id).orEmpty()
                    if (BlockedPeerPolicy.normalize(stableSenderId) == null || isBlockedChatPeer(stableSenderId)) {
                        chatNotice = "A message from an unverified or blocked person was ignored."
                        // This callback is a replay from the service's already-acknowledged durable inbox.
                        // Retire the stale entry without creating a chat row.
                        acknowledge()
                        return@runOnUiThread
                    }
                    if (!TrustedPeerKeyStore.hasPinnedPeer(this@MainActivity, stableSenderId)) {
                        chatNotice = "A message from an unverified person was rejected."
                        acknowledge()
                        return@runOnUiThread
                    }
                    if (!contentBody.startsWith("NR_COMMUNITY:") && !contentBody.startsWith("NR_PROFILE:") && isUnknownChatPeer(stableSenderId)) {
                        if (contentBody.startsWith("NR_")) {
                            chatNotice = "An update from an unknown person was ignored until their contact request is accepted."
                            acknowledge()
                            return@runOnUiThread
                        }
                        val request = ChatContactRequestStore.upsert(this@MainActivity, stableSenderId, senderName)
                        if (request == null) {
                            chatNotice = "The message is being held safely, but NeaRer couldn't save the contact request yet."
                            return@runOnUiThread
                        }
                        chatNotice = "Message request from " + request.displayName + " · NR-" + request.peerId.takeLast(4) + ". Review it in Chats."
                        return@runOnUiThread
                    }
                    var safelyStored = false
                    if (contentBody.startsWith("NR_TYPING:")) {
                        val actorPeerId = nearbyTransport?.stableIdentityForEndpoint(id).orEmpty()
                        safelyStored = applyIncomingTyping(contentBody.removePrefix("NR_TYPING:"), actorPeerId)
                    } else if (contentBody.startsWith("NR_DELETE:")) {
                        val actorPeerId = nearbyTransport?.stableIdentityForEndpoint(id).orEmpty()
                        safelyStored = applyIncomingChatDelete(contentBody.removePrefix("NR_DELETE:"), actorPeerId)
                    } else if (contentBody.startsWith("NR_DELETE_ACK:")) {
                        val actorPeerId = nearbyTransport?.stableIdentityForEndpoint(id).orEmpty()
                        safelyStored = applyIncomingChatDeleteAcknowledgement(contentBody.removePrefix("NR_DELETE_ACK:"), actorPeerId)
                    } else if (contentBody.startsWith("NR_READ_RECEIPT:")) {
                        val actorPeerId = nearbyTransport?.stableIdentityForEndpoint(id).orEmpty()
                        safelyStored = applyIncomingChatReadReceipt(contentBody.removePrefix("NR_READ_RECEIPT:"), actorPeerId)
                    } else if (contentBody.startsWith("NR_REACTION:")) {
                        val actorPeerId = nearbyTransport?.stableIdentityForEndpoint(id).orEmpty()
                        safelyStored = applyIncomingChatReaction(contentBody.removePrefix("NR_REACTION:"), actorPeerId)
                    } else if (contentBody.startsWith("NR_EDIT:")) {
                        val actorPeerId = nearbyTransport?.stableIdentityForEndpoint(id).orEmpty()
                        safelyStored = applyIncomingChatEdit(contentBody.removePrefix("NR_EDIT:"), actorPeerId)
                    } else if (contentBody.startsWith("NR_PROFILE:")) {
                        safelyStored = applyIncomingChatProfile(contentBody.removePrefix("NR_PROFILE:"), stableSenderId)
                    } else if (contentBody.startsWith("NR_COMMUNITY:")) {
                        val senderPeerId = nearbyTransport?.stableIdentityForEndpoint(id).orEmpty()
                        val communityBody = contentBody.removePrefix("NR_COMMUNITY:")
                        val packet = try { JSONObject(communityBody) } catch (_: Exception) { JSONObject() }
                        val type = packet.optString("type")
                        if (!CommunityIngressPolicy.isValid(communityBody, senderPeerId)) {
                            communityNotice = "An invalid or unauthenticated community packet was rejected before processing."
                        } else {
                        // Never mutate group/game state until packet shape and transport identity pass.
                        val code = packet.optString("code")
                        val groupBefore = communityGroups.firstOrNull { it.code == code }
                        val messageBefore = communityMessages.firstOrNull {
                            it.groupCode == code && it.id == packet.optString("messageId")
                        }
                        handleCommunityPacket(senderName, senderPeerId, communityBody)
                        val group = communityGroups.firstOrNull { it.code == code }
                        val accepted = when (type) {
                            "group_created" -> group != null && CommunityGroupPolicy.canManageGroup(group, senderPeerId) &&
                                NeaRerIdentity.normalize(senderPeerId) == senderPeerId
                            "group_join" -> group != null && CommunityGroupPolicy.canManageGroup(group, nearbyTransport?.localIdentityId()) &&
                                CommunityGroupPolicy.isMember(group, senderPeerId)
                            "group_removed" -> group == null &&
                                ChatPrivacyPolicy.normalizePeerId(senderPeerId)?.let {
                                    it == ChatPrivacyPolicy.normalizePeerId(packet.optString("ownerPeerId"))
                                } == true &&
                                ChatPrivacyPolicy.normalizePeerId(nearbyTransport?.localIdentityId())?.let {
                                    it == ChatPrivacyPolicy.normalizePeerId(packet.optString("memberPeerId"))
                                } == true &&
                                TrustedPeerKeyStore.hasPinnedPeer(this@MainActivity, senderPeerId)
                            "group_member_removed" -> {
                                val original = groupBefore
                                val actorId = NeaRerIdentity.normalize(packet.optString("actorPeerId"))
                                val ownerId = NeaRerIdentity.normalize(packet.optString("ownerPeerId"))
                                val targetId = NeaRerIdentity.normalize(packet.optString("memberPeerId"))
                                val actorRole = original?.let { CommunityAdminPolicy.roleFor(senderPeerId, it.ownerPeerId, it.adminPeerIds.toSet()) }
                                val targetRole = original?.let { CommunityAdminPolicy.roleFor(nearbyTransport?.localIdentityId().orEmpty(), it.ownerPeerId, it.adminPeerIds.toSet()) }
                                original != null && group == null &&
                                    actorId == NeaRerIdentity.normalize(senderPeerId) &&
                                    ownerId == NeaRerIdentity.normalize(original.ownerPeerId) &&
                                    targetId == NeaRerIdentity.normalize(nearbyTransport?.localIdentityId()) &&
                                    TrustedPeerKeyStore.hasPinnedPeer(this@MainActivity, senderPeerId) &&
                                    CommunityAdminPolicy.mayPerform(actorRole, CommunityAdminPolicy.Action.REMOVE_MEMBER, targetRole)
                            }
                            "group_members" -> {
                                val packetOwnerId = packet.optString("ownerPeerId")
                                val packetIds = packet.optJSONArray("memberPeerIds")
                                val incomingPeerIds = packetIds?.let { array ->
                                    (0 until array.length()).map { array.optString(it) }
                                }.orEmpty()
                                val adminArray = packet.optJSONArray("adminPeerIds")
                                val incomingAdmins = adminArray?.let { array ->
                                    (0 until array.length()).map { array.optString(it) }
                                } ?: group?.adminPeerIds.orEmpty()
                                val localPeerId = nearbyTransport?.localIdentityId().orEmpty()
                                group != null && CommunityRosterPolicy.mayAcknowledgeRosterUpdate(
                                    packetOwnerId, senderPeerId, incomingPeerIds, localPeerId,
                                    group.ownerPeerId, group.memberPeerIds
                                ) && CommunityAdminPolicy.validAdminRoster(packetOwnerId, incomingAdmins, incomingPeerIds.toSet()) &&
                                    group.memberPeerIds == incomingPeerIds && group.adminPeerIds == incomingAdmins
                            }
                            "group_invite" -> {
                                val ownerId = packet.optString("ownerPeerId")
                                val ownerMatches = if (group != null) {
                                    ChatPrivacyPolicy.normalizePeerId(ownerId) == ChatPrivacyPolicy.normalizePeerId(group.ownerPeerId)
                                } else ChatPrivacyPolicy.normalizePeerId(ownerId) == ChatPrivacyPolicy.normalizePeerId(senderPeerId)
                                val inviterRole = if (group != null) {
                                    CommunityAdminPolicy.roleFor(senderPeerId, group.ownerPeerId, group.adminPeerIds.toSet())
                                } else if (ownerMatches) {
                                    CommunityAdminPolicy.Role.OWNER
                                } else null
                                ownerMatches && CommunityGroupToolPolicy.validInvite(
                                    code, packet.optString("name"), ownerId, packet.optString("inviterPeerId"),
                                    packet.optString("inviteePeerId"), senderPeerId,
                                    nearbyTransport?.localIdentityId().orEmpty(), packet.optLong("createdAtMillis", 0L)
                                ) && inviterRole == CommunityAdminPolicy.Role.OWNER &&
                                    pendingCommunityInvites.any { it.code == code && it.inviterPeerId == senderPeerId }
                            }
                            "group_tool" -> {
                                val toolJson = packet.optJSONObject("tool")
                                val tool = if (group != null && toolJson != null)
                                    CommunityGroupToolPolicy.decode(toolJson.toString(), group.memberPeerIds.toSet()) else null
                                val role = group?.let { CommunityAdminPolicy.roleFor(senderPeerId, it.ownerPeerId, it.adminPeerIds.toSet()) }
                                group != null && tool != null && tool.groupCode == code &&
                                    ChatPrivacyPolicy.normalizePeerId(tool.creatorPeerId) == ChatPrivacyPolicy.normalizePeerId(senderPeerId) &&
                                    (role == CommunityAdminPolicy.Role.OWNER || role == CommunityAdminPolicy.Role.ADMIN) &&
                                    tool.votes.isEmpty() && tool.rsvps.isEmpty() &&
                                    communityTools.any { it.id == tool.id && it.groupCode == code }
                            }
                            "group_tool_vote" -> {
                                val tool = communityTools.firstOrNull { it.id == packet.optString("toolId") && it.groupCode == code }
                                group != null && tool != null &&
                                    ChatPrivacyPolicy.normalizePeerId(packet.optString("voterPeerId")) == ChatPrivacyPolicy.normalizePeerId(senderPeerId) &&
                                    CommunityGroupPolicy.isMember(group, senderPeerId) &&
                                    tool.votes[ChatPrivacyPolicy.normalizePeerId(senderPeerId)] == packet.optInt("option", -1) &&
                                    CommunityGroupToolPolicy.vote(tool, senderPeerId, packet.optInt("option", -1), true) != null
                            }
                            "group_tool_rsvp" -> {
                                val tool = communityTools.firstOrNull { it.id == packet.optString("toolId") && it.groupCode == code }
                                group != null && tool != null &&
                                    ChatPrivacyPolicy.normalizePeerId(packet.optString("rsvpPeerId")) == ChatPrivacyPolicy.normalizePeerId(senderPeerId) &&
                                    CommunityGroupPolicy.isMember(group, senderPeerId) &&
                                    tool.rsvps[ChatPrivacyPolicy.normalizePeerId(senderPeerId)] == packet.optString("answer") &&
                                    CommunityGroupToolPolicy.rsvp(tool, senderPeerId, packet.optString("answer"), true) != null
                            }
                            "group_tool_close" -> {
                                val tool = communityTools.firstOrNull { it.id == packet.optString("toolId") && it.groupCode == code }
                                group != null && tool != null &&
                                    ChatPrivacyPolicy.normalizePeerId(packet.optString("actorPeerId")) == ChatPrivacyPolicy.normalizePeerId(senderPeerId) &&
                                    tool.closed &&
                                    CommunityGroupToolPolicy.close(tool, senderPeerId, group.ownerPeerId, group.adminPeerIds.toSet()) != null
                            }
                            "group_message_delete" -> {
                                val targetRole = messageBefore?.let { CommunityAdminPolicy.roleFor(it.senderPeerId, group?.ownerPeerId.orEmpty(), group?.adminPeerIds.orEmpty().toSet()) }
                                val actorRole = group?.let { CommunityAdminPolicy.roleFor(senderPeerId, it.ownerPeerId, it.adminPeerIds.toSet()) }
                                group != null && messageBefore != null &&
                                    ChatPrivacyPolicy.normalizePeerId(packet.optString("actorPeerId")) == ChatPrivacyPolicy.normalizePeerId(senderPeerId) &&
                                    CommunityAdminPolicy.mayPerform(actorRole, CommunityAdminPolicy.Action.MODERATE_MESSAGE, targetRole) &&
                                    communityMessages.none { it.groupCode == code && it.id == packet.optString("messageId") }
                            }
                            "group_read_receipt" -> {
                                group != null && ChatPrivacyPolicy.normalizePeerId(senderPeerId) == ChatPrivacyPolicy.normalizePeerId(packet.optString("readerPeerId")) &&
                                    CommunityGroupPolicy.isMember(group, senderPeerId)
                            }
                            "group_message" -> {
                                val id = packet.optString("id")
                                group != null && CommunityGroupPolicy.isMember(group, senderPeerId) &&
                                    id.isNotBlank() && communityMessages.any { it.id == id && it.groupCode == code }
                            }
                            "broadcast", "ludo_invite", "ludo_accept", "ludo_reject", "ludo_action",
                            "ludo_chat", "ludo_end", "ludo_rematch", "ludo_state", "ludo_sync" -> true
                            else -> false
                        }
                        safelyStored = accepted && persistCommunityData()
                        }
                    } else if (decodedExpiry.alreadyExpired) {
                        safelyStored = true
                        chatNotice = "An expired message was discarded after reconnecting."
                    } else if (chatMessages.any { it.id == messageId }) {
                        safelyStored = true
                    } else {
                        val quoteValid = ChatReplyPolicy.isValidIncomingQuote(replyToMessageId, replyToPreview, replyToSender)
                        if ((replyToMessageId != null || replyToPreview != null || replyToSender != null) && !quoteValid) {
                            chatNotice = "A message with invalid reply details was rejected."
                        } else {
                            chatMessages.add(ChatMessage(
                                messageId, contentBody, outgoing = false, delivery = "Received",
                                conversationId = nearbyTransport?.stableIdentityForEndpoint(id).orEmpty(),
                                conversationName = senderName,
                                replyToMessageId = replyToMessageId,
                                replyToPreview = replyToPreview,
                                replyToSender = replyToSender,
                                expiresAtMillis = if (decodedExpiry.hasSenderPolicy) decodedExpiry.expiresAtMillis else
                                    ChatPrivacyPolicy.expiresAtMillis(
                                        System.currentTimeMillis(), ChatLocalPrivacyStore.expiryDuration(this@MainActivity)
                                    )
                            ))
                            safelyStored = persistMessages()
                            if (safelyStored) {
                                trimChatMessages()
                                PrivateMessageNotification.show(
                                    this@MainActivity, messageId, isNewMessage = true,
                                    inboxPersisted = true, conversationId = stableSenderId
                                )
                                chatNotice = "New offline message received from $senderName."
                            } else {
                                chatMessages.removeAll { it.id == messageId }
                                chatNotice = "Message received, but could not be saved. Delivery was not confirmed."
                            }
                        }
                    }
                    if (safelyStored) acknowledge()
                }
            }
            override fun onMeshMessage(originPeerId: String, senderName: String, messageId: String, body: String, acknowledge: () -> Boolean) {
                onMeshMessageWithReply(originPeerId, senderName, messageId, body, null, null, null, acknowledge)
            }
            override fun onMeshMessageWithReply(
                originPeerId: String, senderName: String, messageId: String, body: String,
                replyToMessageId: String?, replyToPreview: String?, replyToSender: String?,
                acknowledge: () -> Boolean
            ) {
                runOnUiThread {
                    if (BlockedPeerPolicy.normalize(originPeerId) == null || isBlockedChatPeer(originPeerId)) {
                        chatNotice = "A message from an unverified or blocked person was ignored."
                        // This callback is a replay from the service's already-acknowledged durable inbox.
                        // Retire the stale entry without creating a chat row.
                        acknowledge()
                        return@runOnUiThread
                    }
                    val decodedExpiry = ChatExpiryEnvelope.decode(body, System.currentTimeMillis())
                    if (decodedExpiry == null) {
                        chatNotice = "A message with invalid expiry information was rejected."
                        acknowledge()
                        return@runOnUiThread
                    }
                    val contentBody = decodedExpiry.body
                    if (!TrustedPeerKeyStore.hasPinnedPeer(this@MainActivity, originPeerId)) {
                        chatNotice = "A nearby message from an unverified person was rejected."
                        acknowledge()
                        return@runOnUiThread
                    }
                    if (!contentBody.startsWith("NR_COMMUNITY:") && !contentBody.startsWith("NR_PROFILE:") && isUnknownChatPeer(originPeerId)) {
                        if (contentBody.startsWith("NR_")) {
                            chatNotice = "An update from an unknown person was ignored until their contact request is accepted."
                            acknowledge()
                            return@runOnUiThread
                        }
                        val request = ChatContactRequestStore.upsert(this@MainActivity, originPeerId, senderName)
                        if (request == null) {
                            chatNotice = "The message is being held safely, but NeaRer couldn't save the contact request yet."
                            return@runOnUiThread
                        }
                        chatNotice = "Message request from " + request.displayName + " · NR-" + request.peerId.takeLast(4) + ". Review it in Chats."
                        return@runOnUiThread
                    }
                    var safelyStored = false
                    if (contentBody.startsWith("NR_TYPING:")) {
                        safelyStored = applyIncomingTyping(contentBody.removePrefix("NR_TYPING:"), originPeerId)
                    } else if (contentBody.startsWith("NR_DELETE:")) {
                        safelyStored = applyIncomingChatDelete(contentBody.removePrefix("NR_DELETE:"), originPeerId)
                    } else if (contentBody.startsWith("NR_DELETE_ACK:")) {
                        safelyStored = applyIncomingChatDeleteAcknowledgement(contentBody.removePrefix("NR_DELETE_ACK:"), originPeerId)
                    } else if (contentBody.startsWith("NR_READ_RECEIPT:")) {
                        safelyStored = applyIncomingChatReadReceipt(contentBody.removePrefix("NR_READ_RECEIPT:"), originPeerId)
                    } else if (contentBody.startsWith("NR_REACTION:")) {
                        safelyStored = applyIncomingChatReaction(contentBody.removePrefix("NR_REACTION:"), originPeerId)
                    } else if (contentBody.startsWith("NR_EDIT:")) {
                        safelyStored = applyIncomingChatEdit(contentBody.removePrefix("NR_EDIT:"), originPeerId)
                    } else if (contentBody.startsWith("NR_PROFILE:")) {
                        safelyStored = applyIncomingChatProfile(contentBody.removePrefix("NR_PROFILE:"), originPeerId)
                    } else if (decodedExpiry.alreadyExpired) {
                        safelyStored = true
                        chatNotice = "An expired message was discarded after reconnecting."
                    } else if (chatMessages.any { it.id == messageId }) {
                        safelyStored = true
                    } else {
                        val quoteValid = ChatReplyPolicy.isValidIncomingQuote(replyToMessageId, replyToPreview, replyToSender)
                        if ((replyToMessageId != null || replyToPreview != null || replyToSender != null) && !quoteValid) {
                            chatNotice = "A message with invalid reply details was rejected."
                        } else {
                            chatMessages.add(ChatMessage(
                                messageId, contentBody, outgoing = false, delivery = "Received",
                                conversationId = originPeerId, conversationName = senderName,
                                replyToMessageId = replyToMessageId, replyToPreview = replyToPreview,
                                replyToSender = replyToSender,
                                expiresAtMillis = if (decodedExpiry.hasSenderPolicy) decodedExpiry.expiresAtMillis else
                                    ChatPrivacyPolicy.expiresAtMillis(
                                        System.currentTimeMillis(), ChatLocalPrivacyStore.expiryDuration(this@MainActivity)
                                    )
                            ))
                            safelyStored = persistMessages()
                            if (safelyStored) {
                                trimChatMessages()
                                PrivateMessageNotification.show(
                                    this@MainActivity, messageId, isNewMessage = true,
                                    inboxPersisted = true, conversationId = originPeerId
                                )
                                chatNotice = "New offline message received from $senderName."
                            } else {
                                chatMessages.removeAll { it.id == messageId }
                                chatNotice = "Message received, but could not be saved. Delivery was not confirmed."
                            }
                        }
                    }
                    if (safelyStored) acknowledge()
                }
            }
            override fun onMessageStatus(messageId: String, status: String) {
                runOnUiThread {
                    val index = chatMessages.indexOfFirst { it.id == messageId }
                    if (index >= 0) {
                        chatMessages[index] = chatMessages[index].copy(delivery = status)
                        persistMessages()
                        chatNotice = when (status) {
                            "Delivered" -> "Your message was received by the other NeaRer phone."
                            "Queued" -> "Not delivered yet. NeaRer saved it and will retry when this person reconnects."
                            "Blocked" -> "Message not sent because this person is blocked."
                            else -> "Message delivery failed. Reconnect and try again."
                        }
                    }

                    val ref = communityDeliveryRefs[messageId]
                    if (ref != null) {
                        val communityIndex = communityMessages.indexOfFirst { it.id == ref.communityMessageId }
                        if (communityIndex >= 0) {
                            val previous = communityMessages[communityIndex]
                            val communityStatus = if (status == "Blocked") "Failed" else status
                            val updated = CommunityDeliveryPolicy.applyStatus(previous.deliveryByPeerId, ref.peerId, communityStatus)
                            if (updated != null) {
                                communityMessages[communityIndex] = previous.copy(deliveryByPeerId = updated)
                                if (status == "Delivered") communityDeliveryRefs.remove(messageId)
                                if (!persistCommunityData()) {
                                    // Keep the in-memory receipt; retry persistence when the
                                    // activity pauses/resumes because transport ACK has retired.
                                    communityNotice = "A group delivery receipt is updated on this phone but could not yet be saved to disk."
                                }
                            }
                        } else if (status == "Delivered") {
                            communityDeliveryRefs.remove(messageId)
                            persistCommunityData()
                        }
                    }
                }
            }
            // The transport's combined callback below handles ordinary progress updates.
            // This legacy callback remains for the completed-payload notification path.
            override fun onFileProgress(id: String, payloadId: Long, name: String, transferred: Long, total: Long, incoming: Boolean) {
                if (incoming && total > 0L && transferred >= total) {
                    runOnUiThread {
                        incomingTransferName = name
                        incomingProgress = 1f
                    }
                }
            }
            override fun onFileTransferUpdate(
                id: String,
                payloadId: Long,
                name: String,
                transferred: Long,
                total: Long,
                incoming: Boolean,
                snapshot: TransferSpeedSnapshot
            ) {
                runOnUiThread {
                    // One main-thread dispatch now carries both progress and measured
                    // throughput; the old path queued two UI tasks for every SDK update.
                    val rate = snapshot.recentBytesPerSecond.toLong().coerceAtLeast(0L)
                    val peak = snapshot.peakWindowBytesPerSecond.toLong().coerceAtLeast(0L)
                    val fraction = snapshot.progressFraction
                        ?: if (total > 0L) (transferred.toDouble() / total.toDouble()).coerceIn(0.0, 1.0).toFloat()
                        else 0f
                    val isGroupTransfer = !incoming && id in groupShareProgress.keys
                    val isPausedTransfer = !incoming &&
                        nearbyTransport?.canResumeOutgoingHyperTransfer(payloadId) == true
                    if (incoming) {
                        incomingRateBytesPerSecond = rate
                        incomingAverageRateBytesPerSecond = snapshot.averageBytesPerSecond.toLong().coerceAtLeast(0L)
                        incomingPeakRateBytesPerSecond = peak
                        incomingTransferName = name
                    } else {
                        outgoingRateBytesPerSecond = rate
                        outgoingAverageRateBytesPerSecond = snapshot.averageBytesPerSecond.toLong().coerceAtLeast(0L)
                        outgoingPeakRateBytesPerSecond = peak
                        if (isGroupTransfer) {
                            val peerName = connectedNearbyPeers[id] ?: "Nearby phone"
                            groupShareProgress[id] = SharePeerProgress(
                                peerName, name, fraction,
                                when {
                                    isPausedTransfer -> "Sending paused"
                                    fraction >= 1f -> "Checking the saved file…"
                                    else -> "Sending"
                                },
                                paused = isPausedTransfer,
                                canPause = nearbyTransport?.canPauseOutgoingHyperTransfer(payloadId) == true,
                                endpointId = id
                            )
                        } else {
                            activeOutgoingFileName = name
                            activeOutgoingFileBytes = total
                            if (outgoingTransferId?.startsWith("hyper:") != true) {
                                outgoingTransferId = "nearby:$payloadId"
                            }
                            outgoingTransferPaused = isPausedTransfer
                        }
                    }
                    if (incoming) incomingProgress = fraction else if (!isGroupTransfer) outgoingProgress = fraction

                    val currentRateText = when {
                        rate >= 1_000_000L -> String.format(java.util.Locale.US, "%.1f MB/s", rate / 1_000_000.0)
                        rate >= 1_000L -> String.format(java.util.Locale.US, "%.0f KB/s", rate / 1_000.0)
                        else -> ""
                    }
                    val peakText = if (peak > rate && peak >= 1_000L) {
                        if (peak >= 1_000_000L) String.format(java.util.Locale.US, " • peak %.1f MB/s", peak / 1_000_000.0)
                        else String.format(java.util.Locale.US, " • peak %.0f KB/s", peak / 1_000.0)
                    } else ""
                    val remaining = if (total > transferred && rate > 0L) (total - transferred) / rate else -1L
                    val etaText = if (remaining >= 0L) " • ~${remaining / 60}:${(remaining % 60).toString().padStart(2, '0')} left" else ""
                    val action = if (incoming) "Receiving" else "Sending"
                    val speedText = if (currentRateText.isBlank()) "" else " • $currentRateText$peakText"
                    chatNotice = when {
                        isPausedTransfer -> "Sending paused. Your saved progress is safe."
                        total > 0L -> "$action $name • ${(fraction * 100).toInt()}%$speedText$etaText"
                        else -> "$action $name…"
                    }
                }
            }
            override fun onOutgoingTransferRestored(
                id: String, payloadId: Long, name: String, sizeBytes: Long, paused: Boolean
            ) {
                runOnUiThread {
                    activeOutgoingFileName = name
                    activeOutgoingFileBytes = sizeBytes
                    outgoingTransferId = "nearby:$payloadId"
                    outgoingProgress = 0f
                    outgoingTransferPaused = paused
                    chatNotice = if (paused) {
                        "A paused transfer is ready. Reconnect to the same phone and tap Continue."
                    } else {
                        "Restoring your saved transfer to the same phone…"
                    }
                }
            }
            override fun onIncomingHyperTransferOffer(
                id: String, peerId: String, offer: HyperTransferTcpOfferCodec.Offer
            ) {
                runOnUiThread {
                    if (pendingHyperTransferOffer == null) {
                        pendingHyperTransferOffer = PendingHyperTransferOfferUi(id, peerId, offer)
                    } else {
                        // Never replace an offer while the user is reviewing it.
                        nearbyServiceBinder?.respondToHyperTransferTcpOffer(id, offer.transferId, false)
                    }
                }
            }
            override fun onHyperTransferOfferDecision(
                id: String, peerId: String, decision: HyperTransferTcpOfferCodec.Decision
            ) {
                runOnUiThread {
                    chatNotice = if (decision.accepted) {
                        "The recipient approved the secure transfer. Establishing the protected Wi-Fi Direct session…"
                    } else {
                        "The recipient declined the secure transfer."
                    }
                }
            }
            override fun onFileReceived(id: String, name: String, file: File) {
                val isAppBundle = isNeaRerAppBundle(file)
                val senderPeerId = runCatching { nearbyTransport?.stableIdentityForEndpoint(id) }.getOrNull()
                val voiceDurationMillis = readVoiceNoteDurationMillis(file, name)
                val voiceWaveform = readVoiceNoteWaveform(file, name, voiceDurationMillis)
                runOnUiThread {
                    incomingTransferName = null
                    incomingProgress = 0f
                    val catalogSaved = rememberReceivedFile(name, file, isAppBundle, senderPeerId, voiceDurationMillis, voiceWaveform)
                    recordNearbyTransfer("Received", name, file.length(), "Complete")
                    incomingRateBytesPerSecond = 0L
                    incomingAverageRateBytesPerSecond = 0L
                    incomingPeakRateBytesPerSecond = 0L
                    chatNotice = when {
                        !catalogSaved -> "Received $name, but NeaRer could not save its library details. Keep the app's received files folder intact."
                        isAppBundle -> "Received an app bundle: $name. Review it and tap Install when ready."
                        else -> "Received and saved: $name. Tap it below to open."
                    }
                    ReceivedFileNotification.show(this@MainActivity, name, file.length())
                }
            }
            override fun onFileTransferSaved(id: String, payloadId: Long, name: String) {
                runOnUiThread {
                    val previous = groupShareProgress[id] ?: return@runOnUiThread
                    groupShareProgress[id] = previous.copy(progress = 1f, status = "Saved")
                    if (groupShareProgress.isNotEmpty() && groupShareProgress.values.all { it.status == "Saved" }) {
                        outgoingTransferId = null
                        outgoingProgress = 0f
                        outgoingTransferPaused = false
                        chatNotice = "Files sent and saved on all selected phones."
                    }
                }
            }
            override fun onFileTransferFailed(id: String, name: String, reason: String) {
                runOnUiThread {
                    val previous = groupShareProgress[id]
                    if (previous != null) {
                        groupShareProgress[id] = previous.copy(status = "Not sent: " + reason.take(70))
                        if (groupShareProgress.isNotEmpty() &&
                            groupShareProgress.values.all { it.status == "Saved" || it.status.startsWith("Not sent:") }) {
                            outgoingTransferId = null
                            outgoingProgress = 0f
                            chatNotice = "Group transfer finished. Check which phones saved the files."
                        }
                    } else if (outgoingTransferId == "bundle:preparing") {
                        outgoingTransferId = null
                        outgoingProgress = 0f
                        chatNotice = "Could not prepare the selected files: " + reason
                    }
                }
            }
            override fun onFileStatus(message: String) {
                runOnUiThread {
                    chatNotice = message
                    if (message.startsWith("Transfer paused.") ||
                        message.startsWith("HyperTransfer paused safely") ||
                        message.startsWith("Nearby outgoing file transfer paused") ||
                        message.startsWith("Connection ended. Your saved transfer")) {
                        outgoingTransferPaused = true
                    }
                    if (message.startsWith("Continuing your transfer") ||
                        message.startsWith("Resuming") ||
                        message.startsWith("File sent to the nearby phone") ||
                        message.startsWith("Verified and saved on the recipient's phone:")) {
                        outgoingTransferPaused = false
                    }
                    if ((message.startsWith("File sent to the nearby phone") && groupShareProgress.isEmpty()) ||
                        message.startsWith("Nearby file transfer failed") ||
                        message.startsWith("Nearby file transfer paused") ||
                        message.startsWith("Could not start file transfer") ||
                        message.startsWith("Could not send file details") ||
                        message.startsWith("File could not be prepared")) {
                        outgoingTransferId = null
                        outgoingProgress = 0f
                        if (message.startsWith("File sent to the nearby phone")) {
                            completeNearbyQueuedFileAfterDelivery()
                        } else if (nearbyQueueTotal > 0) {
                            // Keep the active file and remaining queue for retry after reconnect.
                            persistNearbyFileQueue()
                            chatNotice = message + " Your transfer is saved; reconnect to retry it."
                        }
                    }
                    if (message.startsWith("Nearby file transfer failed")) {
                        incomingTransferName = null
                        incomingProgress = 0f
                    }
                    if (message.startsWith("Verified and saved on the recipient's phone:")) {
                        val wasHyperTransfer = outgoingTransferId?.startsWith("hyper:") == true
                        if (wasHyperTransfer) {
                            outgoingTransferId = null
                            outgoingProgress = 0f
                            if (nearbyQueueTotal > 0) {
                                completeNearbyQueuedFileAfterDelivery()
                            } else {
                                completeDirectQueuedFile(true)
                            }
                        }
                    }
                    if (message.startsWith("HyperTransfer stopped safely:") ||
                        message.startsWith("Secure HyperTransfer authentication failed.") ||
                        message.startsWith("Could not prepare the secure HyperTransfer file:") ||
                        message.startsWith("The secure HyperTransfer offer could not be sent.") ||
                        message.startsWith("The recipient declined ")) {
                        if (outgoingTransferId?.startsWith("hyper:") == true) {
                            outgoingTransferId = null
                            outgoingProgress = 0f
                            if (nearbyQueueTotal > 0) persistNearbyFileQueue()
                        }
                    }
                }
            }
    }

    private var displayName by mutableStateOf("NeaRer User")
    private var onboardingComplete by mutableStateOf(false)
    private var onboardingSaveInProgress = false
    private var profileSaveInProgress = false
    private var profileAvatarId by mutableStateOf("orbit")
    private var profilePhotoPath by mutableStateOf<String?>(null)
    private var hybridSearching by mutableStateOf(false)
    private var pendingHybridEndpoint: String? = null
    private var hybridConnected = false
    private var hybridConnectedEndpoint: String? = null
    private var hybridConnectedStableId: String? = null
    private var nearbyQueuePeerStableId: String? = null
    private var meshRelayEnabled by mutableStateOf(false)
    private val discoveryHandler = Handler(Looper.getMainLooper())
    private var discoveryTimeout: Runnable? = null
    private var discoveryGeneration = 0
    private var connectingAddress by mutableStateOf<String?>(null)
    private var connectedDeviceName by mutableStateOf<String?>(null)
    private var connectionMessage by mutableStateOf("Not connected")
    private var incomingRequesterName by mutableStateOf<String?>(null)
    private var approvalMessage by mutableStateOf("Waiting for app approval")
    private var pairingCode by mutableStateOf<String?>(null)
    private var pendingHyperTransferOffer by mutableStateOf<PendingHyperTransferOfferUi?>(null)
    private var chatReady by mutableStateOf(false)
    private var transportStarted = false
    private var serverSocket: ServerSocket? = null
    private var peerSocket: Socket? = null
    private var peerWriter: PrintWriter? = null
    private val writerLock = Any()
    private val receivedMessageIds = ConcurrentHashMap.newKeySet<String>()
    private val io = Executors.newCachedThreadPool()
    private val approvalDecision = LinkedBlockingQueue<Boolean>()
    private val chatMessages = mutableStateListOf<ChatMessage>()
    // Prevent writes from replacing the persisted snapshot until its background restore is reconciled.
    private var chatHistoryRestorePending = true
    private val communityGroups = mutableStateListOf<CommunityGroup>()
    private val communityMessages = mutableStateListOf<CommunityChatMessage>()
    private val communityTools = mutableStateListOf<CommunityGroupTool>()
    private val pendingCommunityInvites = mutableStateListOf<PendingCommunityInvite>()
    // Maps durable transport copies back to their group bubble and stable recipient.
    // This survives process restart so late ACKs update the correct group message.
    private val communityDeliveryRefs = ConcurrentHashMap<String, CommunityDeliveryRef>()
    // Prevent community writes from replacing the persisted snapshot before async restore finishes.
    private var communityRestorePending = true
    private var communityToolsRestorePending = true
    private var communityDataDirty = false
    private var selectedCommunityCode by mutableStateOf<String?>(null)
    private var communityNotice by mutableStateOf("Create or join a nearby group.")
    private var incomingGameInvite by mutableStateOf<GameInvite?>(null)
    private var activeGame by mutableStateOf<LudoNetworkMatch?>(null)
    private val gameChatMessages = mutableStateListOf<String>()
    private val receivedFiles = mutableStateListOf<ReceivedFile>()
    private val sentMediaCatalog = mutableStateListOf<SentMediaEntry>()
    private var receivedFilesRestoreStarted = false
    private val nearbyTransferHistory = mutableStateListOf<NearbyTransferRecord>()
    // Do not write a partial transfer list over disk before its saved history is restored.
    private var transferHistoryRestorePending = true
    private var transferHistoryRestoreReady = false
    private var transferHistoryDirty = false
    private var activeOutgoingFileName = "shared-file"
    private var activeOutgoingFileBytes = 0L
    private val pendingDirectOutgoing = ConcurrentHashMap<String, DirectOutgoingTransfer>()
    // Legacy Wi-Fi Direct sends multi-select baskets sequentially to bound memory and receiver load.
    private val directFileQueue = SequentialTransferQueue<Uri>()
    private val incomingTransfers = ConcurrentHashMap<String, IncomingTransfer>()
    private val cancelledOutgoingTransfers = ConcurrentHashMap.newKeySet<String>()
    private var outgoingTransferId by mutableStateOf<String?>(null)
    private var outgoingProgress by mutableStateOf(0f)
    private var outgoingTransferPaused by mutableStateOf(false)
    // ContentResolver calls can block on remote/document providers; keep selection checks off the UI thread.
    private var fileSelectionCheckPending by mutableStateOf(false)
    private var nearbyQueueMetadataLookupPending by mutableStateOf(false)
    // Nearby multi-file jobs are sent one file at a time to protect slower phones.
    private val pendingNearbyFileQueue = java.util.ArrayDeque<Uri>()
    // FIFO persistence prevents stale queue snapshots from overwriting newer state.
    private val nearbyQueuePersistence = NearbyQueuePersistence.executor
    private var nearbyQueuePersistenceRevision = 0L
    // Keep the active item separate so a dropped connection or app restart can retry it.
    private var currentNearbyQueuedFile: Uri? = null
    // Prevent new sends from racing the asynchronous recovery of a previously saved job.
    private var nearbyQueueRestorePending by mutableStateOf(false)
    private var nearbyQueueTotal = 0
    private var nearbyQueueCompleted = 0
    private var incomingTransferName by mutableStateOf<String?>(null)
    private var incomingProgress by mutableStateOf(0f)
    // These rates come from the transport's monotonic rolling-window meter.
    private var outgoingRateBytesPerSecond by mutableStateOf(0L)
    private var incomingRateBytesPerSecond by mutableStateOf(0L)
    private var outgoingAverageRateBytesPerSecond by mutableStateOf(0L)
    private var incomingAverageRateBytesPerSecond by mutableStateOf(0L)
    private var outgoingPeakRateBytesPerSecond by mutableStateOf(0L)
    private var incomingPeakRateBytesPerSecond by mutableStateOf(0L)
    // The legacy Wi-Fi Direct socket path uses the same monotonic goodput meter.
    private var directOutgoingSpeedMeter = TransferSpeedMeter()
    private val directIncomingSpeedMeters = ConcurrentHashMap<String, TransferSpeedMeter>()
    private var pendingExternalShareUris by mutableStateOf<List<Uri>>(emptyList())
    private var chatNotice by mutableStateOf("Messages are sent directly between connected phones.")
    private var activityResumed by mutableStateOf(false)
    private var chatExpirySweepJob: kotlinx.coroutines.Job? = null
    private var nearbyConnectionEpoch by mutableStateOf(0)
    private var readReceiptsEnabled by mutableStateOf(true)
    private var startupDiagnosticsLoaded by mutableStateOf(false)
    private var startupCrashReport by mutableStateOf<String?>(null)
    private var startupPreferencesLoaded by mutableStateOf(false)
    private var startupPreferencesFailed by mutableStateOf(false)
    private var typingPeerId by mutableStateOf<String?>(null)
    private var typingExpiresAt by mutableStateOf(0L)
    private var statusMessage by mutableStateOf("Ready to find nearby Android phones.")
    private val nearbyDevices = mutableStateListOf<WifiP2pDevice>()
    private val wifiDirectUiListener = object : WifiDirectUiListener {
        override fun onStateChanged(state: String, detail: String) {
            runOnUiThread {
                scanning = state == WifiDirectConnectionCoordinator.State.DISCOVERING.name
                if (state == WifiDirectConnectionCoordinator.State.FAILED.name) {
                    finishDiscovery()
                    statusMessage = detail
                } else if (state == WifiDirectConnectionCoordinator.State.DISCONNECTED.name &&
                    (transportStarted || connectedDeviceName != null)) {
                    updateConnectionState(WifiP2pInfo())
                } else if (state == WifiDirectConnectionCoordinator.State.DISCOVERING.name) {
                    statusMessage = detail
                }
            }
        }

        override fun onPeersChanged(peers: List<WifiDirectPeerSnapshot>) {
            runOnUiThread {
                nearbyDevices.clear()
                nearbyDevices.addAll(peers.map { peer ->
                    WifiP2pDevice().apply {
                        deviceName = peer.name
                        deviceAddress = peer.address
                        status = peer.status
                    }
                })
                if (scanning) finishDiscovery()
                statusMessage = if (nearbyDevices.isEmpty()) {
                    "No nearby Wi-Fi Direct devices found yet. Keep both phones nearby and scan again."
                } else {
                    "${nearbyDevices.size} nearby device(s) found. Select one to request a connection."
                }
            }
        }

        override fun onLinkReady(isGroupOwner: Boolean, groupOwnerAddress: java.net.InetAddress) {
            runOnUiThread {
                val info = WifiP2pInfo().apply {
                    groupFormed = true
                    this.isGroupOwner = isGroupOwner
                    this.groupOwnerAddress = groupOwnerAddress
                }
                updateConnectionState(info)
            }
        }
    }

    private inline fun <T> traceStartupSection(name: String, block: () -> T): T {
        android.os.Trace.beginSection(name)
        return try {
            block()
        } finally {
            android.os.Trace.endSection()
        }
    }

    // AndroidX lint does not carry Media3 opt-in markers through these nested Compose call sites.
    // Keep this suppression on the entry point rather than broadening it to the whole Activity.
    @android.annotation.SuppressLint("UnsafeOptInUsageError")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        captureExternalShareIntent(intent)
        window.statusBarColor = android.graphics.Color.rgb(7, 24, 42)
        window.navigationBarColor = android.graphics.Color.rgb(7, 24, 42)
        window.decorView.systemUiVisibility = 0
        // Check crash recovery and load the small startup settings snapshot off the UI thread.
        // A previous fatal crash must be shown before we start normal services or restore UI state.
        ultraSpeedRestartRequired = false
        nearbyTransport = null
        meshRelayEnabled = false
        lifecycleScope.launch {
            val bootstrap = try {
                withContext(Dispatchers.IO) {
                    val crashReport = getSharedPreferences("nearer_diagnostics", Context.MODE_PRIVATE)
                        .getString("nearer_startup_crash", null)
                    if (!crashReport.isNullOrBlank()) {
                        null to crashReport
                    } else {
                        val preferences = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                        preferences.edit().putBoolean("mesh_relay_enabled", false).apply()
                        val initial = InitialPreferences(
                            ultraSpeedMode = preferences.getBoolean("ultra_speed_mode", false),
                            readReceiptsEnabled = preferences.getBoolean("read_receipts_enabled", true),
                            displayName = preferences.getString("display_name", "NeaRer User")
                                ?.take(24)?.ifBlank { "NeaRer User" } ?: "NeaRer User",
                            onboardingComplete = preferences.getBoolean("onboarding_complete", false),
                            profileAvatarId = preferences.getString("profile_avatar_id", "orbit") ?: "orbit",
                            profilePhotoPath = preferences.getString("profile_photo_path", null)
                        )
                        initial to null
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null to null
            }
            startupDiagnosticsLoaded = true
            val crashReport = bootstrap.second
            if (!crashReport.isNullOrBlank()) {
                startupCrashReport = crashReport
                return@launch
            }
            val initial = bootstrap.first
            if (initial == null) {
                // Do not show first-run onboarding when persisted settings could not be read.
                startupPreferencesFailed = true
                statusMessage = "NeaRer could not read your saved startup settings. Your profile has not been changed."
                return@launch
            }
            ultraSpeedMode = initial.ultraSpeedMode
            readReceiptsEnabled = initial.readReceiptsEnabled
            displayName = initial.displayName
            onboardingComplete = initial.onboardingComplete
            profileAvatarId = initial.profileAvatarId
            profilePhotoPath = initial.profilePhotoPath
            runCatching { nearbyTransport?.setDisplayName(displayName) }

            traceStartupSection("NeaRer.restoreLocalData") {
                runCatching { restoreLocalData() }.onFailure {
                    statusMessage = "NeaRer opened, but some saved local data could not be restored."
                }
            }
            traceStartupSection("NeaRer.restoreTransferHistory") {
                runCatching { restoreNearbyTransferHistory() }
                runCatching { restoreSentMediaCatalog() }
            }
            traceStartupSection("NeaRer.scheduleFileQueueRestore") {
                runCatching { restoreNearbyFileQueue() }
            }
            traceStartupSection("NeaRer.restoreCommunity") {
                runCatching { restoreCommunityData() }
            }
            runCatching { restoreRecentlySeen() }

            startupPreferencesLoaded = true
            // onResume may have run while the bootstrap was still loading.
            if (activityResumed) startAlwaysReadyDiscovery()
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Midnight,
                surface = Panel,
                surfaceVariant = Panel,
                primary = Mint,
                onPrimary = Midnight,
                secondary = Gold,
                onSecondary = Midnight,
                tertiary = BrandBlue,
                onBackground = White,
                onSurface = White,
                onSurfaceVariant = Muted
            )) {
                if (!startupDiagnosticsLoaded) {
                    Surface(modifier = Modifier.fillMaxSize(), color = Midnight) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("NEARER", color = Gold, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                            Text("Checking saved recovery information…", color = Muted, fontSize = 14.sp)
                        }
                    }
                } else if (!startupCrashReport.isNullOrBlank()) {
                    StartupCrashRecoveryScreen(
                        report = startupCrashReport.orEmpty(),
                        onShare = {
                            val reportIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "NeaRer startup crash report")
                                putExtra(Intent.EXTRA_TEXT, startupCrashReport)
                            }
                            startActivity(Intent.createChooser(reportIntent, "Share NeaRer crash report"))
                        },
                        onRetry = {
                            lifecycleScope.launch {
                                val cleared = withContext(Dispatchers.IO) {
                                    getSharedPreferences("nearer_diagnostics", Context.MODE_PRIVATE)
                                        .edit().remove("nearer_startup_crash").commit()
                                }
                                if (cleared) recreate()
                                else statusMessage = "NeaRer could not clear the saved crash report. Please try again."
                            }
                        }
                    )
                } else if (startupPreferencesFailed) {
                    Surface(modifier = Modifier.fillMaxSize(), color = Midnight) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("NEARER", color = Gold, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                            Text(
                                "NeaRer could not read your saved settings. Your existing profile and messages have not been changed. Please close and reopen the app.",
                                color = White, fontSize = 14.sp
                            )
                        }
                    }
                } else if (!startupPreferencesLoaded) {
                    Surface(modifier = Modifier.fillMaxSize(), color = Midnight) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("NEARER", color = Gold, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                            Text("Getting your phone ready…", color = Muted, fontSize = 14.sp)
                        }
                    }
                } else if (onboardingComplete) {
                NeaRerHome(
                    status = statusMessage,
                    // Keep automatic SmartConnect discovery separate from the manual Wi-Fi Direct refresh spinner.
                    // Otherwise the screen would look permanently busy and disable its refresh action.
                    scanning = scanning,
                    devices = nearbyDevices,
                    connectingAddress = connectingAddress,
                    connectedDeviceName = connectedDeviceName,
                    connectionMessage = connectionMessage,
                    incomingRequesterName = incomingRequesterName,
                    approvalMessage = approvalMessage,
                    pairingCode = pairingCode,
                    chatReady = chatReady,
                    usingNearbyConnections = hybridConnected,
                    meshRecipients = meshRecipients.values.toList(),
                    selectedMeshRecipientId = selectedMeshRecipientId,
                    onSelectMeshRecipient = { selectedMeshRecipientId = it },
                    connectedPeerStableId = hybridConnectedStableId,
                    profileAbout = ChatLocalPrivacyStore.profileAbout(this@MainActivity),
                    profileVisibility = ChatLocalPrivacyStore.profileVisibility(this@MainActivity),
                    onSaveProfileAbout = { saveChatProfileAbout(it) },
                    onSaveProfileVisibility = { saveChatProfileVisibility(it) },
                    messages = chatMessages,
                    chatNotice = chatNotice,
                    incomingRateBytesPerSecond = incomingRateBytesPerSecond,
                    incomingAverageRateBytesPerSecond = incomingAverageRateBytesPerSecond,
                    incomingPeakRateBytesPerSecond = incomingPeakRateBytesPerSecond,
                    outgoingRateBytesPerSecond = outgoingRateBytesPerSecond,
                    outgoingAverageRateBytesPerSecond = outgoingAverageRateBytesPerSecond,
                    outgoingPeakRateBytesPerSecond = outgoingPeakRateBytesPerSecond,
                    externalShareUris = pendingExternalShareUris,
                    onExternalShareConsumed = { pendingExternalShareUris = emptyList() },
                    receivedFiles = receivedFiles,
                    sentMedia = sentMediaCatalog.toList(),
                    onOpenSentMedia = ::openSentMedia,
                    transferHistory = nearbyTransferHistory.toList(),
                    onSendMessage = ::sendChatMessage,
                    activityResumed = activityResumed,
                    connectionEpoch = nearbyConnectionEpoch,
                    onMarkConversationRead = { peerId -> markConversationRead(peerId ?: hybridConnectedStableId) },
                    readReceiptsEnabled = readReceiptsEnabled,
                    onReadReceiptsEnabledChange = ::persistReadReceiptsEnabled,
                    onRequestNotifications = ::requestChatNotifications,
                    typingIndicator = typingPeerId == (selectedMeshRecipientId ?: hybridConnectedStableId) &&
                        typingExpiresAt > System.currentTimeMillis(),
                    onTyping = { typing -> sendTypingIndicator(selectedMeshRecipientId ?: hybridConnectedStableId, typing) },
                    onDeleteMessageForEveryone = ::deleteChatMessageForEveryone,
                    onDeleteMessage = ::deleteChatMessage,
                    onEditMessage = ::editChatMessage,
                    onReactToMessage = ::sendChatReaction,
                    groups = communityGroups.toList(),
                    groupMessages = communityMessages.toList(),
                    communityTools = communityTools.toList(),
                    pendingCommunityInvites = pendingCommunityInvites.toList(),
                    selectedGroupCode = selectedCommunityCode,
                    communityNotice = communityNotice,
                    incomingGameInvite = incomingGameInvite,
                    activeGame = activeGame,
                    gameChatMessages = gameChatMessages.toList(),
                    onCreateGroup = ::createCommunityGroup,
                    onJoinGroup = ::joinCommunityGroup,
                    onSelectGroup = { selectedCommunityCode = it },
                    onSendGroupMessage = ::sendCommunityGroupMessage,
                    onMarkGroupRead = ::sendGroupReadReceipts,
                    onBroadcast = ::sendCommunityBroadcast,
                    onRemoveGroupMember = ::removeCommunityGroupMember,
                    onChangeGroupAdminRole = ::changeCommunityAdminRole,
                    onInviteGroupMember = ::inviteCommunityGroupMember,
                    onAcceptCommunityInvite = ::acceptCommunityInvite,
                    onDeclineCommunityInvite = ::declineCommunityInvite,
                    onCreateCommunityPoll = ::createCommunityPoll,
                    onCreateCommunityEvent = ::createCommunityEvent,
                    onVoteCommunityPoll = ::voteCommunityPoll,
                    onRsvpCommunityEvent = ::rsvpCommunityEvent,
                    onCloseCommunityTool = ::closeCommunityGroupTool,
                    onModerateGroupMessage = ::moderateCommunityMessage,
                    onGameInvite = ::inviteToGame,
                    onAcceptGameInvite = ::acceptGameInvite,
                    onRejectGameInvite = ::rejectGameInvite,
                    onGameMove = ::playGameMove,
                    onGameChat = ::sendGameChat,
                    onGameRematch = ::requestGameRematch,
                    onEndGame = ::endGame,
                    onSendFiles = ::sendFiles,
                    onSendFolder = ::prepareAndSendFolder,
                    connectedNearbyPeers = connectedNearbyPeers.toMap(),
                    groupShareProgress = groupShareProgress.values.toList(),
                    onChooseGroupFiles = { endpoints -> pendingGroupShareEndpoints = endpoints },
                    onPauseGroupTransfer = { endpoint ->
                        if (nearbyTransport?.pauseOutgoingHyperTransferForPeer(endpoint) == true) {
                            groupShareProgress[endpoint]?.let { groupShareProgress[endpoint] = it.copy(paused = true, canPause = false, status = "Sending paused") }
                        }
                    },
                    onResumeGroupTransfer = { endpoint ->
                        if (nearbyTransport?.resumeOutgoingHyperTransferForPeer(endpoint) == true) {
                            groupShareProgress[endpoint]?.let { groupShareProgress[endpoint] = it.copy(paused = false, canPause = false, status = "Getting files ready") }
                        }
                    },
                    onClearGroupShareSelection = { pendingGroupShareEndpoints = emptyList() },
                    onCancelTransfer = ::cancelOutgoingFileTransfer,
                    outgoingTransferId = outgoingTransferId,
                    outgoingProgress = outgoingProgress,
                    outgoingTransferPaused = outgoingTransferPaused,
                    canPauseOutgoingTransfer = outgoingTransferId?.substringAfter("nearby:")?.toLongOrNull()?.let { nearbyTransport?.canPauseOutgoingHyperTransfer(it) } == true,
                    canResumeOutgoingTransfer = outgoingTransferId?.substringAfter("nearby:")?.toLongOrNull()?.let { nearbyTransport?.canResumeOutgoingHyperTransfer(it) } == true,
                    activeOutgoingFileName = activeOutgoingFileName,
                    onPauseOutgoingTransfer = {
                        val payloadId = outgoingTransferId?.substringAfter("nearby:")?.toLongOrNull()
                        if (payloadId != null && nearbyTransport?.pauseOutgoingHyperTransfer(payloadId) == true) outgoingTransferPaused = true
                    },
                    onResumeOutgoingTransfer = {
                        val payloadId = outgoingTransferId?.substringAfter("nearby:")?.toLongOrNull()
                        if (payloadId != null && nearbyTransport?.resumeOutgoingHyperTransfer(payloadId) == true) outgoingTransferPaused = false
                    },
                    incomingTransferName = incomingTransferName,
                    incomingProgress = incomingProgress,
                    onOpenFile = ::openReceivedFile,
                    onForwardReceivedFile = ::forwardReceivedFile,
                    onSaveReceivedFile = ::saveReceivedFileToDownloads,
                    onInstallAppBundle = ::installReceivedAppBundle,
                    onDisconnect = ::disconnectFromPeer,
                    onAccept = ::approveIncoming,
                    onReject = ::rejectIncoming,
                    hybridPeers = hybridPeers.toMap(),
                    recentlySeenPeers = recentlySeenPeers.toMap(),
                    displayName = displayName,
                    profileAvatarId = profileAvatarId,
                    profilePhotoPath = profilePhotoPath,
                    onSaveProfile = ::saveProfileEdits,
                    nearbyIdentityId = nearbyTransport?.localIdentityId().orEmpty(),
                    ultraSpeedMode = ultraSpeedMode,
                    ultraSpeedRestartRequired = ultraSpeedRestartRequired,
                    onUltraSpeedModeChange = ::updateUltraSpeedMode,
                    onSaveDisplayName = ::saveDisplayName,
                    meshRelayEnabled = meshRelayEnabled,
                    onMeshRelayChange = ::updateMeshRelayEnabled,
                    onHybridConnect = { id -> nearbyTransport?.request(id) },
                    onFindNearby = ::startDiscovery,
                    onStopSearch = ::stopDiscovery,
                    onConnect = ::connectToDevice
                )
                } else {
                    NeaRerOnboarding(
                        publicId = nearbyTransport?.localIdentityId().orEmpty(),
                        onComplete = ::completeOnboarding
                    )
                }
                pendingHyperTransferOffer?.let { pending ->
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { decideHyperTransferOffer(false) },
                        shape = RoundedCornerShape(26.dp),
                        containerColor = Panel,
                        title = {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("↓", color = Gold, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                                Text("Someone wants to share with you", color = White, fontWeight = FontWeight.Bold)
                            }
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "From ${connectedNearbyPeers[pending.endpointId] ?: pending.peerId}",
                                    color = Muted,
                                    fontSize = 13.sp
                                )
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Midnight,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(pending.offer.name, color = White, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            android.text.format.Formatter.formatShortFileSize(this@MainActivity, pending.offer.sizeBytes),
                                            color = Gold,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text("NeaRer checks the file before saving it.", color = White, fontSize = 13.sp)
                                Text("Only accept files from someone you trust. Nothing is saved until you approve.", color = Muted, fontSize = 12.sp)
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = { decideHyperTransferOffer(true) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
                            ) { Text("Accept file", fontWeight = FontWeight.Bold) }
                        },
                        dismissButton = {
                            Button(
                                onClick = { decideHyperTransferOffer(false) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = White)
                            ) { Text("Decline") }
                        }
                    )
                }
            }
        }
    }

    private fun decideHyperTransferOffer(accepted: Boolean) {
        val pending = pendingHyperTransferOffer ?: return
        val sent = nearbyServiceBinder?.respondToHyperTransferTcpOffer(
            pending.endpointId, pending.offer.transferId, accepted
        ) == true
        pendingHyperTransferOffer = null
        chatNotice = when {
            !sent -> "NeaRer could not send your HyperTransfer decision. Ask the sender to retry."
            accepted -> "You approved ${pending.offer.name}. Waiting for the secure Wi-Fi Direct transfer session…"
            else -> "You declined ${pending.offer.name}."
        }
    }

    private fun completeOnboarding(rawName: String, avatarId: String, photoUri: Uri?, answers: Map<String, String>, optionalPhoneNumber: String?) {
        val cleanName = rawName.trim().replace(Regex("[\\r\\n|]"), " ").replace(Regex("\\s+"), " ").take(24)
        if (cleanName.isBlank() || onboardingSaveInProgress) return
        onboardingSaveInProgress = true
        val answerJson = JSONObject().apply { answers.forEach { (key, value) -> put(key, value) } }
        lifecycleScope.launch {
            try {
                val photoPath = withContext(Dispatchers.IO) { photoUri?.let(::storeProfilePhotoOnDisk) }
                getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
                    .putBoolean("onboarding_complete", true)
                    .putString("display_name", cleanName)
                    .putString("profile_avatar_id", avatarId)
                    .putString("profile_photo_path", photoPath)
                    .putString("optional_phone_number", optionalPhoneNumber?.trim()?.take(24)?.ifBlank { null })
                    .putString("onboarding_answers", answerJson.toString())
                    .apply()
                displayName = cleanName
                profileAvatarId = avatarId
                profilePhotoPath = photoPath
                runCatching { nearbyTransport?.setDisplayName(cleanName) }
                syncChatProfileToTrustedPeers()
                onboardingComplete = true
                statusMessage = if (photoUri != null && photoPath == null) {
                    "Welcome to NeaRer, $cleanName. Your profile photo couldn't be saved, but you can add it later."
                } else {
                    "Welcome to NeaRer, $cleanName."
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                statusMessage = "We couldn't finish saving your profile. Please try again."
            } finally {
                onboardingSaveInProgress = false
            }
        }
    }

    @Deprecated("Deprecated in Android API 33; retained for Android 7–12 permission callback compatibility.")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 7901) {
            chatNotice = if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                "NeaRer message notifications are enabled."
            } else {
                "Notifications were not allowed. You can enable them later in Android app settings."
            }
        }
        if (requestCode == REQUEST_DISCOVERY_PERMISSION) {
            if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                startAlwaysReadyDiscovery()
            } else {
                statusMessage = "Nearby access was not granted. You can enable it in Android app settings or tap Find nearby later."
            }
        }
    }

    override fun onResume() {
        super.onResume()
        activityResumed = true
        purgeExpiredChatMessages()
        chatExpirySweepJob?.cancel()
        chatExpirySweepJob = lifecycleScope.launch {
            while (activityResumed) {
                kotlinx.coroutines.delay(30_000L)
                if (activityResumed) purgeExpiredChatMessages()
            }
        }
        nearbyServiceBinder?.replayPendingMessages()
        (selectedMeshRecipientId ?: hybridConnectedStableId)?.let(::sendPendingReadReceipts)
        // Retry any local community receipt write that failed during a previous
        // ACK callback before the activity was paused or the process was reclaimed.
        if (communityDataDirty) persistCommunityData()
        // Always-Ready: automatically prepare nearby discovery after onboarding.
        // Nearby Connections negotiates the available radios; users do not need
        // to launch a separate Wi-Fi Direct scan or configure a hotspot.
        startAlwaysReadyDiscovery()
    }

    override fun onDestroy() {
        finishDiscovery()
        nearbyServiceBinder?.detachUiListener(nearbyListener)
        nearbyServiceBinder?.detachWifiDirectUiListener(wifiDirectUiListener)
        nearbyServiceBinder = null
        if (nearbyServiceBound) runCatching { unbindService(nearbyServiceConnection) }
        nearbyServiceBound = false
        nearbyServiceBinding = false
        // NearbyConnectionsTransport is service-owned; Activity recreation must not stop it.
        nearbyTransport = null
        closePeerTransport()
        io.shutdownNow()
        super.onDestroy()
    }

    override fun onPause() {
        activityResumed = false
        chatExpirySweepJob?.cancel()
        chatExpirySweepJob = null
        if (communityDataDirty) persistCommunityData()
        super.onPause()
    }

    private fun ensureNearbyServiceBound(startForeground: Boolean = true) {
        val actions = NearbyServiceBindingPolicy.actions(
            requestForeground = startForeground,
            serviceStarted = nearbyServiceStarted,
            serviceBound = nearbyServiceBound,
            serviceBinding = nearbyServiceBinding
        )
        try {
            // Promotion must happen even when an earlier non-foreground bind is
            // already pending or has completed. Otherwise the service dies when
            // the Activity unbinds after permissions/radios become available.
            if (actions.startForegroundService) {
                NearbyTransportService.start(this)
                nearbyServiceStarted = true
            }
            if (!actions.bindService) return
            nearbyServiceBinding = true
            val bound = bindService(
                Intent(this, NearbyTransportService::class.java),
                nearbyServiceConnection,
                Context.BIND_AUTO_CREATE
            )
            if (!bound) {
                nearbyServiceBinding = false
                statusMessage = "NeaRer could not bind to its nearby connection service."
            }
        } catch (error: Exception) {
            nearbyServiceBinding = false
            nearbyServiceStarted = false
            statusMessage = "Nearby service could not start: " +
                (error.localizedMessage ?: error.javaClass.simpleName)
        }
    }
    private fun reconcileNearbyStateAfterServiceAttach() {
        val transport = nearbyTransport ?: return
        val queued = runCatching { transport.pendingMessageIds() }.getOrDefault(emptySet())
        val delivered = runCatching { transport.completedMessageIds() }.getOrDefault(emptySet())
        val recovered = runCatching {
            ChatRestartRecoveryPolicy.reconcile(chatMessages, queued, delivered)
        }.getOrDefault(false)
        if (recovered) {
            runCatching { persistMessages() }
            chatNotice = when {
                queued.isNotEmpty() -> "Some messages are safely queued. NeaRer will retry when those people reconnect."
                chatMessages.any { it.outgoing && it.delivery == "Interrupted" } ->
                    "A message was interrupted before delivery could be confirmed. Check with the recipient before retrying."
                else -> chatNotice
            }
        }
        runCatching { reconcileCommunityDeliveryReceipts(delivered) }
    }

    /**
     * Starts the primary Nearby Connections engine without requiring a manual
     * Wi-Fi Direct peer scan. The SDK selects the available nearby transports.
     */
    private fun startAlwaysReadyDiscovery() {
        if (!startupPreferencesLoaded) return
        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val bluetoothOn = try { bluetoothManager?.adapter?.isEnabled == true } catch (_: SecurityException) { false }
        val wifiOn = isWifiEnabled()
        val permissionsGranted = hasNearbyPermissions()
        val radioAvailable = SmartConnectPolicy.hasUsableRadio(bluetoothOn, wifiOn)
        val locationServicesEnabled = Build.VERSION.SDK_INT > Build.VERSION_CODES.R || isLocationEnabled()
        val platformReady = NearbyServiceStartPolicy.shouldStartDiscovery(
            onboardingComplete = onboardingComplete,
            permissionsGranted = permissionsGranted,
            radioAvailable = radioAvailable,
            sdkInt = Build.VERSION.SDK_INT,
            locationServicesEnabled = locationServicesEnabled
        )

        if (!platformReady) {
            // Do not leave a discovery session advertising after the user revokes
            // access, turns off the required radio, or disables Location on Android 8–11.
            nearbyTransport?.stopSearching()
            hybridSearching = false
            statusMessage = when {
                !onboardingComplete -> "Complete NeaRer setup before starting nearby discovery."
                !permissionsGranted -> "Nearby discovery is paused until the required nearby-device permissions are granted."
                !radioAvailable -> "NeaRer is ready. Turn on Bluetooth or Wi-Fi to discover nearby people; mobile data is not needed."
                !locationServicesEnabled -> "Nearby discovery is paused. On Android 8–11, turn Location on to allow nearby radio discovery."
                else -> "Nearby discovery is paused. Review your phone's nearby settings."
            }
            if (onboardingComplete) ensureNearbyServiceBound(startForeground = false)
            return
        }

        if (!SmartConnectPolicy.shouldStartDiscovery(
                onboardingComplete = onboardingComplete,
                permissionsGranted = permissionsGranted,
                radioAvailable = radioAvailable,
                alreadySearching = hybridSearching,
                alreadyConnected = hybridConnected
            )) {
            if (onboardingComplete) ensureNearbyServiceBound(startForeground = false)
            return
        }

        val transport = nearbyTransport
        if (transport == null) {
            statusMessage = "Starting NeaRer's background nearby service…"
            ensureNearbyServiceBound(startForeground = true)
            return
        }
        ensureNearbyServiceBound(startForeground = true)
        getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
            .putBoolean("nearby_service_active", true)
            // This is a best-effort activity-state marker, not a durability gate.
            // Avoid synchronous commit/fsync on the UI thread before discovery starts.
            .apply()
        transport.start()
        hybridSearching = true
        statusMessage = "NeaRer is ready. Nearby people will appear automatically while the app is open."
    }

    private fun hasDiscoveryPermission(): Boolean {
        val permission = NearbyPermissionPolicy.discoveryPermission(Build.VERSION.SDK_INT)
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun isWifiEnabled(): Boolean {
        val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        return wifi?.isWifiEnabled == true
    }

    private fun isLocationEnabled(): Boolean {
        val location = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            location.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            location.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                location.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    private fun finishDiscovery() {
        discoveryGeneration += 1
        discoveryTimeout?.let(discoveryHandler::removeCallbacks)
        discoveryTimeout = null
        scanning = false
    }

    private fun stopDiscovery() {
        finishDiscovery()
        hybridSearching = false
        nearbyTransport?.stopSearching()
        nearbyServiceBinder?.stopWifiDirectDiscovery()
        statusMessage = "Nearby search stopped. You can search again whenever you are ready."
    }

    private fun updateMeshRelayEnabled(enabled: Boolean) {
        // Keep transit disabled until the explicit relay-consent onboarding and
        // safety gates are shipped. The transport also enforces this default.
        meshRelayEnabled = false
        nearbyTransport?.setMeshTransitEnabled(false)
        getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit().putBoolean("mesh_relay_enabled", false).apply()
        statusMessage = "Community relay is paused. This phone will not store or forward other people's mesh messages."
    }

    private fun storeProfilePhotoOnDisk(uri: Uri): String? {
        var decoded: android.graphics.Bitmap? = null
        var outputBitmap: android.graphics.Bitmap? = null
        var destination: File? = null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
            }
            decoded = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: return null
            val source = decoded ?: return null
            val scale = minOf(1f, 512f / maxOf(source.width, source.height).toFloat())
            val renderBitmap = if (scale < 1f) android.graphics.Bitmap.createScaledBitmap(
                source, (source.width * scale).toInt().coerceAtLeast(1),
                (source.height * scale).toInt().coerceAtLeast(1), true
            ) else source
            outputBitmap = renderBitmap
            val profileDirectory = File(filesDir, "profile")
            if (!profileDirectory.exists() && !profileDirectory.mkdirs()) {
                throw java.io.IOException("Unable to create profile photo directory")
            }
            val photoFile = File(profileDirectory, "profile-photo-${System.currentTimeMillis()}.jpg")
            destination = photoFile
            FileOutputStream(photoFile).use { output ->
                if (!renderBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 86, output)) {
                    throw java.io.IOException("Unable to encode profile photo")
                }
            }
            photoFile.absolutePath.takeIf { photoFile.exists() && photoFile.length() > 0L }
                ?: throw java.io.IOException("Profile photo was not written")
        } catch (_: Exception) {
            destination?.delete()
            null
        } finally {
            outputBitmap?.takeIf { it !== decoded }?.recycle()
            decoded?.recycle()
        }
    }

    private fun saveProfileEdits(rawName: String, avatarId: String, photoUri: Uri?, removePhoto: Boolean) {
        val cleanName = rawName.trim().replace(Regex("[\\r\\n|]"), " ").replace(Regex("\\s+"), " ").take(24)
        if (cleanName.isBlank() || profileSaveInProgress) return
        profileSaveInProgress = true
        val oldPhotoPath = profilePhotoPath
        lifecycleScope.launch {
            try {
                val newPhotoPath = withContext(Dispatchers.IO) {
                    when {
                        photoUri != null -> storeProfilePhotoOnDisk(photoUri) ?: oldPhotoPath
                        removePhoto -> null
                        else -> oldPhotoPath
                    }
                }
                if ((removePhoto && photoUri == null || photoUri != null && newPhotoPath != oldPhotoPath) &&
                    oldPhotoPath != null && oldPhotoPath != newPhotoPath) {
                    withContext(Dispatchers.IO) { runCatching { File(oldPhotoPath).delete() } }
                }
                getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
                    .putString("display_name", cleanName)
                    .putString("profile_avatar_id", avatarId)
                    .putString("profile_photo_path", newPhotoPath)
                    .apply()
                displayName = cleanName
                profileAvatarId = avatarId
                profilePhotoPath = newPhotoPath
                runCatching { nearbyTransport?.setDisplayName(cleanName) }
                syncChatProfileToTrustedPeers()
                statusMessage = if (photoUri != null && newPhotoPath == oldPhotoPath) {
                    "Your profile details were updated, but the new photo couldn't be saved. You can try again."
                } else {
                    "Your NeaRer profile has been updated."
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                statusMessage = "We couldn't update your profile. Please try again."
            } finally {
                profileSaveInProgress = false
            }
        }
    }

    /** Save an About line locally and publish only fields allowed by the owner's privacy choices. */
    internal fun saveChatProfileAbout(rawValue: String): Boolean {
        val normalized = ChatPrivacyPolicy.normalizeAbout(rawValue)
        if (!ChatLocalPrivacyStore.saveProfileAbout(this, normalized)) return false
        syncChatProfileToTrustedPeers()
        chatNotice = "Your About information was saved. It will be shared only with people allowed by your privacy settings."
        return true
    }

    internal fun saveChatProfileVisibility(value: ChatPrivacyPolicy.ProfileVisibility): Boolean {
        if (!ChatLocalPrivacyStore.saveProfileVisibility(this, value)) return false
        syncChatProfileToTrustedPeers()
        chatNotice = "Your profile privacy choices were saved."
        return true
    }

    private fun profilePhotoThumbnailBase64(): String? {
        val path = profilePhotoPath ?: return null
        val source = runCatching { BitmapFactory.decodeFile(path) }.getOrNull() ?: return null
        return try {
            val ratio = minOf(1f, 160f / maxOf(source.width, source.height).coerceAtLeast(1))
            val bitmap = if (ratio < 1f) android.graphics.Bitmap.createScaledBitmap(
                source, (source.width * ratio).toInt().coerceAtLeast(1),
                (source.height * ratio).toInt().coerceAtLeast(1), true
            ) else source
            val output = ByteArrayOutputStream()
            if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 42, output)) return null
            val bytes = output.toByteArray()
            if (bitmap !== source) bitmap.recycle()
            if (source !== bitmap) source.recycle()
            if (bytes.size > 2_000) return null
            Base64.getEncoder().encodeToString(bytes)
        } finally {
            if (!source.isRecycled) source.recycle()
        }
    }

    private fun syncChatProfileToTrustedPeers() {
        val transport = nearbyTransport ?: return
        val ownerId = ChatPrivacyPolicy.normalizePeerId(transport.localIdentityId()) ?: return
        val prefs = getSharedPreferences("nearer_chat_privacy", Context.MODE_PRIVATE)
        val previouslyShared = prefs.getStringSet("profile_shared_peer_ids", emptySet()).orEmpty()
        val connectedPeers = transport.connectedPeersSnapshot()
        val connectedById = connectedPeers.mapNotNull { peer ->
            ChatPrivacyPolicy.normalizePeerId(peer.stablePeerId)?.let { it to peer.endpointId }
        }.toMap()
        val connectedVerified = connectedById.keys
        val candidates = (connectedVerified + previouslyShared.mapNotNull(ChatPrivacyPolicy::normalizePeerId)).toSet()
        val blocked = blockedChatPeerIds()
        val revision = (prefs.getLong("profile_revision", 0L) + 1L).coerceAtLeast(1L)
        if (!prefs.edit().putLong("profile_revision", revision).commit()) return
        val trusted = connectedVerified.filter { TrustedPeerKeyStore.hasPinnedPeer(this, it) }.toSet()
        val photo = profilePhotoThumbnailBase64()
        val about = ChatLocalPrivacyStore.profileAbout(this)
        val sharedAfterQueue = previouslyShared.toMutableSet()
        candidates.forEach { peerId ->
            // Everyone means every currently authenticated nearby peer; Contacts
            // means only pinned identities. Offline peers are retried on reconnect.
            if (peerId !in connectedVerified || BlockedPeerPolicy.isBlocked(peerId, blocked)) return@forEach
            val photoAllowed = ChatLocalPrivacyStore.canShareProfileField(
                this, ChatPrivacyPolicy.ProfileField.PHOTO, ownerId, peerId, true, trusted, blocked
            )
            val aboutAllowed = ChatLocalPrivacyStore.canShareProfileField(
                this, ChatPrivacyPolicy.ProfileField.ABOUT, ownerId, peerId, true, trusted, blocked
            )
            val payload = ChatProfileSyncPolicy.encode(
                ChatProfileSyncPolicy.Profile(
                    ownerPeerId = ownerId,
                    displayName = displayName,
                    about = if (aboutAllowed) about else null,
                    photoBase64 = if (photoAllowed) photo else null,
                    revision = revision,
                    aboutVisible = aboutAllowed,
                    photoVisible = photoAllowed
                )
            ) ?: return@forEach
            val queued = if (TrustedPeerKeyStore.hasPinnedPeer(this, peerId)) {
                transport.sendDurableToPeerIds("NR_PROFILE:$payload", setOf(peerId))
            } else {
                val endpoint = connectedById[peerId]
                endpoint != null && transport.send("NR_PROFILE:$payload", UUID.randomUUID().toString(), endpoint)
            }
            if (queued) {
                if (photoAllowed || aboutAllowed) sharedAfterQueue.add(peerId)
                else sharedAfterQueue.remove(peerId)
            }
        }
        prefs.edit().putStringSet("profile_shared_peer_ids", sharedAfterQueue).commit()
    }

    private fun applyIncomingChatProfile(raw: String, authenticatedPeerId: String): Boolean {
        val peerId = ChatPrivacyPolicy.normalizePeerId(authenticatedPeerId) ?: return false
        val blocked = blockedChatPeerIds()
        val profile = ChatProfileSyncPolicy.decode(raw, peerId, blocked) ?: return false
        val prefs = getSharedPreferences("nearer_chat_inbox", Context.MODE_PRIVATE)
        val revisionKey = "profile_revision_$peerId"
        val currentRevision = prefs.getLong(revisionKey, 0L)
        if (!ChatProfileSyncPolicy.mayReplace(currentRevision, profile.revision)) return true
        val editor = prefs.edit()
            .putLong(revisionKey, profile.revision)
            .putString("profile_name_$peerId", profile.displayName)
        if (profile.aboutVisible) editor.putString("profile_about_$peerId", profile.about.orEmpty())
        else editor.remove("profile_about_$peerId")
        var photoPath: String? = null
        if (profile.photoVisible && profile.photoBase64 != null) {
            val bytes = runCatching { Base64.getDecoder().decode(profile.photoBase64) }.getOrNull() ?: return false
            if (bytes.isEmpty() || bytes.size > 2_000) return false
            val decodedPhoto = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull() ?: return false
            val photoDimensionsValid = decodedPhoto.width in 1..160 && decodedPhoto.height in 1..160
            decodedPhoto.recycle()
            if (!photoDimensionsValid) return false
            val folder = File(filesDir, "peer_profiles")
            if (!folder.exists() && !folder.mkdirs()) return false
            val target = File(folder, peerId.lowercase() + ".jpg")
            val temporary = File(folder, peerId.lowercase() + ".jpg.tmp")
            return try {
                temporary.writeBytes(bytes)
                if (!temporary.renameTo(target)) {
                    temporary.delete()
                    return false
                }
                photoPath = target.absolutePath
                editor.putString("profile_photo_$peerId", photoPath)
                if (!editor.commit()) false else {
                    chatMessages.indices.forEach { index ->
                        val message = chatMessages[index]
                        if (ChatPrivacyPolicy.normalizePeerId(message.conversationId) == peerId) {
                            chatMessages[index] = message.copy(conversationName = profile.displayName)
                        }
                    }
                    persistMessages()
                    chatNotice = "Profile updated from " + profile.displayName + "."
                    true
                }
            } catch (_: Exception) {
                temporary.delete()
                false
            }
        }
        if (profile.photoBase64 == null || !profile.photoVisible) {
            prefs.getString("profile_photo_$peerId", null)?.let { old -> runCatching { File(old).delete() } }
            editor.remove("profile_photo_$peerId")
        }
        if (!editor.commit()) return false
        chatMessages.indices.forEach { index ->
            val message = chatMessages[index]
            if (ChatPrivacyPolicy.normalizePeerId(message.conversationId) == peerId) {
                chatMessages[index] = message.copy(conversationName = profile.displayName)
            }
        }
        persistMessages()
        chatNotice = "Profile updated from " + profile.displayName + "."
        return true
    }

    private fun saveDisplayName(rawName: String) {
        val cleanName = rawName.trim().replace(Regex("[\\r\\n|]"), " ").replace(Regex("\\s+"), " ").take(24)
        if (cleanName.isBlank()) { statusMessage = "Choose a name so nearby people know what to call you."; return }
        displayName = cleanName
        getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit().putString("display_name", cleanName).apply()
        nearbyTransport?.setDisplayName(cleanName)
        syncChatProfileToTrustedPeers()
        statusMessage = "Your nearby name is now $cleanName."
    }

    private fun recordRecentlySeen(id: String, name: String) {
        val person = NearbyPerson(name, System.currentTimeMillis())
        recentlySeenPeers[id] = person
        // Peer-loss callbacks can arrive during normal use. Keep JSON parsing and
        // SharedPreferences access off the main thread, and serialize updates so
        // two simultaneous disconnects cannot overwrite one another.
        runCatching {
            io.execute {
                synchronized(recentlySeenPersistenceLock) {
                    runCatching {
                        val prefs = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                        val saved = org.json.JSONArray(prefs.getString("recently_seen", "[]"))
                        val updated = org.json.JSONArray()
                        for (index in 0 until saved.length()) {
                            val item = saved.optJSONObject(index) ?: continue
                            if (item.optString("id") != id) updated.put(item)
                        }
                        updated.put(org.json.JSONObject().put("id", id).put("name", name).put("time", person.lastSeenAt))
                        val trimmed = org.json.JSONArray()
                        for (index in (updated.length() - 30).coerceAtLeast(0) until updated.length()) {
                            trimmed.put(updated.get(index))
                        }
                        prefs.edit().putString("recently_seen", trimmed.toString()).apply()
                    }
                }
            }
        }
    }

    private fun restoreRecentlySeen() {
        lifecycleScope.launch {
            val restored: Map<String, NearbyPerson> = try {
                withContext(Dispatchers.IO) {
                    synchronized(recentlySeenPersistenceLock) {
                        val array = org.json.JSONArray(
                            getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                                .getString("recently_seen", "[]")
                        )
                        val now = System.currentTimeMillis()
                        buildMap<String, NearbyPerson> {
                            for (index in 0 until array.length()) {
                                val item = array.optJSONObject(index) ?: continue
                                val id = item.optString("id")
                                val name = item.optString("name")
                                val time = item.optLong("time")
                                if (id.isNotBlank() && name.isNotBlank() &&
                                    time > 0L && now - time < 7L * 24L * 60L * 60L * 1000L
                                ) put(id, NearbyPerson(name, time))
                            }
                        }
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyMap()
            }
            // Live peer events win if they arrived while the persisted snapshot was decoded.
            val merged = RecentlySeenRestorePolicy.merge(restored, recentlySeenPeers.toMap())
            recentlySeenPeers.clear()
            recentlySeenPeers.putAll(merged)
        }
    }

    private fun nearbyPermissionList(): Array<String> =
        NearbyPermissionPolicy.runtimePermissions(Build.VERSION.SDK_INT).toTypedArray()

    private fun hasNearbyPermissions(): Boolean =
        nearbyPermissionList().all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }

    private fun updateUltraSpeedMode(enabled: Boolean) {
        if (enabled == ultraSpeedMode) return
        if (hybridSearching || hybridConnected || scanning) {
            statusMessage = "Stop nearby searching and disconnect before changing transfer mode."
            return
        }
        getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
            .putBoolean("ultra_speed_mode", enabled)
            .apply()
        ultraSpeedMode = enabled
        ultraSpeedRestartRequired = true
        statusMessage = if (enabled) {
            "Ultra Speed Mode saved. Restart NeaRer on BOTH phones before searching. It uses a one-to-one high-throughput connection."
        } else {
            "Standard mode saved. Restart NeaRer to use flexible nearby connections again."
        }
    }

    private fun startDiscovery() {
        if (ultraSpeedRestartRequired) {
            statusMessage = "Restart NeaRer on both phones to apply the selected transfer mode, then search again."
            return
        }
        if (!hasNearbyPermissions()) {
            ActivityCompat.requestPermissions(this, nearbyPermissionList(), REQUEST_DISCOVERY_PERMISSION)
            statusMessage = "Allow Nearby devices and Bluetooth permissions so NeaRer can find phones without internet."
            return
        }
        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val bluetoothOn = try { bluetoothManager?.adapter?.isEnabled == true } catch (_: SecurityException) { false }
        val wifiOn = isWifiEnabled()
        if (!bluetoothOn && !wifiOn) {
            finishDiscovery()
            statusMessage = "Turn Bluetooth or Wi-Fi ON on both phones. NeaRer does not need mobile data or an internet connection for nearby play."
            return
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.R && !isLocationEnabled()) {
            finishDiscovery()
            statusMessage = "Nearby discovery is paused. On Android 8–11, turn Location on before searching for nearby phones."
            return
        }
        nearbyTransport?.start()
        hybridSearching = true
        if (!wifiOn) {
            finishDiscovery()
            statusMessage = "Bluetooth discovery is active. Turn Wi-Fi ON too for faster nearby play and file sharing. Hotspot and mobile data are not required."
            return
        }
        if (!bluetoothOn) statusMessage = "Wi-Fi is active. Turn Bluetooth ON as well for the widest range of nearby connection options."
        if (!hasDiscoveryPermission()) {
            statusMessage = "Bluetooth discovery is running. Allow Nearby devices permission to add Wi-Fi Direct discovery."
            return
        }
        val binder = nearbyServiceBinder
        if (binder == null) {
            ensureNearbyServiceBound()
            statusMessage = "Preparing NeaRer's background nearby service. Search will be ready shortly."
            return
        }
        finishDiscovery()
        scanning = true
        statusMessage = "Looking for nearby phones. Keep NeaRer open on both devices…"
        val generation = discoveryGeneration
        val timeout = Runnable {
            if (generation == discoveryGeneration && scanning) {
                finishDiscovery()
                statusMessage = if (nearbyDevices.isEmpty()) {
                    "No Wi-Fi Direct phones found in 20 seconds. Check Wi-Fi on both phones, Location for Wi-Fi Direct, and keep NeaRer open."
                } else {
                    "${nearbyDevices.size} nearby phone(s) found. Choose one to connect."
                }
            }
        }
        discoveryTimeout = timeout
        discoveryHandler.postDelayed(timeout, 20_000L)
        binder.discoverWifiDirectPeers()
    }

    private fun connectToDevice(device: WifiP2pDevice) {
        if (!hasDiscoveryPermission()) {
            statusMessage = "Nearby-device permission is needed before connecting."
            startDiscovery()
            return
        }
        val binder = nearbyServiceBinder ?: run {
            statusMessage = "NeaRer's background nearby service is not ready. Please retry."
            ensureNearbyServiceBound()
            return
        }
        if (device.status == WifiP2pDevice.CONNECTED) {
            statusMessage = "This device already reports a Wi-Fi Direct connection."
            return
        }
        connectingAddress = device.deviceAddress
        statusMessage = "Sending a connection invitation to ${device.deviceName.ifBlank { "nearby device" }}…"
        connectionMessage = "Waiting for the other phone to approve"
        binder.connectWifiDirectPeer(device.deviceAddress)
    }

    private fun updateConnectionState(info: WifiP2pInfo) {
        if (info.groupFormed) {
            val active = nearbyDevices.firstOrNull { it.deviceAddress == connectingAddress }
            connectedDeviceName = active?.deviceName?.ifBlank { null } ?: "Nearby device"
            connectingAddress = null
            connectionMessage = if (info.isGroupOwner) {
                "Connected • this phone hosts the local link"
            } else {
                "Connected • secure local link established"
            }
            statusMessage = "Direct link formed. Checking whether the other phone has NeaRer…"
            if (!transportStarted) {
                transportStarted = true
                if (info.isGroupOwner) startApprovalServer(info) else connectToApprovalServer(info)
            }
        } else {
            connectedDeviceName = null
            connectingAddress = null
            connectionMessage = "Not connected"
            chatReady = false
            incomingRequesterName = null
            transportStarted = false
            closePeerTransport()
            statusMessage = "The Wi-Fi Direct connection is not active. You can scan and connect again."
        }
    }

    private fun startApprovalServer(info: WifiP2pInfo) {
        io.execute {
            try {
                // Listen only on the Wi-Fi Direct group-owner interface, not every network interface.
                val server = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(info.groupOwnerAddress, 8988), 1)
                }
                serverSocket = server
                val socket = server.accept()
                peerSocket = socket
                socket.soTimeout = 60_000
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val writer = PrintWriter(socket.getOutputStream(), true)
                peerWriter = writer
                val hello = reader.readLine().orEmpty()
                if (!hello.startsWith("NEARER_HELLO|")) {
                    writer.println("REJECT")
                    runOnUiThread { statusMessage = "A device connected, but it did not identify as NeaRer." }
                    closePeerTransport()
                    return@execute
                }
                val name = hello.substringAfter("|").take(40).ifBlank { "Nearby NeaRer user" }
                val code = (100000 + SecureRandom().nextInt(900000)).toString()
                writer.println("PAIR|$code")
                runOnUiThread {
                    pairingCode = code
                    incomingRequesterName = name
                    approvalMessage = "FIRST-TIME TRUST CHECK: compare the code on both phones in person. Accept only if it matches and you expected this person."
                    statusMessage = "$name wants to connect on NeaRer."
                }
                val accepted = approvalDecision.poll(60, java.util.concurrent.TimeUnit.SECONDS) ?: false
                writer.println(if (accepted) "ACCEPT" else "REJECT")
                if (accepted) {
                    runOnUiThread {
                        chatReady = true
                        if (directFileQueue.hasPending) startNextDirectQueuedFile()
                        resumeLudoAfterReconnect(name)
                        incomingRequesterName = null
                        approvalMessage = "Wi-Fi Direct link approved. Private chat requires encrypted Nearby Connections."
                        connectionMessage = "NeaRer connection approved"
                        chatNotice = "Wi-Fi Direct link ready for compatible transfers. Chat, community and game messages require encrypted Nearby Connections."
                        statusMessage = "You approved $name. Reconnect through encrypted Nearby Connections for private chat."
                    }
                    startMessageReader(socket)
                } else {
                    runOnUiThread {
                        incomingRequesterName = null
                        pairingCode = null
                        approvalMessage = "Request declined or expired"
                        statusMessage = "The NeaRer connection request was declined or expired."
                    }
                    transportStarted = false
                    closePeerTransport()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    incomingRequesterName = null
                    statusMessage = "Could not complete the NeaRer approval handshake. Keep both apps open and retry."
                }
                closePeerTransport()
            }
        }
    }

    private fun connectToApprovalServer(info: WifiP2pInfo) {
        io.execute {
            try {
                var connectedSocket: Socket? = null
                var lastError: Exception? = null
                for (attempt in 0 until 5) {
                    val candidate = Socket()
                    try {
                        candidate.connect(InetSocketAddress(info.groupOwnerAddress, 8988), 8_000)
                        connectedSocket = candidate
                        break
                    } catch (e: Exception) {
                        lastError = e
                        try { candidate.close() } catch (_: Exception) { }
                        Thread.sleep(350L * (attempt + 1))
                    }
                }
                val socket = connectedSocket ?: throw (lastError ?: IllegalStateException("Could not connect to the NeaRer host"))
                peerSocket = socket
                socket.soTimeout = 65_000
                val writer = PrintWriter(socket.getOutputStream(), true)
                peerWriter = writer
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val localName = Build.MODEL.orEmpty().replace("|", " ").take(40).ifBlank { "Android phone" }
                writer.println("NEARER_HELLO|$localName")
                val pairingLine = reader.readLine().orEmpty()
                if (!pairingLine.startsWith("PAIR|")) throw IllegalStateException("The other phone did not provide a pairing code")
                val code = pairingLine.substringAfter("PAIR|").take(6)
                runOnUiThread {
                    pairingCode = code
                    statusMessage = "Compare code $code with the other phone before approving."
                }
                when (reader.readLine()) {
                    "ACCEPT" -> {
                        runOnUiThread {
                            chatReady = true
                            if (directFileQueue.hasPending) startNextDirectQueuedFile()
                            resumeLudoAfterReconnect(connectedDeviceName ?: "Nearby device")
                            approvalMessage = "Wi-Fi Direct link approved. Private chat requires encrypted Nearby Connections."
                            connectionMessage = "NeaRer connection approved"
                            chatNotice = "Wi-Fi Direct link ready for compatible transfers. Private chat uses encrypted Nearby Connections."
                            statusMessage = "Connection approved. Reconnect through encrypted Nearby Connections for private chat."
                        }
                        startMessageReader(socket)
                    }
                    else -> {
                        runOnUiThread {
                            chatReady = false
                            pairingCode = null
                            approvalMessage = "Request declined or expired"
                            statusMessage = "The other person declined the request or it expired."
                            transportStarted = false
                        }
                        closePeerTransport()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    chatReady = false
                    statusMessage = "The other phone did not complete NeaRer approval. Both phones must have NeaRer open."
                }
                closePeerTransport()
            }
        }
    }

    private fun disconnectFromPeer() {
        nearbyTransport?.disconnect()
        hybridConnected = false
        activeGame = null
        incomingGameInvite = null
        gameChatMessages.clear()
        transportStarted = false
        closePeerTransport()
        connectedDeviceName = null
        connectingAddress = null
        pairingCode = null
        connectionMessage = "Disconnecting…"
        statusMessage = "Closing the nearby NeaRer connection…"
        nearbyServiceBinder?.disconnectWifiDirectGroup()
        connectionMessage = "Not connected"
        statusMessage = "Disconnected. You can find nearby people again."
    }

    private fun approveIncoming() {
        val endpoint = pendingHybridEndpoint
        if (endpoint != null) {
            nearbyTransport?.accept(endpoint)
            approvalMessage = "Accepting secure nearby connection…"
        } else {
            approvalDecision.offer(true)
            approvalMessage = "Approving connection…"
        }
        incomingRequesterName = null
    }

    private fun rejectIncoming() {
        val endpoint = pendingHybridEndpoint
        if (endpoint != null) {
            nearbyTransport?.reject(endpoint)
            pendingHybridEndpoint = null
            pairingCode = null
            approvalMessage = "Nearby connection declined"
        } else {
            approvalDecision.offer(false)
            approvalMessage = "Declining connection…"
        }
        incomingRequesterName = null
    }

    private fun closePeerTransport() {
        try { peerSocket?.close() } catch (_: Exception) { }
        try { serverSocket?.close() } catch (_: Exception) { }
        peerSocket = null
        peerWriter = null
        serverSocket = null
        incomingTransfers.values.forEach {
            it.close()
            it.file.delete()
        }
        incomingTransfers.clear()
        cancelledOutgoingTransfers.clear()
        val resetUi = {
            incomingTransferName = null
            incomingProgress = 0f
            outgoingTransferId = null
            outgoingProgress = 0f
            chatReady = false
        }
        if (Looper.myLooper() == Looper.getMainLooper()) resetUi() else runOnUiThread { resetUi() }
    }

    private fun restoreLocalData() {
        // The received-file scan is independent; let it start while chat history is decoded.
        restoreReceivedFiles()
        lifecycleScope.launch {
            val restored: List<ChatMessage> = try {
                withContext(Dispatchers.IO) {
                    traceStartupSection("NeaRer.readChatHistory") {
                        val stored = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                            .getString("messages", null)
                        val messages = ArrayList<ChatMessage>()
                        if (!stored.isNullOrBlank()) {
                            val array = JSONArray(stored)
                            for (i in 0 until array.length()) {
                                val item = array.getJSONObject(i)
                                val outgoing = item.getBoolean("outgoing")
                                messages.add(ChatMessage(
                                    id = item.getString("id"),
                                    body = item.getString("body"),
                                    outgoing = outgoing,
                                    delivery = ChatMessageRecoveryPolicy.deliveryAfterProcessRestart(
                                        outgoing, item.optString("delivery", "Sent")
                                    ),
                                    timestamp = item.optLong("timestamp", System.currentTimeMillis()),
                                    conversationId = item.optString("conversationId", ""),
                                    conversationName = item.optString("conversationName", ""),
                                    replyToMessageId = item.optString("replyToMessageId").takeIf { it.isNotBlank() },
                                    replyToPreview = item.optString("replyToPreview").takeIf { it.isNotBlank() },
                                    replyToSender = item.optString("replyToSender").takeIf { it.isNotBlank() },
                                    editVersion = item.optInt("editVersion", 0).coerceIn(0, ChatEditPolicy.MAX_REVISION),
                                    editedAt = item.optLong("editedAt", 0L).coerceAtLeast(0L),
                                    readAt = item.optLong("readAt", 0L).coerceAtLeast(0L),
                                    readReceiptSentAt = item.optLong("readReceiptSentAt", 0L).coerceAtLeast(0L),
                                    deletedForEveryone = item.optBoolean("deletedForEveryone", false),
                                    deletedAt = item.optLong("deletedAt", 0L).coerceAtLeast(0L),
                                    deleteAcknowledgedAt = item.optLong("deleteAcknowledgedAt", 0L).coerceAtLeast(0L),
                                    expiresAtMillis = if (item.isNull("expiresAtMillis")) null else item.optLong("expiresAtMillis", 0L).takeIf { it > 0L },
                                    reactions = item.optJSONObject("reactions")?.let { reactionObject ->
                                        buildMap {
                                            val keys = reactionObject.keys()
                                            while (keys.hasNext()) {
                                                val key = keys.next()
                                                val emoji = reactionObject.optString(key)
                                                if (ChatReactionPolicy.isValidActor(key) && ChatReactionPolicy.isValidEmoji(emoji)) put(key, emoji)
                                            }
                                        }
                                    }.orEmpty()
                                ))
                            }
                        }
                        messages
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                chatNotice = "NeaRer opened, but saved chat history could not be restored."
                emptyList()
            }

            // Apply the snapshot on the main thread. Any live entries win for matching IDs.
            val merged = ChatHistoryRestorePolicy.merge(restored, chatMessages.toList())
            chatMessages.clear()
            val nowMillis = System.currentTimeMillis()
            chatMessages.addAll(merged.filterNot { message ->
                message.expiresAtMillis?.let { it <= nowMillis } == true
            })
            chatMessages.filterNot { it.outgoing }.forEach { receivedMessageIds.add(it.id) }
            chatHistoryRestorePending = false
            if (chatMessages.size != merged.size) persistMessages()
            trimChatMessages()
        }
    }

    private fun restoreReceivedFiles() {
        if (receivedFilesRestoreStarted) return
        receivedFilesRestoreStarted = true
        lifecycleScope.launch {
            val snapshot = try {
                withContext(Dispatchers.IO) {
                    android.os.Trace.beginSection("NeaRer.scanReceivedFiles")
                    try {
                        val folder = File(filesDir, "received")
                        if (!folder.exists()) {
                            ReceivedFilesRestoreSnapshot(emptyList(), emptyList())
                        } else {
                            val canonicalFolder = runCatching { folder.canonicalFile }.getOrNull()
                            if (canonicalFolder == null) {
                                ReceivedFilesRestoreSnapshot(emptyList(), emptyList())
                            } else {
                                val preferences = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                                val savedEntries = ReceivedFileCatalogPolicy.decode(
                                    preferences.getString("received_file_catalog_v1", null)
                                ).associateBy { it.relativePath }
                                val restoredFiles = ArrayList<ReceivedFile>()
                                val repairedEntries = ArrayList<ReceivedFileCatalogEntry>()
                                folder.listFiles()
                                    ?.asSequence()
                                    ?.filter { file -> file.isFile && !file.name.startsWith(".") }
                                    ?.sortedByDescending { it.lastModified() }
                                    ?.take(ReceivedFileCatalogPolicy.MAX_ENTRIES)
                                    ?.forEach { file ->
                                        val canonical = runCatching { file.canonicalFile }.getOrNull()
                                            ?: return@forEach
                                        if (canonical.parentFile != canonicalFolder || !canonical.isFile) return@forEach
                                        val saved = savedEntries[canonical.name]
                                            ?.takeIf { it.sizeBytes == canonical.length() }
                                        val displayName = saved?.displayName
                                            ?: ReceivedFileCatalogPolicy.legacyDisplayName(canonical.name)
                                        val isBundle = saved?.isAppBundle ?: isNeaRerAppBundle(canonical)
                                        val voiceDuration = saved?.voiceNoteDurationMillis ?: readVoiceNoteDurationMillis(canonical, displayName)
                                        val voiceWaveform = saved?.voiceNoteWaveform
                                            ?: voiceDuration?.let { VoiceNoteWaveformDecoder.decode(canonical, it) }
                                        val entry = ReceivedFileCatalogPolicy.create(
                                            displayName, canonical.name, canonical.length(),
                                            canonical.lastModified(), isBundle, saved?.conversationId,
                                            voiceDuration, voiceWaveform
                                        ) ?: return@forEach
                                        repairedEntries.add(entry)
                                        restoredFiles.add(ReceivedFile(
                                            entry.displayName, canonical, entry.isAppBundle, entry.conversationId,
                                            entry.voiceNoteDurationMillis, entry.voiceNoteWaveform
                                        ))
                                    }
                                ReceivedFilesRestoreSnapshot(restoredFiles, repairedEntries)
                            }
                        }
                    } finally {
                        android.os.Trace.endSection()
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                receivedFilesRestoreStarted = false
                return@launch
            }

            // A file may arrive while the folder scan is running. Merge current in-memory
            // arrivals with the scan rather than replacing them with an older snapshot.
            val mergedFiles = (receivedFiles.toList() + snapshot.files)
                .distinctBy { it.file.absolutePath }
                .sortedByDescending { it.file.lastModified() }
                .take(ReceivedFileCatalogPolicy.MAX_ENTRIES)
            receivedFiles.clear()
            receivedFiles.addAll(mergedFiles)

            // Reconcile against the latest catalog so a newly received file's metadata
            // cannot be overwritten by the earlier background scan.
            val latestEntries = ReceivedFileCatalogPolicy.decode(
                getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                    .getString("received_file_catalog_v1", null)
            )
            val currentEntries = mergedFiles.mapNotNull { received ->
                val file = received.file
                ReceivedFileCatalogPolicy.create(
                    received.displayName, file.name, file.length(), file.lastModified(), received.isAppBundle,
                    received.conversationId, received.voiceNoteDurationMillis, received.voiceNoteWaveform
                )
            }
            val repairedEntries = ReceivedFileCatalogPolicy.reconcileRestoreEntries(
                currentEntries, snapshot.catalogEntries, latestEntries
            )
            getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
                .putString("received_file_catalog_v1", ReceivedFileCatalogPolicy.encode(repairedEntries))
                .apply()
        }
    }

    /**
     * Adds a completed file only when it is a regular file inside NeaRer's private
     * received directory. Persisting the display name separately means UUID and
     * timestamp prefixes never leak into the user's file list after a restart.
     */
    private fun readVoiceNoteDurationMillis(file: File, displayName: String): Long? {
        if (!displayName.startsWith("NeaRer_Voice_", ignoreCase = true) ||
            !file.extension.equals("m4a", ignoreCase = true) || !file.isFile
        ) return null
        val retriever = MediaMetadataRetriever()
        return runCatching {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?.takeIf { it in 1L..600_000L }
        }.getOrNull().also { runCatching { retriever.release() } }
    }

    private fun readVoiceNoteWaveform(file: File, displayName: String, durationMillis: Long?): List<Float>? {
        if (!displayName.startsWith("NeaRer_Voice_", ignoreCase = true)) return null
        val duration = durationMillis ?: return null
        return VoiceNoteWaveformDecoder.decode(file, duration)
    }

    private fun rememberReceivedFile(
        displayName: String,
        file: File,
        isAppBundle: Boolean,
        conversationId: String? = null,
        voiceNoteDurationMillis: Long? = null,
        voiceNoteWaveform: List<Float>? = null
    ): Boolean {
        val folder = File(filesDir, "received")
        if (!folder.exists() && !folder.mkdirs()) return false
        val canonicalFolder = runCatching { folder.canonicalFile }.getOrNull() ?: return false
        val canonicalFile = runCatching { file.canonicalFile }.getOrNull() ?: return false
        if (!canonicalFile.isFile || canonicalFile.parentFile != canonicalFolder) return false
        val entry = ReceivedFileCatalogPolicy.create(
            displayName, canonicalFile.name, canonicalFile.length(), canonicalFile.lastModified(), isAppBundle,
            conversationId, voiceNoteDurationMillis, voiceNoteWaveform
        ) ?: return false
        val preferences = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
        val previous = ReceivedFileCatalogPolicy.decode(preferences.getString("received_file_catalog_v1", null))
        val updated = (listOf(entry) + previous.filterNot { it.relativePath == entry.relativePath })
            .take(ReceivedFileCatalogPolicy.MAX_ENTRIES)
        val saved = preferences.edit()
            .putString("received_file_catalog_v1", ReceivedFileCatalogPolicy.encode(updated))
            .commit()
        receivedFiles.removeAll { existing ->
            runCatching { existing.file.canonicalFile == canonicalFile }.getOrDefault(false)
        }
        receivedFiles.add(0, ReceivedFile(entry.displayName, canonicalFile, entry.isAppBundle, entry.conversationId, entry.voiceNoteDurationMillis, entry.voiceNoteWaveform))
        while (receivedFiles.size > ReceivedFileCatalogPolicy.MAX_ENTRIES) {
            receivedFiles.removeAt(receivedFiles.lastIndex)
        }
        return saved
    }

    private fun persistSentMediaCatalog(): Boolean = runCatching {
        getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
            .putString("sent_media_catalog_v1", SentMediaCatalogPolicy.encode(sentMediaCatalog.toList()))
            .commit()
    }.getOrDefault(false)

    private fun restoreSentMediaCatalog() {
        lifecycleScope.launch {
            val restored = withContext(Dispatchers.IO) {
                SentMediaCatalogPolicy.decode(
                    getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                        .getString("sent_media_catalog_v1", null)
                )
            }
            val merged = SentMediaCatalogPolicy.add(restored, sentMediaCatalog.toList())
            sentMediaCatalog.clear()
            sentMediaCatalog.addAll(merged)
        }
    }

    private fun recordSentMedia(entries: List<SentMediaEntry>) {
        if (entries.isEmpty()) return
        val merged = SentMediaCatalogPolicy.add(sentMediaCatalog.toList(), entries)
        sentMediaCatalog.clear()
        sentMediaCatalog.addAll(merged)
        if (!persistSentMediaCatalog()) {
            chatNotice = "The files were queued, but the sent-media list could not be saved."
        }
    }

    private fun openSentMedia(entry: SentMediaEntry) {
        val uri = runCatching { Uri.parse(entry.uri) }.getOrNull()
        if (uri == null || !runCatching {
                contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
            }.getOrDefault(false)
        ) {
            sentMediaCatalog.removeAll { it.id == entry.id }
            persistSentMediaCatalog()
            chatNotice = "NeaRer can no longer access the original file. Choose it again from your phone to share it."
            return
        }
        val mime = entry.mimeType ?: contentResolver.getType(uri) ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newUri(contentResolver, entry.displayName, uri)
        }
        try {
            startActivity(Intent.createChooser(intent, "Open " + entry.displayName))
        } catch (_: Exception) {
            chatNotice = "No app on this phone can open that file type."
        }
    }

    private fun recordNearbyTransfer(direction: String, fileName: String, bytes: Long, status: String) {
        nearbyTransferHistory.add(0, NearbyTransferRecord(direction, fileName.take(140), bytes.coerceAtLeast(0L), System.currentTimeMillis(), status))
        while (nearbyTransferHistory.size > 100) nearbyTransferHistory.removeAt(nearbyTransferHistory.lastIndex)
        persistNearbyTransferHistory()
    }

    private fun persistNearbyTransferHistory(): Boolean {
        if (transferHistoryRestorePending || !transferHistoryRestoreReady) {
            transferHistoryDirty = true
            return false
        }
        return try {
            val array = JSONArray()
            nearbyTransferHistory.forEach { item ->
                array.put(JSONObject().put("direction", item.direction).put("fileName", item.fileName)
                    .put("bytes", item.bytes).put("timestamp", item.timestamp).put("status", item.status))
            }
            getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
                .putString("nearby_transfer_history", array.toString()).apply()
            transferHistoryDirty = false
            true
        } catch (_: Exception) { false }
    }

    private fun restoreNearbyTransferHistory() {
        lifecycleScope.launch {
            var restoreSucceeded = false
            val restored = try {
                withContext(Dispatchers.IO) {
                    traceStartupSection("NeaRer.readTransferHistory") {
                        val raw = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                            .getString("nearby_transfer_history", "[]") ?: "[]"
                        val array = JSONArray(raw)
                        buildList<NearbyTransferRecord> {
                            for (i in 0 until array.length()) {
                                val item = array.optJSONObject(i) ?: continue
                                val direction = item.optString("direction")
                                if (direction != "Sent" && direction != "Received") continue
                                add(NearbyTransferRecord(
                                    direction, item.optString("fileName", "shared-file").take(140),
                                    item.optLong("bytes").coerceAtLeast(0L), item.optLong("timestamp"),
                                    item.optString("status", "Complete")
                                ))
                            }
                        }
                    }
                }.also { restoreSucceeded = true }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                statusMessage = "NeaRer opened, but transfer history could not be restored."
                emptyList()
            }
            // Keep any transfers recorded while the disk snapshot was being decoded.
            // Transfer records have no stable ID. Append the live snapshot rather than
            // guessing identity from filename/size/time and accidentally dropping a real transfer.
            val merged = restored + nearbyTransferHistory.toList()
            nearbyTransferHistory.clear()
            nearbyTransferHistory.addAll(merged)
            transferHistoryRestorePending = false
            transferHistoryRestoreReady = restoreSucceeded
            // Flush new transfers only after the persisted history and live events are reconciled.
            if (restoreSucceeded && transferHistoryDirty) persistNearbyTransferHistory()
        }
    }

    private fun trimChatMessages() { ChatHistoryPolicy.trim(chatMessages) }

    private fun applyIncomingChatEdit(payload: String, actorPeerId: String): Boolean {
        val packet = try { JSONObject(payload) } catch (_: Exception) { return false }
        val targetId = packet.optString("messageId")
        val revision = ChatEditPolicy.Revision(
            version = packet.optInt("revision", 0),
            body = packet.optString("body"),
            editedAt = packet.optLong("editedAt", 0L)
        )
        if (packet.optInt("version", 0) != 1 ||
            !ChatReactionPolicy.isValidActor(actorPeerId) ||
            targetId.isBlank() || targetId.length > 80) return false
        val index = chatMessages.indexOfFirst { it.id == targetId }
        if (index < 0) return false
        val previous = chatMessages[index]
        // A delayed edit must never resurrect content after delete-for-everyone.
        if (previous.deletedForEveryone) return true
        if (!ChatEditPolicy.mayApplyToMessage(previous.conversationId, actorPeerId, previous.outgoing)) return false
        return when (ChatEditPolicy.apply(previous.body, previous.editVersion, previous.editedAt, revision)) {
            ChatEditPolicy.ApplyResult.STALE,
            ChatEditPolicy.ApplyResult.ALREADY_APPLIED -> true
            ChatEditPolicy.ApplyResult.REJECTED -> false
            ChatEditPolicy.ApplyResult.APPLIED -> {
                chatMessages[index] = previous.copy(
                    body = revision.body,
                    editVersion = revision.version,
                    editedAt = revision.editedAt
                )
                if (persistMessages()) {
                    chatNotice = "A message from ${previous.conversationName} was edited."
                    true
                } else {
                    chatMessages[index] = previous
                    chatNotice = "An edit arrived but could not be saved. It was not confirmed."
                    false
                }
            }
        }
    }

    private fun editChatMessage(messageId: String, newBody: String): Boolean {
        val index = chatMessages.indexOfFirst { it.id == messageId }
        if (index < 0) return false
        val previous = chatMessages[index]
        if (!previous.outgoing) {
            chatNotice = "You can only edit messages you sent."
            return false
        }
        if (previous.deletedForEveryone) {
            chatNotice = "A deleted message cannot be edited."
            return false
        }
        val revision = ChatEditPolicy.create(
            previous.body, previous.editVersion, newBody, System.currentTimeMillis()
        )
        if (revision == null) {
            chatNotice = "Make a change to the message. Edits must be under 3,500 characters."
            return false
        }
        val peerId = previous.conversationId
        val localPeerId = nearbyTransport?.localIdentityId().orEmpty()
        if (!ChatReactionPolicy.isValidActor(localPeerId) || !ChatReactionPolicy.isValidActor(peerId)) {
            chatNotice = "Editing needs a verified NeaRer connection."
            return false
        }
        chatMessages[index] = previous.copy(
            body = revision.body, editVersion = revision.version, editedAt = revision.editedAt
        )
        if (!persistMessages()) {
            chatMessages[index] = previous
            chatNotice = "Couldn't save your edit. The original message was kept."
            return false
        }
        val packet = "NR_EDIT:" + JSONObject()
            .put("version", 1)
            .put("messageId", messageId)
            .put("revision", revision.version)
            .put("body", revision.body)
            .put("editedAt", revision.editedAt)
            .toString()
        if (packet.toByteArray(Charsets.UTF_8).size > 4000) {
            chatMessages[index] = previous
            persistMessages()
            chatNotice = "That edit is too large to send. Shorten it and try again."
            return false
        }
        val eventId = UUID.randomUUID().toString()
        val meshRecipient = meshRecipients[peerId]
        var sent = if (meshRecipient != null) {
            nearbyTransport?.sendMeshMessage(peerId, packet, eventId) == true
        } else false
        if (!sent && peerId == hybridConnectedStableId && !hybridConnectedEndpoint.isNullOrBlank() &&
            (meshRecipient == null || meshRecipient.isDirect)) {
            sent = nearbyTransport?.send(packet, eventId, hybridConnectedEndpoint) == true
        }
        if (!sent) {
            chatMessages[index] = previous
            persistMessages()
            chatNotice = "Edit not sent. Reconnect to this person; the original message was restored."
            return false
        }
        chatNotice = "Edit saved and queued for secure nearby delivery."
        return true
    }

    private fun applyIncomingChatReaction(payload: String, actorPeerId: String): Boolean {
        val packet = try { JSONObject(payload) } catch (_: Exception) { return false }
        val targetId = packet.optString("messageId")
        val emoji = if (packet.isNull("emoji")) null else packet.optString("emoji")
        if (packet.optInt("version", 0) != 1 ||
            !ChatReactionPolicy.isValidActor(actorPeerId) ||
            targetId.isBlank() || targetId.length > 80 ||
            (emoji != null && !ChatReactionPolicy.isValidEmoji(emoji))) return false
        val index = chatMessages.indexOfFirst {
            it.id == targetId && it.conversationId == actorPeerId
        }
        if (index < 0) return false
        val previous = chatMessages[index]
        // Reactions queued before a delete are stale control events.
        if (previous.deletedForEveryone) return true
        val updated = ChatReactionPolicy.set(previous.reactions, actorPeerId, emoji)
        chatMessages[index] = previous.copy(reactions = updated)
        if (persistMessages()) return true
        chatMessages[index] = previous
        chatNotice = "A reaction arrived but could not be saved. It was not confirmed."
        return false
    }

    private fun sendChatReaction(messageId: String, emoji: String) {
        val index = chatMessages.indexOfFirst { it.id == messageId }
        if (index < 0 || !ChatReactionPolicy.isValidEmoji(emoji)) return
        val target = chatMessages[index]
        if (target.deletedForEveryone) {
            chatNotice = "A deleted message cannot receive reactions."
            return
        }
        val peerId = target.conversationId
        val localPeerId = nearbyTransport?.localIdentityId().orEmpty()
        if (!ChatReactionPolicy.isValidActor(localPeerId) || !ChatReactionPolicy.isValidActor(peerId)) {
            chatNotice = "Reactions need a verified NeaRer connection."
            return
        }
        val previous = target
        val updatedReactions = ChatReactionPolicy.toggle(target.reactions, localPeerId, emoji)
        val nextEmoji = updatedReactions[localPeerId]
        chatMessages[index] = target.copy(reactions = updatedReactions)
        if (!persistMessages()) {
            chatMessages[index] = previous
            chatNotice = "Couldn't save your reaction. It was not sent."
            return
        }
        val packet = "NR_REACTION:" + JSONObject()
            .put("version", 1)
            .put("messageId", messageId)
            .put("emoji", nextEmoji ?: JSONObject.NULL)
            .toString()
        val eventId = UUID.randomUUID().toString()
        val meshRecipient = meshRecipients[peerId]
        var sent = if (meshRecipient != null) {
            nearbyTransport?.sendMeshMessage(peerId, packet, eventId) == true
        } else false
        if (!sent && peerId == hybridConnectedStableId && !hybridConnectedEndpoint.isNullOrBlank() &&
            (meshRecipient == null || meshRecipient.isDirect)) {
            sent = nearbyTransport?.send(packet, eventId, hybridConnectedEndpoint) == true
        }
        if (!sent) {
            chatMessages[index] = previous
            persistMessages()
            chatNotice = "Reaction not sent. Reconnect to this person and try again."
        } else {
            chatNotice = "Reaction saved and queued for secure nearby delivery."
        }
    }

    private fun persistReadReceiptsEnabled(enabled: Boolean) {
        readReceiptsEnabled = enabled
        getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
            .putBoolean("read_receipts_enabled", enabled).apply()
        if (enabled) {
            (selectedMeshRecipientId ?: hybridConnectedStableId)?.let(::sendPendingReadReceipts)
        }
    }

    private fun requestChatNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7901)
            chatNotice = "Allow notifications first. You can return here to adjust alert settings."
            return
        }
        val settingsIntent = if (Build.VERSION.SDK_INT >= 26) {
            Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
                putExtra("app_package", packageName)
                putExtra("app_uid", applicationInfo.uid)
            }
        } else {
            Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            )
        }
        runCatching { startActivity(settingsIntent) }
            .onSuccess { chatNotice = "Choose NeaRer notification settings on your phone." }
            .onFailure { chatNotice = "Open Android Settings, then Apps → NeaRer → Notifications to change alerts." }
    }

    private fun sendTypingIndicator(peerId: String?, typing: Boolean) {
        val target = peerId?.takeIf { ChatReactionPolicy.isValidActor(it) } ?: return
        val packet = JSONObject()
            .put("version", 1)
            .put("typing", typing)
            .put("expiresAt", if (typing) System.currentTimeMillis() + 2_000L else System.currentTimeMillis())
        nearbyTransport?.sendToPeerIds("NR_TYPING:$packet", setOf(target))
    }

    private fun applyIncomingTyping(raw: String, actorPeerId: String): Boolean {
        // Typing is ephemeral: malformed, unauthenticated or expired hints are safely
        // discarded and acknowledged rather than being retained for replay forever.
        val packet = try { JSONObject(raw) } catch (_: Exception) { return true }
        val typing = packet.optBoolean("typing", false)
        val expiresAt = packet.optLong("expiresAt", 0L)
        val now = System.currentTimeMillis()
        if (!ChatReactionPolicy.isValidActor(actorPeerId) ||
            !ChatTypingPolicy.isValid(packet.optInt("version", 0), typing, expiresAt, now)
        ) return true
        if (!typing) {
            if (typingPeerId == actorPeerId) {
                typingPeerId = null
                typingExpiresAt = 0L
            }
            return true
        }
        typingPeerId = actorPeerId
        typingExpiresAt = expiresAt
        Handler(Looper.getMainLooper()).postDelayed({
            if (typingPeerId == actorPeerId && typingExpiresAt <= System.currentTimeMillis()) {
                typingPeerId = null
                typingExpiresAt = 0L
            }
        }, (expiresAt - now).coerceAtLeast(0L))
        return true
    }

    private fun markConversationRead(conversationId: String?) {
        val peerId = conversationId?.takeIf { ChatReactionPolicy.isValidActor(it) } ?: return
        val newlyRead = chatMessages.indices.filter { index ->
            val message = chatMessages[index]
            ChatReadReceiptPolicy.shouldMarkRead(
                message.outgoing, message.conversationId, peerId,
                message.readReceiptSentAt, message.readAt
            )
        }
        if (newlyRead.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val previous = newlyRead.associateWith { chatMessages[it] }
            newlyRead.forEach { index -> chatMessages[index] = chatMessages[index].copy(readAt = now) }
            if (!persistMessages()) {
                previous.forEach { (index, message) -> chatMessages[index] = message }
                chatNotice = "NeaRer could not save the read state. No receipt was sent."
                return
            }
        }
        sendPendingReadReceipts(peerId)
    }

    private fun sendPendingReadReceipts(peerId: String) {
        if (!readReceiptsEnabled) return
        val pending = chatMessages.filter { message ->
            ChatReadReceiptPolicy.shouldSendReceipt(
                message.outgoing, message.conversationId, peerId,
                message.readAt, message.readReceiptSentAt
            )
        }
        pending.chunked(ChatReadReceiptPolicy.MAX_MESSAGE_IDS).forEach { batch ->
            val now = System.currentTimeMillis()
            val packet = "NR_READ_RECEIPT:" + JSONObject()
                .put("version", 1)
                .put("messageIds", JSONArray(batch.map { it.id }))
                .put("readAt", now)
                .toString()
            val queued = nearbyTransport?.sendDurableToPeerIds(packet, setOf(peerId)) == true
            if (!queued) {
                chatNotice = "Your read state is saved. NeaRer will retry the receipt when this person reconnects."
                return
            }
            val previous = batch.associate { it.id to it.readReceiptSentAt }
            batch.forEach { message ->
                val index = chatMessages.indexOfFirst { it.id == message.id }
                if (index >= 0) chatMessages[index] = chatMessages[index].copy(readReceiptSentAt = now)
            }
            if (!persistMessages()) {
                batch.forEach { message ->
                    val index = chatMessages.indexOfFirst { it.id == message.id }
                    if (index >= 0) chatMessages[index] =
                        chatMessages[index].copy(readReceiptSentAt = previous[message.id] ?: 0L)
                }
                chatNotice = "The receipt was queued but its local sent marker could not be saved."
                return
            }
        }
    }

    private fun applyIncomingChatReadReceipt(raw: String, actorPeerId: String): Boolean {
        val packet = try { JSONObject(raw) } catch (_: Exception) { return false }
        val idsJson = packet.optJSONArray("messageIds") ?: return false
        val ids = (0 until idsJson.length()).map { idsJson.optString(it) }
        val readAt = packet.optLong("readAt", 0L)
        if (!ChatReadReceiptPolicy.isValidPacket(
                packet.optInt("version", 0), ids, readAt, System.currentTimeMillis()
            ) || !ChatReactionPolicy.isValidActor(actorPeerId)
        ) return false
        val updates = chatMessages.indices.filter { index ->
            val message = chatMessages[index]
            message.id in ids && ChatReadReceiptPolicy.canApplyReceipt(
                message.outgoing, message.conversationId, actorPeerId, readAt
            )
        }
        if (updates.isEmpty()) return true
        val previous = updates.associateWith { chatMessages[it] }
        updates.forEach { index ->
            val message = chatMessages[index]
            chatMessages[index] = message.copy(
                readAt = maxOf(message.readAt, minOf(readAt, System.currentTimeMillis()))
            )
        }
        if (persistMessages()) return true
        previous.forEach { (index, message) -> chatMessages[index] = message }
        chatNotice = "A read receipt arrived but could not be saved on this phone."
        return false
    }

    private fun deleteChatMessageForEveryone(messageId: String): Boolean {
        val index = chatMessages.indexOfFirst { it.id == messageId }
        if (index < 0) return false
        val message = chatMessages[index]
        if (!ChatDeletePolicy.canDeleteForEveryone(
                message.outgoing, message.delivery, message.readAt, message.deletedForEveryone
            )
        ) {
            chatNotice = "You can delete for everyone only after this message has been delivered."
            return false
        }
        val peerId = message.conversationId
        val now = System.currentTimeMillis()
        val previousMessages = chatMessages.toList()
        chatMessages[index] = message.copy(
            body = "This message was deleted",
            deletedForEveryone = true,
            deletedAt = now,
            deleteAcknowledgedAt = 0L,
            reactions = emptyMap(),
            replyToMessageId = null,
            replyToPreview = null,
            replyToSender = null
        )
        scrubDeletedMessageQuotes(messageId)
        if (!persistMessages()) {
            chatMessages.clear()
            chatMessages.addAll(previousMessages)
            chatNotice = "Couldn't save the deletion. The message was kept."
            return false
        }
        val packet = "NR_DELETE:" + JSONObject()
            .put("version", 1)
            .put("messageId", messageId)
            .put("deletedAt", now)
            .toString()
        if (nearbyTransport?.sendDurableToPeerIds(packet, setOf(peerId)) != true) {
            chatMessages.clear()
            chatMessages.addAll(previousMessages)
            persistMessages()
            chatNotice = "Deletion could not be queued. The original message was restored on this phone."
            return false
        }
        chatNotice = "Deletion request queued. Waiting for the other phone to confirm."
        return true
    }

    private fun applyIncomingChatDelete(raw: String, actorPeerId: String): Boolean {
        val packet = try { JSONObject(raw) } catch (_: Exception) { return false }
        val messageId = packet.optString("messageId")
        val deletedAt = packet.optLong("deletedAt", 0L)
        if (!ChatDeletePolicy.isValidPacket(packet.optInt("version", 0), messageId, deletedAt) ||
            !ChatReactionPolicy.isValidActor(actorPeerId)
        ) return false
        val index = chatMessages.indexOfFirst { it.id == messageId }
        if (index < 0) return sendChatDeleteAcknowledgement(messageId, actorPeerId)
        val message = chatMessages[index]
        if (message.deletedForEveryone) {
            return if (ChatDeletePolicy.canAcknowledgeIncoming(
                    message.outgoing, message.conversationId, actorPeerId
                )
            ) sendChatDeleteAcknowledgement(messageId, actorPeerId) else false
        }
        if (!ChatDeletePolicy.canApplyIncoming(
                message.outgoing, message.conversationId, actorPeerId, message.deletedForEveryone
            )
        ) return false
        val previousMessages = chatMessages.toList()
        chatMessages[index] = message.copy(
            body = "This message was deleted",
            deletedForEveryone = true,
            deletedAt = minOf(deletedAt, System.currentTimeMillis()),
            reactions = emptyMap(),
            replyToMessageId = null,
            replyToPreview = null,
            replyToSender = null
        )
        scrubDeletedMessageQuotes(messageId)
        if (persistMessages()) return sendChatDeleteAcknowledgement(messageId, actorPeerId)
        chatMessages.clear()
        chatMessages.addAll(previousMessages)
        chatNotice = "A deletion arrived but could not be saved. Delivery was not confirmed."
        return false
    }

    /** Queue a recipient-authenticated acknowledgement only after the local deletion is durable. */
    private fun sendChatDeleteAcknowledgement(messageId: String, recipientPeerId: String): Boolean {
        val now = System.currentTimeMillis()
        val packet = "NR_DELETE_ACK:" + JSONObject()
            .put("version", 1)
            .put("messageId", messageId)
            .put("acknowledgedAt", now)
            .toString()
        val queued = nearbyTransport?.sendDurableToPeerIds(packet, setOf(recipientPeerId)) == true
        if (!queued) chatNotice = "The message was deleted here, but confirmation could not be queued yet."
        return queued
    }

    /** Only the original recipient may confirm deletion, and only for its own conversation copy. */
    private fun applyIncomingChatDeleteAcknowledgement(raw: String, actorPeerId: String): Boolean {
        val packet = try { JSONObject(raw) } catch (_: Exception) { return false }
        val messageId = packet.optString("messageId")
        val acknowledgedAt = packet.optLong("acknowledgedAt", 0L)
        if (!ChatDeletePolicy.isValidAcknowledgement(packet.optInt("version", 0), messageId, acknowledgedAt) ||
            !ChatReactionPolicy.isValidActor(actorPeerId)
        ) return false
        val index = chatMessages.indexOfFirst { it.id == messageId }
        if (index < 0) return true
        val message = chatMessages[index]
        if (!message.outgoing || !message.deletedForEveryone ||
            ChatPrivacyPolicy.normalizePeerId(message.conversationId) != ChatPrivacyPolicy.normalizePeerId(actorPeerId)
        ) return false
        if (message.deleteAcknowledgedAt > 0L) return true
        val previous = message
        chatMessages[index] = message.copy(deleteAcknowledgedAt = acknowledgedAt)
        if (persistMessages()) {
            chatNotice = "The other phone confirmed the message deletion."
            return true
        }
        chatMessages[index] = previous
        chatNotice = "Deletion was confirmed, but NeaRer couldn't save the confirmation on this phone."
        return false
    }

    private fun scrubDeletedMessageQuotes(messageId: String) {
        chatMessages.indices.forEach { index ->
            val quoted = chatMessages[index]
            if (quoted.replyToMessageId == messageId) {
                chatMessages[index] = quoted.copy(
                    replyToMessageId = null,
                    replyToPreview = null,
                    replyToSender = null
                )
            }
        }
    }

    private fun sendGroupReadReceipts(code: String) {
        if (!readReceiptsEnabled) return
        val transport = nearbyTransport ?: return
        val localPeerId = transport.localIdentityId().takeIf { it.isNotBlank() } ?: return
        val group = communityGroups.firstOrNull { it.code == code } ?: return
        if (localPeerId !in group.memberPeerIds) return
        val pending = communityMessages.filter {
            it.groupCode == code && it.senderPeerId.isNotBlank() &&
                it.senderPeerId != localPeerId && it.readReceiptSentAt <= 0L
        }.groupBy { it.senderPeerId }
        pending.forEach { (authorPeerId, authorMessages) ->
            if (isBlockedChatPeer(authorPeerId)) return@forEach
            authorMessages.chunked(ChatReadReceiptPolicy.MAX_MESSAGE_IDS).forEach { batch ->
                val packet = JSONObject()
                    .put("type", "group_read_receipt")
                    .put("code", code)
                    .put("readerPeerId", localPeerId)
                    .put("messageIds", JSONArray(batch.map { it.id }))
                    .put("readAt", System.currentTimeMillis())
                val queued = transport.sendDurableToPeerIds("NR_COMMUNITY:$packet", setOf(authorPeerId))
                if (queued) {
                    val sentAt = System.currentTimeMillis()
                    batch.forEach { original ->
                        val index = communityMessages.indexOfFirst { it.id == original.id && it.groupCode == code }
                        if (index >= 0) communityMessages[index] =
                            communityMessages[index].copy(readReceiptSentAt = sentAt)
                    }
                    if (!persistCommunityData()) {
                        communityNotice = "Group read receipts were queued, but their local sent state could not be saved."
                    }
                }
            }
        }
    }

    private fun deleteChatMessage(messageId: String): Boolean {
        val index = chatMessages.indexOfFirst { it.id == messageId }
        if (index < 0) return false
        val removed = chatMessages.removeAt(index)
        if (persistMessages()) {
            chatNotice = "Message deleted from this phone. It remains on the other person's phone."
            return true
        }
        chatMessages.add(index.coerceAtMost(chatMessages.size), removed)
        chatNotice = "Couldn't save that change. The message was kept."
        return false
    }

    private fun blockedChatPeerIds(): Set<String> =
        getSharedPreferences("nearer_chat_inbox", Context.MODE_PRIVATE)
            .getStringSet("blocked_peer_ids", emptySet()).orEmpty()
            .mapNotNull(BlockedPeerPolicy::normalize).toSet()

    private fun isBlockedChatPeer(stablePeerId: String?): Boolean =
        BlockedPeerPolicy.isBlocked(stablePeerId, blockedChatPeerIds())

    private fun isUnknownChatPeer(stablePeerId: String?): Boolean {
        val normalized = BlockedPeerPolicy.normalize(stablePeerId) ?: return false
        val savedIds = getSharedPreferences("nearer_people", Context.MODE_PRIVATE)
            .getStringSet("saved_nearer_ids", emptySet()).orEmpty()
        val trustedIds = savedIds + ChatContactRequestStore.acceptedPeerIds(this)
        return ChatPrivacyPolicy.shouldCreateContactRequest(
            peerId = normalized,
            identityVerified = TrustedPeerKeyStore.hasPinnedPeer(this, normalized),
            trustedPeerIds = trustedIds,
            blockedPeerIds = blockedChatPeerIds()
        )
    }

    internal fun acceptChatContactRequest(peerId: String) {
        if (ChatContactRequestStore.accept(this, peerId)) {
            chatNotice = "Contact accepted. NeaRer is adding the held message to your chat."
            nearbyServiceBinder?.replayPendingMessages()
        } else {
            chatNotice = "That contact request is no longer waiting. Refresh Chats and try again."
        }
    }

    internal fun declineChatContactRequest(peerId: String) {
        if (ChatContactRequestStore.decline(this, peerId)) {
            nearbyServiceBinder?.discardPendingMessages(peerId)
            chatNotice = "Contact request declined. Its held messages were removed from this phone."
        }
    }

    internal fun blockChatContactRequest(peerId: String) {
        if (ChatContactRequestStore.block(this, peerId)) {
            nearbyServiceBinder?.discardPendingMessages(peerId)
            chatNotice = "This person is blocked. Their held messages were removed from this phone."
        }
    }

    private fun allowedChatRecipients(peerIds: Set<String>): Set<String> {
        val blocked = blockedChatPeerIds()
        return peerIds.filterNot { BlockedPeerPolicy.isBlocked(it, blocked) }.toSet()
    }

    private fun purgeExpiredChatMessages() {
        if (chatHistoryRestorePending) return
        val now = System.currentTimeMillis()
        val expired = chatMessages.filter { it.expiresAtMillis?.let { expiry -> expiry <= now } == true }
        if (expired.isEmpty()) return
        chatMessages.removeAll(expired.toSet())
        if (!persistMessages()) {
            chatMessages.addAll(expired)
            chatNotice = "Some expired messages could not be removed from this phone yet."
        } else {
            chatNotice = "Expired messages were removed from this phone."
        }
    }

    private fun persistMessages(): Boolean {
        // Never replace durable history with a partial in-memory list during restore.
        if (chatHistoryRestorePending) return false
        return try {
            val array = JSONArray()
            chatMessages.takeLast(500).forEach { message ->
                array.put(JSONObject()
                    .put("id", message.id)
                    .put("body", message.body)
                    .put("outgoing", message.outgoing)
                    .put("delivery", message.delivery)
                    .put("timestamp", message.timestamp)
                    .put("conversationId", message.conversationId)
                    .put("conversationName", message.conversationName)
                    .put("replyToMessageId", message.replyToMessageId)
                    .put("replyToPreview", message.replyToPreview)
                    .put("replyToSender", message.replyToSender)
                    .put("editVersion", message.editVersion)
                    .put("editedAt", message.editedAt)
                    .put("readAt", message.readAt)
                    .put("readReceiptSentAt", message.readReceiptSentAt)
                    .put("deletedForEveryone", message.deletedForEveryone)
                    .put("deletedAt", message.deletedAt)
                    .put("deleteAcknowledgedAt", message.deleteAcknowledgedAt)
                    .put("expiresAtMillis", message.expiresAtMillis ?: JSONObject.NULL)
                    .put("reactions", JSONObject(message.reactions)))
            }
            // commit() is intentional here: a delivery receipt must follow the disk write,
            // not just an in-memory SharedPreferences update queued by apply().
            getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                .edit().putString("messages", array.toString()).commit()
        } catch (_: Exception) { false }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun sendWireLine(line: String): Boolean {
        val writer = peerWriter ?: return false
        synchronized(writerLock) {
            writer.println(line)
            return !writer.checkError()
        }
    }

    private fun sendChatMessage(rawText: String, replyTarget: ChatMessage? = null) {
        if (chatHistoryRestorePending) {
            chatNotice = "Restoring your messages. Please try sending again in a moment."
            return
        }
        val body = rawText.trim()
        if (body.isEmpty()) return
        if (replyTarget?.deletedForEveryone == true) {
            chatNotice = "You cannot reply to a message that was deleted for everyone."
            return
        }
        val id = UUID.randomUUID().toString()
        val expiresAtMillis = ChatPrivacyPolicy.expiresAtMillis(
            System.currentTimeMillis(), ChatLocalPrivacyStore.expiryDuration(this@MainActivity)
        )
        val wireBody = ChatExpiryEnvelope.encode(body, expiresAtMillis)
        if (wireBody == null) {
            chatNotice = "This message is too long to send with its expiry settings."
            return
        }
        val targetPeerId = selectedMeshRecipientId ?: hybridConnectedStableId
        if (isBlockedChatPeer(targetPeerId)) {
            chatNotice = "This person is blocked. Unblock them before sending a message."
            return
        }
        val conversationIdForReply = targetPeerId ?: connectedDeviceName?.let { "direct:$it" }.orEmpty()
        val replyQuote = if (replyTarget != null) ChatReplyPolicy.createQuote(
            replyTarget, conversationIdForReply, if (replyTarget.outgoing) displayName else replyTarget.conversationName
        ) else null
        if (replyTarget != null && replyQuote == null) {
            chatNotice = "That message cannot be quoted in this conversation."
            return
        }
        val meshRecipient = targetPeerId?.let { meshRecipients[it] }
        if (meshRecipient != null) {
            chatMessages.add(ChatMessage(
                id, body, outgoing = true, delivery = "Sending…",
                conversationId = meshRecipient.peerId,
                conversationName = meshRecipient.displayName,
                replyToMessageId = replyQuote?.messageId, replyToPreview = replyQuote?.preview,
                replyToSender = replyQuote?.sender,
                expiresAtMillis = expiresAtMillis
            ))
            if (!persistMessages()) {
                chatMessages.removeAll { it.id == id }
                chatNotice = "NeaRer could not save this message on your phone. It was not sent."
                return
            }
            trimChatMessages()
            var sent = nearbyTransport?.sendMeshMessage(meshRecipient.peerId, wireBody, id, replyQuote) == true
            // Preserve the proven direct-chat path if the new recipient-encrypted route
            // cannot be used for a directly connected peer.
            if (!sent && meshRecipient.isDirect &&
                meshRecipient.peerId == hybridConnectedStableId && hybridConnectedEndpoint != null) {
                sent = nearbyTransport?.send(wireBody, id, hybridConnectedEndpoint!!, replyQuote) == true
            }
            if (!sent) {
                val index = chatMessages.indexOfFirst { it.id == id }
                if (index >= 0) chatMessages[index] = chatMessages[index].copy(delivery = "Failed")
                persistMessages()
                chatNotice = "No working secure route to ${meshRecipient.displayName}. The message was not delivered."
                return
            }
            chatNotice = if (meshRecipient.isDirect) {
                "Sent over the secure nearby link • waiting for final delivery."
            } else {
                "Queued for ${meshRecipient.displayName} through ${meshRecipient.hopCount} relay(s). Only that recipient can read it."
            }
            return
        }
        // Never fall back to a different connected phone when the user selected
        // a remote mesh recipient whose route has disappeared.
        if (selectedMeshRecipientId != null && selectedMeshRecipientId != hybridConnectedStableId) {
            chatNotice = "That recipient is no longer reachable. NeaRer has not sent the message to someone else."
            return
        }
        if (!chatReady) return
        if (hybridConnected) {
            val targetEndpoint = hybridConnectedEndpoint
            if (targetEndpoint.isNullOrBlank()) {
                chatNotice = "Your private connection is not ready. Reconnect to the person before sending."
                return
            }
            // Add the pending bubble before dispatch so a very fast receipt cannot race the UI.
            chatMessages.add(ChatMessage(
                id, body, outgoing = true, delivery = "Sending…",
                conversationId = nearbyTransport?.stableIdentityForEndpoint(targetEndpoint).orEmpty(),
                conversationName = nearbyTransport?.displayNameForEndpoint(targetEndpoint).orEmpty(),
                replyToMessageId = replyQuote?.messageId, replyToPreview = replyQuote?.preview,
                replyToSender = replyQuote?.sender,
                expiresAtMillis = expiresAtMillis
            ))
            if (!persistMessages()) {
                chatMessages.removeAll { it.id == id }
                chatNotice = "NeaRer could not save this message on your phone. It was not sent."
                return
            }
            trimChatMessages()
            if (nearbyTransport?.send(wireBody, id, targetEndpoint, replyQuote) != true) {
                val index = chatMessages.indexOfFirst { it.id == id }
                if (index >= 0) chatMessages[index] = chatMessages[index].copy(delivery = "Failed")
                persistMessages()
                chatNotice = "Message could not be sent. Check the nearby connection."
                return
            }
            chatNotice = "Sent over the offline link • waiting for the recipient's NeaRer app to acknowledge it."
            return
        }
        if (!LegacySocketChatPolicy.mayUseSocketChat()) {
            chatNotice = "This older Wi-Fi Direct link is not encrypted for chat. Your message was kept private. Reconnect through NeaRer Nearby Connections to send it securely."
            return
        }
        // Deliberately no plaintext socket-chat implementation remains here.
        chatNotice = "Private chat requires an authenticated, encrypted Nearby Connections session."

    }


    private fun persistCommunityData(): Boolean {
        if (communityRestorePending || communityToolsRestorePending) {
            communityDataDirty = true
            return false
        }
        return try {
            val prefs = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
            val groups = JSONArray()
            communityGroups.forEach { groups.put(
                JSONObject()
                    .put("code", it.code)
                    .put("name", it.name)
                    .put("members", JSONArray(it.members))
                    .put("ownerPeerId", it.ownerPeerId)
                    .put("memberPeerIds", JSONArray(it.memberPeerIds))
                    .put("adminPeerIds", JSONArray(it.adminPeerIds))
            ) }
            val tools = JSONArray()
            communityTools.takeLast(200).forEach { tools.put(JSONObject(CommunityGroupToolPolicy.encode(it))) }
            val invites = JSONArray()
            pendingCommunityInvites.takeLast(100).forEach { invite ->
                invites.put(JSONObject().put("code", invite.code).put("name", invite.groupName)
                    .put("ownerPeerId", invite.ownerPeerId).put("inviterPeerId", invite.inviterPeerId)
                    .put("createdAtMillis", invite.createdAtMillis))
            }
            val messages = JSONArray()
            communityMessages.takeLast(300).forEach { message ->
                val delivery = JSONObject()
                message.deliveryByPeerId.forEach { (peerId, status) -> delivery.put(peerId, status) }
                val readBy = JSONObject()
                message.readByPeerId.forEach { (peerId, readAt) -> readBy.put(peerId, readAt) }
                messages.put(
                    JSONObject()
                        .put("id", message.id)
                        .put("code", message.groupCode)
                        .put("sender", message.sender)
                        .put("body", message.body)
                        .put("time", message.time)
                        .put("deliveryByPeerId", delivery)
                        .put("senderPeerId", message.senderPeerId)
                        .put("readByPeerId", readBy)
                        .put("readReceiptSentAt", message.readReceiptSentAt)
                )
            }
            val deliveryRefs = JSONArray()
            communityDeliveryRefs.forEach { (transportId, ref) ->
                deliveryRefs.put(
                    JSONObject()
                        .put("transportId", transportId)
                        .put("communityMessageId", ref.communityMessageId)
                        .put("peerId", ref.peerId)
                )
            }
            val saved = prefs.edit()
                .putString("community_groups", groups.toString())
                .putString("community_messages", messages.toString())
                .putString("community_tools", tools.toString())
                .putString("community_invites", invites.toString())
                .putString("community_delivery_refs", deliveryRefs.toString())
                .commit()
            communityDataDirty = !saved
            saved
        } catch (_: Exception) {
            communityDataDirty = true
            false
        }
    }
    private fun restoreCommunityToolsAndInvites() {
        lifecycleScope.launch {
            val groupSnapshot = communityGroups.toList()
            val restored = withContext(Dispatchers.IO) {
                val prefs = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                val tools = buildList {
                    val array = runCatching { JSONArray(prefs.getString("community_tools", "[]")) }.getOrElse { JSONArray() }
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        val group = groupSnapshot.firstOrNull { it.code == item.optString("groupCode") }
                        val memberIds = group?.memberPeerIds?.toSet().orEmpty()
                        CommunityGroupToolPolicy.decode(item.toString(), memberIds)?.let(::add)
                    }
                }
                val invites = buildList {
                    val array = runCatching { JSONArray(prefs.getString("community_invites", "[]")) }.getOrElse { JSONArray() }
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        val invite = PendingCommunityInvite(
                            item.optString("code"), item.optString("name"),
                            item.optString("ownerPeerId"), item.optString("inviterPeerId"),
                            item.optLong("createdAtMillis", 0L)
                        )
                        if (invite.code.matches(Regex("[0-9]{6}")) && invite.groupName.isNotBlank() &&
                            invite.groupName.length <= 32 && ChatPrivacyPolicy.normalizePeerId(invite.ownerPeerId) != null &&
                            ChatPrivacyPolicy.normalizePeerId(invite.inviterPeerId) != null && invite.createdAtMillis > 0L
                        ) add(invite)
                    }
                }
                tools to invites
            }
            communityTools.clear()
            communityTools.addAll(restored.first)
            pendingCommunityInvites.clear()
            pendingCommunityInvites.addAll(restored.second)
            communityToolsRestorePending = false
            if (communityDataDirty && !persistCommunityData()) {
                communityNotice = "Some group changes are waiting to be saved on this phone."
            }
        }
    }

    private fun restoreCommunityData() {
        lifecycleScope.launch {
            var restoreSucceeded = false
            val restored: Triple<List<CommunityGroup>, List<CommunityChatMessage>, Map<String, CommunityDeliveryRef>> = try {
                withContext(Dispatchers.IO) {
                    traceStartupSection("NeaRer.readCommunityData") {
                        val prefs = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                        val groups = buildList {
                            val array = JSONArray(prefs.getString("community_groups", "[]"))
                            for (i in 0 until array.length()) {
                                val item = array.getJSONObject(i)
                                val members = item.optJSONArray("members") ?: JSONArray()
                                val memberPeerIds = item.optJSONArray("memberPeerIds") ?: JSONArray()
                                val adminPeerIds = item.optJSONArray("adminPeerIds") ?: JSONArray()
                                val ownerPeerId = item.optString("ownerPeerId")
                                val stableMembers = (0 until memberPeerIds.length()).map { memberPeerIds.optString(it) }
                                val candidateAdmins = (0 until adminPeerIds.length()).map { adminPeerIds.optString(it) }
                                val safeAdmins = if (CommunityAdminPolicy.validAdminRoster(ownerPeerId, candidateAdmins, stableMembers.toSet())) {
                                    candidateAdmins
                                } else emptyList()
                                add(CommunityGroup(
                                    item.getString("code"),
                                    item.optString("name"),
                                    (0 until members.length()).map { members.optString(it) },
                                    ownerPeerId,
                                    stableMembers,
                                    safeAdmins
                                ))
                            }
                        }
                        val messages = buildList {
                            val array = JSONArray(prefs.getString("community_messages", "[]"))
                            for (i in 0 until array.length()) {
                                val item = array.getJSONObject(i)
                                val deliveryJson = item.optJSONObject("deliveryByPeerId") ?: JSONObject()
                                val delivery = deliveryJson.keys().asSequence()
                                    .associateWith { deliveryJson.optString(it) }
                                val readJson = item.optJSONObject("readByPeerId") ?: JSONObject()
                                val readBy = readJson.keys().asSequence()
                                    .associateWith { readJson.optLong(it) }
                                add(CommunityChatMessage(
                                    item.getString("id"), item.getString("code"), item.optString("sender"),
                                    item.getString("body"), item.optLong("time"), delivery,
                                    item.optString("senderPeerId"), readBy,
                                    item.optLong("readReceiptSentAt", 0L)
                                ))
                            }
                        }
                        val refs = LinkedHashMap<String, CommunityDeliveryRef>()
                        val refArray = JSONArray(prefs.getString("community_delivery_refs", "[]"))
                        for (i in 0 until refArray.length()) {
                            val item = refArray.optJSONObject(i) ?: continue
                            val transportId = item.optString("transportId")
                            val messageId = item.optString("communityMessageId")
                            val peerId = item.optString("peerId")
                            if (transportId.isNotBlank() && messageId.isNotBlank() && peerId.isNotBlank()) {
                                refs[transportId] = CommunityDeliveryRef(messageId, peerId)
                            }
                        }
                        Triple(groups, messages, refs)
                    }
                }.also { restoreSucceeded = true }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                communityNotice = "NeaRer opened, but saved community data could not be restored."
                Triple(emptyList<CommunityGroup>(), emptyList<CommunityChatMessage>(), emptyMap<String, CommunityDeliveryRef>())
            }

            // Merge on the main thread: live events that arrived during restore take precedence.
            val groups = StartupRestorePolicy.mergeByKey(
                restored.first, communityGroups.toList()
            ) { it.code }
            val messages = StartupRestorePolicy.mergeByKey(
                restored.second, communityMessages.toList()
            ) { it.id }
            val refs = LinkedHashMap<String, CommunityDeliveryRef>().apply {
                putAll(restored.third)
                putAll(communityDeliveryRefs)
            }
            communityGroups.clear()
            communityGroups.addAll(groups)
            communityMessages.clear()
            communityMessages.addAll(messages)
            communityDeliveryRefs.clear()
            communityDeliveryRefs.putAll(refs)
            communityRestorePending = false
            restoreCommunityToolsAndInvites()
            // Persist events that arrived during restore only after the saved snapshot is merged.
            if (restoreSucceeded && communityDataDirty && !persistCommunityData()) {
                communityNotice = "Some community changes are waiting to be saved on this phone."
            }
        }
    }
    private fun reconcileCommunityDeliveryReceipts(deliveredTransportIds: Set<String>) {
        if (deliveredTransportIds.isEmpty() || communityDeliveryRefs.isEmpty()) return
        var changed = false
        communityDeliveryRefs.entries.toList().forEach { (transportId, ref) ->
            if (transportId !in deliveredTransportIds) return@forEach
            val index = communityMessages.indexOfFirst { it.id == ref.communityMessageId }
            if (index >= 0) {
                val message = communityMessages[index]
                val updated = CommunityDeliveryPolicy.applyStatus(message.deliveryByPeerId, ref.peerId, "Delivered")
                if (updated != null) communityMessages[index] = message.copy(deliveryByPeerId = updated)
            }
            communityDeliveryRefs.remove(transportId)
            changed = true
        }
        if (changed && !persistCommunityData()) {
            communityNotice = "Some saved group delivery receipts could not yet be reconciled to disk."
        }
    }

    private fun sendCommunityPacket(packet: JSONObject): Boolean {
        val body = "NR_COMMUNITY:$packet"
        if (nearbyTransport?.send(body) == true) return true
        communityNotice = "Community and game messages require an authenticated, encrypted Nearby Connections session."
        return false
    }

    private fun sendCommunityToPeerIds(body: String, targetPeerIds: Set<String>): Boolean {
        val allowed = allowedChatRecipients(targetPeerIds)
        return allowed.isNotEmpty() && nearbyTransport?.sendToPeerIds(body, allowed) == true
    }

    private fun sendCommunityToNames(body: String, targetNames: Set<String>): Boolean {
        if (nearbyTransport?.sendToNames(body, targetNames) == true) return true
        return false
    }

    private fun sendLudoPacket(packet: JSONObject, targetNames: Set<String>, targetPeerIds: Set<String> = emptySet()): Boolean {
        // Community and game packets are never sent over the legacy unauthenticated socket.
        return if (targetPeerIds.isNotEmpty()) sendCommunityToPeerIds("NR_COMMUNITY:$packet", targetPeerIds)
        else sendCommunityToNames("NR_COMMUNITY:$packet", targetNames)
    }
    private fun createCommunityGroup(raw: String) {
        val name = raw.trim().take(32)
        if (name.isBlank() || communityGroups.size >= 20) return
        var code = (100000..999999).random().toString()
        while (communityGroups.any { it.code == code }) code = (100000..999999).random().toString()
        val localPeerId = nearbyTransport?.localIdentityId().orEmpty()
        if (NeaRerIdentity.normalize(localPeerId) != localPeerId) {
            communityNotice = "This phone's secure NeaRer identity is not ready. The group was not created."
            return
        }
        val previousSelection = selectedCommunityCode
        communityGroups.add(0, CommunityGroup(code, name, listOf(displayName), localPeerId, listOf(localPeerId)))
        selectedCommunityCode = code
        if (!persistCommunityData()) {
            communityGroups.removeAll { it.code == code }
            selectedCommunityCode = previousSelection
            communityNotice = "The new group could not be saved on this phone, so it was not announced."
            return
        }
        val announced = nearbyTransport?.send(
            "NR_COMMUNITY:" + JSONObject()
                .put("type", "group_created")
                .put("code", code)
                .put("name", name)
                .put("sender", displayName)
                .put("ownerPeerId", localPeerId)
        ) == true
        communityNotice = if (announced) {
            "Created $name. Share group code $code with nearby people."
        } else {
            "Created $name locally. Connect through NeaRer Nearby to announce and verify group members."
        }
    }
    private fun joinCommunityGroup(raw: String) {
        val code = raw.filter { it.isDigit() }.take(6)
        if (code.length != 6) return
        val localPeerId = nearbyTransport?.localIdentityId().orEmpty()
        if (NeaRerIdentity.normalize(localPeerId) != localPeerId) {
            communityNotice = "This phone's secure NeaRer identity is not ready. The group was not joined."
            return
        }
        val previousGroups = communityGroups.toList()
        val previousSelection = selectedCommunityCode
        val existing = communityGroups.indexOfFirst { it.code == code }
        if (existing < 0) {
            communityGroups.add(0, CommunityGroup(code, "Nearby group $code", listOf(displayName), "", listOf(localPeerId)))
        } else {
            val old = communityGroups[existing]
            communityGroups[existing] = old.copy(
                members = (old.members + displayName).distinct(),
                memberPeerIds = (old.memberPeerIds + localPeerId).distinct()
            )
        }
        selectedCommunityCode = code
        if (!persistCommunityData()) {
            communityGroups.clear()
            communityGroups.addAll(previousGroups)
            selectedCommunityCode = previousSelection
            communityNotice = "This group could not be saved on this phone, so no join request was sent."
            return
        }
        val joinSent = nearbyTransport?.send(
            "NR_COMMUNITY:" + JSONObject().put("type", "group_join").put("code", code).put("sender", displayName)
        ) == true
        communityNotice = if (joinSent) {
            "Group $code saved locally. Waiting for the verified group roster."
        } else {
            "Group $code saved locally. Connect through NeaRer Nearby to request verified membership."
        }
    }
    private fun removeCommunityGroupMember(code: String, peerId: String) {
        val index = communityGroups.indexOfFirst { it.code == code }
        if (index < 0) return
        val group = communityGroups[index]
        val localPeerId = nearbyTransport?.localIdentityId().orEmpty()
        val normalizedTarget = ChatPrivacyPolicy.normalizePeerId(peerId)
        val normalizedLocal = ChatPrivacyPolicy.normalizePeerId(localPeerId)
        if (normalizedTarget == null || normalizedLocal == null) {
            communityNotice = "This member does not have a valid NeaRer identity. Nothing was changed."
            return
        }
        val updated = CommunityGroupPolicy.removeMember(group, localPeerId, normalizedTarget)
            ?.let { changed -> changed.copy(adminPeerIds = changed.adminPeerIds.filterNot {
                ChatPrivacyPolicy.normalizePeerId(it) == normalizedTarget
            }) }
        if (updated == null) {
            communityNotice = "Only the group owner can remove a member. Admins can moderate ordinary member messages."
            return
        }

        // Save the owner's new roster first, then commit the private removal notice.
        // If the durable outbox refuses the exact recipient, restore the old roster
        // and do not publish a conflicting roster to the remaining members.
        communityGroups[index] = updated
        if (!persistCommunityData()) {
            communityGroups[index] = group
            communityNotice = "The member change could not be saved. Nothing was changed."
            return
        }

        val removalPacket = JSONObject()
            .put("type", "group_member_removed")
            .put("code", code)
            .put("ownerPeerId", group.ownerPeerId)
            .put("actorPeerId", normalizedLocal)
            .put("memberPeerId", normalizedTarget)
        val removalQueued = nearbyTransport?.sendDurableToPeerIds(
            "NR_COMMUNITY:$removalPacket",
            setOf(normalizedTarget)
        ) == true
        if (!removalQueued) {
            communityGroups[index] = group
            val restored = persistCommunityData()
            communityNotice = if (restored) {
                "NeaRer could not safely queue the private removal notice. The original group roster was restored; reconnect with this member and try again."
            } else {
                "The removal notice could not be queued, and the old roster could not be confirmed on disk. Keep NeaRer open and retry after checking the group."
            }
            return
        }

        // Publish the smaller roster only after the removed identity has a durable
        // private notice waiting in its own recipient-bound outbox.
        val rosterQueued = sendGroupMembers(code, updated.memberPeerIds.toSet())
        communityNotice = if (rosterQueued) {
            "Member removed. The private removal notice and the updated roster are safely queued for the intended NeaRer IDs."
        } else {
            "Member removed and the private notice is safely queued. The updated roster could not be queued to every remaining member yet; NeaRer will retry when those trusted members reconnect."
        }
    }

    private fun changeCommunityAdminRole(code: String, peerId: String, makeAdmin: Boolean) {
        val index = communityGroups.indexOfFirst { it.code == code }
        if (index < 0) return
        val group = communityGroups[index]
        val localId = ChatPrivacyPolicy.normalizePeerId(nearbyTransport?.localIdentityId()) ?: return
        val target = ChatPrivacyPolicy.normalizePeerId(peerId) ?: return
        if (ChatPrivacyPolicy.normalizePeerId(group.ownerPeerId) != localId ||
            target == localId ||
            group.memberPeerIds.none { ChatPrivacyPolicy.normalizePeerId(it) == target } ||
            !TrustedPeerKeyStore.hasPinnedPeer(this, target)
        ) {
            communityNotice = "Only the group owner can change admin roles for verified members."
            return
        }
        val admins = group.adminPeerIds.mapNotNull(ChatPrivacyPolicy::normalizePeerId).toMutableSet()
        if (makeAdmin) admins.add(target) else admins.remove(target)
        val nextAdmins = admins.toList().sorted()
        if (!CommunityAdminPolicy.validAdminRoster(group.ownerPeerId, nextAdmins, group.memberPeerIds.toSet())) {
            communityNotice = "That admin change is not valid for this group roster."
            return
        }
        communityGroups[index] = group.copy(adminPeerIds = nextAdmins)
        if (!persistCommunityData()) {
            communityGroups[index] = group
            communityNotice = "The admin role could not be saved. Nothing was changed."
            return
        }
        if (!sendGroupMembers(code)) {
            communityGroups[index] = group
            persistCommunityData()
            communityNotice = "The updated admin role could not be safely queued for every group member. The previous role was restored."
            return
        }
        communityNotice = if (makeAdmin) "Admin role granted. The verified group roster was queued for members."
            else "Admin role removed. The verified group roster was queued for members."
    }

    private fun sendCommunityToolPacket(group: CommunityGroup, packet: JSONObject): Boolean {
        val localId = ChatPrivacyPolicy.normalizePeerId(nearbyTransport?.localIdentityId()) ?: return false
        val otherMembers = group.memberPeerIds.mapNotNull(ChatPrivacyPolicy::normalizePeerId).toSet() - localId
        if (otherMembers.isEmpty()) return true
        val recipients = allowedChatRecipients(otherMembers)
        if (recipients.isEmpty()) return false
        return nearbyTransport?.sendDurableToPeerIds("NR_COMMUNITY:$packet", recipients) == true
    }

    private fun createCommunityPoll(code: String, title: String, rawOptions: String) {
        val group = communityGroups.firstOrNull { it.code == code } ?: return
        val localId = nearbyTransport?.localIdentityId().orEmpty()
        val role = CommunityAdminPolicy.roleFor(localId, group.ownerPeerId, group.adminPeerIds.toSet())
        val tool = CommunityGroupToolPolicy.create(
            UUID.randomUUID().toString(), code, "POLL", title,
            rawOptions.lines().map { it.trim() }.filter { it.isNotBlank() },
            null, localId, System.currentTimeMillis(), role
        )
        if (tool == null || communityTools.count { it.groupCode == code } >= CommunityGroupToolPolicy.MAX_TOOLS_PER_GROUP) {
            communityNotice = "Only the group owner or an admin can create a poll. Add 2–6 different options."
            return
        }
        communityTools.add(0, tool)
        if (!persistCommunityData()) {
            communityTools.removeAll { it.id == tool.id }
            communityNotice = "The poll could not be saved on this phone. It was not shared."
            return
        }
        val packet = JSONObject().put("type", "group_tool").put("code", code)
            .put("tool", JSONObject(CommunityGroupToolPolicy.encode(tool)))
        if (!sendCommunityToolPacket(group, packet)) {
            communityTools.removeAll { it.id == tool.id }
            persistCommunityData()
            communityNotice = "The poll could not be queued for the group. It was not published."
        } else communityNotice = "Poll shared with the group's verified members."
    }

    private fun createCommunityEvent(code: String, title: String, startsAtMillis: Long) {
        val group = communityGroups.firstOrNull { it.code == code } ?: return
        val localId = nearbyTransport?.localIdentityId().orEmpty()
        val role = CommunityAdminPolicy.roleFor(localId, group.ownerPeerId, group.adminPeerIds.toSet())
        val tool = CommunityGroupToolPolicy.create(
            UUID.randomUUID().toString(), code, "EVENT", title, emptyList(),
            startsAtMillis, localId, System.currentTimeMillis(), role
        )
        if (tool == null || communityTools.count { it.groupCode == code } >= CommunityGroupToolPolicy.MAX_TOOLS_PER_GROUP) {
            communityNotice = "Only the group owner or an admin can create an event. Choose a date within the next year."
            return
        }
        communityTools.add(0, tool)
        if (!persistCommunityData()) {
            communityTools.removeAll { it.id == tool.id }
            communityNotice = "The event could not be saved on this phone. It was not shared."
            return
        }
        val packet = JSONObject().put("type", "group_tool").put("code", code)
            .put("tool", JSONObject(CommunityGroupToolPolicy.encode(tool)))
        if (!sendCommunityToolPacket(group, packet)) {
            communityTools.removeAll { it.id == tool.id }
            persistCommunityData()
            communityNotice = "The event could not be queued for the group. It was not published."
        } else communityNotice = "Event shared with the group's verified members."
    }

    private fun voteCommunityPoll(code: String, toolId: String, option: Int) {
        val group = communityGroups.firstOrNull { it.code == code } ?: return
        val index = communityTools.indexOfFirst { it.id == toolId && it.groupCode == code }
        if (index < 0) return
        val localId = nearbyTransport?.localIdentityId().orEmpty()
        val previous = communityTools[index]
        val updated = CommunityGroupToolPolicy.vote(previous, localId, option,
            CommunityGroupPolicy.isMember(group, localId)) ?: return
        communityTools[index] = updated
        if (!persistCommunityData()) {
            communityTools[index] = previous
            communityNotice = "Your vote could not be saved on this phone."
            return
        }
        val packet = JSONObject().put("type", "group_tool_vote").put("code", code)
            .put("toolId", toolId).put("voterPeerId", localId).put("option", option)
        if (!sendCommunityToolPacket(group, packet)) {
            communityTools[index] = previous
            persistCommunityData()
            communityNotice = "Your vote could not be queued for the group. Your previous vote was restored."
        } else communityNotice = "Your vote was saved and queued for the group."
    }

    private fun rsvpCommunityEvent(code: String, toolId: String, answer: String) {
        val group = communityGroups.firstOrNull { it.code == code } ?: return
        val index = communityTools.indexOfFirst { it.id == toolId && it.groupCode == code }
        if (index < 0) return
        val localId = nearbyTransport?.localIdentityId().orEmpty()
        val previous = communityTools[index]
        val updated = CommunityGroupToolPolicy.rsvp(previous, localId, answer,
            CommunityGroupPolicy.isMember(group, localId)) ?: return
        communityTools[index] = updated
        if (!persistCommunityData()) {
            communityTools[index] = previous
            communityNotice = "Your event response could not be saved on this phone."
            return
        }
        val packet = JSONObject().put("type", "group_tool_rsvp").put("code", code)
            .put("toolId", toolId).put("rsvpPeerId", localId).put("answer", answer)
        if (!sendCommunityToolPacket(group, packet)) {
            communityTools[index] = previous
            persistCommunityData()
            communityNotice = "Your response could not be queued for the group. Your previous response was restored."
        } else communityNotice = "Your event response was saved and queued for the group."
    }

    private fun closeCommunityGroupTool(code: String, toolId: String) {
        val group = communityGroups.firstOrNull { it.code == code } ?: return
        val index = communityTools.indexOfFirst { it.id == toolId && it.groupCode == code }
        if (index < 0) return
        val localId = nearbyTransport?.localIdentityId().orEmpty()
        val previous = communityTools[index]
        val updated = CommunityGroupToolPolicy.close(previous, localId, group.ownerPeerId, group.adminPeerIds.toSet()) ?: return
        communityTools[index] = updated
        if (!persistCommunityData()) {
            communityTools[index] = previous
            communityNotice = "The poll or event could not be closed on this phone."
            return
        }
        val packet = JSONObject().put("type", "group_tool_close").put("code", code)
            .put("toolId", toolId).put("actorPeerId", localId)
        if (!sendCommunityToolPacket(group, packet)) {
            communityTools[index] = previous
            persistCommunityData()
            communityNotice = "The close request could not be queued. The tool remains open."
        } else communityNotice = "The poll or event is now closed."
    }

    private fun inviteCommunityGroupMember(code: String, inviteePeerId: String) {
        val group = communityGroups.firstOrNull { it.code == code } ?: return
        val localId = nearbyTransport?.localIdentityId().orEmpty()
        if (!CommunityGroupToolPolicy.mayInvite(localId, group.ownerPeerId, group.adminPeerIds.toSet(),
                inviteePeerId, group.memberPeerIds.toSet()) ||
            !TrustedPeerKeyStore.hasPinnedPeer(this, inviteePeerId) || isBlockedChatPeer(inviteePeerId)
        ) {
            communityNotice = "Only the owner or an admin can invite a verified, unblocked person who is not already a member."
            return
        }
        val packet = JSONObject().put("type", "group_invite").put("code", code)
            .put("name", group.name).put("ownerPeerId", group.ownerPeerId)
            .put("inviterPeerId", localId).put("inviteePeerId", inviteePeerId)
            .put("createdAtMillis", System.currentTimeMillis())
        val queued = nearbyTransport?.sendDurableToPeerIds("NR_COMMUNITY:$packet", setOf(inviteePeerId)) == true
        communityNotice = if (queued) "Group invitation saved for the selected NeaRer contact."
            else "The invitation could not be queued. Check that the person is still a trusted contact."
    }

    private fun acceptCommunityInvite(code: String) {
        val invite = pendingCommunityInvites.firstOrNull { it.code == code } ?: return
        val localId = ChatPrivacyPolicy.normalizePeerId(nearbyTransport?.localIdentityId()) ?: run {
            communityNotice = "Your secure NeaRer identity is not ready. The invitation is still waiting."
            return
        }
        val ownerId = ChatPrivacyPolicy.normalizePeerId(invite.ownerPeerId) ?: return
        val previousGroups = communityGroups.toList()
        val existingIndex = communityGroups.indexOfFirst { it.code == code }
        if (existingIndex < 0) {
            communityGroups.add(0, CommunityGroup(
                code, invite.groupName, listOf(displayName, "Group owner"),
                ownerId, listOf(localId, ownerId)
            ))
        } else {
            val existing = communityGroups[existingIndex]
            if (ChatPrivacyPolicy.normalizePeerId(existing.ownerPeerId) != ownerId) {
                communityNotice = "This invitation does not match the owner identity already recorded for that group."
                return
            }
            communityGroups[existingIndex] = existing.copy(
                members = (existing.members + displayName).distinct(),
                memberPeerIds = (existing.memberPeerIds + localId).distinctBy(ChatPrivacyPolicy::normalizePeerId)
            )
        }
        if (!persistCommunityData()) {
            communityGroups.clear()
            communityGroups.addAll(previousGroups)
            communityNotice = "The group invitation could not be saved. It is still waiting."
            return
        }
        val joinPacket = JSONObject().put("type", "group_join").put("code", code).put("sender", displayName)
        val queued = nearbyTransport?.sendDurableToPeerIds("NR_COMMUNITY:$joinPacket", setOf(ownerId)) == true
        if (!queued) {
            communityGroups.clear()
            communityGroups.addAll(previousGroups)
            persistCommunityData()
            communityNotice = "The join request could not be queued for the group owner. The invitation is still waiting."
            return
        }
        pendingCommunityInvites.removeAll { it.code == code }
        if (!persistCommunityData()) {
            pendingCommunityInvites.add(invite)
            communityNotice = "Your join request is queued. The invitation will remain visible until its status is saved."
        } else communityNotice = "Joining " + invite.groupName + ". Your request is safely queued for the group owner."
    }

    private fun declineCommunityInvite(code: String) {
        val invite = pendingCommunityInvites.firstOrNull { it.code == code } ?: return
        pendingCommunityInvites.removeAll { it.code == code }
        if (!persistCommunityData()) {
            pendingCommunityInvites.add(invite)
            communityNotice = "The invitation could not be saved as declined. It is still waiting."
        } else communityNotice = "Group invitation declined."
    }

    private fun moderateCommunityMessage(code: String, messageId: String) {
        val group = communityGroups.firstOrNull { it.code == code } ?: return
        val index = communityMessages.indexOfFirst { it.groupCode == code && it.id == messageId }
        if (index < 0) return
        val localId = nearbyTransport?.localIdentityId().orEmpty()
        val actorRole = CommunityAdminPolicy.roleFor(localId, group.ownerPeerId, group.adminPeerIds.toSet())
        val targetRole = CommunityAdminPolicy.roleFor(communityMessages[index].senderPeerId, group.ownerPeerId, group.adminPeerIds.toSet())
        if (!CommunityAdminPolicy.mayPerform(actorRole, CommunityAdminPolicy.Action.MODERATE_MESSAGE, targetRole)) {
            communityNotice = "Only the group owner or an admin can moderate messages from members with a lower role."
            return
        }
        val removed = communityMessages[index]
        communityMessages.removeAt(index)
        if (!persistCommunityData()) {
            communityMessages.add(index.coerceIn(0, communityMessages.size), removed)
            communityNotice = "The message could not be removed on this phone."
            return
        }
        val packet = JSONObject().put("type", "group_message_delete").put("code", code)
            .put("messageId", messageId).put("actorPeerId", localId)
        if (!sendCommunityToolPacket(group, packet)) {
            communityMessages.add(index.coerceIn(0, communityMessages.size), removed)
            persistCommunityData()
            communityNotice = "The moderation update could not be queued for the group. The message was restored."
        } else communityNotice = "The group message was removed and the moderation update was queued."
    }

    private fun sendGroupMembers(code: String, targetPeerIds: Set<String>? = null): Boolean {
        val group = communityGroups.firstOrNull { it.code == code } ?: return false
        val localPeerId = nearbyTransport?.localIdentityId().orEmpty()
        if (!CommunityGroupPolicy.canManageGroup(group, localPeerId)) return false
        val requested = (targetPeerIds ?: group.memberPeerIds.toSet()) - localPeerId
        val recipients = allowedChatRecipients(requested)
        if (recipients.isEmpty()) return requested.isEmpty()
        val packet = JSONObject()
            .put("type", "group_members")
            .put("code", code)
            .put("ownerPeerId", group.ownerPeerId)
            .put("members", JSONArray(group.members))
            .put("memberPeerIds", JSONArray(group.memberPeerIds))
            .put("adminPeerIds", JSONArray(group.adminPeerIds))
        // A roster contains private membership metadata. Send only to authenticated
        // stable identities already recorded in this group's member roster.
        // A successful result means every requested trusted recipient was queued.
        return recipients == requested &&
            nearbyTransport?.sendDurableToPeerIds("NR_COMMUNITY:$packet", recipients) == true
    }

    private fun syncCommunityRostersForPeer(peerId: String) {
        if (peerId.isBlank() || isBlockedChatPeer(peerId)) return
        val localPeerId = nearbyTransport?.localIdentityId().orEmpty()
        communityGroups
            .filter { CommunityGroupPolicy.canManageGroup(it, localPeerId) && CommunityGroupPolicy.isMember(it, peerId) }
            .forEach { sendGroupMembers(it.code, setOf(peerId)) }
    }

    private fun sendCommunityGroupMessage(raw: String) {
        val code = selectedCommunityCode ?: return
        val group = communityGroups.firstOrNull { it.code == code } ?: return
        val body = raw.trim().take(1500)
        if (body.isBlank()) return
        val id = UUID.randomUUID().toString()
        val localPeerId = nearbyTransport?.localIdentityId().orEmpty()
        val packet = JSONObject().put("type", "group_message").put("code", code).put("sender", displayName).put("body", body).put("id", id)
        val localMessage = CommunityChatMessage(
            id, code, displayName, body, System.currentTimeMillis(), senderPeerId = localPeerId
        )

        // Commit the sender's local copy before any recipient can receive and ACK it.
        communityMessages.add(localMessage)
        if (!persistCommunityData()) {
            communityMessages.remove(localMessage)
            communityNotice = "This group message could not be saved on this phone, so it was not sent."
            return
        }

        val transport = nearbyTransport
        if (transport == null || group.ownerPeerId.isBlank() || !CommunityGroupPolicy.isMember(group, localPeerId)) {
            communityNotice = "Secure group messaging needs a synced identity roster. The message is saved on this phone."
            return
        }
        val targetPeerIds = allowedChatRecipients(group.memberPeerIds.filter { it != localPeerId }.toSet())
        val localIndex = communityMessages.indexOfFirst { it.id == id }
        val previousDeliveryByPeerId = communityMessages.getOrNull(localIndex)?.deliveryByPeerId.orEmpty()
        val receipts = transport.sendDurableToPeerIdsWithReceipts("NR_COMMUNITY:$packet", targetPeerIds) { queuedCopies ->
            val deliveryByPeerId = CommunityDeliveryPolicy.initialStatuses(targetPeerIds, queuedCopies.values.toSet())
            val currentIndex = communityMessages.indexOfFirst { it.id == id }
            if (currentIndex >= 0) {
                communityMessages[currentIndex] = communityMessages[currentIndex].copy(deliveryByPeerId = deliveryByPeerId)
            }
            queuedCopies.forEach { (transportId, peerId) ->
                communityDeliveryRefs[transportId] = CommunityDeliveryRef(id, peerId)
            }
            if (persistCommunityData()) {
                true
            } else {
                queuedCopies.keys.forEach { communityDeliveryRefs.remove(it) }
                val rollbackIndex = communityMessages.indexOfFirst { it.id == id }
                if (rollbackIndex >= 0) {
                    communityMessages[rollbackIndex] = communityMessages[rollbackIndex].copy(
                        deliveryByPeerId = previousDeliveryByPeerId
                    )
                }
                false
            }
        }
        val queued = receipts.isNotEmpty()
        communityNotice = if (queued) {
            "Group message saved. " + receipts.size + " verified recipient copy/copies queued; delivery receipts update separately."
        } else {
            "Message saved locally, but no verified group member could be queued. Connect to members once and sync the identity roster."
        }
    }

    private fun sendCommunityBroadcast(raw: String) {
        val body = raw.trim().take(500)
        if (body.isNotBlank() && sendCommunityPacket(JSONObject().put("type", "broadcast").put("sender", displayName).put("body", body))) {
            communityNotice = "Broadcast sent to currently connected nearby phones. Automatic durable retry is not yet enabled for broadcasts."
        } else if (body.isNotBlank()) {
            communityNotice = "No connected nearby phone is available for this broadcast."
        }
    }
    private fun handleCommunityPacket(sender: String, senderPeerId: String, raw: String) {
        try {
            val packet = JSONObject(raw)
            val type = packet.optString("type")
            val code = packet.optString("code")
            when (type) {
                "group_created" -> {
                    val i = communityGroups.indexOfFirst { it.code == code }
                    val senderId = NeaRerIdentity.normalize(senderPeerId)
                    if (i >= 0 && senderId != null && TrustedPeerKeyStore.hasPinnedPeer(this, senderId)) {
                        val old = communityGroups[i]
                        val claimedOwner = packet.optString("ownerPeerId").ifBlank { senderId }
                        val owner = CommunityRosterPolicy.resolveOwner(old.ownerPeerId, senderId)
                        if (claimedOwner == senderId && owner != null) {
                            val localId = nearbyTransport?.localIdentityId().orEmpty()
                            communityGroups[i] = old.copy(
                                members = (old.members + sender).distinct(),
                                ownerPeerId = owner,
                                memberPeerIds = (old.memberPeerIds + senderId + localId)
                                    .filter { it.isNotBlank() }
                                    .distinctBy { ChatPrivacyPolicy.normalizePeerId(it) }
                            )
                            if (!persistCommunityData()) {
                                communityGroups[i] = old
                                communityNotice = "The group announcement was verified, but the updated membership could not be saved. The previous group details were restored."
                            }
                        }
                    }
                }
                "group_join" -> {
                    val i = communityGroups.indexOfFirst { it.code == code }
                    val senderId = NeaRerIdentity.normalize(senderPeerId)
                    val localId = nearbyTransport?.localIdentityId().orEmpty()
                    if (i >= 0 && senderId != null && TrustedPeerKeyStore.hasPinnedPeer(this, senderId)) {
                        val old = communityGroups[i]
                        if (CommunityGroupPolicy.canManageGroup(old, localId)) {
                            val alreadyMember = CommunityGroupPolicy.isMember(old, senderId)
                            if (old.memberPeerIds.size >= 100 && !alreadyMember) {
                                communityNotice = "This community has reached its 100-member identity roster limit."
                            } else {
                                communityGroups[i] = old.copy(
                                    members = if (alreadyMember) old.members else (old.members + sender).distinct(),
                                    memberPeerIds = if (alreadyMember) old.memberPeerIds
                                        else (old.memberPeerIds + senderId).distinctBy { ChatPrivacyPolicy.normalizePeerId(it) }
                                )
                                if (persistCommunityData()) {
                                    if (!sendGroupMembers(code, setOf(senderId))) {
                                        communityNotice = "The join request was saved, but the updated group roster could not be queued yet. It will be retried when the member reconnects."
                                    }
                                } else {
                                    communityGroups[i] = old
                                    communityNotice = "The join request could not be saved. The previous group roster was restored."
                                }
                            }
                        }
                    }
                }
                "group_member_removed" -> {
                    val i = communityGroups.indexOfFirst { it.code == code }
                    val senderId = NeaRerIdentity.normalize(senderPeerId)
                    val localId = nearbyTransport?.localIdentityId().orEmpty()
                    val targetId = NeaRerIdentity.normalize(packet.optString("memberPeerId"))
                    val ownerId = NeaRerIdentity.normalize(packet.optString("ownerPeerId"))
                    val actorId = NeaRerIdentity.normalize(packet.optString("actorPeerId"))
                    if (i >= 0 && senderId != null && senderId == actorId &&
                        ownerId == NeaRerIdentity.normalize(communityGroups[i].ownerPeerId) &&
                        targetId == NeaRerIdentity.normalize(localId) &&
                        TrustedPeerKeyStore.hasPinnedPeer(this, senderId)
                    ) {
                        val group = communityGroups[i]
                        val actorRole = CommunityAdminPolicy.roleFor(senderId, group.ownerPeerId, group.adminPeerIds.toSet())
                        val targetRole = CommunityAdminPolicy.roleFor(localId, group.ownerPeerId, group.adminPeerIds.toSet())
                        if (CommunityAdminPolicy.mayPerform(actorRole, CommunityAdminPolicy.Action.REMOVE_MEMBER, targetRole)) {
                            val previousMessages = communityMessages.filter { it.groupCode == code }
                            val previousTools = communityTools.filter { it.groupCode == code }
                            communityGroups.removeAt(i)
                            communityMessages.removeAll { it.groupCode == code }
                            communityTools.removeAll { it.groupCode == code }
                            if (!persistCommunityData()) {
                                communityGroups.add(i.coerceIn(0, communityGroups.size), group)
                                communityMessages.addAll(previousMessages)
                                communityTools.addAll(previousTools)
                            } else communityNotice = "A group admin or owner removed this phone from the group."
                        }
                    }
                }
                "group_removed" -> {
                    val i = communityGroups.indexOfFirst { it.code == code }
                    val senderId = NeaRerIdentity.normalize(senderPeerId)
                    val localId = nearbyTransport?.localIdentityId().orEmpty()
                    val targetId = NeaRerIdentity.normalize(packet.optString("memberPeerId"))
                    val claimedOwner = NeaRerIdentity.normalize(packet.optString("ownerPeerId"))
                    if (i >= 0 && senderId != null && senderId == claimedOwner &&
                        communityGroups[i].ownerPeerId == senderId && targetId == localId &&
                        TrustedPeerKeyStore.hasPinnedPeer(this, senderId)) {
                        // Do not discard local history until the membership change is
                        // durably committed. If storage fails, restore the in-memory
                        // group and messages so the user is not left in a half-removed state.
                        val previousGroup = communityGroups[i]
                        val previousMessages = communityMessages.filter { it.groupCode == code }
                        communityGroups.removeAt(i)
                        communityMessages.removeAll { it.groupCode == code }
                        if (persistCommunityData()) {
                            communityNotice = "The group owner removed this phone from the group. The change is saved on this phone."
                        } else {
                            communityGroups.add(i.coerceIn(0, communityGroups.size), previousGroup)
                            communityMessages.addAll(previousMessages)
                            communityNotice = "The removal notice was verified, but this phone could not save the change. The group and its history were restored; free some storage and reopen NeaRer before trying again."
                        }
                    }
                }
                "group_members" -> {
                    val i = communityGroups.indexOfFirst { it.code == code }
                    val senderId = NeaRerIdentity.normalize(senderPeerId)
                    if (i >= 0 && senderId != null && TrustedPeerKeyStore.hasPinnedPeer(this, senderId)) {
                        val old = communityGroups[i]
                        val claimedOwner = packet.optString("ownerPeerId").ifBlank { senderId }
                        val owner = CommunityRosterPolicy.resolveOwner(old.ownerPeerId, senderId)
                        val idsArray = packet.optJSONArray("memberPeerIds") ?: JSONArray()
                        val incomingIds = (0 until idsArray.length()).map { idsArray.optString(it) }
                        val localId = nearbyTransport?.localIdentityId().orEmpty()
                        val validatedIds = if (claimedOwner == senderId && owner != null) {
                            CommunityRosterPolicy.validateRoster(owner, senderId, incomingIds, localId)
                        } else null
                        val adminArray = packet.optJSONArray("adminPeerIds")
                        val incomingAdmins = adminArray?.let { array ->
                            (0 until array.length()).map { array.optString(it) }
                        } ?: old.adminPeerIds.filter { admin ->
                            validatedIds?.any { ChatPrivacyPolicy.normalizePeerId(it) == ChatPrivacyPolicy.normalizePeerId(admin) } == true
                        }
                        if (validatedIds != null &&
                            CommunityAdminPolicy.validAdminRoster(owner.orEmpty(), incomingAdmins, validatedIds.toSet())
                        ) {
                            val namesArray = packet.optJSONArray("members") ?: JSONArray()
                            val members = (0 until namesArray.length()).map { namesArray.optString(it) }
                                .filter { it.isNotBlank() }.distinct()
                            val firstCoordinator = old.ownerPeerId.isBlank()
                            communityGroups[i] = old.copy(
                                members = members,
                                ownerPeerId = owner.orEmpty(),
                                memberPeerIds = validatedIds,
                                adminPeerIds = incomingAdmins
                            )
                            if (persistCommunityData()) {
                                if (firstCoordinator) {
                                    communityNotice = "Group identity roster anchored to $sender. Confirm this is the trusted person who shared the group code before sending private group messages."
                                }
                            } else {
                                communityGroups[i] = old
                                communityNotice = "A verified group roster arrived, but it could not be saved. Your previous roster was restored; reconnect to receive it again."
                            }
                        }
                    }
                }
                "group_invite" -> {
                    val localId = nearbyTransport?.localIdentityId().orEmpty()
                    val ownerId = packet.optString("ownerPeerId")
                    val existing = communityGroups.firstOrNull { it.code == code }
                    val ownerMatches = if (existing != null) {
                        ChatPrivacyPolicy.normalizePeerId(ownerId) == ChatPrivacyPolicy.normalizePeerId(existing.ownerPeerId)
                    } else ChatPrivacyPolicy.normalizePeerId(ownerId) == ChatPrivacyPolicy.normalizePeerId(senderPeerId)
                    val inviterRole = if (existing != null) {
                        CommunityAdminPolicy.roleFor(senderPeerId, existing.ownerPeerId, existing.adminPeerIds.toSet())
                    } else if (ownerMatches) {
                        CommunityAdminPolicy.Role.OWNER
                    } else null
                    if (ownerMatches && CommunityGroupToolPolicy.validInvite(
                            code, packet.optString("name"), ownerId, packet.optString("inviterPeerId"),
                            packet.optString("inviteePeerId"), senderPeerId, localId,
                            packet.optLong("createdAtMillis", 0L)
                        ) && inviterRole == CommunityAdminPolicy.Role.OWNER
                    ) {
                        val invite = PendingCommunityInvite(code, packet.optString("name"), ownerId,
                            senderPeerId, packet.optLong("createdAtMillis"))
                        if (pendingCommunityInvites.none { it.code == code && it.inviterPeerId == senderPeerId }) {
                            pendingCommunityInvites.add(0, invite)
                            if (persistCommunityData()) communityNotice = "New invitation to join ${invite.groupName}."
                            else pendingCommunityInvites.removeAll { it == invite }
                        }
                    }
                }
                "group_tool" -> {
                    val group = communityGroups.firstOrNull { it.code == code }
                    val toolJson = packet.optJSONObject("tool")
                    val tool = if (group != null && toolJson != null)
                        CommunityGroupToolPolicy.decode(toolJson.toString(), group.memberPeerIds.toSet()) else null
                    val role = group?.let { CommunityAdminPolicy.roleFor(senderPeerId, it.ownerPeerId, it.adminPeerIds.toSet()) }
                    if (group != null && tool != null && tool.groupCode == code &&
                        ChatPrivacyPolicy.normalizePeerId(tool.creatorPeerId) == ChatPrivacyPolicy.normalizePeerId(senderPeerId) &&
                        (role == CommunityAdminPolicy.Role.OWNER || role == CommunityAdminPolicy.Role.ADMIN) &&
                        tool.votes.isEmpty() && tool.rsvps.isEmpty()
                    ) {
                        val previous = communityTools.firstOrNull { it.id == tool.id }
                        if (previous == null) {
                            communityTools.add(0, tool)
                            if (!persistCommunityData()) communityTools.removeAll { it.id == tool.id }
                        }
                    }
                }
                "group_tool_vote" -> {
                    val group = communityGroups.firstOrNull { it.code == code }
                    val index = communityTools.indexOfFirst { it.id == packet.optString("toolId") && it.groupCode == code }
                    if (group != null && index >= 0 &&
                        ChatPrivacyPolicy.normalizePeerId(packet.optString("voterPeerId")) == ChatPrivacyPolicy.normalizePeerId(senderPeerId) &&
                        CommunityGroupPolicy.isMember(group, senderPeerId)
                    ) {
                        val previous = communityTools[index]
                        val updated = CommunityGroupToolPolicy.vote(previous, senderPeerId, packet.optInt("option", -1), true)
                        if (updated != null) {
                            communityTools[index] = updated
                            if (!persistCommunityData()) communityTools[index] = previous
                        }
                    }
                }
                "group_tool_rsvp" -> {
                    val group = communityGroups.firstOrNull { it.code == code }
                    val index = communityTools.indexOfFirst { it.id == packet.optString("toolId") && it.groupCode == code }
                    if (group != null && index >= 0 &&
                        ChatPrivacyPolicy.normalizePeerId(packet.optString("rsvpPeerId")) == ChatPrivacyPolicy.normalizePeerId(senderPeerId) &&
                        CommunityGroupPolicy.isMember(group, senderPeerId)
                    ) {
                        val previous = communityTools[index]
                        val updated = CommunityGroupToolPolicy.rsvp(previous, senderPeerId, packet.optString("answer"), true)
                        if (updated != null) {
                            communityTools[index] = updated
                            if (!persistCommunityData()) communityTools[index] = previous
                        }
                    }
                }
                "group_tool_close" -> {
                    val group = communityGroups.firstOrNull { it.code == code }
                    val index = communityTools.indexOfFirst { it.id == packet.optString("toolId") && it.groupCode == code }
                    if (group != null && index >= 0 &&
                        ChatPrivacyPolicy.normalizePeerId(packet.optString("actorPeerId")) == ChatPrivacyPolicy.normalizePeerId(senderPeerId)
                    ) {
                        val previous = communityTools[index]
                        val updated = CommunityGroupToolPolicy.close(previous, senderPeerId, group.ownerPeerId, group.adminPeerIds.toSet())
                        if (updated != null) {
                            communityTools[index] = updated
                            if (!persistCommunityData()) communityTools[index] = previous
                        }
                    }
                }
                "group_message_delete" -> {
                    val group = communityGroups.firstOrNull { it.code == code }
                    val index = communityMessages.indexOfFirst { it.groupCode == code && it.id == packet.optString("messageId") }
                    if (group != null && index >= 0 &&
                        ChatPrivacyPolicy.normalizePeerId(packet.optString("actorPeerId")) == ChatPrivacyPolicy.normalizePeerId(senderPeerId)
                    ) {
                        val targetRole = CommunityAdminPolicy.roleFor(
                            communityMessages[index].senderPeerId, group.ownerPeerId, group.adminPeerIds.toSet()
                        )
                        val actorRole = CommunityAdminPolicy.roleFor(senderPeerId, group.ownerPeerId, group.adminPeerIds.toSet())
                        if (CommunityAdminPolicy.mayPerform(actorRole, CommunityAdminPolicy.Action.MODERATE_MESSAGE, targetRole)) {
                            val removed = communityMessages.removeAt(index)
                            if (!persistCommunityData()) communityMessages.add(index.coerceIn(0, communityMessages.size), removed)
                        }
                    }
                }
                "group_read_receipt" -> {
                    val group = communityGroups.firstOrNull { it.code == code }
                    val localPeerId = nearbyTransport?.localIdentityId().orEmpty()
                    val readerPeerId = packet.optString("readerPeerId")
                    val idsJson = packet.optJSONArray("messageIds") ?: JSONArray()
                    val ids = (0 until idsJson.length()).map { idsJson.optString(it) }
                    val readAt = packet.optLong("readAt", 0L).coerceAtMost(System.currentTimeMillis())
                    if (group != null &&
                        CommunityReadReceiptPolicy.mayAcceptReader(senderPeerId, readerPeerId, group.memberPeerIds.toSet()) &&
                        localPeerId in group.memberPeerIds &&
                        CommunityReadReceiptPolicy.isValid(ids, packet.optLong("readAt", 0L), System.currentTimeMillis())
                    ) {
                        ids.forEach { id ->
                            val index = communityMessages.indexOfFirst {
                                it.id == id && it.groupCode == code && it.senderPeerId == localPeerId
                            }
                            if (index >= 0) {
                                val message = communityMessages[index]
                                communityMessages[index] = message.copy(
                                    readByPeerId = CommunityReadReceiptPolicy.apply(
                                        message.readByPeerId, senderPeerId, readAt
                                    )
                                )
                            }
                        }
                        persistCommunityData()
                    }
                }
                "group_message" -> {
                    val group = communityGroups.firstOrNull { it.code == code }
                    val senderId = NeaRerIdentity.normalize(senderPeerId)
                    if (group != null && senderId != null &&
                        CommunityRosterPolicy.mayAcceptGroupMessage(senderId, group.memberPeerIds)) {
                        val id = packet.optString("id")
                        if (id.isNotBlank() && communityMessages.none { it.id == id }) {
                            communityMessages.add(
                                CommunityChatMessage(
                                    id, code, sender, packet.optString("body").take(1500),
                                    System.currentTimeMillis(), senderPeerId = senderPeerId
                                )
                            )
                            persistCommunityData()
                        }
                    } else if (group != null) {
                        communityNotice = "A group message from an identity outside this group's verified roster was rejected."
                    }
                }
                "broadcast" -> communityNotice = "Broadcast from " + sender + ": " + packet.optString("body").take(500)
                "ludo_invite" -> {
                    val matchId = packet.optString("matchId")
                    if (activeGame == null && matchId.isNotBlank() && matchId.length <= 80) {
                        incomingGameInvite = GameInvite(matchId, sender, senderPeerId.trim())
                    }
                }
                "ludo_reject" -> activeGame?.let { game ->
                    if (game.matchId == packet.optString("matchId")) {
                        if (game.isHost) {
                            communityNotice = "$sender declined the invitation. Your Ludo room remains open."
                        } else if (LudoPeerAuthorization.matches(
                                game.hostPeerId, senderPeerId, game.opponentName, sender,
                                allowLegacyNameFallback = game.hostPeerId.isBlank() && senderPeerId.isBlank()
                            )) {
                            activeGame = null
                            gameChatMessages.clear()
                            communityNotice = "The host can no longer add players to this Ludo room."
                        }
                    }
                }
                "ludo_accept" -> activeGame?.let { game ->
                    val rosterOpen = game.isHost && game.matchId == packet.optString("matchId") &&
                        game.state.turnNumber == 1L && game.state.diceValue == null &&
                        !game.state.isFinished && game.state.players.size < 4
                    val alreadyJoined = if (senderPeerId.isNotBlank()) senderPeerId in game.remotePeerIds.values
                        else sender in game.remotePlayers.values
                    if (rosterOpen && !alreadyJoined) {
                        val nextColor = LudoColor.entries.firstOrNull { color -> game.state.players.none { it.color == color } }
                        if (nextColor != null) {
                            val names = game.state.players.associate { it.color to it.name }.toMutableMap()
                            names[nextColor] = sender
                            val expanded = LudoEngine.newGame(names, playerColors = game.state.players.map { it.color } + nextColor)
                                .copy(currentPlayerIndex = game.state.currentPlayerIndex, turnNumber = game.state.turnNumber)
                            val remotes = game.remotePlayers + (nextColor to sender)
                            val remoteIds = if (senderPeerId.isNotBlank()) game.remotePeerIds + (nextColor to senderPeerId.trim()) else game.remotePeerIds
                            val updated = game.copy(
                                state = expanded,
                                opponentName = game.opponentName.takeIf { it != "Waiting for players…" } ?: sender,
                                ready = true,
                                revision = game.revision + 1L,
                                remotePlayers = remotes,
                                remotePeerIds = remoteIds
                            )
                            activeGame = updated
                            sendLudoState(updated)
                            communityNotice = "$sender joined as ${nextColor.name}. ${expanded.players.size}/4 seats filled."
                        }
                    } else if (game.isHost && game.matchId == packet.optString("matchId") &&
                        (if (senderPeerId.isNotBlank()) senderPeerId !in game.remotePeerIds.values else sender !in game.remotePlayers.values)) {
                        val rejection = "NR_COMMUNITY:" + JSONObject().put("type", "ludo_reject")
                            .put("matchId", game.matchId).put("reason", "room_closed")
                        if (senderPeerId.isNotBlank()) sendCommunityToPeerIds(rejection, setOf(senderPeerId))
                        else sendCommunityToNames(rejection, setOf(sender))
                    }
                }
                "ludo_state" -> activeGame?.let { game ->
                    val revision = packet.optLong("revision", -1L)
                    if (!game.isHost && game.matchId == packet.optString("matchId") &&
                        LudoPeerAuthorization.matches(
                            game.hostPeerId, senderPeerId, game.opponentName, sender,
                            allowLegacyNameFallback = game.hostPeerId.isBlank() && senderPeerId.isBlank()
                        ) && revision > game.revision) {
                        parseLudoState(packet.optJSONObject("state"))?.let { state ->
                            val assignedColor = runCatching { LudoColor.valueOf(packet.optString("localColor", game.localColor.name)) }.getOrDefault(game.localColor)
                            if (state.players.any { it.color == assignedColor }) {
                                activeGame = game.copy(state = state, localColor = assignedColor, ready = true, revision = revision)
                            }
                        }
                    }
                }
                "ludo_sync" -> activeGame?.let { game ->
                    if (game.isHost && game.matchId == packet.optString("matchId") &&
                        LudoPeerAuthorization.findRemoteColor(
                            game.remotePeerIds, game.remotePlayers, senderPeerId, sender,
                            allowLegacyNameFallback = senderPeerId.isBlank()
                        ) != null) {
                        // A room may have several remote players. One player's reconnect
                        // must not prevent another player from syncing later.
                        val resumed = game.copy(ready = true, revision = game.revision + 1L)
                        activeGame = resumed
                        sendLudoState(resumed)
                        communityNotice = "$sender reconnected. Ludo board synchronised."
                    }
                }
                "ludo_rematch" -> activeGame?.let { game ->
                    if (game.isHost && game.matchId == packet.optString("matchId") &&
                        game.ready && game.state.isFinished && LudoPeerAuthorization.findRemoteColor(
                            game.remotePeerIds, game.remotePlayers, senderPeerId, sender,
                            allowLegacyNameFallback = senderPeerId.isBlank()
                        ) != null && packet.optLong("revision", -1L) == game.revision) {
                        val reset = newNetworkLudoState(game)
                        activeGame = reset
                        gameChatMessages.clear()
                        sendLudoState(reset)
                        communityNotice = "$sender accepted a rematch. New game started!"
                    }
                }
                "ludo_action" -> activeGame?.let { game ->
                    if (game.isHost && game.ready && game.matchId == packet.optString("matchId")) {
                        val senderColor = LudoPeerAuthorization.findRemoteColor(
                            game.remotePeerIds, game.remotePlayers, senderPeerId, sender,
                            allowLegacyNameFallback = senderPeerId.isBlank()
                        )
                        if (senderColor != null && senderColor == game.state.currentPlayer.color &&
                            packet.optLong("revision", -1L) == game.revision) {
                            applyHostLudoAction(game, packet.optString("action"), packet.optInt("token", -1))
                        } else sendLudoState(game)
                    }
                }
                "ludo_chat" -> activeGame?.let { game ->
                    if (game.matchId == packet.optString("matchId") &&
                        (LudoPeerAuthorization.matches(
                            game.hostPeerId, senderPeerId, game.opponentName, sender,
                            allowLegacyNameFallback = game.hostPeerId.isBlank() && senderPeerId.isBlank()
                        ) || LudoPeerAuthorization.findRemoteColor(
                            game.remotePeerIds, game.remotePlayers, senderPeerId, sender,
                            allowLegacyNameFallback = senderPeerId.isBlank()
                        ) != null)) {
                        val chatSender = packet.optString("sender").ifBlank { sender }.take(23)
                        val body = packet.optString("body").take(300)
                        gameChatMessages.add("$chatSender: $body")
                        while (gameChatMessages.size > 60) gameChatMessages.removeAt(0)
                        if (game.isHost) {
                            val senderColor = LudoPeerAuthorization.findRemoteColor(
                                game.remotePeerIds, game.remotePlayers, senderPeerId, sender,
                                allowLegacyNameFallback = senderPeerId.isBlank()
                            )
                            val otherIds = game.remotePeerIds.filterKeys { it != senderColor }.values.toSet()
                            val otherNames = game.remotePlayers.filterKeys { it != senderColor }.values.toSet()
                            val forwarded = "NR_COMMUNITY:" + JSONObject().put("type", "ludo_chat")
                                .put("matchId", game.matchId).put("sender", chatSender).put("body", body)
                            if (otherIds.isNotEmpty()) sendCommunityToPeerIds(forwarded, otherIds)
                            else if (otherNames.isNotEmpty()) sendCommunityToNames(forwarded, otherNames)
                        }
                    }
                }
                "ludo_end" -> activeGame?.let { game ->
                    if (game.matchId == packet.optString("matchId")) {
                        if (!game.isHost && LudoPeerAuthorization.matches(
                            game.hostPeerId, senderPeerId, game.opponentName, sender,
                            allowLegacyNameFallback = game.hostPeerId.isBlank() && senderPeerId.isBlank()
                        )) {
                            activeGame = null
                            gameChatMessages.clear()
                            communityNotice = "$sender ended the Ludo match."
                        } else if (game.isHost && LudoPeerAuthorization.findRemoteColor(
                                game.remotePeerIds, game.remotePlayers, senderPeerId, sender,
                                allowLegacyNameFallback = senderPeerId.isBlank()
                            ) != null) {
                            removeLudoParticipant(game, sender, senderPeerId)
                        }
                    }
                }
            }
        } catch (_: Exception) { communityNotice = "A community packet was invalid and ignored." }
    }

    private fun removeLudoParticipant(game: LudoNetworkMatch, sender: String, senderPeerId: String) {
        val leavingColor = LudoPeerAuthorization.findRemoteColor(
            game.remotePeerIds, game.remotePlayers, senderPeerId, sender,
            allowLegacyNameFallback = senderPeerId.isBlank()
        ) ?: return
        if (game.state.isFinished) {
            val otherNames = (game.remotePlayers - leavingColor).values.toSet()
            val otherIds = (game.remotePeerIds - leavingColor).values.toSet()
            val endPacket = "NR_COMMUNITY:" + JSONObject().put("type", "ludo_end").put("matchId", game.matchId)
            if (otherIds.isNotEmpty()) sendCommunityToPeerIds(endPacket, otherIds)
            else if (otherNames.isNotEmpty()) sendCommunityToNames(endPacket, otherNames)
            activeGame = null
            gameChatMessages.clear()
            communityNotice = "$sender left after the match ended. The table is now closed."
            return
        }
        val remainingPlayers = game.state.players.filterNot { it.color == leavingColor }
        val remainingRemotes = game.remotePlayers - leavingColor
        val remainingRemoteIds = game.remotePeerIds - leavingColor
        if (remainingPlayers.size < 2) {
            val others = remainingRemotes.values.toSet()
            val otherIds = remainingRemoteIds.values.toSet()
            val endPacket = "NR_COMMUNITY:" + JSONObject().put("type", "ludo_end").put("matchId", game.matchId)
            if (otherIds.isNotEmpty()) sendCommunityToPeerIds(endPacket, otherIds)
            else if (others.isNotEmpty()) sendCommunityToNames(endPacket, others)
            activeGame = null
            gameChatMessages.clear()
            communityNotice = "$sender left the table. The match has ended."
            return
        }
        val removedIndex = game.state.players.indexOfFirst { it.color == leavingColor }
        val currentWasRemoved = game.state.currentPlayer.color == leavingColor
        var nextIndex = game.state.currentPlayerIndex
        if (removedIndex < nextIndex) nextIndex -= 1
        if (currentWasRemoved && nextIndex >= remainingPlayers.size) nextIndex = 0
        val nextState = game.state.copy(
            players = remainingPlayers,
            currentPlayerIndex = nextIndex.coerceIn(0, remainingPlayers.lastIndex),
            diceValue = if (currentWasRemoved) null else game.state.diceValue,
            consecutiveSixes = if (currentWasRemoved) 0 else game.state.consecutiveSixes
        )
        val updated = game.copy(
            state = nextState,
            revision = game.revision + 1L,
            remotePlayers = remainingRemotes,
            remotePeerIds = remainingRemoteIds,
            opponentName = remainingRemotes.values.firstOrNull() ?: "Nearby player"
        )
        activeGame = updated
        sendLudoState(updated)
        communityNotice = "$sender left the table. The remaining players can continue."
    }

    private fun inviteToGame() {
        val existing = activeGame
        if (existing != null) {
            val canAdd = existing.isHost && existing.state.players.size < 4 &&
                existing.state.turnNumber == 1L && existing.state.diceValue == null && !existing.state.isFinished
            if (!canAdd) {
                communityNotice = "This Ludo table is already playing or has four players."
                return
            }
            val sent = sendCommunityPacket(JSONObject().put("type", "ludo_invite")
                .put("matchId", existing.matchId).put("sender", displayName))
            communityNotice = if (sent) "Invitation sent. ${existing.state.players.size}/4 seats filled."
                else "No additional nearby players are connected."
            return
        }
        if (!hybridConnected && !chatReady) {
            communityNotice = "Connect to nearby NeaRer phones first."
            return
        }
        val id = UUID.randomUUID().toString()
        val initial = LudoEngine.newGame(mapOf(LudoColor.RED to displayName), playerColors = listOf(LudoColor.RED))
        activeGame = LudoNetworkMatch(id, initial, LudoColor.RED, true, "Waiting for players…", false)
        gameChatMessages.clear()
        if (!sendCommunityPacket(JSONObject().put("type", "ludo_invite").put("matchId", id).put("sender", displayName))) {
            activeGame = null
        } else communityNotice = "Ludo room opened. Invite up to three nearby players."
    }

    private fun rejectGameInvite() {
        val invite = incomingGameInvite ?: return
        sendLudoPacket(
            JSONObject().put("type", "ludo_reject").put("matchId", invite.matchId).put("sender", displayName),
            setOf(invite.sender), invite.senderPeerId.takeIf { it.isNotBlank() }?.let { setOf(it) }.orEmpty()
        )
        incomingGameInvite = null
    }

    private fun acceptGameInvite() {
        val invite = incomingGameInvite ?: return
        val initial = LudoEngine.newGame(
            mapOf(LudoColor.RED to invite.sender, LudoColor.YELLOW to displayName),
            playerColors = listOf(LudoColor.RED, LudoColor.YELLOW)
        )
        activeGame = LudoNetworkMatch(invite.matchId, initial, LudoColor.YELLOW, false, invite.sender, false, hostPeerId = invite.senderPeerId)
        incomingGameInvite = null
        gameChatMessages.clear()
        val sent = sendLudoPacket(
            JSONObject().put("type", "ludo_accept").put("matchId", invite.matchId).put("sender", displayName),
            setOf(invite.sender), invite.senderPeerId.takeIf { it.isNotBlank() }?.let { setOf(it) }.orEmpty()
        )
        if (!sent) {
            activeGame = null
            communityNotice = "The invitation could not reach the host. Reconnect and try again."
        } else communityNotice = "Joining ${invite.sender}'s Ludo table…"
    }

    private fun sendLudoState(match: LudoNetworkMatch) {
        val players = JSONArray()
        match.state.players.forEach { player ->
            players.put(JSONObject()
                .put("color", player.color.name)
                .put("name", player.name)
                .put("computer", player.isComputer)
                .put("tokens", JSONArray(player.tokens.map { it.steps })))
        }
        val snapshot = JSONObject()
            .put("players", players)
            .put("current", match.state.currentPlayerIndex)
            .put("dice", match.state.diceValue ?: 0)
            .put("winner", match.state.winner?.name ?: "")
            .put("turn", match.state.turnNumber)
            .put("sixes", match.state.consecutiveSixes)
        val recipients = if (match.isHost) match.remotePlayers.entries.map { it.value to it.key }
            else listOf(match.opponentName to match.localColor)
        var sentAny = false
        recipients.forEach { (name, color) ->
            val packet = JSONObject().put("type", "ludo_state").put("matchId", match.matchId)
                .put("revision", match.revision).put("localColor", color.name).put("state", snapshot)
            // The single-peer Wi-Fi Direct fallback has no authenticated Nearby endpoint ID.
            val peerId = if (match.isHost) match.remotePeerIds[color].orEmpty() else match.hostPeerId
            val sent = if (!hybridConnected && chatReady && match.isHost && match.remotePlayers.size == 1) {
                sendCommunityPacket(packet)
            } else if (peerId.isNotBlank()) {
                sendCommunityToPeerIds("NR_COMMUNITY:$packet", setOf(peerId))
            } else {
                sendCommunityToNames("NR_COMMUNITY:$packet", setOf(name))
            }
            if (sent) sentAny = true
        }
        if (!sentAny) communityNotice = "The Ludo board could not sync. Check that the nearby players are still connected."
    }

    private fun parseLudoState(snapshot: JSONObject?): LudoGameState? {
        snapshot ?: return null
        val array = snapshot.optJSONArray("players") ?: return null
        if (array.length() !in 2..4) return null
        val players = (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val color = LudoColor.valueOf(item.getString("color"))
            val tokenArray = item.getJSONArray("tokens")
            if (tokenArray.length() != 4) throw IllegalArgumentException("Invalid token count")
            val tokens = (0 until 4).map { LudoToken(tokenArray.getInt(it)) }
            LudoPlayer(color, item.optString("name").take(20), item.optBoolean("computer"), tokens)
        }
        if (players.map { it.color }.distinct().size != players.size) return null
        val current = snapshot.optInt("current", -1)
        if (current !in players.indices) return null
        val rawDice = snapshot.optInt("dice", 0)
        if (rawDice !in 0..6) return null
        val dice = rawDice.takeIf { it in 1..6 }
        val winner = snapshot.optString("winner").takeIf { it.isNotBlank() }?.let { LudoColor.valueOf(it) }
        if (winner != null && players.none { it.color == winner }) return null
        val turn = snapshot.optLong("turn", 1L)
        if (turn < 1L) return null
        return LudoGameState(players, current, dice, winner, turn, snapshot.optInt("sixes", 0).coerceIn(0, 3))
    }

    private fun applyHostLudoAction(game: LudoNetworkMatch, action: String, token: Int) {
        try {
            val next = when (action) {
                "roll" -> LudoEngine.rollDice(game.state)
                "move" -> LudoEngine.moveToken(game.state, token).state
                "pass" -> LudoEngine.passTurn(game.state)
                else -> return
            }
            val updated = game.copy(state = next, ready = true, revision = game.revision + 1L)
            activeGame = updated
            sendLudoState(updated)
        } catch (_: Exception) {
            communityNotice = "That Ludo move was not legal. The board was not changed."
            sendLudoState(game)
        }
    }

    private fun playGameMove(action: String, token: Int) {
        val game = activeGame ?: return
        if (!game.ready || game.state.isFinished || game.state.currentPlayer.color != game.localColor) return
        if (game.isHost) {
            applyHostLudoAction(game, action, token)
        } else {
            val sent = sendLudoPacket(
                JSONObject().put("type", "ludo_action").put("matchId", game.matchId)
                    .put("action", action).put("token", token).put("revision", game.revision).put("sender", displayName),
                setOf(game.opponentName), game.hostPeerId.takeIf { it.isNotBlank() }?.let { setOf(it) }.orEmpty()
            )
            if (!sent) communityNotice = "Your move could not reach the host. Check the nearby connection."
        }
    }

    private fun resumeLudoAfterReconnect(peerName: String, stablePeerId: String = "") {
        val game = activeGame ?: return
        val expectedPeer = if (hybridConnected) {
            if (game.isHost) {
                if (stablePeerId.isNotBlank()) stablePeerId in game.remotePeerIds.values
                else peerName in game.remotePlayers.values
            } else if (game.hostPeerId.isNotBlank()) stablePeerId == game.hostPeerId
            else peerName == game.opponentName
        } else {
            // Wi-Fi Direct exposes only one live socket; its Android device label can
            // differ from the profile name stored in the Ludo room.
            chatReady && connectedDeviceName != null &&
                (if (game.isHost) game.remotePlayers.size == 1 else true)
        }
        if (!expectedPeer || game.ready) return
        if (game.isHost) {
            val resumed = game.copy(ready = true, revision = game.revision + 1L)
            activeGame = resumed
            sendLudoState(resumed)
        } else {
            // Keep the guest board locked until the host sends the authoritative snapshot.
            activeGame = game.copy(ready = false)
            val syncPacket = JSONObject().put("type", "ludo_sync")
                .put("matchId", game.matchId).put("revision", game.revision).put("sender", displayName)
            val sent = if (hybridConnected && game.hostPeerId.isNotBlank()) {
                sendCommunityToPeerIds("NR_COMMUNITY:$syncPacket", setOf(game.hostPeerId))
            } else if (hybridConnected) {
                nearbyTransport?.sendToNames("NR_COMMUNITY:$syncPacket", setOf(game.opponentName)) == true
            } else {
                sendCommunityPacket(syncPacket)
            }
            if (!sent) communityNotice = "Reconnected, but the host has not resumed the match yet."
        }
        communityNotice = "Reconnected to $peerName. Restoring your Ludo match…"
    }

    private fun newNetworkLudoState(game: LudoNetworkMatch): LudoNetworkMatch {
        val names = game.state.players.associate { it.color to it.name }.toMutableMap()
        names[game.localColor] = if (game.isHost) displayName else names[game.localColor].orEmpty()
        val fresh = LudoEngine.newGame(names, playerColors = game.state.players.map { it.color })
        return game.copy(state = fresh, ready = true, revision = game.revision + 1L)
    }

    private fun requestGameRematch() {
        val game = activeGame ?: return
        if (!game.ready || !game.state.isFinished) return
        if (game.isHost) {
            val reset = newNetworkLudoState(game)
            activeGame = reset
            gameChatMessages.clear()
            sendLudoState(reset)
            communityNotice = "Rematch started. Good luck!"
        } else {
            val sent = sendLudoPacket(
                JSONObject().put("type", "ludo_rematch")
                    .put("matchId", game.matchId).put("revision", game.revision).put("sender", displayName),
                setOf(game.opponentName), game.hostPeerId.takeIf { it.isNotBlank() }?.let { setOf(it) }.orEmpty()
            )
            communityNotice = if (sent) "Rematch request sent to ${game.opponentName}."
                else "Could not request a rematch. Check the nearby connection."
        }
    }

    private fun endGame() {
        activeGame?.let { game ->
            val targetNames = if (game.isHost) game.remotePlayers.values.toSet() else setOf(game.opponentName)
            val targetIds = if (game.isHost) game.remotePeerIds.values.toSet() else setOf(game.hostPeerId).filter { it.isNotBlank() }.toSet()
            sendLudoPacket(
                JSONObject().put("type", "ludo_end").put("matchId", game.matchId), targetNames, targetIds
            )
        }
        activeGame = null
        incomingGameInvite = null
        gameChatMessages.clear()
        communityNotice = "Ludo match closed."
    }

    private fun sendGameChat(raw: String) {
        val game = activeGame ?: return
        val body = raw.trim().take(300)
        val targetNames = if (game.isHost) game.remotePlayers.values.toSet() else setOf(game.opponentName)
        val targetIds = if (game.isHost) game.remotePeerIds.values.toSet() else setOf(game.hostPeerId).filter { it.isNotBlank() }.toSet()
        if (body.isNotBlank() && sendLudoPacket(
                JSONObject().put("type", "ludo_chat").put("matchId", game.matchId).put("sender", displayName).put("body", body),
                targetNames, targetIds
            )) {
            gameChatMessages.add("$displayName: $body")
            while (gameChatMessages.size > 60) gameChatMessages.removeAt(0)
        }
    }

    private fun installReceivedAppBundle(item: ReceivedFile) {
        if (!item.isAppBundle) {
            chatNotice = "This received ZIP is not a NeaRer app bundle."
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            chatNotice = "Allow NeaRer to install apps in Android settings, then tap Install again."
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + packageName)))
            } catch (_: Exception) {
                chatNotice = "Open Android Settings and allow NeaRer to install unknown apps, then try again."
            }
            return
        }
        chatNotice = "Preparing the app bundle for Android's installer…"
        io.execute {
            var sessionId = -1
            try {
                ZipFile(item.file).use { archive ->
                    if (archive.getEntry("INSTALLATION.txt") == null) {
                        throw IllegalArgumentException("The app bundle installation guide is missing.")
                    }
                    val apkEntries = ArrayList<ZipEntry>()
                    val sessionNames = HashSet<String>()
                    val entries = archive.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (!AppBundleEntryPolicy.isAllowedApkEntry(entry.name)) continue
                        if (entry.isDirectory || entry.size <= 0L) {
                            throw IllegalArgumentException("The app bundle contains an invalid APK entry.")
                        }
                        val sessionName = AppBundleEntryPolicy.sessionName(entry.name)
                        if (!sessionNames.add(sessionName)) {
                            throw IllegalArgumentException("The app bundle contains duplicate APK parts.")
                        }
                        apkEntries.add(entry)
                    }
                    if (apkEntries.none { it.name == "base.apk" }) {
                        throw IllegalArgumentException("The app bundle does not contain base.apk.")
                    }
                    if (apkEntries.size > 128) {
                        throw IllegalArgumentException("The app bundle contains too many APK parts.")
                    }
                    val totalBytes = apkEntries.fold(0L) { total, entry ->
                        Math.addExact(total, entry.size)
                    }
                    // NeaRer writes APK entries without compression. Reject suspicious
                    // archives whose expanded APK data is wildly larger than the received ZIP.
                    val archiveAllowance = Math.addExact(item.file.length(), apkEntries.size.toLong() * 1_048_576L)
                    if (totalBytes > archiveAllowance) {
                        throw IllegalArgumentException("The app bundle expands beyond its received archive size.")
                    }
                    val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                    if (totalBytes > 0L) params.setSize(totalBytes)
                    sessionId = packageManager.packageInstaller.createSession(params)
                    packageManager.packageInstaller.openSession(sessionId).use { session ->
                        apkEntries.forEach { entry ->
                            val sessionName = AppBundleEntryPolicy.sessionName(entry.name)
                            session.openWrite(sessionName, 0L, entry.size).use { output ->
                                archive.getInputStream(entry).use { input ->
                                    input.copyTo(output, 256 * 1024)
                                }
                                session.fsync(output)
                            }
                        }
                        val resultIntent = Intent(this, AppInstallResultActivity::class.java)
                            .putExtra("received_app_name", item.displayName)
                        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                        val callback = PendingIntent.getActivity(this, sessionId, resultIntent, pendingFlags)
                        session.commit(callback.intentSender)
                    }
                }
                runOnUiThread { chatNotice = "App bundle prepared. Android will ask you to confirm installation." }
            } catch (error: Exception) {
                if (sessionId >= 0) runCatching { packageManager.packageInstaller.abandonSession(sessionId) }
                runOnUiThread {
                    chatNotice = "Could not prepare this app for installation: " +
                        (error.localizedMessage ?: "invalid app bundle")
                }
            }
        }
    }

    private fun captureExternalShareIntent(sharedIntent: Intent?) {
        if (sharedIntent == null) return
        if (sharedIntent.action != Intent.ACTION_SEND && sharedIntent.action != Intent.ACTION_SEND_MULTIPLE) return
        val uris = linkedSetOf<Uri>()
        if (sharedIntent.action == Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            (sharedIntent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri)?.let { uris.add(it) }
        } else {
            @Suppress("DEPRECATION")
            sharedIntent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.forEach { uris.add(it) }
        }
        sharedIntent.clipData?.let { clip ->
            for (index in 0 until clip.itemCount) clip.getItemAt(index).uri?.let { uris.add(it) }
        }
        if (uris.isEmpty()) return
        uris.forEach { uri ->
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // Many Android share providers grant temporary read access only.
            }
        }
        pendingExternalShareUris = (pendingExternalShareUris + uris).distinct()
        chatNotice = uris.size.toString() + " file(s) received from another app. Choose a nearby recipient in Share."
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureExternalShareIntent(intent)
    }

    private fun openReceivedFile(item: ReceivedFile) {
        try {
            val uri = FileProvider.getUriForFile(this, "${packageName}.files", item.file)
            val extension = item.file.extension.lowercase()
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (_: Exception) {
            chatNotice = "No app is available to open this file, or the file could not be accessed."
        }
    }

    private fun forwardReceivedFile(item: ReceivedFile) {
        try {
            val uri = FileProvider.getUriForFile(this, "${packageName}.files", item.file)
            sendFiles(listOf(uri))
        } catch (error: Exception) {
            chatNotice = "Could not prepare ${item.displayName} to send again: ${error.localizedMessage ?: "file access error"}"
        }
    }

    private fun saveReceivedFileToDownloads(item: ReceivedFile) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            chatNotice = "Saving directly to shared media folders is supported on Android 10 and newer. You can still open this file and use your phone's Save or Share option."
            return
        }
        chatNotice = "Saving ${item.displayName} to your device…"
        io.execute {
            var destination: Uri? = null
            try {
                val extension = item.file.extension.lowercase()
                val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
                val safeName = item.displayName.replace(Regex("[\\\\/:*?\\\"<>|]"), "_").ifBlank { "received-file" }
                val (collection, relativeFolder) = when {
                    mime.startsWith("image/") -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI to (Environment.DIRECTORY_PICTURES + "/NeaRer")
                    mime.startsWith("video/") -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to (Environment.DIRECTORY_MOVIES + "/NeaRer")
                    mime.startsWith("audio/") -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to (Environment.DIRECTORY_MUSIC + "/NeaRer")
                    else -> MediaStore.Downloads.EXTERNAL_CONTENT_URI to (Environment.DIRECTORY_DOWNLOADS + "/NeaRer")
                }
                val requiredBytes = item.file.length()
                val availableBytes = Environment.getExternalStorageDirectory().usableSpace
                if (!ReceivedFileStoragePolicy.hasEnoughSpace(requiredBytes, availableBytes)) {
                    throw IllegalStateException("Not enough free storage. Free up space and try again.")
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativeFolder)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                destination = contentResolver.insert(collection, values)
                    ?: throw IllegalStateException("Android could not create a saved-file entry")
                val copied = contentResolver.openOutputStream(destination!!, "w")?.use { output ->
                    item.file.inputStream().use { input ->
                        val result = TransferStreamCopy.copyAndSha256(input, output)
                        output.flush()
                        result.bytesCopied
                    }
                } ?: throw IllegalStateException("Android could not open the saved file")
                if (copied != requiredBytes || item.file.length() != requiredBytes) {
                    throw IllegalStateException("The saved copy was incomplete. Your received original is still safe.")
                }
                val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                if (contentResolver.update(destination!!, ready, null, null) <= 0) {
                    throw IllegalStateException("Android could not finish saving the file")
                }
                runOnUiThread { chatNotice = "Saved ${item.displayName} to ${relativeFolder.replace("/", " ")}." }
            } catch (error: Exception) {
                destination?.let { runCatching { contentResolver.delete(it, null, null) } }
                runOnUiThread { chatNotice = "Could not save ${item.displayName}: ${error.localizedMessage ?: "please try again"}" }
            }
        }
    }

    /** Deletes only archives generated by NeaRer folder sharing; ordinary user files are untouched. */
    private fun deleteGeneratedFolderArchive(uri: Uri?) {
        if (uri == null || uri.authority != packageName + ".files") return
        val fileName = uri.lastPathSegment ?: return
        if (!fileName.startsWith("nearer-folder-") || !fileName.endsWith(".zip")) return
        val archive = File(cacheDir, "nearer-folder-shares/$fileName")
        if (archive.exists()) archive.delete()
    }

    private fun cancelOutgoingFileTransfer() {
        val id = outgoingTransferId ?: return
        if (id.startsWith("hyper:")) {
            val payloadId = id.substringAfter("hyper:").toLongOrNull()
            if (payloadId != null) nearbyServiceBinder?.cancelHyperTransferTcpFile(payloadId)
            outgoingTransferId = null
            outgoingProgress = 0f
            outgoingTransferPaused = false
            chatNotice = "Cancelling secure HyperTransfer…"
            return
        }
        if (id.startsWith("nearby:")) {
            val payloadId = id.substringAfter("nearby:").toLongOrNull()
            val endpoint = hybridConnectedEndpoint
            if (payloadId != null && endpoint != null) nearbyTransport?.cancelFile(payloadId)
            outgoingTransferId = null
            outgoingProgress = 0f
            outgoingTransferPaused = false
            val oldCurrent = currentNearbyQueuedFile
            val oldPending = pendingNearbyFileQueue.toList()
            val oldTotal = nearbyQueueTotal
            val oldCompleted = nearbyQueueCompleted
            val oldPeer = nearbyQueuePeerStableId
            val discarded = oldPending.size
            pendingNearbyFileQueue.clear()
            currentNearbyQueuedFile = null
            nearbyQueueTotal = 0
            nearbyQueueCompleted = 0
            nearbyQueuePeerStableId = null
            chatNotice = "Saving cancellation…"
            persistNearbyFileQueue { saved ->
                if (NearbyQueuePersistencePolicy.mayDeleteRecoveryArchive(saved)) {
                    deleteGeneratedFolderArchive(oldCurrent)
                    oldPending.forEach(::deleteGeneratedFolderArchive)
                    chatNotice = if (discarded > 0) "Transfer cancelled. " + discarded + " queued files were not sent." else "Transfer cancelled."
                } else {
                    currentNearbyQueuedFile = oldCurrent
                    oldPending.forEach(pendingNearbyFileQueue::addLast)
                    nearbyQueueTotal = oldTotal
                    nearbyQueueCompleted = oldCompleted
                    nearbyQueuePeerStableId = oldPeer
                    chatNotice = "Cancellation could not be saved. The transfer files were kept for recovery; reconnect to retry or try cancelling again."
                }
            }
            return
        }
        cancelledOutgoingTransfers.add(id)
        sendWireLine("FILE_CANCEL|$id")
        directFileQueue.clear()
        chatNotice = "Cancelling file transfer and clearing the remaining file queue…"
    }

    private fun prepareAndSendFolder(treeUri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
            // Some document providers grant access only for the current app session.
        }
        chatNotice = "Getting your folder ready. NeaRer will keep its folder names."
        io.execute {
            try {
                val rootId = DocumentsContract.getTreeDocumentId(treeUri)
                val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)
                var rootName = "Shared folder"
                contentResolver.query(rootUri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) rootName = cursor.getString(0)?.takeIf { it.isNotBlank() } ?: rootName
                }
                fun safeSegment(value: String): String {
                    val cleaned = value.replace("/", "_").replace("\\", "_").trim().trim('.')
                    return cleaned.ifBlank { "folder-item" }
                }
                val sources = mutableListOf<NearbyBundleSource>()
                val visited = HashSet<String>()
                fun addChildren(parentId: String, parentPath: String, depth: Int) {
                    if (depth > 12) throw IllegalStateException("This folder is nested too deeply to share safely.")
                    if (!visited.add(parentId)) return
                    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
                    val projection = arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    )
                    contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                        val idColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val nameColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        while (cursor.moveToNext()) {
                            if (sources.size >= TransferBundleManifest.MAX_ITEMS) {
                                throw IllegalStateException("This folder has too many files to share at once.")
                            }
                            val childId = cursor.getString(idColumn) ?: continue
                            val childName = safeSegment(cursor.getString(nameColumn).orEmpty())
                            val childPath = if (parentPath.isBlank()) childName else "$parentPath/$childName"
                            val childMime = cursor.getString(mimeColumn)
                            if (childMime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                addChildren(childId, childPath, depth + 1)
                            } else {
                                val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                                sources += NearbyBundleSource(childUri, childPath, childMime)
                            }
                        }
                    } ?: throw IllegalStateException("The selected folder could not be listed.")
                }
                addChildren(rootId, safeSegment(rootName), 0)
                if (sources.isEmpty()) throw IllegalStateException("The selected folder is empty or has no readable files.")
                runOnUiThread {
                    val endpoint = hybridConnectedEndpoint
                    if (!hybridConnected || endpoint == null) {
                        chatNotice = "Connect to a nearby phone before sending this folder. Your folder has not been changed."
                        return@runOnUiThread
                    }
                    if (outgoingTransferId != null) {
                        chatNotice = "Finish or pause the current transfer before sending another folder."
                        return@runOnUiThread
                    }
                    val started = nearbyTransport?.sendBundle(endpoint, rootName, sources) == true
                    if (started) {
                        outgoingTransferId = "bundle:preparing"
                        outgoingProgress = 0f
                        chatNotice = "Preparing ${sources.size} files from $rootName. Folder names will be kept."
                    } else {
                        chatNotice = "NeaRer could not start this folder transfer. Please reconnect and try again."
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    chatNotice = "Could not prepare this folder: " + (error.localizedMessage ?: "check folder access and try again")
                }
            }
        }
    }

    private fun sendFiles(uris: List<Uri>) {
        val selected = uris.distinct()
        if (selected.isEmpty()) return
        if (fileSelectionCheckPending) {
            chatNotice = "NeaRer is still checking the previous file selection."
            return
        }
        val groupShareRequested = pendingGroupShareEndpoints.isNotEmpty()
        val selectedForNearby = hybridConnected ||
            (groupShareRequested && pendingGroupShareEndpoints.any { it in connectedNearbyPeers })
        val expectedPeerId = if (hybridConnected) hybridConnectedStableId else
            pendingGroupShareEndpoints.firstOrNull { it in connectedNearbyPeers }
                ?.let { nearbyTransport?.stableIdentityForEndpoint(it) }
        val expectedDirectSocket = if (selectedForNearby) null else peerSocket
        val targetPeerForBlockCheck = expectedPeerId ?: selectedMeshRecipientId
        // A group share has several independent recipients. Do not let the first
        // connected endpoint decide whether every other group member can receive it;
        // each recipient is checked again individually immediately before dispatch.
        if (!groupShareRequested && isBlockedChatPeer(targetPeerForBlockCheck)) {
            chatNotice = "This person is blocked. Unblock them before sending files."
            return
        }
        if (selectedForNearby) {
            if (nearbyQueueRestorePending) {
                chatNotice = "NeaRer is checking your saved transfer. Please try sending again in a moment."
                return
            }
            if (outgoingTransferId != null || pendingNearbyFileQueue.isNotEmpty() ||
                currentNearbyQueuedFile != null || nearbyQueueMetadataLookupPending
            ) {
                chatNotice = "Finish or cancel the current transfer job first."
                return
            }
            if (expectedPeerId.isNullOrBlank()) {
                chatNotice = "This phone's nearby identity is unavailable. Reconnect and try again before sending files."
                return
            }
        } else {
            if (!chatReady) {
                chatNotice = "Connect to the other phone before sending files."
                return
            }
            if (outgoingTransferId != null || directFileQueue.hasPending) {
                chatNotice = "Finish or cancel the current transfer job first."
                return
            }
        }

        fileSelectionCheckPending = true
        chatNotice = "Checking access to " + selected.size + " selected file(s)…"
        io.execute {
            val readable = mutableListOf<Uri>()
            selected.forEach { uri ->
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {
                    // Some providers grant temporary access only; the current session may still read them.
                }
                val canRead = try {
                    contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
                } catch (_: Exception) {
                    false
                }
                if (canRead) readable.add(uri)
            }
            val bundleSources = readable.map { uri ->
                var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "shared-file"
                runCatching {
                    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (index >= 0) displayName = cursor.getString(index) ?: displayName
                        }
                    }
                }
                val safeName = displayName.replace("/", "_").replace("\\", "_").trim().ifBlank { "shared-file" }
                NearbyBundleSource(uri, safeName, contentResolver.getType(uri))
            }
            val sentMediaCandidates = bundleSources.mapNotNull { source ->
                val bytes = runCatching {
                    contentResolver.openAssetFileDescriptor(source.uri, "r")?.use { it.length }
                }.getOrNull()?.coerceAtLeast(0L) ?: 0L
                SentMediaCatalogPolicy.create(
                    UUID.randomUUID().toString(), source.uri.toString(),
                    File(source.relativePath).name.ifBlank { "Shared file" },
                    source.mimeType, bytes, System.currentTimeMillis(), null
                )
            }
            val unavailableCount = selected.size - readable.size
            runOnUiThread {
                fileSelectionCheckPending = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                val connectionStillValid = if (groupShareRequested) {
                    pendingGroupShareEndpoints.any { it in connectedNearbyPeers }
                } else {
                    FilePreparationPolicy.sameConnection(
                        selectedForNearby, expectedPeerId, hybridConnected, hybridConnectedStableId
                    )
                }
                if (!connectionStillValid) {
                    chatNotice = "Your nearby connection changed while checking the files. Please select them again."
                    return@runOnUiThread
                }
                if (readable.isEmpty()) {
                    chatNotice = "NeaRer could not access the selected files. Choose them again from a shareable location."
                    return@runOnUiThread
                }
                if (selectedForNearby) {
                    if (pendingGroupShareEndpoints.isNotEmpty()) {
                        val endpoints = pendingGroupShareEndpoints.distinct()
                        val connectedEndpoints = endpoints.filter { it in connectedNearbyPeers }
                        val blockedEndpoints = connectedEndpoints.filter { endpoint ->
                            isBlockedChatPeer(nearbyTransport?.stableIdentityForEndpoint(endpoint))
                        }.toSet()
                        val activeEndpoints = connectedEndpoints.filterNot { it in blockedEndpoints }
                        groupShareProgress.clear()
                        endpoints.forEach { endpoint ->
                            val peerName = connectedNearbyPeers[endpoint] ?: "Nearby phone"
                            val status = when {
                                endpoint in blockedEndpoints -> "Not sent: blocked"
                                endpoint in activeEndpoints -> "Getting files ready"
                                else -> "Not sent: phone disconnected"
                            }
                            groupShareProgress[endpoint] = SharePeerProgress(peerName, "Shared files", 0f, status, endpointId = endpoint)
                        }
                        val results = nearbyTransport?.sendBundleToPeers(activeEndpoints, "Shared files", bundleSources).orEmpty()
                        val accepted = results.filterValues { it }.keys
                        endpoints.filter { it !in accepted }.forEach { endpoint ->
                            val previous = groupShareProgress[endpoint] ?: SharePeerProgress(
                                connectedNearbyPeers[endpoint] ?: "Nearby phone", "Shared files", 0f, "Not sent", endpointId = endpoint
                            )
                            if (endpoint !in activeEndpoints) {
                                groupShareProgress[endpoint] = previous.copy(status = "Not sent: phone disconnected")
                            } else {
                                groupShareProgress[endpoint] = previous.copy(status = "Not sent: could not start")
                            }
                        }
                        pendingGroupShareEndpoints = emptyList()
                        if (accepted.isNotEmpty()) {
                            accepted.forEach { endpoint ->
                                val recipientId = nearbyTransport?.stableIdentityForEndpoint(endpoint)
                                if (!recipientId.isNullOrBlank()) {
                                    recordSentMedia(sentMediaCandidates.map { it.copy(id = UUID.randomUUID().toString(), conversationId = recipientId) })
                                }
                            }
                            outgoingTransferId = "group:preparing"
                            outgoingProgress = 0f
                            outgoingTransferPaused = false
                            chatNotice = "Preparing to share with ${accepted.size} phones. Each phone has its own progress."
                        } else {
                            outgoingTransferId = null
                            chatNotice = "No files were sent. Check the phones marked Not sent and try again."
                        }
                        return@runOnUiThread
                    }
                    groupShareProgress.clear()
                    if (bundleSources.size > 1) {
                        val endpoint = hybridConnectedEndpoint
                        if (endpoint == null || hybridConnectedStableId != expectedPeerId) {
                            chatNotice = "Your nearby connection changed. Reconnect and choose the files again."
                            return@runOnUiThread
                        }
                        val started = nearbyTransport?.sendBundle(endpoint, "Shared files", bundleSources) == true
                        if (started) {
                            recordSentMedia(sentMediaCandidates.map { it.copy(conversationId = expectedPeerId) })
                            outgoingTransferId = "bundle:preparing"
                            outgoingProgress = 0f
                            chatNotice = "Preparing ${bundleSources.size} files as one transfer. You can keep using NeaRer."
                        } else {
                            chatNotice = "NeaRer could not start this file group. Please reconnect and try again."
                        }
                        return@runOnUiThread
                    }
                    if (nearbyQueueRestorePending || outgoingTransferId != null || pendingNearbyFileQueue.isNotEmpty() ||
                        currentNearbyQueuedFile != null || nearbyQueueMetadataLookupPending
                    ) {
                        chatNotice = "The transfer queue changed while checking your files. Finish or cancel the current job first."
                        return@runOnUiThread
                    }
                    readable.forEach { pendingNearbyFileQueue.addLast(it) }
                    currentNearbyQueuedFile = null
                    nearbyQueuePeerStableId = expectedPeerId
                    nearbyQueueTotal = pendingNearbyFileQueue.size
                    nearbyQueueCompleted = 0
                    chatNotice = if (unavailableCount > 0) {
                        "Saving " + nearbyQueueTotal + " readable files. " + unavailableCount + " unavailable file(s) were skipped."
                    } else {
                        "Saving " + nearbyQueueTotal + " files for one transfer job…"
                    }
                    persistNearbyFileQueue { saved ->
                        if (saved) {
                            recordSentMedia(sentMediaCandidates.map { it.copy(conversationId = expectedPeerId) })
                            startNextNearbyQueuedFile()
                        } else {
                            // The selection was never made durable. Release only the in-memory
                            // queue so the user can choose again; the original files are untouched.
                            pendingNearbyFileQueue.clear()
                            currentNearbyQueuedFile = null
                            nearbyQueueTotal = 0
                            nearbyQueueCompleted = 0
                            nearbyQueuePeerStableId = null
                            chatNotice = "NeaRer could not save this transfer queue. Nothing was sent; your original files are untouched. Check storage and select them again."
                        }
                    }
                } else {
                    if (!chatReady || !FilePreparationPolicy.sameDirectConnection(expectedDirectSocket, peerSocket) ||
                        outgoingTransferId != null || directFileQueue.hasPending
                    ) {
                        chatNotice = "The direct connection changed while checking your files. Reconnect and select them again."
                        return@runOnUiThread
                    }
                    directFileQueue.enqueue(readable)
                    recordSentMedia(sentMediaCandidates.map { it.copy(conversationId = expectedPeerId) })
                    chatNotice = readable.size.toString() + " files queued for direct Wi-Fi sharing."
                    if (unavailableCount > 0) {
                        chatNotice += " " + unavailableCount + " unavailable file(s) were skipped."
                    }
                    startNextDirectQueuedFile()
                }
            }
        }
    }

    private fun startNextNearbyQueuedFile() {
        if (nearbyQueueRestorePending || outgoingTransferId != null || nearbyQueueMetadataLookupPending) return
        val uri = currentNearbyQueuedFile ?: pendingNearbyFileQueue.pollFirst()?.also { currentNearbyQueuedFile = it }
        if (uri == null) {
            val total = nearbyQueueTotal
            val completed = nearbyQueueCompleted
            val peer = nearbyQueuePeerStableId
            nearbyQueueTotal = 0
            nearbyQueueCompleted = 0
            currentNearbyQueuedFile = null
            nearbyQueuePeerStableId = null
            persistNearbyFileQueue { saved ->
                if (saved) {
                    if (total > 0) chatNotice = "Transfer job finished: " + completed + " of " + total + " files sent."
                } else {
                    nearbyQueueTotal = total
                    nearbyQueueCompleted = completed
                    nearbyQueuePeerStableId = peer
                    chatNotice = "NeaRer could not save the finished queue state. Keep the app open and retry; no source files were deleted."
                }
            }
            return
        }
        val expectedPeer = nearbyQueuePeerStableId
        if (isBlockedChatPeer(expectedPeer)) {
            chatNotice = "The file queue is paused because this person is blocked. Unblock them before resuming."
            return
        }
        val endpoint = hybridConnectedEndpoint
        if (!hybridConnected || endpoint == null) {
            chatNotice = "Connection lost. Your transfer is saved. Reconnect to continue."
            return
        }
        if (expectedPeer.isNullOrBlank() || hybridConnectedStableId != expectedPeer) {
            chatNotice = "Your saved files are reserved for the phone you originally selected. Reconnect to that same phone to send them."
            return
        }

        // The active source URI must be durable before any transport offer is created.
        persistNearbyFileQueue { saved ->
            if (!saved) return@persistNearbyFileQueue
            if (isFinishing || isDestroyed || currentNearbyQueuedFile != uri || outgoingTransferId != null) return@persistNearbyFileQueue
            nearbyQueueMetadataLookupPending = true
            io.execute {
                var fileName = "shared-file"
                try {
                    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (index >= 0) fileName = cursor.getString(index) ?: fileName
                        }
                    }
                } catch (_: Exception) { }
                runOnUiThread {
                    nearbyQueueMetadataLookupPending = false
                    if (isFinishing || isDestroyed || currentNearbyQueuedFile != uri || outgoingTransferId != null) return@runOnUiThread
                    val currentEndpoint = hybridConnectedEndpoint
                    if (!hybridConnected || currentEndpoint == null) {
                        chatNotice = "Connection lost. Your transfer is saved. Reconnect to continue."
                        return@runOnUiThread
                    }
                    if (nearbyQueuePeerStableId.isNullOrBlank() || hybridConnectedStableId != nearbyQueuePeerStableId) {
                        chatNotice = "Your saved files are reserved for the phone you originally selected. Reconnect to that same phone to send them."
                        return@runOnUiThread
                    }
                    groupShareProgress.clear()
                    val payloadId = nearbyTransport?.sendFile(currentEndpoint, uri, fileName)
                    if (payloadId != null) {
                        outgoingTransferId = "nearby:" + payloadId
                        outgoingProgress = 0f
                        outgoingTransferPaused = false
                        chatNotice = "Sending file " + (nearbyQueueCompleted + 1) + " of " + nearbyQueueTotal + ": " + fileName + "…"
                        return@runOnUiThread
                    }
                    val hyperPayloadId = nearbyServiceBinder?.sendHyperTransferTcpFile(currentEndpoint, uri, fileName)
                    if (hyperPayloadId != null) {
                        outgoingTransferId = "hyper:" + hyperPayloadId
                        outgoingProgress = 0f
                        chatNotice = "Preparing secure file " + (nearbyQueueCompleted + 1) + " of " + nearbyQueueTotal + ": " + fileName + "…"
                    } else {
                        chatNotice = "Could not start " + fileName + ". Reconnect to retry, or cancel the saved transfer."
                    }
                }
            }
        }
    }

    private fun completeNearbyQueuedFileAfterDelivery() {
        val deliveredUri = currentNearbyQueuedFile ?: return
        val deliveredName = activeOutgoingFileName
        val deliveredBytes = activeOutgoingFileBytes
        val previousCompleted = nearbyQueueCompleted
        currentNearbyQueuedFile = null
        nearbyQueueCompleted = previousCompleted + 1
        persistNearbyFileQueue { saved ->
            if (NearbyQueuePersistencePolicy.mayDeleteRecoveryArchive(saved)) {
                recordNearbyTransfer("Sent", deliveredName, deliveredBytes, "Complete")
                deleteGeneratedFolderArchive(deliveredUri)
                activeOutgoingFileName = "shared-file"
                activeOutgoingFileBytes = 0L
                if (nearbyQueueTotal > 0) startNextNearbyQueuedFile()
            } else {
                // Disk still contains the previous active item. Keep its source/archive and
                // restore the in-memory queue to match that durable recovery record.
                currentNearbyQueuedFile = deliveredUri
                nearbyQueueCompleted = previousCompleted
                chatNotice = "The recipient confirmed delivery, but NeaRer could not save queue progress. The source file was retained; do not resend until you review the transfer."
            }
        }
    }

    private fun persistNearbyFileQueue(onSaved: (Boolean) -> Unit = {}) {
        // Capture all mutable UI state before leaving the main thread.
        val items = JSONArray().apply {
            currentNearbyQueuedFile?.let { put(it.toString()) }
            pendingNearbyFileQueue.forEach { put(it.toString()) }
        }.toString()
        val total = nearbyQueueTotal
        val completed = nearbyQueueCompleted
        val peer = nearbyQueuePeerStableId
        val revision = ++nearbyQueuePersistenceRevision
        nearbyQueuePersistence.execute {
            val saved = try {
                getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
                    .putString("nearby_file_queue", items)
                    .putInt("nearby_file_queue_total", total)
                    .putInt("nearby_file_queue_completed", completed)
                    .putString("nearby_file_queue_peer", peer)
                    .commit()
            } catch (_: Exception) {
                false
            }
            runOnUiThread {
                // Do not let a callback from a destroyed Activity start another transfer.
                if (isFinishing || isDestroyed) return@runOnUiThread
                // A newer snapshot is already queued. Its callback owns the next state
                // transition; an older callback must not roll memory back over it.
                if (revision != nearbyQueuePersistenceRevision) return@runOnUiThread
                if (!saved) {
                    chatNotice = "NeaRer could not save the transfer queue. No next file will be sent; keep the source files and try again."
                }
                onSaved(NearbyQueuePersistencePolicy.mayProceed(saved, revision, nearbyQueuePersistenceRevision))
            }
        }
    }

    private fun restoreNearbyFileQueue() {
        if (nearbyQueueRestorePending) return
        nearbyQueueRestorePending = true
        lifecycleScope.launch {
            val snapshot = try {
                withContext(Dispatchers.IO) {
                    // Run restore behind any in-flight queue commits on the same FIFO executor.
                    nearbyQueuePersistence.submit<NearbyFileQueueRestoreSnapshot> {
                        android.os.Trace.beginSection("NeaRer.readSavedFileQueue")
                        try {
                            val prefs = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                            val items = JSONArray(prefs.getString("nearby_file_queue", "[]") ?: "[]")
                            val readableUris = mutableListOf<Uri>()
                            val inaccessible = mutableListOf<String>()
                            for (i in 0 until items.length()) {
                                val raw = items.optString(i)
                                if (raw.isBlank()) continue
                                val uri = Uri.parse(raw)
                                val readable = try {
                                    contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
                                } catch (_: Exception) {
                                    false
                                }
                                if (readable) readableUris.add(uri)
                                else inaccessible.add(uri.lastPathSegment ?: "selected file")
                            }
                            NearbyFileQueueRestoreSnapshot(
                                readableUris = readableUris,
                                inaccessibleNames = inaccessible,
                                completed = prefs.getInt("nearby_file_queue_completed", 0).coerceAtLeast(0),
                                savedTotal = prefs.getInt("nearby_file_queue_total", readableUris.size),
                                peerStableId = prefs.getString("nearby_file_queue_peer", null)
                            )
                        } finally {
                            android.os.Trace.endSection()
                        }
                    }.get()
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                pendingNearbyFileQueue.clear()
                currentNearbyQueuedFile = null
                nearbyQueueTotal = 0
                nearbyQueueCompleted = 0
                nearbyQueuePeerStableId = null
                nearbyQueueRestorePending = false
                chatNotice = "A saved transfer list could not be restored. Please select those files again."
                return@launch
            }
            pendingNearbyFileQueue.clear()
            snapshot.readableUris.forEach(pendingNearbyFileQueue::addLast)
            currentNearbyQueuedFile = null
            nearbyQueueCompleted = snapshot.completed
            nearbyQueueTotal = snapshot.savedTotal.coerceAtLeast(
                nearbyQueueCompleted + pendingNearbyFileQueue.size
            )
            nearbyQueuePeerStableId = snapshot.peerStableId
            nearbyQueueRestorePending = false

            if (snapshot.inaccessibleNames.isNotEmpty()) {
                nearbyQueueTotal = nearbyQueueCompleted + pendingNearbyFileQueue.size
                persistNearbyFileQueue()
                chatNotice = snapshot.inaccessibleNames.size.toString() + " saved file(s) are no longer accessible. " +
                    pendingNearbyFileQueue.size + " readable file(s) remain in the queue."
            } else if (pendingNearbyFileQueue.isNotEmpty()) {
                chatNotice = if (nearbyQueuePeerStableId.isNullOrBlank()) {
                    "An older saved transfer has no verified recipient. Cancel it and select the files again for safety."
                } else {
                    "A saved transfer is waiting. Reconnect to the same phone to continue."
                }
            }
        }
    }

    /** Sends a legacy Wi-Fi Direct multi-select basket one file at a time. */
    private fun startNextDirectQueuedFile() {
        if (outgoingTransferId != null || !chatReady) return
        if (isBlockedChatPeer(selectedMeshRecipientId ?: hybridConnectedStableId)) {
            chatNotice = "The file queue is paused because this person is blocked. Unblock them before resuming."
            return
        }
        val uri = directFileQueue.currentOrNext()
        if (uri == null) {
            val total = directFileQueue.total
            val completed = directFileQueue.completed
            directFileQueue.clear()
            if (total > 0) chatNotice = "Transfer job finished: " + completed + " of " + total + " files delivered and verified."
            return
        }
        // sendFile() resolves the display name and streams the file on the IO executor.
        // Avoid a duplicate ContentResolver query here on the main thread.
        chatNotice = "Sending file " + (directFileQueue.completed + 1) + " of " + directFileQueue.total + "…"
        sendFile(uri)
    }

    /** Advance only after the receiver confirms exact size and SHA-256. */
    private fun completeDirectQueuedFile(success: Boolean) {
        if (!directFileQueue.hasPending) return
        if (!success) {
            chatNotice = "The receiver could not verify this file. It remains queued; reconnect and retry."
            return
        }
        directFileQueue.completeCurrent()
        if (directFileQueue.hasPending) {
            startNextDirectQueuedFile()
        } else {
            val total = directFileQueue.total
            val completed = directFileQueue.completed
            directFileQueue.clear()
            chatNotice = "Transfer job finished: " + completed + " of " + total + " files delivered and verified."
        }
    }
    private fun sendFile(uri: Uri) {
        if (isBlockedChatPeer(hybridConnectedStableId ?: selectedMeshRecipientId)) {
            chatNotice = "This person is blocked. Unblock them before sending files."
            return
        }
        if (hybridConnected) {
            val endpoint = hybridConnectedEndpoint
            if (endpoint == null) {
                chatNotice = "The nearby connection is not ready. Reconnect and try again."
                return
            }
            if (outgoingTransferId != null) {
                chatNotice = "Finish or cancel the current file transfer first."
                return
            }
            var fileName = "shared-file"
            try {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0) fileName = cursor.getString(index) ?: fileName
                    }
                }
            } catch (_: Exception) { }
            val hyperPayloadId = nearbyServiceBinder?.sendHyperTransferTcpFile(endpoint, uri, fileName)
            if (hyperPayloadId != null) {
                outgoingTransferId = "hyper:$hyperPayloadId"
                outgoingProgress = 0f
                chatNotice = "Getting $fileName ready to send securely…"
                return
            }
            val payloadId = nearbyTransport?.sendFile(endpoint, uri, fileName)
            if (payloadId != null) {
                outgoingTransferId = "nearby:$payloadId"
                outgoingProgress = 0f
                chatNotice = "Getting $fileName ready to send…"
            }
            return
        }
        if (!chatReady) return
        if (outgoingTransferId != null) {
            chatNotice = "Finish or cancel the current file transfer first."
            return
        }
        val transferId = UUID.randomUUID().toString()
        outgoingTransferId = transferId
        outgoingProgress = 0f
        io.execute {
            var fileName = "shared-file"
            var fileSize = 0L
            try {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex >= 0) fileName = cursor.getString(nameIndex) ?: fileName
                        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) fileSize = cursor.getLong(sizeIndex)
                    }
                }
                val input = contentResolver.openInputStream(uri) ?: throw IllegalStateException("Cannot open selected file")
                input.use { stream ->
                    val id = transferId
                    val encodedName = Base64.getEncoder().encodeToString(fileName.toByteArray(Charsets.UTF_8))
                    if (!sendWireLine("FILE_START|$id|$encodedName|$fileSize")) throw IllegalStateException("Connection unavailable")
                    pendingDirectOutgoing[id] = DirectOutgoingTransfer(fileName, fileSize)
                    runOnUiThread { chatNotice = "Sending $fileName…" }
                    val buffer = ByteArray(12 * 1024)
                    val digest = MessageDigest.getInstance("SHA-256")
                    var sentBytes = 0L
                    directOutgoingSpeedMeter = TransferSpeedMeter()
                    outgoingRateBytesPerSecond = 0L
                    outgoingAverageRateBytesPerSecond = 0L
                    outgoingPeakRateBytesPerSecond = 0L
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        if (cancelledOutgoingTransfers.contains(id)) {
                            sendWireLine("FILE_CANCEL|$id")
                            throw IllegalStateException("Transfer cancelled")
                        }
                        sentBytes += count
                        val speedSnapshot = directOutgoingSpeedMeter.record(sentBytes, fileSize)
                        digest.update(buffer, 0, count)
                        val chunk = Base64.getEncoder().encodeToString(buffer.copyOf(count))
                        if (!sendWireLine("FILE_CHUNK|$id|0|$chunk")) throw IllegalStateException("Connection lost during transfer")
                        val fraction = if (fileSize > 0L) (sentBytes.toFloat() / fileSize.toFloat()).coerceIn(0f, 1f) else 0f
                        if (sentBytes % (256 * 1024) < count || fraction >= 1f) {
                            val progress = if (fileSize > 0L) " • ${(fraction * 100).toInt()}%" else " • ${sentBytes / 1024} KB"
                            runOnUiThread {
                                outgoingProgress = fraction
                                outgoingRateBytesPerSecond = speedSnapshot.recentBytesPerSecond.toLong().coerceAtLeast(0L)
                                outgoingAverageRateBytesPerSecond = speedSnapshot.averageBytesPerSecond.toLong().coerceAtLeast(0L)
                                outgoingPeakRateBytesPerSecond = speedSnapshot.peakWindowBytesPerSecond.toLong().coerceAtLeast(0L)
                                chatNotice = "Sending $fileName$progress"
                            }
                        }
                    }
                    if (cancelledOutgoingTransfers.contains(id)) {
                        sendWireLine("FILE_CANCEL|$id")
                        throw IllegalStateException("Transfer cancelled")
                    }
                    val hash = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!sendWireLine("FILE_END|$id|$hash")) throw IllegalStateException("Could not finish file transfer")
                    runOnUiThread { chatNotice = "Sending complete. Waiting for the other phone to confirm…" }
                }
            } catch (e: Exception) {
                pendingDirectOutgoing.remove(transferId)?.let { failed ->
                    runOnUiThread { recordNearbyTransfer("Sent", failed.fileName, failed.bytes, "Interrupted") }
                }
                runOnUiThread {
                    outgoingTransferId = null
                    outgoingProgress = 0f
                    chatNotice = "File transfer failed: ${e.message ?: "connection problem"}"
                }
            } finally {
                cancelledOutgoingTransfers.clear()
            }
        }
    }

    private fun startMessageReader(socket: Socket) {
        io.execute {
            try {
                socket.soTimeout = 0
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                while (!socket.isClosed) {
                    val line = reader.readLine() ?: break
                    if (line.length > 24 * 1024) throw IllegalStateException("NeaRer message frame exceeded the allowed size")
                    when {
                        line.startsWith("MSG|") -> {
                            if (!LegacySocketChatPolicy.mayAcceptSocketChatFrame()) {
                                runOnUiThread {
                                    chatNotice = "An unencrypted legacy chat packet was ignored. Reconnect through NeaRer Nearby Connections for private messaging."
                                }
                            }
                        }
                        line.startsWith("ACK|") -> {
                            // An unauthenticated socket ACK must never mark a message as delivered.
                            if (!LegacySocketChatPolicy.mayAcceptSocketChatFrame()) {
                                runOnUiThread {
                                    chatNotice = "An unverified legacy delivery receipt was ignored. Secure Nearby messaging is required."
                                }
                            }
                        }
                        line.startsWith("FILE_START|") -> {
                            val parts = line.split("|", limit = 4)
                            if (parts.size == 4) {
                                val id = parts[1]
                                val name = try { String(Base64.getDecoder().decode(parts[2]), Charsets.UTF_8) } catch (_: Exception) { "shared-file" }
                                val safeName = name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._ -]"), "_").take(100).ifBlank { "shared-file" }
                                val expected = parts[3].toLongOrNull()
                                val folder = File(filesDir, "received")
                                val folderReady = folder.exists() || folder.mkdirs()
                                if (expected == null || expected < 0L || !folderReady ||
                                    !ReceivedFileStoragePolicy.hasEnoughSpace(expected, folder.usableSpace)) {
                                    synchronized(writerLock) { peerWriter?.println("FILE_DONE|$id|ERROR") }
                                    runOnUiThread {
                                        chatNotice = when {
                                            expected == null || expected < 0L -> "The sender supplied invalid file details for $safeName."
                                            !folderReady -> "NeaRer could not prepare storage for $safeName."
                                            else -> "Not enough free storage to receive $safeName. Free up space and try again."
                                        }
                                    }
                                } else {
                                    val target = File(folder, "${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}-$safeName")
                                    try {
                                        incomingTransfers[id] = IncomingTransfer(safeName, expected, target, FileOutputStream(target))
                                        runOnUiThread {
                                            incomingTransferName = safeName
                                            incomingProgress = 0f
                                        }
                                    } catch (error: Exception) {
                                        target.delete()
                                        synchronized(writerLock) { peerWriter?.println("FILE_DONE|$id|ERROR") }
                                        runOnUiThread { chatNotice = "Could not create space for $safeName: ${error.localizedMessage ?: "storage error"}" }
                                    }
                                }
                            }
                        }
                        line.startsWith("FILE_CHUNK|") -> {
                            val parts = line.split("|", limit = 4)
                            if (parts.size == 4) {
                                val transfer = incomingTransfers[parts[1]]
                                if (transfer != null) {
                                    try {
                                        val bytes = Base64.getDecoder().decode(parts[3])
                                        val available = transfer.file.parentFile?.usableSpace ?: 0L
                                        if (!ReceivedFileStoragePolicy.hasEnoughSpace(bytes.size.toLong(), available)) {
                                            throw IllegalStateException("Not enough free storage to continue receiving this file.")
                                        }
                                        transfer.receivedBytes += bytes.size
                                        val speedSnapshot = directIncomingSpeedMeters
                                            .getOrPut(parts[1]) { TransferSpeedMeter() }
                                            .record(transfer.receivedBytes, transfer.expectedBytes)
                                        if (transfer.expectedBytes > 0L && transfer.receivedBytes > transfer.expectedBytes) {
                                            incomingTransfers.remove(parts[1])?.close()
                                            directIncomingSpeedMeters.remove(parts[1])
                                            transfer.file.delete()
                                            runOnUiThread {
                                                incomingTransferName = null
                                                incomingProgress = 0f
                                                chatNotice = "The received file was larger than its declared size. Transfer stopped."
                                            }
                                            synchronized(writerLock) { peerWriter?.println("FILE_DONE|${parts[1]}|ERROR") }
                                        } else {
                                            transfer.output.write(bytes)
                                            val fraction = if (transfer.expectedBytes > 0L) {
                                                (transfer.receivedBytes.toFloat() / transfer.expectedBytes.toFloat()).coerceIn(0f, 1f)
                                            } else 0f
                                            runOnUiThread {
                                                incomingProgress = fraction
                                                incomingRateBytesPerSecond = speedSnapshot.recentBytesPerSecond.toLong().coerceAtLeast(0L)
                                                incomingAverageRateBytesPerSecond = speedSnapshot.averageBytesPerSecond.toLong().coerceAtLeast(0L)
                                                incomingPeakRateBytesPerSecond = speedSnapshot.peakWindowBytesPerSecond.toLong().coerceAtLeast(0L)
                                                incomingTransferName = transfer.name
                                                chatNotice = if (transfer.expectedBytes > 0L) {
                                                    "Receiving ${transfer.name} • ${(fraction * 100).toInt()}%"
                                                } else {
                                                    "Receiving ${transfer.name} • ${transfer.receivedBytes / 1024} KB"
                                                }
                                            }
                                        }
                                    } catch (error: Exception) {
                                        val failed = incomingTransfers.remove(parts[1])
                                        failed?.close()
                                        failed?.file?.delete()
                                        synchronized(writerLock) { peerWriter?.println("FILE_DONE|${parts[1]}|ERROR") }
                                        runOnUiThread {
                                            incomingTransferName = null
                                            incomingProgress = 0f
                                            chatNotice = "Could not save ${transfer.name}: ${error.localizedMessage ?: "storage error"}. The incomplete file was discarded."
                                        }
                                    }
                                }
                            }
                        }
                        line.startsWith("FILE_END|") -> {
                            val parts = line.split("|", limit = 3)
                            if (parts.size >= 2) {
                                val id = parts[1]
                                val transfer = incomingTransfers.remove(id)
                                if (transfer != null) {
                                    transfer.close()
                                    val sizeMatches = transfer.expectedBytes <= 0L || transfer.receivedBytes == transfer.expectedBytes
                                    val hashMatches = parts.getOrNull(2)?.let { it.equals(sha256(transfer.file), ignoreCase = true) } ?: false
                                    if (sizeMatches && hashMatches) {
                                        runOnUiThread {
                                            incomingTransferName = null
                                            incomingProgress = 0f
                                            val catalogSaved = rememberReceivedFile(
                                                transfer.name, transfer.file, isNeaRerAppBundle(transfer.file)
                                            )
                                            recordNearbyTransfer("Received", transfer.name, transfer.receivedBytes, "Complete")
                                            chatNotice = if (catalogSaved) {
                                                "Received and verified: ${transfer.name}. Tap it below to open."
                                            } else {
                                                "Received ${transfer.name}, but its library details could not be saved."
                                            }
                                            ReceivedFileNotification.show(this@MainActivity, transfer.name, transfer.receivedBytes)
                                        }
                                        synchronized(writerLock) { peerWriter?.println("FILE_DONE|$id|OK") }
                                    } else {
                                        transfer.file.delete()
                                        synchronized(writerLock) { peerWriter?.println("FILE_DONE|$id|ERROR") }
                                        runOnUiThread {
                                            incomingTransferName = null
                                            incomingProgress = 0f
                                            chatNotice = "The received file failed its integrity check and was discarded."
                                        }
                                    }
                                }
                            }
                        }
                        line.startsWith("FILE_DONE|") -> {
                            val parts = line.split("|", limit = 3)
                            val ok = parts.getOrNull(2) == "OK"
                            val transferId = parts.getOrNull(1)
                            val completed = transferId?.let { pendingDirectOutgoing.remove(it) }
                            if (completed != null) {
                                runOnUiThread {
                                    recordNearbyTransfer("Sent", completed.fileName, completed.bytes, if (ok) "Complete" else "Not verified")
                                }
                            }
                            runOnUiThread {
                                if (!ok && transferId != null && outgoingTransferId == transferId) {
                                    cancelledOutgoingTransfers.add(transferId)
                                }
                                if (outgoingTransferId == transferId) {
                                    outgoingTransferId = null
                                    outgoingProgress = 0f
                                }
                                val completesDirectQueueItem = completed != null && outgoingTransferId == transferId && directFileQueue.hasPending
                                if (completesDirectQueueItem) completeDirectQueuedFile(ok)
                                else chatNotice = if (ok) "File delivered and verified by the nearby phone." else "The other phone could not verify the file."
                            }
                        }
                        line.startsWith("FILE_CANCEL|") -> {
                            val id = line.substringAfter("FILE_CANCEL|")
                            incomingTransfers.remove(id)?.let { transfer ->
                                transfer.close()
                                transfer.file.delete()
                            }
                            runOnUiThread {
                                incomingTransferName = null
                                incomingProgress = 0f
                                chatNotice = "The other phone cancelled the file transfer."
                            }
                        }
                        line.startsWith("COMMUNITY|") -> {
                            // Legacy Wi-Fi Direct community/game packets are unauthenticated.
                            runOnUiThread {
                                communityNotice = "An unverified legacy community/game packet was ignored. Reconnect through encrypted Nearby Connections."
                            }
                        }
                        line == "PING" -> synchronized(writerLock) { peerWriter?.println("PONG") }
                    }
                }
            } catch (_: Exception) {
                // Socket closure is handled below; no message body is logged.
            } finally {
                incomingTransfers.values.forEach {
                    it.close()
                    it.file.delete()
                }
                incomingTransfers.clear()
                runOnUiThread {
                    val wasReady = chatReady
                    closePeerTransport()
                    if (wasReady) {
                        activeGame = activeGame?.let { it.copy(ready = false) }
                        incomingGameInvite = null
                        chatNotice = if (activeGame != null) "Connection paused. Reconnect to resume your Ludo match." else "The nearby connection ended. Reconnect to continue chatting."
                        if (activeGame != null) communityNotice = "Ludo paused — reconnect to your opponent to resume."
                        connectionMessage = "Connection ended"
                    }
                }
            }
        }
    }

    companion object {
        private const val REQUEST_DISCOVERY_PERMISSION = 410
    }
}

@OptIn(
    androidx.media3.common.util.UnstableApi::class,
    androidx.media3.common.util.ExperimentalApi::class
)
@androidx.compose.runtime.Composable
private fun NeaRerHome(
    status: String,
    scanning: Boolean,
    devices: List<WifiP2pDevice>,
    connectingAddress: String?,
    connectedDeviceName: String?,
    connectionMessage: String,
    incomingRequesterName: String?,
    approvalMessage: String,
    pairingCode: String?,
    chatReady: Boolean,
    usingNearbyConnections: Boolean,
    meshRecipients: List<MeshRecipient>,
    selectedMeshRecipientId: String?,
    onSelectMeshRecipient: (String?) -> Unit,
    connectedPeerStableId: String?,
    profileAbout: String,
    profileVisibility: ChatPrivacyPolicy.ProfileVisibility,
    onSaveProfileAbout: (String) -> Boolean,
    onSaveProfileVisibility: (ChatPrivacyPolicy.ProfileVisibility) -> Boolean,
    messages: List<ChatMessage>,
    chatNotice: String,
    incomingRateBytesPerSecond: Long,
    incomingAverageRateBytesPerSecond: Long,
    incomingPeakRateBytesPerSecond: Long,
    outgoingRateBytesPerSecond: Long,
    outgoingAverageRateBytesPerSecond: Long,
    outgoingPeakRateBytesPerSecond: Long,
    receivedFiles: List<ReceivedFile>,
    sentMedia: List<SentMediaEntry>,
    onOpenSentMedia: (SentMediaEntry) -> Unit,
    externalShareUris: List<Uri>,
    onExternalShareConsumed: () -> Unit,
    transferHistory: List<NearbyTransferRecord>,
    onSendMessage: (String, ChatMessage?) -> Unit,
    activityResumed: Boolean,
    connectionEpoch: Int,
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
    groups: List<CommunityGroup>,
    groupMessages: List<CommunityChatMessage>,
    communityTools: List<CommunityGroupTool>,
    pendingCommunityInvites: List<PendingCommunityInvite>,
    selectedGroupCode: String?,
    communityNotice: String,
    incomingGameInvite: GameInvite?,
    activeGame: LudoNetworkMatch?,
    gameChatMessages: List<String>,
    onCreateGroup: (String) -> Unit,
    onJoinGroup: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onSendGroupMessage: (String) -> Unit,
    onMarkGroupRead: (String) -> Unit,
    onBroadcast: (String) -> Unit,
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
    onGameInvite: () -> Unit,
    onAcceptGameInvite: () -> Unit,
    onRejectGameInvite: () -> Unit,
    onGameMove: (String, Int) -> Unit,
    onGameChat: (String) -> Unit,
    onGameRematch: () -> Unit,
    onEndGame: () -> Unit,
    onSendFiles: (List<Uri>) -> Unit,
    onSendFolder: (Uri) -> Unit,
    connectedNearbyPeers: Map<String, String>,
    groupShareProgress: List<SharePeerProgress>,
    onChooseGroupFiles: (List<String>) -> Unit,
    onPauseGroupTransfer: (String) -> Unit,
    onResumeGroupTransfer: (String) -> Unit,
    onClearGroupShareSelection: () -> Unit,
    onCancelTransfer: () -> Unit,
    outgoingTransferId: String?,
    outgoingProgress: Float,
    outgoingTransferPaused: Boolean,
    canPauseOutgoingTransfer: Boolean,
    canResumeOutgoingTransfer: Boolean,
    activeOutgoingFileName: String,
    onPauseOutgoingTransfer: () -> Unit,
    onResumeOutgoingTransfer: () -> Unit,
    incomingTransferName: String?,
    incomingProgress: Float,
    onOpenFile: (ReceivedFile) -> Unit,
    onForwardReceivedFile: (ReceivedFile) -> Unit,
    onSaveReceivedFile: (ReceivedFile) -> Unit,
    onInstallAppBundle: (ReceivedFile) -> Unit,
    onDisconnect: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    hybridPeers: Map<String, String>,
    recentlySeenPeers: Map<String, NearbyPerson>,
    displayName: String,
    profileAvatarId: String,
    profilePhotoPath: String?,
    onSaveProfile: (String, String, Uri?, Boolean) -> Unit,
    nearbyIdentityId: String,
    ultraSpeedMode: Boolean,
    ultraSpeedRestartRequired: Boolean,
    onUltraSpeedModeChange: (Boolean) -> Unit,
    onSaveDisplayName: (String) -> Unit,
    meshRelayEnabled: Boolean,
    onMeshRelayChange: (Boolean) -> Unit,
    onHybridConnect: (String) -> Unit,
    onFindNearby: () -> Unit,
    onStopSearch: () -> Unit,
    onConnect: (WifiP2pDevice) -> Unit
) {
    val context = LocalContext.current
    fun formatLiveRate(bytesPerSecond: Long): String {
        val rate = bytesPerSecond.coerceAtLeast(0L)
        return when {
            rate >= 1_000_000L -> String.format(java.util.Locale.US, "%.1f MB/s", rate / 1_000_000.0)
            rate >= 1_000L -> String.format(java.util.Locale.US, "%.0f KB/s", rate / 1_000.0)
            else -> "0 KB/s"
        }
    }
    // The folder browser is a secondary Share feature. Defer its preference
    // file access until the user opens Share Hub, not during initial Chats composition.
    val folderPreferences = remember(context) {
        lazy(LazyThreadSafetyMode.NONE) {
            context.getSharedPreferences("nearer_folder_browser", Context.MODE_PRIVATE)
        }
    }
    var phoneFolderTreeUri by remember(context) { mutableStateOf<Uri?>(null) }
    var hasSavedPhoneFolder by remember(context) { mutableStateOf(false) }
    var folderPreferencesLoaded by remember(context) { mutableStateOf(false) }
    var showPhoneFolderBrowser by remember { mutableStateOf(false) }
    var phoneFolderNotice by remember { mutableStateOf("") }
    val phoneFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri == null) {
            phoneFolderNotice = "No folder was selected."
        } else {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                // Keep only the folder grant the user most recently selected.
                // Acquire the new grant first so a failed selection never removes
                // the previous working folder permission.
                phoneFolderTreeUri?.takeIf { it != uri }?.let { previousUri ->
                    runCatching {
                        context.contentResolver.releasePersistableUriPermission(
                            previousUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                }
                phoneFolderTreeUri = uri
                hasSavedPhoneFolder = true
                folderPreferences.value.edit().putString("tree_uri", uri.toString()).apply()
                phoneFolderNotice = "Folder access saved. Choose the files you want to send."
                showPhoneFolderBrowser = true
            } catch (_: SecurityException) {
                phoneFolderNotice = "Android could not keep access to that folder. Please choose it again."
            }
        }
    }
    val openPhoneFolderBrowser = {
        if (!folderPreferencesLoaded) {
            phoneFolderNotice = "Loading saved folder access. Please try again in a moment."
        } else if (hasSavedPhoneFolder) {
            showPhoneFolderBrowser = true
        } else {
            phoneFolderTreeUri = null
            hasSavedPhoneFolder = false
            folderPreferences.value.edit().remove("tree_uri").apply()
            phoneFolderPicker.launch(null)
        }
    }
    if (showPhoneFolderBrowser && phoneFolderTreeUri != null) {
        PhoneFolderBrowser(
            treeUri = phoneFolderTreeUri!!,
            onSelectFiles = { uris ->
                if (!chatReady && !usingNearbyConnections) {
                    phoneFolderNotice = "${uris.size} file(s) selected. Connect to a nearby person first; these files were not queued."
                } else {
                    onSendFiles(uris)
                    phoneFolderNotice = "${uris.size} file(s) handed to NeaRer. The transfer queue will confirm whether they can be sent."
                }
            },
            onClose = { showPhoneFolderBrowser = false }
        )
    }
    var draft by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(NeaRerNavigation.defaultDestinationId.replaceFirstChar { it.uppercase() }) }
    var shareSection by remember { mutableStateOf("Hub") }
    var requestedShareCategory by remember { mutableStateOf(FileCentreCategory.ALL_FILES) }
    LaunchedEffect(selectedTab, shareSection, context) {
        if (selectedTab == "Share" && shareSection == "Hub" && !folderPreferencesLoaded) {
            val restoredFolder = withContext(Dispatchers.IO) {
                runCatching {
                    val savedTreeUri = folderPreferences.value.getString("tree_uri", null)?.let(Uri::parse)
                    val permissionStillValid = savedTreeUri?.let { savedUri ->
                        context.contentResolver.persistedUriPermissions.any {
                            it.uri == savedUri && it.isReadPermission
                        }
                    } == true
                    savedTreeUri to permissionStillValid
                }.getOrDefault(null to false)
            }
            phoneFolderTreeUri = restoredFolder.first
            hasSavedPhoneFolder = restoredFolder.second
            folderPreferencesLoaded = true
        }
    }
    BackHandler(enabled = selectedTab == "Share" && (shareSection == "Received" || shareSection == "History")) { shareSection = "Hub" }
    BackHandler(enabled = selectedTab == "Fast Share" || selectedTab == "Wallet" || selectedTab == "Studio" || selectedTab == "Academy" || selectedTab == "Library" || selectedTab == "Business Center" || selectedTab == "Movies" || selectedTab == "File Hub") { selectedTab = "More" }
    var selectedConversationKey by remember { mutableStateOf<String?>(null) }
    var showRoyalLudo by remember { mutableStateOf(false) }
    BackHandler(enabled = showRoyalLudo) { showRoyalLudo = false }
    val chatAttachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) onSendFiles(uris)
    }
    LaunchedEffect(externalShareUris) { if (externalShareUris.isNotEmpty()) { selectedTab = "Share"; shareSection = "Files" } }
    var showWifiDirectFallback by remember { mutableStateOf(false) }
    var nameDraft by remember(displayName) { mutableStateOf(displayName) }
    var showProfileEditor by remember { mutableStateOf(false) }
    val fastShare = remember(context) { FastShareController(context) }
    LaunchedEffect(selectedTab) {
        if (selectedTab == "Share") fastShare.loadHistoryIfNeeded()
    }
    LaunchedEffect(selectedTab, shareSection) {
        if (selectedTab != "Share" || shareSection != "Files") onClearGroupShareSelection()
    }
    val appCatalog = remember(context) { AppShareCatalog(context) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var shareableApps by remember { mutableStateOf<List<ShareableApp>>(emptyList()) }
    var appsLoading by remember { mutableStateOf(false) }
    var appNotice by remember { mutableStateOf("Load installed apps to prepare a verified APK package.") }
    var pendingAppShare by remember { mutableStateOf<AppShareArchiveInfo?>(null) }
    var validatingAppPath by remember { mutableStateOf<String?>(null) }
    var openSendSession by remember { mutableStateOf<OpenSendSession?>(null) }
    var openSendNotice by remember { mutableStateOf("Choose files to create a temporary local Wi-Fi download page.") }
    var openSendManager by remember { mutableStateOf<OpenSendSessionManager?>(null) }
    var openSendPermissionPending by remember { mutableStateOf(false) }

    val openSendPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            openSendNotice = "Preparing " + uris.size + " file(s) for local sharing…"
            Thread {
                val staged = runCatching {
                    val folder = File(context.cacheDir, "opensend/" + UUID.randomUUID()).apply {
                        if (!mkdirs()) throw IllegalStateException("Could not prepare OpenSend files.")
                    }
                    uris.mapIndexed { index, uri ->
                        val originalName = context.contentResolver.query(
                            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        } ?: ("shared-file-" + (index + 1))
                        val safeName = TransferFileNamePolicy.safeName(originalName)
                        val destination = File(folder, safeName)
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            destination.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                        } ?: throw IllegalStateException("Could not read " + safeName + ".")
                        OpenSendFile(
                            displayName = safeName,
                            file = destination,
                            mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
                        )
                    }
                }
                mainHandler.post {
                    staged.onSuccess { files ->
                        openSendManager?.close()
                        val manager = OpenSendSessionManager(context)
                        openSendManager = manager
                        manager.start(
                            files = files,
                            onReady = { session ->
                                openSendSession = session
                                openSendNotice = "OpenSend is ready. Give the receiver the Wi-Fi details and browser link."
                            },
                            onFailure = { message ->
                                openSendSession = null
                                openSendNotice = message
                                manager.close()
                            }
                        )
                    }.onFailure { error ->
                        openSendNotice = error.localizedMessage ?: "Could not prepare OpenSend files."
                    }
                }
            }.apply { isDaemon = true; start() }
        }
    }
    val openSendPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val shouldPick = openSendPermissionPending
        openSendPermissionPending = false
        if (granted && shouldPick) openSendPicker.launch(arrayOf("*/*"))
        else if (!granted) openSendNotice = "Android's nearby Wi-Fi permission is required to start OpenSend."
    }
    val pickOpenSendFiles: () -> Unit = {
        val permission = NearbyPermissionPolicy.discoveryPermission(Build.VERSION.SDK_INT)
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            openSendPicker.launch(arrayOf("*/*"))
        } else {
            openSendPermissionPending = true
            openSendPermissionLauncher.launch(permission)
        }
    }
    val loadShareableApps: () -> Unit = {
        if (!appsLoading) {
            appsLoading = true
            appNotice = "Scanning apps that Android allows NeaRer to see…"
            Thread {
                val result = runCatching { appCatalog.listApps(includeSystemApps = false) }
                mainHandler.post {
                    appsLoading = false
                    result.onSuccess { apps ->
                        shareableApps = apps
                        appNotice = if (apps.isEmpty()) "No shareable installed apps were found. Android package visibility may be restricted." else apps.size.toString() + " installed app(s) are ready to share."
                    }.onFailure { error ->
                        appNotice = error.localizedMessage ?: "Could not read the installed-app catalogue."
                    }
                }
            }.apply { isDaemon = true; start() }
        }
    }
    val shareAppsNearby: (List<String>) -> Unit = { packageNames ->
        val selectedApps = shareableApps.filter { it.packageName in packageNames }
        Thread {
            val result = runCatching {
                selectedApps.map { app ->
                    val prepared = appCatalog.preparePackage(app)
                    AppShareArchive(context).create(prepared)
                }.map { file ->
                    androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", file)
                }
            }
            mainHandler.post {
                result.onSuccess { uris ->
                    if (uris.isNotEmpty()) {
                        onSendFiles(uris)
                        appNotice = "Verified app archive(s) queued for the connected NeaRer phone."
                    }
                }.onFailure { error ->
                    appNotice = error.localizedMessage ?: "Could not prepare the selected app package(s)."
                }
            }
        }.apply { isDaemon = true; start() }
    }
    val shareAppsToAnyPhone: (List<String>) -> Unit = { packageNames ->
        val selectedApps = shareableApps.filter { it.packageName in packageNames }
        Thread {
            val result = runCatching {
                selectedApps.map { app -> AppShareArchive(context).create(appCatalog.preparePackage(app)) }
                    .map { file -> androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", file) }
            }
            mainHandler.post {
                result.onSuccess { uris ->
                    if (uris.isNotEmpty()) {
                        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                            type = "application/vnd.nearer.appshare"
                            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                            clipData = ClipData.newUri(context.contentResolver, "NeaRer app packages", uris.first()).apply {
                                uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                            }
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share app packages"))
                        appNotice = "App package archive(s) prepared. The receiving Android phone needs NeaRer to verify and install them."
                    }
                }.onFailure { error ->
                    appNotice = error.localizedMessage ?: "Could not prepare the selected app package(s)."
                }
            }
        }.apply { isDaemon = true; start() }
    }
    val installPendingApp: () -> Unit = {
        val app = pendingAppShare
        if (app != null) {
            try {
                if (!AppShareInstaller.canRequestInstall(context)) {
                    context.startActivity(Intent(
                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + context.packageName)
                    ))
                    appNotice = "Allow NeaRer to install apps in Android settings, then return here."
                } else {
                    AppShareInstaller.stageAndCommit(context, app)
                    appNotice = "Android has received the verified package. Follow its installation confirmation."
                }
            } catch (error: Exception) {
                appNotice = error.localizedMessage ?: "Android could not prepare this installation."
            }
        }
    }
    val incomingAppArchive = receivedFiles.firstOrNull { it.displayName.endsWith(".nearerapp", ignoreCase = true) }
    LaunchedEffect(incomingAppArchive?.file?.absolutePath) {
        val candidate = incomingAppArchive
        if (candidate != null && validatingAppPath != candidate.file.absolutePath && pendingAppShare == null) {
            validatingAppPath = candidate.file.absolutePath
            appNotice = "Verifying received app package…"
            Thread {
                val result = runCatching { AppShareArchive(context).validateAndExtract(candidate.file) }
                mainHandler.post {
                    result.onSuccess { verified ->
                        pendingAppShare = verified
                        appNotice = "Verified " + verified.label + ". Review it before asking Android to install."
                    }.onFailure { error ->
                        candidate.file.delete()
                        appNotice = "Received app package rejected: " + (error.localizedMessage ?: "verification failed")
                    }
                }
            }.apply { isDaemon = true; start() }
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { openSendManager?.close() }
    }
    val unifiedTransferHistory = remember(transferHistory, fastShare.history) {
        (transferHistory.map { UnifiedTransferHistoryEntry(it.direction, it.fileName, it.bytes, it.status, it.timestamp, "Nearby") } +
            fastShare.history.map { UnifiedTransferHistoryEntry(it.direction, it.fileName, it.bytesTransferred, it.result, it.timestampMillis, "Fast Share") })
            .sortedByDescending { it.timestamp }
    }
    val shareHistoryItems = remember(unifiedTransferHistory) {
        unifiedTransferHistory.map { entry ->
            val normalizedDirection = when (entry.direction.trim().lowercase()) {
                "received", "receive", "incoming", "inbound", "download", "downloaded" -> "Received"
                else -> "Sent"
            }
            ShareTransferHistoryItem(
                direction = normalizedDirection,
                fileName = entry.fileName,
                sizeLabel = AndroidFileCatalog.formatSize(entry.bytes),
                result = entry.result,
                timeLabel = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
                    .format(java.util.Date(entry.timestamp)),
                source = entry.source
            )
        }
    }
    var pendingFastShareUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val fastSharePermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val allowed = grants.values.all { it }
        val pending = pendingFastShareUris
        pendingFastShareUris = emptyList()
        if (allowed && pending.isNotEmpty()) fastShare.start(pending)
        else if (!allowed) android.widget.Toast.makeText(context, "Nearby Wi-Fi permission is needed for Fast Share.", android.widget.Toast.LENGTH_LONG).show()
    }
    val fastSharePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            val permission = NearbyPermissionPolicy.discoveryPermission(Build.VERSION.SDK_INT)
            if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) fastShare.start(uris)
            else {
                pendingFastShareUris = uris
                fastSharePermissionLauncher.launch(arrayOf(permission))
            }
        }
    }
    androidx.compose.runtime.DisposableEffect(fastShare) {
        onDispose { fastShare.stop() }
    }
    val searchMotion = rememberInfiniteTransition(label = "nearby-search")
    val orbitRotation by searchMotion.animateFloat(0f, 360f, infiniteRepeatable(tween(5200, easing = FastOutSlowInEasing)), label = "orbit")
    val pulse by searchMotion.animateFloat(0.72f, 1f, infiniteRepeatable(tween(1050), RepeatMode.Reverse), label = "pulse")
    // Native Android sharing allows Bluetooth/Quick Share recipients without NeaRer.
    val anyPhonePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = context.contentResolver.getType(uri) ?: "*/*"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newUri(context.contentResolver, "File to share", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Send file to another phone"))
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, "Could not open sharing. Please try again.", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    val anyPhoneMultiplePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            try {
                val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                    val first = uris.first()
                    clipData = ClipData.newUri(context.contentResolver, "Files to share", first).apply {
                        uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                    }
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Send files to another phone"))
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, "Could not open multi-file sharing. Please try again.", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    if (showRoyalLudo) {
        com.nearer.app.games.ludo.LudoGameScreen(
            playerName = displayName,
            onExit = { showRoyalLudo = false },
            roomStatus = "Royal Double Dice is playable offline against computer opponents. Classic Ludo below remains available for nearby multiplayer."
        )
        return
    }
    Surface(modifier = Modifier.fillMaxSize(), color = Midnight) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().then(if (selectedTab == "Chats" || selectedTab == "Share" || selectedTab == "Share Hub" || selectedTab == "Studio" || selectedTab == "Academy" || selectedTab == "Library" || selectedTab == "Business Center" || selectedTab == "Movies" || selectedTab == "File Hub") Modifier else Modifier.verticalScroll(rememberScrollState())).padding(horizontal = if (selectedTab == "Chats") 8.dp else 20.dp, vertical = if (selectedTab == "Chats") 8.dp else 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            if (selectedTab != "Chats") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Nea", color = White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
                            Text("R", color = Gold, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
                            Text("er", color = White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
                        }
                        Text("NeaRer You, NeaRer Everything", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.35.sp)
                    }
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.nearer_logo),
                        contentDescription = "NeaRer logo",
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                    )
                }
            }

            // Keep the live transfer meter visible when the user navigates away
            // from Chats to the file centre, People, Games or another section.
            if (selectedTab != "Chats" && (outgoingTransferId != null || incomingTransferName != null)) {
                Surface(
                    modifier = Modifier.fillMaxWidth().animateContentSize(),
                    shape = RoundedCornerShape(16.dp),
                    color = Panel
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("LIVE FILE SPEED", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        if (outgoingTransferId != null) {
                            Text("Sending • NOW  ${formatLiveRate(outgoingRateBytesPerSecond)}", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("AVG  ${formatLiveRate(outgoingAverageRateBytesPerSecond)}   •   PEAK  ${formatLiveRate(outgoingPeakRateBytesPerSecond)}", color = Muted, fontSize = 11.sp)
                            LinearProgressIndicator(
                                progress = { outgoingProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = Gold,
                                trackColor = Midnight
                            )
                            Button(
                                onClick = onCancelTransfer,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF633D4B), contentColor = White)
                            ) { Text("Cancel transfer") }
                        }
                        incomingTransferName?.let { name ->
                            Text("Receiving $name • NOW  ${formatLiveRate(incomingRateBytesPerSecond)}", color = Mint, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("AVG  ${formatLiveRate(incomingAverageRateBytesPerSecond)}   •   PEAK  ${formatLiveRate(incomingPeakRateBytesPerSecond)}", color = Muted, fontSize = 11.sp)
                            LinearProgressIndicator(
                                progress = { incomingProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = Mint,
                                trackColor = Midnight
                            )
                        }
                    }
                }
            }

            if (selectedTab == "Fast Share") {
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Panel) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("STAY CLOSE, EVEN OFFLINE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text("Stay close. Share freely.", color = White, fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(R.drawable.nearer_logo),
                                contentDescription = "NeaRer logo",
                                modifier = Modifier.size(48.dp)
                            )
                        }
                        Text("Find people around you, chat and share files — without mobile data.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                        Button(
                            onClick = { selectedTab = "Nearby"; onFindNearby() },
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                        ) { Text(if (scanning) "Refreshing nearby…" else "Refresh nearby people", fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = { selectedTab = "Share" },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD12D), contentColor = Midnight)
                        ) { Text("Open files on this phone", fontWeight = FontWeight.Bold) }
                        Text(
                            if (chatReady) "Choose photos, videos, music or documents. You can browse the phone at any time."
                            else "Browse your phone now; connect to a nearby NeaRer user when you are ready to send.",
                            color = Muted, fontSize = 11.sp, lineHeight = 16.sp
                        )
                        Button(
                            onClick = { fastSharePicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                        ) { Text("Send big files with Fast Share", fontWeight = FontWeight.Bold) }
                        Text("Send a large video to a phone without NeaRer using a temporary local Wi-Fi connection. No mobile data.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                        Text(fastShare.status, color = if (fastShare.details != null) Mint else Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        if (fastShare.details != null) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("LET OTHER PHONES SEND TO YOU", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(if (fastShare.allowUploads) "On · connected devices can send files to this phone" else "Off · downloads only until you turn this on", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                                }
                                androidx.compose.material3.Switch(checked = fastShare.allowUploads, onCheckedChange = fastShare::setUploadsAllowed)
                            }
                        }
                        if (fastShare.activeTransfers.isNotEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().background(Midnight, RoundedCornerShape(16.dp)).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("FILES MOVING · ${fastShare.activeTransfers.count { !it.isQueued }} active · ${fastShare.activeTransfers.count { it.isQueued }} waiting", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                fastShare.activeTransfers.forEach { transfer ->
                                    val percent = if (transfer.totalBytes > 0L) ((transfer.bytesSent.toDouble() / transfer.totalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100) else -1
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(transfer.fileName, color = White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                if (transfer.isQueued) "Waiting for a transfer slot…"
                                                else if (percent >= 0) "${if (transfer.isReceiving) "Receiving" else "Sending"} ${formatTransferBytes(transfer.bytesSent)} / ${formatTransferBytes(transfer.totalBytes)} · $percent%"
                                                else "${if (transfer.isReceiving) "Receiving" else "Sending"} ${formatTransferBytes(transfer.bytesSent)} · size unknown",
                                                color = Muted, fontSize = 10.sp
                                            )
                                            Text("${formatTransferBytes(transfer.bytesPerSecond)}/s", color = Mint, fontSize = 10.sp)
                                        }
                                        if (percent >= 0 && !transfer.isQueued) {
                                            androidx.compose.material3.LinearProgressIndicator(
                                                progress = { percent / 100f },
                                                modifier = Modifier.fillMaxWidth().height(5.dp),
                                                color = Gold,
                                                trackColor = Panel
                                            )
                                        } else {
                                            androidx.compose.material3.LinearProgressIndicator(
                                                modifier = Modifier.fillMaxWidth().height(5.dp),
                                                color = Mint,
                                                trackColor = Panel
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (unifiedTransferHistory.isNotEmpty()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("RECENT FILE SHARES", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text("Clear Fast Share", color = Muted, fontSize = 10.sp, modifier = Modifier.clickable { fastShare.clearHistory() })
                            }
                            unifiedTransferHistory.take(8).forEach { entry ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${entry.source} · ${entry.direction} · ${entry.fileName}", color = White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${formatTransferBytes(entry.bytes)} · ${entry.result}", color = Muted, fontSize = 10.sp)
                                    }
                                    Text(java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(entry.timestamp)), color = Muted, fontSize = 10.sp)
                                }
                            }
                        }
                        fastShare.details?.let { share ->
                            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = Midnight) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Text("CONNECT ANOTHER PHONE OR COMPUTER", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text("1. On the receiving phone or computer, join this Wi-Fi network:", color = Muted, fontSize = 12.sp)
                                    Text(share.ssid, color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    Text("Password: ${share.password}", color = White, fontSize = 14.sp)
                                    Text("2. Open a web browser on that device and visit:", color = Muted, fontSize = 12.sp)
                                    Text(share.url, color = Mint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Text("3. Choose the files to download. Keep NeaRer open and stay connected until they finish.", color = Muted, fontSize = 12.sp)
                                    Text("4. To send files back to this phone, first turn on Allow incoming uploads in NeaRer. It is off by default.", color = Muted, fontSize = 12.sp)
                                    Button(onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("NeaRer Fast Share link", share.url))
                                        android.widget.Toast.makeText(context, "Download link copied.", android.widget.Toast.LENGTH_SHORT).show()
                                    }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)) {
                                        Text("Copy download link")
                                    }
                                    Button(onClick = { fastShare.stop() }, modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF633D4B), contentColor = White)) {
                                        Text("Stop Fast Share")
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = { anyPhonePicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)
                        ) { Text("Send to any phone • no NeaRer needed", fontWeight = FontWeight.Bold) }
                        Text("Choose a file, then select Bluetooth or Quick Share. The receiving phone does not need NeaRer.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                        Button(
                            onClick = { anyPhoneMultiplePicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)
                        ) { Text("Send multiple files to any phone", fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = {
                                try {
                                    val shareFolder = java.io.File(context.cacheDir, "nearer-share").apply { mkdirs() }
                                    val apkCopy = java.io.File(shareFolder, "NeaRer.apk")
                                    java.io.File(context.applicationInfo.sourceDir).copyTo(apkCopy, overwrite = true)
                                    val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.files", apkCopy)
                                    val apkIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/vnd.android.package-archive"
                                        putExtra(Intent.EXTRA_STREAM, apkUri)
                                        clipData = ClipData.newUri(context.contentResolver, "NeaRer APK", apkUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(apkIntent, "Share NeaRer APK"))
                                } catch (_: Exception) {
                                    android.widget.Toast.makeText(context, "Could not prepare the NeaRer APK to share.", android.widget.Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)
                        ) { Text("Share NeaRer app (APK)", fontWeight = FontWeight.Bold) }
                    }
                }
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Panel) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("THE NAME PEOPLE NEAR YOU WILL SEE", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it.take(24) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("Choose a name people will see", color = Muted) },
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = { onSaveDisplayName(nameDraft) },
                            enabled = nameDraft.trim().isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)
                        ) { Text("Save my nearby name") }
                        androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Midnight))
                        Text("YOUR NEARER ID", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("NR-$nearbyIdentityId", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Text("This is your public nearby identity. Share it so people can recognise the right NeaRer profile.", color = Muted, fontSize = 12.sp)
                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("NeaRer ID", "NR-$nearbyIdentityId"))
                                android.widget.Toast.makeText(context, "NeaRer ID copied", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)
                        ) { Text("Copy my NeaRer ID") }
                    }
                }
            }

            if (selectedTab == "Home") {
                NeaRerHomeScreen(
                    displayName = displayName,
                    onOpen = { destination -> selectedTab = destination }
                )
            }

            if (selectedTab == "People") {
                PeopleScreen(
                    meshRecipients = meshRecipients,
                    hybridPeers = hybridPeers,
                    scanning = scanning,
                    onSelectMeshRecipient = onSelectMeshRecipient,
                    onOpenChat = { selectedTab = "Chats" },
                    onFindNearby = onFindNearby,
                    onConnectNearby = onHybridConnect
                )
            }

            if (selectedTab == "Share") {
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Panel) {
                    Row(modifier = Modifier.padding(5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Hub" to "Home", "Files" to "Choose files").forEach { option ->
                            val active = shareSection == option.first || (option.first == "Hub" && shareSection in setOf("Received", "History"))
                            Surface(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(13.dp)).clickable { shareSection = option.first },
                                color = if (active) Mint.copy(alpha = 0.18f) else Panel,
                                shape = RoundedCornerShape(13.dp)
                            ) {
                                Column(modifier = Modifier.padding(vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(option.second, color = if (active) White else Muted, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
                if (shareSection == "Received") {
                    NeaRerReceivedFilesScreen(
                        files = receivedFiles.toList(),
                        onBack = { shareSection = "Hub" },
                        onOpenFile = onOpenFile
                    )
                }
                if (shareSection == "History") {
                    NeaRerTransferHistoryScreen(
                        transfers = shareHistoryItems,
                        onBack = { shareSection = "Hub" }
                    )
                }
                if (shareSection == "Files") {
                    FileCentreScreen(
                        connected = chatReady || usingNearbyConnections,
                        initialCategory = requestedShareCategory,
                        onSendFiles = onSendFiles,
                        onFindNearby = { selectedTab = "Nearby"; onFindNearby() },
                        externalShareUris = externalShareUris,
                        onExternalShareConsumed = onExternalShareConsumed,
                        activeTransferName = if (outgoingTransferId != null && outgoingTransferId?.startsWith("group:") != true) activeOutgoingFileName else if (outgoingTransferId == null) incomingTransferName.orEmpty() else "",
                        transferProgress = if (outgoingTransferId != null) outgoingProgress else incomingProgress,
                        transferStatus = chatNotice,
                        transferIsIncoming = outgoingTransferId == null,
                        transferPaused = outgoingTransferPaused,
                        canPauseTransfer = canPauseOutgoingTransfer,
                        canResumeTransfer = canResumeOutgoingTransfer,
                        onPauseTransfer = onPauseOutgoingTransfer,
                        onResumeTransfer = onResumeOutgoingTransfer,
                        groupProgress = groupShareProgress,
                        onPauseGroupTransfer = onPauseGroupTransfer,
                        onResumeGroupTransfer = onResumeGroupTransfer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (selectedTab == "Nearby") {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), color = Panel) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("NEARBY PHONES", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Find a phone to share with.", color = White, fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Your phone shows the name you chose while it looks for other NeaRer phones. NeaRer uses nearby Bluetooth and Wi-Fi to find them. You do not need internet or mobile data.",
                        color = Muted, fontSize = 14.sp, lineHeight = 21.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ShareConnectionRadar(
                            scanning = scanning,
                            connected = chatReady,
                            modifier = Modifier.size(124.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                when {
                                    chatReady -> "You're connected"
                                    scanning -> "Looking for nearby phones…"
                                    else -> "Ready to connect"
                                },
                                color = White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                when {
                                    chatReady -> "Your phone is ready to share with this person."
                                    scanning -> "Keep this screen open. Nearby phones will appear here."
                                    else -> "Tap Find nearby phones to start."
                                },
                                color = Muted,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onFindNearby, modifier = Modifier.weight(1f).height(52.dp), enabled = !scanning,
                            shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)) {
                            Text(if (scanning) "Searching…" else "Find nearby phones", fontWeight = FontWeight.Bold)
                        }
                        if (scanning) {
                            Button(onClick = onStopSearch, modifier = Modifier.height(52.dp), shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = White)) { Text("Stop") }
                        }
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = Midnight, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("EASY CONNECTION", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(8.dp))
                                Text("Automatic", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                "NeaRer picks the best way to connect. You do not need to change your Wi-Fi settings or enter a password.",
                                color = Muted, fontSize = 11.sp, lineHeight = 16.sp
                            )
                        }
                    }
                    Text("To get files from another NeaRer phone, tap Find nearby phones and keep this screen open. When a request appears, tap Accept. For other phones, use your phone's usual sharing options.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    Text(status, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }

            Surface(modifier = Modifier.fillMaxWidth().animateContentSize(), shape = RoundedCornerShape(18.dp), color = if (chatReady) Color(0xFF173C3A) else Panel) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("CONNECTION", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Spacer(modifier = Modifier.weight(1f))
                        if (chatReady) Surface(shape = RoundedCornerShape(30.dp), color = Color(0xFF174B43), modifier = Modifier.alpha(pulse)) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("✓", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                Text("CONNECTED", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text(connectedDeviceName?.let { "You are connected to $it" } ?: connectionMessage, color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(connectionMessage, color = Muted, fontSize = 11.sp)
                    Text(approvalMessage, color = if (chatReady) Mint else Muted, fontSize = 12.sp)
                    pairingCode?.let { code ->
                        Text("CHECK THIS CODE", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(code, color = Mint, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                        Text("Never approve by guesswork. Both phones must show the same code, and you must recognize the person requesting the connection.", color = Muted, fontSize = 10.sp)
                    }
                    if (connectedDeviceName != null || connectingAddress != null) {
                        Button(
                            onClick = onDisconnect,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF633D4B), contentColor = White)
                        ) { Text("Disconnect") }
                    }
                }
            }

            }

            if (selectedTab == "Chats") {
                PremiumChatsScreen(
                    meshRecipients = meshRecipients,
                    selectedMeshRecipientId = selectedMeshRecipientId,
                    onSelectMeshRecipient = onSelectMeshRecipient,
                    connectedPeerStableId = connectedPeerStableId,
                    chatReady = chatReady,
                    connectedDeviceName = connectedDeviceName,
                    connectionMessage = connectionMessage,
                    usingNearbyConnections = usingNearbyConnections,
                    messages = messages,
                    groups = groups,
                    groupMessages = groupMessages,
                    communityTools = communityTools,
                    pendingCommunityInvites = pendingCommunityInvites,
                    selectedGroupCode = selectedGroupCode,
                    communityNotice = communityNotice,
                    onCreateGroup = onCreateGroup,
                    onJoinGroup = onJoinGroup,
                    onSelectGroup = onSelectGroup,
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
                    localPeerId = nearbyIdentityId,
                    profileAbout = profileAbout,
                    profileVisibility = profileVisibility,
                    onSaveProfileAbout = onSaveProfileAbout,
                    onSaveProfileVisibility = onSaveProfileVisibility,
                    onSendGroupMessage = onSendGroupMessage,
                    onBroadcast = onBroadcast,
                    onMarkGroupRead = onMarkGroupRead,
                    connectionEpoch = connectionEpoch,
                    chatNotice = chatNotice,
                    incomingRateBytesPerSecond = incomingRateBytesPerSecond,
                    incomingAverageRateBytesPerSecond = incomingAverageRateBytesPerSecond,
                    incomingPeakRateBytesPerSecond = incomingPeakRateBytesPerSecond,
                    outgoingRateBytesPerSecond = outgoingRateBytesPerSecond,
                    outgoingAverageRateBytesPerSecond = outgoingAverageRateBytesPerSecond,
                    outgoingPeakRateBytesPerSecond = outgoingPeakRateBytesPerSecond,
                    draft = draft,
                    onDraftChange = { draft = it.take(ChatEditPolicy.MAX_BODY_LENGTH) },
                    onSendMessage = { text, reply -> onSendMessage(text, reply); draft = "" },
                    isChatVisible = activityResumed && selectedTab == "Chats",
                    onMarkConversationRead = onMarkConversationRead,
                    readReceiptsEnabled = readReceiptsEnabled,
                    onReadReceiptsEnabledChange = onReadReceiptsEnabledChange,
                    onRequestNotifications = onRequestNotifications,
                    typingIndicator = typingIndicator,
                    onTyping = onTyping,
                    onDeleteMessageForEveryone = onDeleteMessageForEveryone,
                    onDeleteMessage = onDeleteMessage,
                    onEditMessage = onEditMessage,
                    onReactToMessage = onReactToMessage,
                    onFindNearby = { selectedTab = "Nearby"; onFindNearby() },
                    onBackToInbox = { onSelectMeshRecipient(null) },
                    onChooseFiles = { mimeTypes -> chatAttachmentPicker.launch(mimeTypes) },
                    onSendFiles = { uris -> onSendFiles(uris) },
                    onSendVoiceNote = { uri -> onSendFiles(listOf(uri)) },
                    receivedFiles = receivedFiles,
                    sentMedia = sentMedia,
                    onOpenSentMedia = onOpenSentMedia,
                    onOpenFile = onOpenFile,
                    transferHistory = transferHistory,
                    outgoingTransferId = outgoingTransferId,
                    outgoingProgress = outgoingProgress,
                    incomingTransferName = incomingTransferName,
                    incomingProgress = incomingProgress,
                    onCancelTransfer = onCancelTransfer,
                    transferPaused = outgoingTransferPaused,
                    canPauseTransfer = outgoingTransferId?.startsWith("nearby:") == true && !outgoingTransferPaused,
                    canResumeTransfer = outgoingTransferId?.startsWith("nearby:") == true && outgoingTransferPaused,
                    onPauseTransfer = onPauseOutgoingTransfer,
                    onResumeTransfer = onResumeOutgoingTransfer
                )
            }

            if (selectedTab == "Share" && shareSection == "Hub") {
                NeaRerShareHub(
                    apps = shareableApps,
                    recentTransfers = shareHistoryItems.take(3).map { "${it.direction} · ${it.fileName} • ${it.sizeLabel} • ${it.result}" },
                    receivedFiles = receivedFiles.toList(),
                    onOpenReceivedFiles = { shareSection = "Received" },
                    onOpenTransferHistory = { shareSection = "History" },
                    onOpenFiles = { category -> requestedShareCategory = category; selectedTab = "Share"; shareSection = "Files" },
                    onOpenReceive = { selectedTab = "Nearby"; onFindNearby() },
                    appsLoading = appsLoading,
                    appNotice = appNotice,
                    onLoadApps = loadShareableApps,
                    onShareApps = shareAppsNearby,
                    onShareAppsToAnyPhone = shareAppsToAnyPhone,
                    openSendSession = openSendSession,
                    openSendNotice = openSendNotice,
                    onPickOpenSendFiles = pickOpenSendFiles,
                    onBrowsePhoneFolders = openPhoneFolderBrowser,
                    folderNotice = phoneFolderNotice,
                    hasSavedFolder = hasSavedPhoneFolder,
                    onForgetSavedFolder = {
                        if (!folderPreferencesLoaded) {
                            phoneFolderNotice = "Loading saved folder access. Please try again in a moment."
                        } else {
                            phoneFolderTreeUri?.let { uri ->
                                runCatching {
                                    context.contentResolver.releasePersistableUriPermission(
                                        uri,
                                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                                    )
                                }
                            }
                            phoneFolderTreeUri = null
                            hasSavedPhoneFolder = false
                            folderPreferences.value.edit().remove("tree_uri").apply()
                            phoneFolderNotice = "Saved folder access forgotten."
                        }
                    },
                    onStopOpenSend = {
                        openSendManager?.close()
                        openSendManager = null
                        openSendSession = null
                        File(context.cacheDir, "opensend").deleteRecursively()
                        openSendNotice = "Sharing stopped. The temporary download page is closed."
                    },
                    connectedPeers = connectedNearbyPeers,
                    groupProgress = groupShareProgress,
                    onPauseGroupTransfer = onPauseGroupTransfer,
                    onResumeGroupTransfer = onResumeGroupTransfer,
                    onChooseGroupFiles = { endpoints ->
                        onChooseGroupFiles(endpoints)
                        selectedTab = "Share"
                        shareSection = "Files"
                    },
                    activeTransferName = if (outgoingTransferId != null && outgoingTransferId?.startsWith("group:") != true) activeOutgoingFileName else if (outgoingTransferId == null) incomingTransferName.orEmpty() else "",
                    transferProgress = if (outgoingTransferId != null) outgoingProgress else incomingProgress,
                    transferStatus = chatNotice,
                    transferIsIncoming = outgoingTransferId == null,
                    transferPaused = outgoingTransferPaused,
                    canPauseTransfer = outgoingTransferId?.startsWith("nearby:") == true && !outgoingTransferPaused,
                    canResumeTransfer = outgoingTransferId?.startsWith("nearby:") == true && outgoingTransferPaused,
                    onPauseTransfer = onPauseOutgoingTransfer,
                    onResumeTransfer = onResumeOutgoingTransfer,
                    pendingApp = pendingAppShare,
                    onInstallPendingApp = installPendingApp
                )
            }

            if (selectedTab == "Games") {
                CommunityHub(
                    invite = incomingGameInvite,
                    game = activeGame,
                    gameChat = gameChatMessages,
                    nearbyConnected = (usingNearbyConnections || chatReady),
                    onInviteGame = onGameInvite,
                    onAccept = onAcceptGameInvite,
                    onReject = onRejectGameInvite,
                    onMove = onGameMove,
                    onGameChat = onGameChat,
                    onGameRematch = onGameRematch,
                    onEndGame = onEndGame,
                    localAvatarId = profileAvatarId,
                    onOpenRoyalLudo = { showRoyalLudo = true }
                )
            }

            if (selectedTab == "Nearby") {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Panel) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("MESSAGES THROUGH OTHER PHONES", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("We are working on a safe way for messages to pass through other phones.", color = White, fontSize = 12.sp, lineHeight = 17.sp)
                        Text("This is paused for now to help keep your chats private. Direct chats still work.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                    }
                    androidx.compose.material3.Switch(checked = false, onCheckedChange = { }, enabled = false)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PHONES NEAR YOU", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Spacer(modifier = Modifier.weight(1f))
                Text("${devices.size} found", color = Mint, fontSize = 11.sp)
            }

            Surface(modifier = Modifier.fillMaxWidth().animateContentSize(), shape = RoundedCornerShape(24.dp), color = Panel) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("PEOPLE AROUND YOU", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(if (hybridPeers.isEmpty()) "Your nearby circle" else "${hybridPeers.size} active nearby", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (scanning && hybridPeers.isEmpty()) {
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(142.dp), contentAlignment = Alignment.Center) {
                            Surface(shape = CircleShape, color = Panel, modifier = Modifier.size(118.dp).alpha(pulse)) {}
                            Surface(shape = CircleShape, color = Panel, modifier = Modifier.size(82.dp).rotate(orbitRotation)) {
                                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.TopCenter) { Surface(shape = CircleShape, color = Mint, modifier = Modifier.size(12.dp)) {} }
                            }
                            Surface(shape = CircleShape, color = Panel, modifier = Modifier.size(54.dp)) {
                                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) { Text("N", color = White, fontSize = 24.sp, fontWeight = FontWeight.Black) }
                            }
                        }
                        Text("Looking for NeaRer people…", color = White, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.CenterHorizontally))
                        Text("Your chosen name is visible to nearby NeaRer phones.", color = Muted, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                    } else if (hybridPeers.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            hybridPeers.entries.take(5).forEachIndexed { index, entry ->
                                val drift by searchMotion.animateFloat(0f, if (index % 2 == 0) 5f else -5f, infiniteRepeatable(tween(1300 + index * 170), RepeatMode.Reverse), label = "bubble-$index")
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                    Surface(shape = CircleShape, color = Panel, modifier = Modifier.size(54.dp).rotate(drift)) {
                                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) { Text(entry.value.take(1).uppercase(), color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                                    }
                                    Text(entry.value, color = White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text("Active now", color = Mint, fontSize = 9.sp)
                                }
                            }
                        }
                    } else {
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(78.dp), contentAlignment = Alignment.Center) {
                            Surface(shape = CircleShape, color = Panel, modifier = Modifier.size(68.dp)) {
                                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) { Text("•••", color = Mint, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                        Text("Nearby names appear automatically. Keep NeaRer open with Bluetooth or Wi-Fi on.", color = Muted, fontSize = 11.sp)
                    }
                    AnimatedVisibility(visible = recentlySeenPeers.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("RECENTLY SEEN ON THIS PHONE", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            recentlySeenPeers.values.sortedByDescending { it.lastSeenAt }.take(5).forEach { person ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = CircleShape, color = Panel, modifier = Modifier.size(32.dp)) {
                                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) { Text(person.name.take(1).uppercase(), color = Muted, fontWeight = FontWeight.Bold) }
                                    }
                                    Column(Modifier.weight(1f).padding(start = 9.dp)) {
                                        Text(person.name, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Not currently visible", color = Muted, fontSize = 9.sp)
                                    }
                                    Text(seenAgo(person.lastSeenAt), color = Muted, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }

            if (hybridPeers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("CONNECT WITH A NEARBY PERSON", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    hybridPeers.forEach { (id, name) ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onHybridConnect(id) },
                            shape = RoundedCornerShape(16.dp),
                            color = Panel
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = CircleShape, color = Panel, modifier = Modifier.size(38.dp)) {
                                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) { Text(name.take(1).uppercase(), color = White, fontWeight = FontWeight.Bold) }
                                }
                                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(name, color = White, fontWeight = FontWeight.SemiBold)
                                    Text("Active now • Tap to open chat", color = Mint, fontSize = 10.sp)
                                }
                                Text("Chat", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = Panel) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Button(onClick = { showWifiDirectFallback = !showWifiDirectFallback }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = White)) {
                        Text(if (showWifiDirectFallback) "Hide other connection options" else "Other ways to connect (" + devices.size + ")")
                    }
                    Text("Try this if the other phone does not show up. Both phones need to support this connection method.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                    AnimatedVisibility(visible = showWifiDirectFallback) {
                        if (devices.isEmpty()) {
                            Text("No nearby phones found yet. Tap Find nearby phones to search again.", color = Muted, fontSize = 12.sp)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                devices.forEach { device ->
                                    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = Midnight) {
                                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(device.deviceName.ifBlank { "Nearby Android device" }, color = White, fontWeight = FontWeight.SemiBold)
                                                Text(deviceStatus(device.status), color = Muted, fontSize = 11.sp)
                                            }
                                            Button(onClick = { onConnect(device) }, enabled = connectingAddress == null && connectedDeviceName == null && device.status != WifiP2pDevice.UNAVAILABLE, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)) {
                                                Text(if (connectingAddress == device.deviceAddress) "Requesting…" else "Connect", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            if (selectedTab == "Wallet") {
                WalletComingSoonScreen(onBack = { selectedTab = "More" })
            }
            if (selectedTab == "Studio") {
                StudioWorkspaceEntry(onBack = { selectedTab = "More" })
            }
            if (selectedTab == "Academy") {
                AcademyWorkspaceScreen(
                    onBack = { selectedTab = "More" },
                    onOpenStudio = { selectedTab = "Studio" }
                )
            }
            if (selectedTab == "Library") {
                LibraryWorkspaceScreen(onBack = { selectedTab = "More" })
            }
            if (selectedTab == "Business Center") {
                BusinessCenterWorkspaceScreen(onBack = { selectedTab = "More" })
            }
            if (selectedTab == "Movies") {
                MoviesWorkspaceEntry(onBack = { selectedTab = "More" })
            }
            if (selectedTab == "File Hub") {
                FileHubWorkspaceScreen(onBack = { selectedTab = "More" })
            }

            if (selectedTab == "More") {
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = Panel) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("YOUR NEARER SPACE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("One place to chat, share and have fun.", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Your chats come first. You can find more things to enjoy here whenever you need them.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { selectedTab = "Chats" }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)) { Text("Open chats") }
                            Button(onClick = { selectedTab = "People"; onFindNearby() }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)) { Text("Find people") }
                        }
                    }
                }
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = Panel) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("MORE TO EXPLORE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("There’s more to enjoy", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        listOf(
                            "Fast Share" to "Send files to another phone nearby",
                            "Games & Communities" to "Join a group or play with friends",
                            "Wallet" to "Coming Soon · a new way to enjoy more of NeaRer",
                            "Studio" to "Make videos, photos and sounds",
                            "Academy" to "Learn new things, one step at a time",
                            "Library" to "Read books, listen and learn",
                            "Business Center" to "Tools to help your business grow",
                            "Movies" to "Watch videos saved on your phone",
                            "File Hub" to "Find and organise your files"
                        ).forEach { space ->
                            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Midnight).clickable {
                                when (space.first) {
                                    "Fast Share" -> selectedTab = "Fast Share"
                                    "Games & Communities" -> selectedTab = "Games"
                                    "Wallet" -> selectedTab = "Wallet"
                                    "Studio" -> selectedTab = "Studio"
                                    "Academy" -> selectedTab = "Academy"
                                    "Library" -> selectedTab = "Library"
                                    "Business Center" -> selectedTab = "Business Center"
                                    "Movies" -> selectedTab = "Movies"
                                    "File Hub" -> selectedTab = "File Hub"
                                }
                            }.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(space.first, color = White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text(space.second, color = Muted, fontSize = 11.sp)
                                }
                                val isAvailable = space.first == "Fast Share" || space.first == "Games & Communities" || space.first == "File Hub" || space.first == "Studio" || space.first == "Academy" || space.first == "Library" || space.first == "Business Center" || space.first == "Movies"
                                Text(if (isAvailable) "OPEN" else "COMING SOON", color = if (isAvailable) Mint else Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                var profilePhoto by remember(profilePhotoPath) {
                    mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
                }
                LaunchedEffect(profilePhotoPath) {
                    profilePhoto = withContext(Dispatchers.IO) {
                        profilePhotoPath?.let { path ->
                            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
                        }
                    }
                }
                val displayedProfilePhoto = profilePhoto
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Panel) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("YOUR PROFILE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (displayedProfilePhoto != null) {
                                androidx.compose.foundation.Image(
                                    bitmap = displayedProfilePhoto,
                                    contentDescription = "Profile photo",
                                    modifier = Modifier.size(58.dp).clip(CircleShape)
                                )
                            } else {
                                Surface(modifier = Modifier.size(58.dp), shape = CircleShape, color = BrandBlue) {
                                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                        Text(displayName.take(1).uppercase(), color = White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(displayName, color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("Avatar: $profileAvatarId", color = Muted, fontSize = 10.sp)
                                Text("NeaRer ID  •  $nearbyIdentityId", color = Mint, fontSize = 10.sp)
                            }
                        }
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it.take(24) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Nearby display name") }
                        )
                        Button(
                            onClick = { onSaveDisplayName(nameDraft) },
                            enabled = nameDraft.isNotBlank() && nameDraft.trim() != displayName,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(13.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
                        ) { Text("Save profile", fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = { showProfileEditor = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(13.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)
                        ) { Text("Edit name, avatar and photo", fontWeight = FontWeight.Bold) }
                    }
                }
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Panel) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("YOUR NEARER", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                        Text("Everything closer, even without mobile data.", color = White, fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Your nearby identity and direct connections stay on this phone. NeaRer’s core nearby chat and file sharing are designed to work without mobile data.", color = Muted, fontSize = 13.sp, lineHeight = 20.sp)
                        Button(
                            onClick = {
                                try {
                                    val shareFolder = java.io.File(context.cacheDir, "nearer-share").apply { mkdirs() }
                                    val apkCopy = java.io.File(shareFolder, "NeaRer.apk")
                                    java.io.File(context.applicationInfo.sourceDir).copyTo(apkCopy, overwrite = true)
                                    val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.files", apkCopy)
                                    val apkIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/vnd.android.package-archive"
                                        putExtra(Intent.EXTRA_STREAM, apkUri)
                                        clipData = ClipData.newUri(context.contentResolver, "NeaRer APK", apkUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(apkIntent, "Share NeaRer APK"))
                                } catch (_: Exception) {
                                    android.widget.Toast.makeText(context, "Could not prepare the NeaRer APK to share.", android.widget.Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
                        ) { Text("Share NeaRer APK", fontWeight = FontWeight.Bold) }
                        Text("Send the installed NeaRer app file using Bluetooth, Quick Share or another sharing app. The other phone can install it.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        Button(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Try NeaRer")
                                    putExtra(Intent.EXTRA_TEXT, "Let's connect with NeaRer — chat and share files nearby without mobile data. Get the project here: https://github.com/giftrush30-hub/Nearer")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share NeaRer link"))
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
                        ) { Text("Share NeaRer link", fontWeight = FontWeight.Bold) }
                    }
                }
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Panel) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("CONNECTION & PRIVACY", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("Direct nearby chat is available after both phones approve a connection. Multi-hop relay remains paused while secure recipient routing is developed.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f, fill = false))
            Text("NEARER  •  ${selectedTab.uppercase()}", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Panel,
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NeaRerNavigation.destinations.forEach { item ->
                        val selected = selectedTab == item.label
                        Surface(
                            modifier = Modifier.weight(1f).padding(horizontal = 2.dp),
                            shape = RoundedCornerShape(13.dp),
                            color = if (selected) Gold.copy(alpha = 0.12f) else Panel
                        ) {
                            Column(
                                modifier = Modifier.clickable { selectedTab = item.label }.padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(item.glyph, color = if (selected) Gold else Muted, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                Text(item.label, color = if (selected) White else Muted, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                Surface(
                                    modifier = Modifier.width(16.dp).height(2.dp),
                                    shape = RoundedCornerShape(2.dp),
                                    color = if (selected) Gold else Panel
                                ) {}
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProfileEditor) {
        NeaRerProfileEditor(
            currentName = displayName,
            currentAvatarId = profileAvatarId,
            currentPhotoPath = profilePhotoPath,
            onSave = { name, avatar, photo, remove ->
                onSaveProfile(name, avatar, photo, remove)
                showProfileEditor = false
            },
            onDismiss = { showProfileEditor = false }
        )
    }

    // Connection approval is global: users must not miss a request just because
    // they navigated away from the Nearby tab.
    incomingRequesterName?.let { requester ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onReject,
            containerColor = Panel,
            title = { Text("NeaRer connection request", color = Mint, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("$requester wants to connect with you.", color = White)
                    Text("Compare the six-digit code on both phones. Accept only when it matches and you recognise this person.", color = Muted)
                    pairingCode?.let { code ->
                        Text("CHECK THIS CODE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(code, color = White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 5.sp)
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = onAccept) {
                    Text("Accept", color = Mint, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = onReject) {
                    Text("Not now", color = Muted)
                }
            }
        )
    }
}


@androidx.compose.runtime.Composable
private fun CommunityHub(
    invite: GameInvite?,
    game: LudoNetworkMatch?,
    gameChat: List<String>,
    nearbyConnected: Boolean,
    onInviteGame: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onMove: (String, Int) -> Unit,
    onGameChat: (String) -> Unit,
    onGameRematch: () -> Unit,
    onEndGame: () -> Unit,
    localAvatarId: String,
    onOpenRoyalLudo: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("GAMES", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Text("Play together", color = White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("Enjoy games with friends nearby or play on this phone.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Panel,
            border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.75f))
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ROYAL LUDO · DOUBLE DICE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Text("A bright, easy-to-follow Ludo game with two dice and clear moves.", color = White, fontSize = 13.sp, lineHeight = 19.sp)
                Button(
                    onClick = onOpenRoyalLudo,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
                ) { Text("PLAY ROYAL LUDO", fontWeight = FontWeight.Black) }
                Text("Offline play is ready here. Nearby multiplayer still needs two-phone checks.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }
    }
    LudoGamePanel(game, invite, nearbyConnected, onInviteGame, onAccept, onReject, onMove, gameChat, onGameChat, onGameRematch, onEndGame, localAvatarId = localAvatarId)
}

internal data class CommunityGroup(
    val code: String,
    val name: String,
    val members: List<String>,
    val ownerPeerId: String = "",
    val memberPeerIds: List<String> = emptyList(),
    val adminPeerIds: List<String> = emptyList()
)
internal data class CommunityChatMessage(
    val id: String,
    val groupCode: String,
    val sender: String,
    val body: String,
    val time: Long,
    val deliveryByPeerId: Map<String, String> = emptyMap(),
    val senderPeerId: String = "",
    val readByPeerId: Map<String, Long> = emptyMap(),
    val readReceiptSentAt: Long = 0L
)
private data class CommunityDeliveryRef(val communityMessageId: String, val peerId: String)
data class GameInvite(val matchId: String, val sender: String, val senderPeerId: String = "")

private data class NearbyPerson(val name: String, val lastSeenAt: Long)

private fun seenAgo(timestamp: Long): String {
    val seconds = (System.currentTimeMillis() - timestamp).coerceAtLeast(0L) / 1000L
    return when {
        seconds < 60 -> "Seen just now"
        seconds < 3600 -> "Seen ${seconds / 60}m ago"
        seconds < 86400 -> "Seen ${seconds / 3600}h ago"
        else -> "Seen ${seconds / 86400}d ago"
    }
}

internal data class ChatMessage(
    val id: String,
    val body: String,
    val outgoing: Boolean,
    val delivery: String,
    val timestamp: Long = System.currentTimeMillis(),
    val conversationId: String = "",
    val conversationName: String = "",
    val replyToMessageId: String? = null,
    val replyToPreview: String? = null,
    val replyToSender: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val editVersion: Int = 0,
    val editedAt: Long = 0L,
    val readAt: Long = 0L,
    val readReceiptSentAt: Long = 0L,
    val deletedForEveryone: Boolean = false,
    val deletedAt: Long = 0L,
    val deleteAcknowledgedAt: Long = 0L,
    val expiresAtMillis: Long? = null
)

private fun isNeaRerAppBundle(file: File): Boolean {
    if (!file.isFile || !(file.extension.equals("zip", ignoreCase = true) ||
            file.extension.equals("nearerapp", ignoreCase = true))) return false
    return runCatching {
        ZipFile(file).use { archive ->
            archive.getEntry("INSTALLATION.txt") != null && archive.getEntry("base.apk") != null
        }
    }.getOrDefault(false)
}

internal data class ReceivedFile(
    val displayName: String,
    val file: File,
    val isAppBundle: Boolean = false,
    val conversationId: String? = null,
    val voiceNoteDurationMillis: Long? = null,
    val voiceNoteWaveform: List<Float>? = null
)

private data class UnifiedTransferHistoryEntry(
    val direction: String,
    val fileName: String,
    val bytes: Long,
    val result: String,
    val timestamp: Long,
    val source: String
)

private data class ReceivedFilesRestoreSnapshot(
    val files: List<ReceivedFile>,
    val catalogEntries: List<ReceivedFileCatalogEntry>
)

private data class NearbyFileQueueRestoreSnapshot(
    val readableUris: List<Uri>,
    val inaccessibleNames: List<String>,
    val completed: Int,
    val savedTotal: Int,
    val peerStableId: String?
)

private data class DirectOutgoingTransfer(val fileName: String, val bytes: Long)

internal data class NearbyTransferRecord(
    val direction: String,
    val fileName: String,
    val bytes: Long,
    val timestamp: Long,
    val status: String
) {
    val timeLabel: String get() = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(timestamp))
}

private fun formatChatTime(timestamp: Long): String =
    java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(timestamp))

internal fun formatTransferBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(java.util.Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private data class IncomingTransfer(
    val name: String,
    val expectedBytes: Long,
    val file: File,
    val output: FileOutputStream,
    var receivedBytes: Long = 0L
) {
    fun close() {
        try { output.flush(); output.close() } catch (_: Exception) { }
    }
}

internal class AppInstallResultActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirmation = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_INTENT) as? Intent
            }
            if (confirmation != null) startActivity(confirmation)
            finish()
            return
        }
        val success = status == PackageInstaller.STATUS_SUCCESS
        val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        val message = if (success) {
            "Android reports that the app was installed successfully."
        } else {
            "Android did not complete the installation." + if (detail.isBlank()) "" else "\n\n" + detail
        }
        AlertDialog.Builder(this)
            .setTitle(if (success) "App installed" else "Installation not completed")
            .setMessage(message)
            .setPositiveButton("OK") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }
}

private fun deviceStatus(status: Int): String = when (status) {
    WifiP2pDevice.AVAILABLE -> "Available"
    WifiP2pDevice.INVITED -> "Invitation pending"
    WifiP2pDevice.CONNECTED -> "Connected"
    WifiP2pDevice.FAILED -> "Connection failed"
    WifiP2pDevice.UNAVAILABLE -> "Temporarily unavailable"
    else -> "Nearby Wi-Fi Direct device"
}