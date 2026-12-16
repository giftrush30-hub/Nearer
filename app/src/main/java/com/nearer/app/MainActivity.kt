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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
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

// Keep restored and persisted chat history under the same memory bound on lower-end phones.
private const val MAX_PERSISTED_CHAT_MESSAGES = 500

private data class InitialPreferences(
    val onlineMode: Boolean,
    val ultraSpeedMode: Boolean,
    val readReceiptsEnabled: Boolean,
    val contactIdentitySharingEnabled: Boolean,
    val nearbyDiscoverable: Boolean,
    val contactPhoneNumber: String,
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

class MainActivity : ComponentActivity() {
    private var scanning by mutableStateOf(false)
    private var nearbyTransport: NearbyConnectionsTransport? = null
    private var nearbyServiceBinder: NearbyTransportService.LocalBinder? = null
    private var transferGateway: SharedTransferGateway? = null
    private var messagingGateway: SharedMessagingGateway? = null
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
            transferGateway = local.transferGateway()
            messagingGateway = local.messagingGateway()
            nearbyServiceBound = true
            nearbyServiceBinding = false
            nearbyTransport = local.transport()
            local.attachUiListener(nearbyListener)
            local.attachWifiDirectUiListener(wifiDirectUiListener)
            // Wi-Fi Direct is a transfer-only fallback; start it lazily on explicit transfer actions.
            runCatching { nearbyTransport?.setProfile(displayName, profileAvatarId) }
            runCatching { nearbyTransport?.setDiscoverable(nearbyDiscoverable) }
            runCatching { nearbyTransport?.setMeshTransitEnabled(false) }
            runCatching { restoreReceivedFiles() }
            reconcileNearbyStateAfterServiceAttach()
            startAlwaysReadyDiscovery()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            nearbyServiceBinder = null
            transferGateway = null
            messagingGateway = null
            nearbyServiceBound = false
            nearbyServiceBinding = false
            nearbyServiceStarted = false
            nearbyTransport = null
            clearNearbyPresenceAfterServiceLoss()
            connectionMessage = "Nearby service is restarting. NeaRer will reconnect automatically."
            statusMessage = connectionMessage
        }

        override fun onBindingDied(name: ComponentName?) {
            nearbyServiceBinder = null
            transferGateway = null
            messagingGateway = null
            nearbyServiceBound = false
            nearbyServiceBinding = false
            nearbyServiceStarted = false
            nearbyTransport = null
            clearNearbyPresenceAfterServiceLoss()
            runCatching { unbindService(this) }
            ensureNearbyServiceBound()
        }

        override fun onNullBinding(name: ComponentName?) {
            nearbyServiceBinding = false
            nearbyServiceStarted = false
            clearNearbyPresenceAfterServiceLoss()
            statusMessage = "Android did not provide the nearby service. Reopen NeaRer and try again."
        }
    }

    private var ultraSpeedMode by mutableStateOf(false)
    private var ultraSpeedRestartRequired by mutableStateOf(false)
    private val hybridPeers = mutableStateMapOf<String, String>()
    private val connectedNearbyPeers = mutableStateMapOf<String, String>()
    private val hybridPeerAvatarIds = mutableStateMapOf<String, String>()
    private val hybridPeerStableIds = mutableStateMapOf<String, String>()
    private var pendingGroupShareEndpoints by mutableStateOf<List<String>>(emptyList())
    private val groupShareProgress = mutableStateMapOf<String, SharePeerProgress>()
    // Group sends are deliberately serialized. The transfer admission gate may
    // allow only one active file on low-RAM or thermally constrained phones.
    private val pendingGroupBundleEndpoints = java.util.ArrayDeque<String>()
    private var pendingGroupBundleSources: List<NearbyBundleSource> = emptyList()
    private var pendingGroupBundleName: String = "Shared files"
    private var groupBundleInFlightEndpoint: String? = null
    private val meshRecipients = mutableStateMapOf<String, MeshRecipient>()
    private var contactIdentitySharingEnabled by mutableStateOf(false)
    private var nearbyDiscoverable by mutableStateOf(false)
    private var contactPhoneNumber by mutableStateOf("")
    private val verifiedPeerPhoneNumbers = mutableStateMapOf<String, String>()
    private val contactIdentityPeerOptIns = mutableSetOf<String>()
    private val contactIdentitySentForMutualOptIn = mutableSetOf<String>()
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
                    recipients.forEach { recipient ->
                        // Reuse the saved identity's chosen display name across Chats,
                        // Share and Games without changing the transport's stable route ID.
                        val savedPerson = NeaRerPeopleDirectory.find(this@MainActivity, recipient.peerId)
                        meshRecipients[recipient.peerId] = if (savedPerson != null) {
                            recipient.copy(displayName = savedPerson.displayName)
                        } else recipient
                    }
                    // Keep an unreachable selection as an explicit target. Never silently
                    // switch the recipient to another nearby person after route loss.
                    // Retry only messages saved for the exact stable identity whose route appeared.
                    recipients.forEach { recipient -> sendPendingChatMessages(recipient.peerId) }
                }
            }
            override fun onFoundProfile(id: String, name: String, stableId: String, avatarId: String) {
                runOnUiThread {
                    hybridPeerAvatarIds[id] = avatarId
                    if (stableId.isNotBlank()) hybridPeerStableIds[id] = stableId
                    if (stableId.isNotBlank()) {
                        NeaRerPeopleDirectory.recordDiscovery(this@MainActivity, stableId, name, avatarId)
                    }
                    onFound(id, name, stableId)
                }
            }
            override fun onFound(id: String, name: String, stableId: String) { runOnUiThread {
                val savedName = NeaRerPeopleDirectory.find(this@MainActivity, stableId)?.displayName
                if (stableId.isNotBlank()) hybridPeerStableIds[id] = stableId
                hybridPeers[id] = savedName ?: name
                if (stableId.isNotBlank()) {
                    NeaRerPeopleDirectory.recordDiscovery(this@MainActivity, stableId, name, hybridPeerAvatarIds[id])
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
                // onLost is also used when one authenticated peer disconnects but
                // other direct peers remain. Remove this endpoint and persist its
                // disconnected state without treating a discovery miss as a disconnect.
                val wasDirectlyConnected = connectedNearbyPeers.remove(id) != null
                val name = hybridPeers.remove(id)
                hybridPeerAvatarIds.remove(id)
                hybridPeerStableIds.remove(id)
                if (stableId.isNotBlank()) {
                    requeueInFlightChatMessages(stableId)
                    NeaRerPeopleDirectory.markEndpointLost(this@MainActivity, stableId, wasDirectlyConnected)
                    contactIdentityPeerOptIns.remove(stableId)
                    contactIdentitySentForMutualOptIn.remove(stableId)
                    verifiedPeerPhoneNumbers.remove(stableId)
                }
                if (name != null) recordRecentlySeen(stableId.ifBlank { id }, name)
                if (pendingHybridEndpoint == id) {
                    pendingHybridEndpoint = null
                    incomingRequesterName = null
                    pairingCode = null
                }
                reconcileSelectedNearbyConnection()
            } }
            override fun onRequest(id: String, name: String, token: String) {
                runOnUiThread {
                    val advertisedStableId = messagingGateway?.stableIdentityForEndpoint(id).orEmpty()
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
            override fun onConnectedProfile(id: String, name: String, stableId: String, avatarId: String) {
                runOnUiThread {
                    hybridPeerAvatarIds[id] = avatarId
                    if (stableId.isNotBlank()) hybridPeerStableIds[id] = stableId
                    NeaRerPeopleDirectory.recordConnection(this@MainActivity, stableId, name, avatarId)
                    onConnected(id, name, stableId)
                }
            }
            override fun onConnected(id: String, name: String, stableId: String) {
                runOnUiThread {
                    trustedPeerReconnectTracker.clear(id)
                    hybridSearching = false
                    val savedName = NeaRerPeopleDirectory.find(this@MainActivity, stableId)?.displayName
                    val canonicalName = savedName ?: name
                    connectedNearbyPeers[id] = canonicalName
                    if (selectedMeshRecipientId == null) {
                        selectedMeshRecipientId = NeaRerIdentity.normalize(stableId)
                    }
                    reconcileSelectedNearbyConnection()
                    NeaRerPeopleDirectory.recordConnection(this@MainActivity, stableId, name, hybridPeerAvatarIds[id])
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
                    // reconcileSelectedNearbyConnection() above is the single source
                    // of truth for the selected stable identity and its direct endpoint.
                    // Do not force chatReady=true here: that would enable Chats for a
                    // different connected person when the user has another person selected.
                    if (stableId.isNotBlank()) sendContactIdentityDisclosure(stableId, includePhone = false)
                    nearbyConnectionEpoch += 1
                    sendPendingReadReceipts(stableId)
                    sendPendingChatMessages(stableId)
                    resumeLudoAfterReconnect(canonicalName, stableId)
                    val selectedPeerIsConnected = chatReady && hybridConnectedStableId == stableId
                    approvalMessage = if (selectedPeerIsConnected) {
                        "You are connected."
                    } else {
                        "Secure connection established with $canonicalName."
                    }
                    chatNotice = when {
                        !selectedPeerIsConnected ->
                            "Connected to $canonicalName, but your selected person is different. Select $canonicalName in People before chatting."
                        requestedIncomingResume -> "Connection restored. Requesting the saved receive position…"
                        hasQueuedOutgoingFile -> "Connection restored. Checking for a saved transfer position…"
                        else -> "Connected to $canonicalName. Offline chat is ready."
                    }
                    statusMessage = if (selectedPeerIsConnected) {
                        "Connected to $canonicalName using Bluetooth / nearby Wi-Fi."
                    } else {
                        "Secure link established with $canonicalName. Select this person in People to chat."
                    }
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
                    val wasActiveEndpoint = hybridConnectedEndpoint == id
                    val lostLudoPeer = activeGame?.let { game ->
                        NearbyPeerDisconnectPolicy.shouldPauseLudo(
                            disconnectedPeerId = stableId,
                            isHost = game.isHost,
                            hostPeerId = game.hostPeerId,
                            remotePeerIds = game.remotePeerIds.values.toList()
                        )
                    } == true
                    val lostInvitePeer = NearbyPeerDisconnectPolicy.isSamePeer(
                        stableId, incomingGameInvite?.senderPeerId
                    )
                    val lostQueuedTransferPeer = NearbyPeerDisconnectPolicy.isSamePeer(
                        stableId, nearbyQueuePeerStableId
                    )
                    requeueInFlightChatMessages(stableId)
                    connectedNearbyPeers.remove(id)
                    hybridPeerAvatarIds.remove(id)
                    hybridPeerStableIds.remove(id)
                    NeaRerPeopleDirectory.markUnavailable(this@MainActivity, stableId)
                    contactIdentityPeerOptIns.remove(stableId)
                    contactIdentitySentForMutualOptIn.remove(stableId)
                    verifiedPeerPhoneNumbers.remove(stableId)
                    val lastName = hybridPeers.remove(id) ?: name
                    recordRecentlySeen(stableId.ifBlank { id }, lastName)

                    // Keep the selected person's direct route when possible. Losing one
                    // endpoint must not erase another authenticated connection or make
                    // Chats/Share/Games appear globally disconnected.
                    reconcileSelectedNearbyConnection()

                    val lostActiveTransfer = wasActiveEndpoint || lostQueuedTransferPeer
                    if (lostActiveTransfer && outgoingTransferId?.startsWith("nearby:") == true) {
                        outgoingTransferPaused = true
                    }
                    if (lostLudoPeer) {
                        activeGame = activeGame?.let { it.copy(ready = false) }
                    }
                    if (lostInvitePeer) incomingGameInvite = null
                    if (pendingHybridEndpoint == id) {
                        pendingHybridEndpoint = null
                        incomingRequesterName = null
                        pairingCode = null
                    }

                    chatNotice = when {
                        lostLudoPeer -> "Connection paused. Your Ludo match is saved here; reconnect to $lastName to continue."
                        lostActiveTransfer && outgoingTransferId?.startsWith("nearby:") == true ->
                            "Connection ended. Your saved transfer can continue when the same phone reconnects."
                        else -> chatNotice
                    }
                    if (lostLudoPeer) {
                        communityNotice = "Ludo paused — waiting for $lastName to reconnect."
                    }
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
                    val stablePeerId = messagingGateway?.stableIdentityForEndpoint(id).orEmpty()
                    if (body.startsWith(ContactIdentityDisclosureCodec.PREFIX)) {
                        val disclosure = ContactIdentityDisclosureCodec.decode(body, stablePeerId)
                        if (disclosure != null && TrustedPeerKeyStore.hasPinnedPeer(this@MainActivity, stablePeerId)) {
                            if (!disclosure.optedIn) {
                                contactIdentityPeerOptIns.remove(stablePeerId)
                                contactIdentitySentForMutualOptIn.remove(stablePeerId)
                                verifiedPeerPhoneNumbers.remove(stablePeerId)
                            } else {
                                contactIdentityPeerOptIns.add(stablePeerId)
                                if (contactIdentitySharingEnabled) {
                                    disclosure.phoneDigits?.let { verifiedPeerPhoneNumbers[stablePeerId] = it }
                                    if (contactIdentitySentForMutualOptIn.add(stablePeerId)) {
                                        sendContactIdentityDisclosure(stablePeerId, includePhone = true)
                                    }
                                } else {
                                    verifiedPeerPhoneNumbers.remove(stablePeerId)
                                }
                            }
                        }
                        acknowledge()
                        return@runOnUiThread
                    }
                    if (holdIncomingMessageForContactRequest(stablePeerId, senderName, messageId, body, acknowledge)) {
                        return@runOnUiThread
                    }
                    var safelyStored = false
                    if (body.startsWith("NR_TYPING:")) {
                        val actorPeerId = messagingGateway?.stableIdentityForEndpoint(id).orEmpty()
                        safelyStored = applyIncomingTyping(body.removePrefix("NR_TYPING:"), actorPeerId)
                    } else if (body.startsWith("NR_DELETE:")) {
                        val actorPeerId = messagingGateway?.stableIdentityForEndpoint(id).orEmpty()
                        safelyStored = applyIncomingChatDelete(body.removePrefix("NR_DELETE:"), actorPeerId)
                    } else if (body.startsWith("NR_READ_RECEIPT:")) {
                        val actorPeerId = messagingGateway?.stableIdentityForEndpoint(id).orEmpty()
                        safelyStored = applyIncomingChatReadReceipt(body.removePrefix("NR_READ_RECEIPT:"), actorPeerId)
                    } else if (body.startsWith("NR_REACTION:")) {
                        val actorPeerId = messagingGateway?.stableIdentityForEndpoint(id).orEmpty()
                        safelyStored = applyIncomingChatReaction(body.removePrefix("NR_REACTION:"), actorPeerId)
                    } else if (body.startsWith("NR_EDIT:")) {
                        val actorPeerId = messagingGateway?.stableIdentityForEndpoint(id).orEmpty()
                        safelyStored = applyIncomingChatEdit(body.removePrefix("NR_EDIT:"), actorPeerId)
                    } else if (body.startsWith("NR_COMMUNITY:")) {
                        val senderPeerId = messagingGateway?.stableIdentityForEndpoint(id).orEmpty()
                        val communityBody = body.removePrefix("NR_COMMUNITY:")
                        val packet = try { JSONObject(communityBody) } catch (_: Exception) { JSONObject() }
                        val type = packet.optString("type")
                        if (!CommunityIngressPolicy.isValid(communityBody, senderPeerId)) {
                            communityNotice = "An invalid or unauthenticated community packet was rejected before processing."
                        } else {
                        // Never mutate group/game state until packet shape and transport identity pass.
                        handleCommunityPacket(senderName, senderPeerId, communityBody)
                        val code = packet.optString("code")
                        val group = communityGroups.firstOrNull { it.code == code }
                        val accepted = when (type) {
                            "group_created" -> group != null && group.ownerPeerId == senderPeerId &&
                                NeaRerIdentity.normalize(senderPeerId) == senderPeerId
                            "group_join" -> group != null && group.ownerPeerId == messagingGateway?.localIdentityId() &&
                                senderPeerId in group.memberPeerIds
                            "group_members" -> {
                                val packetOwnerId = packet.optString("ownerPeerId")
                                val packetIds = packet.optJSONArray("memberPeerIds")
                                val incomingPeerIds = packetIds?.let { array ->
                                    (0 until array.length()).map { array.optString(it) }
                                }.orEmpty()
                                val localPeerId = messagingGateway?.localIdentityId().orEmpty()
                                group != null && CommunityRosterPolicy.mayAcknowledgeRosterUpdate(
                                    packetOwnerId, senderPeerId, incomingPeerIds, localPeerId,
                                    group.ownerPeerId, group.memberPeerIds
                                )
                            }
                            "group_read_receipt" -> {
                                group != null && senderPeerId == packet.optString("readerPeerId") &&
                                    senderPeerId in group.memberPeerIds
                            }
                            "group_message" -> {
                                val id = packet.optString("id")
                                group != null && CommunityRosterPolicy.mayAcceptGroupMessage(senderPeerId, group.memberPeerIds) &&
                                    id.isNotBlank() && communityMessages.any { it.id == id && it.groupCode == code }
                            }
                            "broadcast", "ludo_invite", "ludo_accept", "ludo_reject", "ludo_action",
                            "ludo_chat", "ludo_end", "ludo_rematch", "ludo_state", "ludo_sync" -> true
                            else -> false
                        }
                        safelyStored = accepted && persistCommunityData()
                        }
                    } else if (chatMessages.any { it.id == messageId }) {
                        safelyStored = true
                    } else {
                        val quoteValid = ChatReplyPolicy.isValidIncomingQuote(replyToMessageId, replyToPreview, replyToSender)
                        if ((replyToMessageId != null || replyToPreview != null || replyToSender != null) && !quoteValid) {
                            chatNotice = "A message with invalid reply details was rejected."
                        } else {
                            chatMessages.add(ChatMessage(
                                messageId, body, outgoing = false, delivery = "Received",
                                conversationId = messagingGateway?.stableIdentityForEndpoint(id).orEmpty(),
                                conversationName = senderName,
                                replyToMessageId = replyToMessageId,
                                replyToPreview = replyToPreview,
                                replyToSender = replyToSender
                            ))
                            safelyStored = persistMessages()
                            if (safelyStored) {
                                trimChatMessages()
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
                    if (holdIncomingMessageForContactRequest(originPeerId, senderName, messageId, body, acknowledge)) {
                        return@runOnUiThread
                    }
                    var safelyStored = false
                    if (body.startsWith("NR_TYPING:")) {
                        safelyStored = applyIncomingTyping(body.removePrefix("NR_TYPING:"), originPeerId)
                    } else if (body.startsWith("NR_DELETE:")) {
                        safelyStored = applyIncomingChatDelete(body.removePrefix("NR_DELETE:"), originPeerId)
                    } else if (body.startsWith("NR_READ_RECEIPT:")) {
                        safelyStored = applyIncomingChatReadReceipt(body.removePrefix("NR_READ_RECEIPT:"), originPeerId)
                    } else if (body.startsWith("NR_REACTION:")) {
                        safelyStored = applyIncomingChatReaction(body.removePrefix("NR_REACTION:"), originPeerId)
                    } else if (body.startsWith("NR_EDIT:")) {
                        safelyStored = applyIncomingChatEdit(body.removePrefix("NR_EDIT:"), originPeerId)
                    } else if (chatMessages.any { it.id == messageId }) {
                        safelyStored = true
                    } else {
                        val quoteValid = ChatReplyPolicy.isValidIncomingQuote(replyToMessageId, replyToPreview, replyToSender)
                        if ((replyToMessageId != null || replyToPreview != null || replyToSender != null) && !quoteValid) {
                            chatNotice = "A message with invalid reply details was rejected."
                        } else {
                            chatMessages.add(ChatMessage(
                                messageId, body, outgoing = false, delivery = "Received",
                                conversationId = originPeerId, conversationName = senderName,
                                replyToMessageId = replyToMessageId, replyToPreview = replyToPreview,
                                replyToSender = replyToSender
                            ))
                            safelyStored = persistMessages()
                            if (safelyStored) {
                                trimChatMessages()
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
                    // Release the in-flight guard when the transport reports a state
                    // transition; a queued/failed message can then retry on the next route.
                    if (status != "Sending…" && status != "Sending...") {
                        chatOutboxInFlight.remove(messageId)
                    }
                    val index = chatMessages.indexOfFirst { it.id == messageId }
                    if (index >= 0) {
                        chatMessages[index] = chatMessages[index].copy(delivery = status)
                        persistMessages()
                        chatNotice = when (status) {
                            "Delivered" -> "Your message was received by the other NeaRer phone."
                            "Queued" -> "Not delivered yet. NeaRer saved it and will retry when this person reconnects."
                            else -> "Message delivery failed. Reconnect and try again."
                        }
                    }

                    val ref = communityDeliveryRefs[messageId]
                    if (ref != null) {
                        val communityIndex = communityMessages.indexOfFirst { it.id == ref.communityMessageId }
                        if (communityIndex >= 0) {
                            val previous = communityMessages[communityIndex]
                            val updated = CommunityDeliveryPolicy.applyStatus(previous.deliveryByPeerId, ref.peerId, status)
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
                        incomingTransferPayloadId = payloadId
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
                        incomingTransferredBytes = transferred.coerceAtLeast(0L)
                        incomingTotalBytes = total.coerceAtLeast(0L)
                        incomingRateBytesPerSecond = rate
                        incomingAverageRateBytesPerSecond = snapshot.averageBytesPerSecond.toLong().coerceAtLeast(0L)
                        incomingPeakRateBytesPerSecond = peak
                        incomingTransferName = name
                    } else {
                        outgoingTransferredBytes = transferred.coerceAtLeast(0L)
                        outgoingTotalBytes = total.coerceAtLeast(0L)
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
                runOnUiThread {
                    incomingTransferName = null
            incomingTransferPayloadId = null
                    incomingProgress = 0f
                    val catalogSaved = rememberReceivedFile(name, file, isAppBundle)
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
            override fun onFileTransferDelivered(id: String, payloadId: Long, name: String) {
                runOnUiThread {
                    val previous = groupShareProgress[id] ?: return@runOnUiThread
                    groupShareProgress[id] = previous.copy(
                        progress = 1f,
                        status = "Delivered · receiver save unconfirmed"
                    )
                    if (groupBundleInFlightEndpoint == id) {
                        groupBundleInFlightEndpoint = null
                        startNextGroupBundleRecipient()
                    }
                }
            }
            override fun onFileTransferSaved(id: String, payloadId: Long, name: String) {
                runOnUiThread {
                    val previous = groupShareProgress[id] ?: return@runOnUiThread
                    groupShareProgress[id] = previous.copy(progress = 1f, status = "Saved and verified")
                    if (groupBundleInFlightEndpoint == id) {
                        groupBundleInFlightEndpoint = null
                        startNextGroupBundleRecipient()
                    }
                }
            }
            override fun onFileTransferFailed(id: String, name: String, reason: String) {
                runOnUiThread {
                    val previous = groupShareProgress[id]
                    if (previous != null) {
                        groupShareProgress[id] = previous.copy(status = "Not sent: " + reason.take(70))
                        if (groupBundleInFlightEndpoint == id) {
                            groupBundleInFlightEndpoint = null
                            startNextGroupBundleRecipient()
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
                    val legacyPayloadDelivered = message.startsWith(
                        "File delivered to the nearby phone; receiver save is not confirmed:"
                    )
                    val verifiedRecipientSave = message.startsWith(
                        "File sent to the nearby phone and verified:"
                    )
                    if (message.startsWith("Continuing your transfer") ||
                        message.startsWith("Resuming") ||
                        legacyPayloadDelivered || verifiedRecipientSave ||
                        message.startsWith("Verified and saved on the recipient's phone:")) {
                        outgoingTransferPaused = false
                    }
                    if (((legacyPayloadDelivered || verifiedRecipientSave) && groupShareProgress.isEmpty()) ||
                        message.startsWith("Nearby file transfer failed") ||
                        message.startsWith("Nearby file transfer paused") ||
                        message.startsWith("Could not start file transfer") ||
                        message.startsWith("Could not send file details") ||
                        message.startsWith("File could not be prepared")) {
                        outgoingTransferId = null
                        outgoingProgress = 0f
                        if (legacyPayloadDelivered || verifiedRecipientSave) {
                            completeNearbyQueuedFileAfterDelivery(verifiedSave = verifiedRecipientSave)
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
                                completeNearbyQueuedFileAfterDelivery(verifiedSave = true)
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

    private var onlineMode by mutableStateOf(false)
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
    // A message accepted by the transport stays in-flight until its receipt arrives or the app restarts.
    // This prevents repeated route callbacks from dispatching the same pending bubble multiple times.
    private val chatOutboxInFlight = ConcurrentHashMap.newKeySet<String>()
    // Prevent writes from replacing the persisted snapshot until its background restore is reconciled.
    private var chatHistoryRestorePending = true
    private val communityGroups = mutableStateListOf<CommunityGroup>()
    private val communityMessages = mutableStateListOf<CommunityChatMessage>()
    // Maps durable transport copies back to their group bubble and stable recipient.
    // This survives process restart so late ACKs update the correct group message.
    private val communityDeliveryRefs = ConcurrentHashMap<String, CommunityDeliveryRef>()
    // Prevent community writes from replacing the persisted snapshot before async restore finishes.
    private var communityRestorePending = true
    private var communityDataDirty = false
    private var selectedCommunityCode by mutableStateOf<String?>(null)
    private var communityNotice by mutableStateOf("Create or join a nearby group.")
    private var incomingGameInvite by mutableStateOf<GameInvite?>(null)
    private var activeGame by mutableStateOf<LudoNetworkMatch?>(null)
    private var pendingGameInvitePeerId: String? = null
    private var pendingGameInvitePeerName: String? = null
    private val gameChatMessages = mutableStateListOf<String>()
    private val receivedFiles = mutableStateListOf<ReceivedFile>()
    private var receivedFilesRestoreStarted = false
    private val nearbyTransferHistory = mutableStateListOf<NearbyTransferRecord>()
    // Do not write a partial transfer list over disk before its saved history is restored.
    private var transferHistoryRestorePending = true
    private var transferHistoryRestoreReady = false
    private var transferHistoryDirty = false
    private var activeOutgoingFileName = "shared-file"
    // A lightweight URI reference only; the UI decodes a bounded thumbnail off the main thread.
    private var activeOutgoingPreviewUri by mutableStateOf<Uri?>(null)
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
    // Stable Nearby payload identity resets the journey for same-name files.
    private var incomingTransferPayloadId by mutableStateOf<Long?>(null)
    private var incomingProgress by mutableStateOf(0f)
    // These rates come from the transport's monotonic rolling-window meter.
    private var outgoingRateBytesPerSecond by mutableStateOf(0L)
    private var incomingRateBytesPerSecond by mutableStateOf(0L)
    private var outgoingAverageRateBytesPerSecond by mutableStateOf(0L)
    private var incomingAverageRateBytesPerSecond by mutableStateOf(0L)
    private var outgoingPeakRateBytesPerSecond by mutableStateOf(0L)
    private var incomingPeakRateBytesPerSecond by mutableStateOf(0L)
    private var outgoingTransferredBytes by mutableStateOf(0L)
    private var outgoingTotalBytes by mutableStateOf(0L)
    private var incomingTransferredBytes by mutableStateOf(0L)
    private var incomingTotalBytes by mutableStateOf(0L)
    // The legacy Wi-Fi Direct socket path uses the same monotonic goodput meter.
    private var directOutgoingSpeedMeter = TransferSpeedMeter()
    private val directIncomingSpeedMeters = ConcurrentHashMap<String, TransferSpeedMeter>()
    private var pendingExternalShareUris by mutableStateOf<List<Uri>>(emptyList())
    private var chatNotice by mutableStateOf("Messages are sent directly between connected phones.")
    private var activityResumed by mutableStateOf(false)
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NeaRerOnlineApi.configureSessionStore(this)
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
                            onlineMode = preferences.getBoolean("online_mode", false),
                            ultraSpeedMode = preferences.getBoolean("ultra_speed_mode", false),
                            readReceiptsEnabled = preferences.getBoolean("read_receipts_enabled", true),
                            contactIdentitySharingEnabled = preferences.getBoolean("contact_identity_sharing_enabled", false),
                            // Fresh installs become discoverable after onboarding; saved opt-outs remain respected.
                            nearbyDiscoverable = preferences.getBoolean("nearby_discoverable", true),
                            contactPhoneNumber = preferences.getString("optional_phone_number", "").orEmpty(),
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
            onlineMode = initial.onlineMode
            ultraSpeedMode = initial.ultraSpeedMode
            readReceiptsEnabled = initial.readReceiptsEnabled
            contactIdentitySharingEnabled = initial.contactIdentitySharingEnabled
            nearbyDiscoverable = initial.nearbyDiscoverable
            contactPhoneNumber = initial.contactPhoneNumber
            runCatching { nearbyTransport?.setDiscoverable(nearbyDiscoverable) }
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
            MaterialTheme(typography = NeaRerMaterialTypography, colorScheme = darkColorScheme(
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
                    onlineMode = onlineMode,
                    onOnlineModeChange = ::updateOnlineMode,
                    onOpenGameForPeer = { peerId, peerName ->
                        pendingGameInvitePeerId = peerId
                        pendingGameInvitePeerName = peerName
                    },
                    onClearPendingGameInvite = {
                        pendingGameInvitePeerId = null
                        pendingGameInvitePeerName = null
                    },
                    pendingGameInvitePeerId = pendingGameInvitePeerId,
                    onChatBackupRestored = { restoreLocalData() },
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
                    onSelectMeshRecipient = { peerId ->
                        selectedMeshRecipientId = peerId
                        reconcileSelectedNearbyConnection()
                    },
                    connectedPeerStableId = hybridConnectedStableId,
                    hybridPeerStableIds = hybridPeerStableIds.toMap(),
                    hybridPeerAvatarIds = hybridPeerAvatarIds.toMap(),
                    nearbyDiscoverable = nearbyDiscoverable,
                    onNearbyDiscoverableChange = ::updateNearbyDiscoverability,
                    messages = chatMessages,
                    chatNotice = chatNotice,
                    contactIdentitySharingEnabled = contactIdentitySharingEnabled,
                    contactPhoneNumber = contactPhoneNumber,
                    onSaveContactPhoneNumber = ::updateContactPhoneNumber,
                    verifiedPeerPhoneNumbers = verifiedPeerPhoneNumbers.toMap(),
                    onContactIdentitySharingEnabledChange = ::updateContactIdentitySharingEnabled,
                    incomingRateBytesPerSecond = incomingRateBytesPerSecond,
                    incomingAverageRateBytesPerSecond = incomingAverageRateBytesPerSecond,
                    incomingPeakRateBytesPerSecond = incomingPeakRateBytesPerSecond,
                    incomingTransferredBytes = incomingTransferredBytes,
                    incomingTotalBytes = incomingTotalBytes,
                    outgoingTransferredBytes = outgoingTransferredBytes,
                    outgoingTotalBytes = outgoingTotalBytes,
                    outgoingRateBytesPerSecond = outgoingRateBytesPerSecond,
                    outgoingAverageRateBytesPerSecond = outgoingAverageRateBytesPerSecond,
                    outgoingPeakRateBytesPerSecond = outgoingPeakRateBytesPerSecond,
                    externalShareUris = pendingExternalShareUris,
                    onExternalShareConsumed = { pendingExternalShareUris = emptyList() },
                    receivedFiles = receivedFiles,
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
                    onGameInvite = ::inviteToGame,
                    onAcceptGameInvite = ::acceptGameInvite,
                    onRejectGameInvite = ::rejectGameInvite,
                    onGameMove = ::playGameMove,
                    onGameChat = ::sendGameChat,
                    onGameRematch = ::requestGameRematch,
                    onEndGame = ::endGame,
                    onSendFiles = ::sendFiles,
                    onSetGroupShareEndpoints = { endpoints -> pendingGroupShareEndpoints = endpoints },
                    onSendFolder = ::prepareAndSendFolder,
                    connectedNearbyPeers = connectedNearbyPeers.toMap(),
                    hasGroupShareRecipients = pendingGroupShareEndpoints.any { it in connectedNearbyPeers },
                    groupShareProgress = groupShareProgress.values.toList(),
                    onChooseGroupFiles = { endpoints -> pendingGroupShareEndpoints = endpoints },
                    onPauseGroupTransfer = { endpoint ->
                        if (transferGateway?.pauseForPeer(endpoint) == true) {
                            groupShareProgress[endpoint]?.let { groupShareProgress[endpoint] = it.copy(paused = true, canPause = false, status = "Sending paused") }
                        }
                    },
                    onResumeGroupTransfer = { endpoint ->
                        if (transferGateway?.resumeForPeer(endpoint) == true) {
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
                    activeOutgoingPreviewUri = activeOutgoingPreviewUri,
                    onSetOutgoingPreviewUri = { activeOutgoingPreviewUri = it },
                    onPauseOutgoingTransfer = {
                        val payloadId = outgoingTransferId?.substringAfter("nearby:")?.toLongOrNull()
                        if (payloadId != null && transferGateway?.pause(payloadId) == true) outgoingTransferPaused = true
                    },
                    onResumeOutgoingTransfer = {
                        val payloadId = outgoingTransferId?.substringAfter("nearby:")?.toLongOrNull()
                        if (payloadId != null && transferGateway?.resume(payloadId) == true) outgoingTransferPaused = false
                    },
                    incomingTransferName = incomingTransferName,
                    incomingTransferPayloadId = incomingTransferPayloadId,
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
                    nearbyIdentityId = localNeaRerIdentityId(),
                    ultraSpeedMode = ultraSpeedMode,
                    ultraSpeedRestartRequired = ultraSpeedRestartRequired,
                    onUltraSpeedModeChange = ::updateUltraSpeedMode,
                    onSaveDisplayName = ::saveDisplayName,
                    meshRelayEnabled = meshRelayEnabled,
                    onMeshRelayChange = ::updateMeshRelayEnabled,
                    onHybridConnect = { id ->
                        NeaRerIdentity.normalize(hybridPeerStableIds[id])?.let {
                            selectedMeshRecipientId = it
                            reconcileSelectedNearbyConnection()
                        }
                        val transport = nearbyTransport
                        if (transport == null) {
                            statusMessage = "Nearby is waking up. Please try again in a moment."
                        } else {
                            statusMessage = "Requesting a secure connection…"
                            transport.request(id) {
                                statusMessage = "Could not start the nearby connection. NeaRer is still searching; try again shortly."
                            }
                        }
                    },
                    nearbySearching = hybridSearching,
                    onFindNearby = ::startDiscovery,
                    onStopSearch = ::stopDiscovery,
                    onConnect = ::connectToDevice
                )
                } else {
                    NeaRerOnboarding(
                        publicId = localNeaRerIdentityId(),
                        onComplete = ::completeOnboarding
                    )
                }
                pendingHyperTransferOffer?.let { pending ->
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { decideHyperTransferOffer(false) },
                        shape = RoundedCornerShape(26.dp),
                        containerColor = Panel,
                        title = {
                            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Surface(shape = RoundedCornerShape(15.dp), color = Gold.copy(alpha = 0.13f), modifier = Modifier.size(48.dp)) {
                                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                        Text("↓", color = Gold, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                                Text("A file is ready for you", color = White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                                Text("Review it before you accept.", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Normal)
                            }
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(shape = CircleShape, color = Mint.copy(alpha = 0.14f), modifier = Modifier.size(30.dp)) {
                                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                            Text((connectedNearbyPeers[pending.endpointId] ?: pending.peerId).trim().firstOrNull()?.uppercase() ?: "N", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text("SENT BY", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                                        Text(connectedNearbyPeers[pending.endpointId] ?: pending.peerId, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(17.dp),
                                    color = Midnight,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Text("FILE DETAILS", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                                        Text(pending.offer.name, color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 19.sp)
                                        Text(
                                            android.text.format.Formatter.formatShortFileSize(this@MainActivity, pending.offer.sizeBytes),
                                            color = Mint,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text("Only accept files from people you trust. You decide what comes onto your phone.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = { decideHyperTransferOffer(true) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
                            ) { Text("Accept and receive", fontWeight = FontWeight.Bold) }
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

    /**
     * The public NeaRer ID belongs to this installation, not to the nearby radio
     * service. Create and durably store it before onboarding completes so the
     * first-run screen never waits for Nearby Connections to bind.
     */
    private fun localNeaRerIdentityId(): String {
        val prefs = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
        val stored = prefs.getString("nearer_stable_id", null)
        val identity = NeaRerIdentity.getOrCreate(stored)
        if (identity != stored) {
            check(prefs.edit().putString("nearer_stable_id", identity).commit()) {
                "Could not save this phone's NeaRer ID."
            }
        }
        return identity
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
                runCatching { nearbyTransport?.setProfile(cleanName, avatarId) }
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
        transferGateway = null
        messagingGateway = null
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
        statusMessage = if (bluetoothOn && wifiOn) {
            "NeaRer is ready. Nearby people will appear automatically while the app is open."
        } else {
            "Nearby discovery is active. Turn on both Wi-Fi and Bluetooth for the best nearby experience; mobile data is not needed."
        }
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
                runCatching { nearbyTransport?.setProfile(cleanName, avatarId) }
                var onlinePhotoSyncFailed = false
                val onlinePhotoToken = if (onlineMode && NeaRerOnlineApi.isConfigured) {
                    NeaRerOnlineSessionStore(this@MainActivity).readToken()
                } else null
                if (photoUri != null && newPhotoPath != null && !onlinePhotoToken.isNullOrBlank()) {
                    try {
                        NeaRerOnlineApi.uploadMyProfilePhoto(onlinePhotoToken, newPhotoPath)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        onlinePhotoSyncFailed = true
                    }
                }
                statusMessage = when {
                    photoUri != null && newPhotoPath == oldPhotoPath ->
                        "Your profile details were updated, but the new photo couldn't be saved. You can try again."
                    onlinePhotoSyncFailed ->
                        "Your photo is saved on this phone, but Online profile sync failed. Reconnect and try selecting the photo again."
                    photoUri != null && !onlinePhotoToken.isNullOrBlank() ->
                        "Your profile photo is saved on this phone and synced to your Online profile."
                    photoUri != null && onlineMode && NeaRerOnlineApi.isConfigured ->
                        "Your photo is saved on this phone. Sign in to your NeaRer account to sync it Online."
                    removePhoto && onlineMode ->
                        "Your photo was removed from this phone. Your Online profile photo is unchanged."
                    else -> "Your NeaRer profile has been updated."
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

    private fun saveDisplayName(rawName: String) {
        val cleanName = rawName.trim().replace(Regex("[\\r\\n|]"), " ").replace(Regex("\\s+"), " ").take(24)
        if (cleanName.isBlank()) { statusMessage = "Choose a name so nearby people know what to call you."; return }
        displayName = cleanName
        getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit().putString("display_name", cleanName).apply()
        nearbyTransport?.setDisplayName(cleanName)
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

    private fun updateOnlineMode(enabled: Boolean) {
        if (enabled == onlineMode) return
        getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
            .putBoolean("online_mode", enabled)
            .apply()
        onlineMode = enabled
        statusMessage = if (enabled) {
            "Online mode selected. Turn on mobile data or connect to Wi-Fi for NeaRer online services. Nearby chats and sharing remain available locally."
        } else {
            "Offline mode selected. NeaRer will prioritise features that work directly on your phone and nearby devices."
        }
    }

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
            "Ultra Speed Mode saved. Restart NeaRer on BOTH phones before searching. It uses a one-to-one connection strategy; actual speed depends on both phones and their link."
        } else {
            "Standard mode saved. Restart NeaRer to use flexible nearby connections again."
        }
    }

    /**
     * A service restart invalidates every endpoint handle. Clear live presence,
     * but preserve saved identities and local chat history for later reconnection.
     */
    private fun clearNearbyPresenceAfterServiceLoss() {
        val lostPeers = hybridPeerStableIds.toMap()
        val lostPeerIds = (lostPeers.values + meshRecipients.keys)
            .mapNotNull { NeaRerIdentity.normalize(it) }
            .toSet()
        lostPeerIds.forEach { peerId ->
            requeueInFlightChatMessages(peerId)
            NeaRerPeopleDirectory.markUnavailable(this, peerId)
            contactIdentityPeerOptIns.remove(peerId)
            contactIdentitySentForMutualOptIn.remove(peerId)
            verifiedPeerPhoneNumbers.remove(peerId)
            val directName = lostPeers.entries.firstOrNull { (_, value) ->
                NeaRerIdentity.normalize(value) == peerId
            }?.key?.let { hybridPeers[it] }
            val peerName = directName ?: meshRecipients[peerId]?.displayName
            peerName?.let { recordRecentlySeen(peerId, it) }
        }
        connectedNearbyPeers.clear()
        hybridPeers.clear()
        hybridPeerAvatarIds.clear()
        hybridPeerStableIds.clear()
        meshRecipients.clear()
        groupShareProgress.keys.toList().forEach { endpointId ->
            val progress = groupShareProgress[endpointId] ?: return@forEach
            if (!progress.status.contains("saved", ignoreCase = true) &&
                !progress.status.startsWith("Not sent:", ignoreCase = true)
            ) {
                groupShareProgress[endpointId] = progress.copy(
                    status = "Connection lost. Waiting to reconnect…",
                    paused = false,
                    canPause = false
                )
            }
        }
        pendingHyperTransferOffer = null
        hybridSearching = false
        pendingHybridEndpoint = null
        incomingRequesterName = null
        pairingCode = null
        if (outgoingTransferId?.startsWith("nearby:") == true) {
            outgoingTransferPaused = true
            chatNotice = "Nearby service restarted. Your saved transfer can continue when the same phone reconnects."
        }
        activeGame = activeGame?.let { it.copy(ready = false) }
        incomingGameInvite = null
        reconcileSelectedNearbyConnection()
    }

    /**
     * Rebinds the direct transport handle to the selected stable person.
     * Multiple connected endpoints must never make Chats use whichever peer
     * happened to connect last.
     */
    private fun reconcileSelectedNearbyConnection() {
        val rawSelectedId = selectedMeshRecipientId?.trim().orEmpty()
        val selectedId = if (rawSelectedId.isEmpty()) null else NeaRerIdentity.normalize(rawSelectedId)
        val hasInvalidSelection = rawSelectedId.isNotEmpty() && selectedId == null
        val selectedEndpoint = selectedId?.let { wanted ->
            NearbyPeerDisconnectPolicy.endpointForPeer(
                wanted,
                connectedNearbyPeers.keys.associateWith { hybridPeerStableIds[it].orEmpty() }
            )
        }
        val existingEndpoint = hybridConnectedEndpoint?.takeIf { it in connectedNearbyPeers }
        // Keep an existing transport handle alive while the user views a different
        // saved/offline person. Chat's exact-peer policy still blocks sending to the
        // wrong person, while in-flight work to the currently connected peer can finish.
        val resolvedEndpoint = selectedEndpoint ?: existingEndpoint
        hybridConnected = connectedNearbyPeers.isNotEmpty()
        if (resolvedEndpoint != null) {
            hybridConnectedEndpoint = resolvedEndpoint
            hybridConnectedStableId = NeaRerIdentity.normalize(hybridPeerStableIds[resolvedEndpoint])
            connectedDeviceName = connectedNearbyPeers[resolvedEndpoint]
            chatReady = !hasInvalidSelection && (selectedId == null || selectedEndpoint != null)
            connectionMessage = when {
                hasInvalidSelection -> "The selected nearby identity is not valid. Choose the person again."
                chatReady -> "Connected securely nearby."
                else -> "Your selected person is not directly connected. Another nearby connection is still available."
            }
        } else {
            hybridConnectedEndpoint = null
            hybridConnectedStableId = null
            connectedDeviceName = null
            chatReady = false
            connectionMessage = if (hybridConnected) {
                "Another nearby person is connected. Select them to chat or share directly."
            } else {
                "Not connected"
            }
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
        if (!bluetoothOn || !wifiOn) {
            finishDiscovery()
            statusMessage = if (!bluetoothOn && !wifiOn) {
                "Turn on Bluetooth and Wi-Fi to find nearby phones. Android will open the relevant system control; mobile data is not required."
            } else if (!bluetoothOn) {
                "Please switch Bluetooth on in the Android prompt, then tap Find nearby again."
            } else {
                "Please switch Wi-Fi on in Android settings, return to NeaRer, then tap Find nearby again."
            }
            // Android does not allow apps to silently enable radios. Ask the
            // operating system to show its user-controlled enable/settings UI.
            try {
                if (!bluetoothOn) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.BLUETOOTH_CONNECT
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        ActivityCompat.requestPermissions(
                            this,
                            arrayOf(Manifest.permission.BLUETOOTH_CONNECT),
                            REQUEST_DISCOVERY_PERMISSION
                        )
                        return
                    }
                    startActivity(Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE))
                } else {
                    val wifiSettingsIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Intent(Settings.Panel.ACTION_WIFI)
                    } else {
                        Intent(Settings.ACTION_WIFI_SETTINGS)
                    }
                    startActivity(wifiSettingsIntent)
                }
            } catch (_: Exception) {
                runCatching { startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
            }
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
            val transport = nearbyTransport
            if (transport == null) {
                approvalMessage = "Nearby service is not ready. Please try again."
                statusMessage = "Could not accept the request because the nearby connection service is unavailable."
                return
            }
            transport.accept(endpoint)
            approvalMessage = "Accepted here. Waiting for the other phone to accept…"
            statusMessage = "You accepted the request. The other phone must also accept before NeaRer can connect."
        } else {
            approvalDecision.offer(true)
            approvalMessage = "Approving connection…"
            statusMessage = "Approving the nearby connection…"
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
            var historyRestoreSucceeded = true
            val restored: List<ChatMessage> = try {
                withContext(Dispatchers.IO) {
                    traceStartupSection("NeaRer.readChatHistory") {
                        val stored = ChatHistoryStorage.read(this@MainActivity)
                        val messages = ArrayList<ChatMessage>()
                        if (!stored.isNullOrBlank()) {
                            // Stream one saved message object at a time. Retaining only the
                            // newest window avoids building a second full JSONArray tree at startup.
                            val newestItems = ChatHistorySnapshotReader.readNewestObjects(
                                stored, MAX_PERSISTED_CHAT_MESSAGES
                            )
                            messages.ensureCapacity(newestItems.size)
                            for (item in newestItems) {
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
                historyRestoreSucceeded = false
                chatHistoryRestorePending = true
                chatNotice = "NeaRer could not safely unlock saved chats. Your original history has been preserved; Chats is paused to protect it."
                emptyList()
            }

            // Never let an unreadable or failed migration be mistaken for an empty history.
            // Keeping restore pending prevents a later message write from replacing the saved ciphertext.
            if (!historyRestoreSucceeded) return@launch

            // Apply the snapshot on the main thread. Any live entries win for matching IDs.
            val merged = ChatHistoryRestorePolicy.merge(restored, chatMessages.toList())
            chatMessages.clear()
            chatMessages.addAll(merged)
            merged.filterNot { it.outgoing }.forEach { receivedMessageIds.add(it.id) }
            chatHistoryRestorePending = false
            trimChatMessages()
            // A nearby route can arrive while history is still restoring. Reconcile
            // the outbox after restore so those early callbacks are not missed.
            hybridConnectedStableId?.let(::sendPendingChatMessages)
            meshRecipients.keys.toList().forEach(::sendPendingChatMessages)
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
                                        val entry = ReceivedFileCatalogPolicy.create(
                                            displayName, canonical.name, canonical.length(),
                                            canonical.lastModified(), isBundle
                                        ) ?: return@forEach
                                        repairedEntries.add(entry)
                                        restoredFiles.add(ReceivedFile(entry.displayName, canonical, entry.isAppBundle))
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
                    received.displayName, file.name, file.length(), file.lastModified(), received.isAppBundle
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
    private fun rememberReceivedFile(displayName: String, file: File, isAppBundle: Boolean): Boolean {
        val folder = File(filesDir, "received")
        if (!folder.exists() && !folder.mkdirs()) return false
        val canonicalFolder = runCatching { folder.canonicalFile }.getOrNull() ?: return false
        val canonicalFile = runCatching { file.canonicalFile }.getOrNull() ?: return false
        if (!canonicalFile.isFile || canonicalFile.parentFile != canonicalFolder) return false
        val entry = ReceivedFileCatalogPolicy.create(
            displayName, canonicalFile.name, canonicalFile.length(), canonicalFile.lastModified(), isAppBundle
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
        receivedFiles.add(0, ReceivedFile(entry.displayName, canonicalFile, entry.isAppBundle))
        while (receivedFiles.size > ReceivedFileCatalogPolicy.MAX_ENTRIES) {
            receivedFiles.removeAt(receivedFiles.lastIndex)
        }
        return saved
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
        val localPeerId = messagingGateway?.localIdentityId().orEmpty()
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
            messagingGateway?.sendMesh(peerId, packet, eventId) == true
        } else false
        if (!sent && peerId == hybridConnectedStableId && !hybridConnectedEndpoint.isNullOrBlank() &&
            (meshRecipient == null || meshRecipient.isDirect)) {
            sent = messagingGateway?.sendDirect(packet, eventId, hybridConnectedEndpoint) == true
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
        val localPeerId = messagingGateway?.localIdentityId().orEmpty()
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
            messagingGateway?.sendMesh(peerId, packet, eventId) == true
        } else false
        if (!sent && peerId == hybridConnectedStableId && !hybridConnectedEndpoint.isNullOrBlank() &&
            (meshRecipient == null || meshRecipient.isDirect)) {
            sent = messagingGateway?.sendDirect(packet, eventId, hybridConnectedEndpoint) == true
        }
        if (!sent) {
            chatMessages[index] = previous
            persistMessages()
            chatNotice = "Reaction not sent. Reconnect to this person and try again."
        } else {
            chatNotice = "Reaction saved and queued for secure nearby delivery."
        }
    }

    private fun updateNearbyDiscoverability(enabled: Boolean) {
        nearbyDiscoverable = enabled
        getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
            .putBoolean("nearby_discoverable", enabled).apply()
        nearbyTransport?.setDiscoverable(enabled)
        statusMessage = if (enabled) {
            "Your NeaRer profile can appear to nearby phones."
        } else {
            "You are hidden from nearby discovery. You can still find other people."
        }
    }

    private fun updateContactPhoneNumber(raw: String) {
        val cleaned = raw.trim().take(24)
        if (cleaned.isNotBlank() && ContactIdentityDisclosureCodec.normalizePhoneNumber(cleaned) == null) {
            chatNotice = "Enter a valid phone number with its country code."
            return
        }
        contactPhoneNumber = cleaned
        getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
            .putString("optional_phone_number", cleaned.ifBlank { null }).apply()
        if (cleaned.isBlank() && contactIdentitySharingEnabled) {
            updateContactIdentitySharingEnabled(false)
            return
        }
        if (contactIdentitySharingEnabled) {
            connectedNearbyPeers.keys.mapNotNull { endpoint ->
                messagingGateway?.stableIdentityForEndpoint(endpoint)?.takeIf { it.isNotBlank() }
            }.toMutableSet().apply { hybridConnectedStableId?.let(::add) }
                .filter { it in contactIdentityPeerOptIns }
                .forEach { sendContactIdentityDisclosure(it, includePhone = true) }
        }
        chatNotice = if (cleaned.isBlank()) "Your phone number was cleared from this NeaRer profile."
            else "Your phone number was saved on this device."
    }

    private fun updateContactIdentitySharingEnabled(enabled: Boolean) {
        val preferences = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
        if (enabled && ContactIdentityDisclosureCodec.normalizePhoneNumber(contactPhoneNumber) == null) {
            contactIdentitySharingEnabled = false
            chatNotice = "Add a valid phone number with its country code before enabling contact matching."
            return
        }
        contactIdentitySharingEnabled = enabled
        preferences.edit().putBoolean("contact_identity_sharing_enabled", enabled).apply()
        if (!enabled) {
            verifiedPeerPhoneNumbers.clear()
            contactIdentityPeerOptIns.clear()
            contactIdentitySentForMutualOptIn.clear()
        }
        val connectedIds = connectedNearbyPeers.keys.mapNotNull { endpoint ->
            messagingGateway?.stableIdentityForEndpoint(endpoint)?.takeIf { it.isNotBlank() }
        }.toMutableSet()
        hybridConnectedStableId?.let(connectedIds::add)
        connectedIds.forEach { peerId ->
            sendContactIdentityDisclosure(peerId, includePhone = enabled && peerId in contactIdentityPeerOptIns)
        }
        chatNotice = if (enabled) {
            "Contact matching is on. Your number is shared only with authenticated NeaRer peers who also opt in."
        } else {
            "Contact matching is off. Your phone number will no longer be shared for matching."
        }
    }

    private fun sendContactIdentityDisclosure(peerId: String, includePhone: Boolean = false) {
        val target = NeaRerIdentity.normalize(peerId) ?: return
        val packet = ContactIdentityDisclosureCodec.encode(
            messagingGateway?.localIdentityId().orEmpty(),
            contactPhoneNumber,
            contactIdentitySharingEnabled,
            includePhone = includePhone && contactIdentitySharingEnabled && target in contactIdentityPeerOptIns
        ) ?: return
        messagingGateway?.sendToPeerIds(packet, setOf(target))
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
            val preferences = getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
            val hasAskedBefore = preferences.getBoolean("notification_permission_requested", false)
            if (!hasAskedBefore || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                preferences.edit().putBoolean("notification_permission_requested", true).apply()
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7901)
                return
            }
        }

        // Permission is already granted, or Android has stopped showing the
        // permission prompt. Take the member to the real app notification page.
        val notificationSettings = if (Build.VERSION.SDK_INT >= 26) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(
                Settings.EXTRA_APP_PACKAGE,
                packageName
            )
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        }
        try {
            startActivity(notificationSettings)
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                chatNotice = "Open Android Settings, choose Apps, then NeaRer to manage message notifications."
            }
        }
    }

    private fun sendTypingIndicator(peerId: String?, typing: Boolean) {
        val target = peerId?.takeIf { ChatReactionPolicy.isValidActor(it) } ?: return
        val packet = JSONObject()
            .put("version", 1)
            .put("typing", typing)
            .put("expiresAt", if (typing) System.currentTimeMillis() + 2_000L else System.currentTimeMillis())
        messagingGateway?.sendToPeerIds("NR_TYPING:$packet", setOf(target))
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
            val queued = messagingGateway?.sendDurableToPeerIds(packet, setOf(peerId)) == true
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
        if (messagingGateway?.sendDurableToPeerIds(packet, setOf(peerId)) != true) {
            chatMessages.clear()
            chatMessages.addAll(previousMessages)
            persistMessages()
            chatNotice = "Deletion could not be queued. The original message was restored on this phone."
            return false
        }
        chatNotice = "Message deleted for everyone."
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
        if (index < 0) return true
        val message = chatMessages[index]
        if (message.deletedForEveryone) return true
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
        if (persistMessages()) return true
        chatMessages.clear()
        chatMessages.addAll(previousMessages)
        chatNotice = "A deletion arrived but could not be saved. Delivery was not confirmed."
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

    private fun persistMessages(): Boolean {
        // Never replace durable history with a partial in-memory list during restore.
        if (chatHistoryRestorePending) return false
        return try {
            val array = JSONArray()
            chatMessages.takeLast(MAX_PERSISTED_CHAT_MESSAGES).forEach { message ->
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
                    .put("reactions", JSONObject(message.reactions)))
            }
            // commit() is intentional here: a delivery receipt must follow the disk write,
            // not just an in-memory SharedPreferences update queued by apply().
            // Encrypt before the durable commit; delivery acknowledgements must follow disk persistence.
            ChatHistoryStorage.write(this, array.toString())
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

    private fun sendChatMessage(rawText: String, replyTarget: ChatMessage? = null): Boolean {
        if (chatHistoryRestorePending) {
            chatNotice = "Restoring your messages. Please try sending again in a moment."
            return false
        }
        val body = rawText.trim()
        if (body.isEmpty()) return false
        if (replyTarget?.deletedForEveryone == true) {
            chatNotice = "You cannot reply to a message that was deleted for everyone."
            return false
        }
        val id = UUID.randomUUID().toString()
        val targetPeerId = selectedMeshRecipientId ?: hybridConnectedStableId
        val conversationIdForReply = targetPeerId ?: connectedDeviceName?.let { "direct:$it" }.orEmpty()
        val replyQuote = if (replyTarget != null) ChatReplyPolicy.createQuote(
            replyTarget, conversationIdForReply, if (replyTarget.outgoing) displayName else replyTarget.conversationName
        ) else null
        if (replyTarget != null && replyQuote == null) {
            chatNotice = "That message cannot be quoted in this conversation."
            return false
        }
        val meshRecipient = targetPeerId?.let { meshRecipients[it] }
        // Saved conversations remain writable while their person is out of range.
        // Queue against that stable identity only; never reroute to another peer.
        if (meshRecipient == null && !targetPeerId.isNullOrBlank() &&
            targetPeerId != hybridConnectedStableId
        ) {
            val savedPerson = NeaRerPeopleDirectory.find(this, targetPeerId)
            if (savedPerson != null) {
                chatMessages.add(ChatMessage(
                    id, body, outgoing = true, delivery = "Queued",
                    conversationId = savedPerson.peerId,
                    conversationName = savedPerson.displayName,
                    replyToMessageId = replyQuote?.messageId,
                    replyToPreview = replyQuote?.preview,
                    replyToSender = replyQuote?.sender
                ))
                if (!persistMessages()) {
                    chatMessages.removeAll { it.id == id }
                    chatNotice = "NeaRer could not save this message on your phone. It was not queued."
                    return false
                }
                trimChatMessages()
                chatNotice = "Saved for " + savedPerson.displayName + ". NeaRer will retry when that same person reconnects."
                return true
            }
        }
        if (meshRecipient != null) {
            chatMessages.add(ChatMessage(
                id, body, outgoing = true, delivery = "Sending…",
                conversationId = meshRecipient.peerId,
                conversationName = meshRecipient.displayName,
                replyToMessageId = replyQuote?.messageId, replyToPreview = replyQuote?.preview,
                replyToSender = replyQuote?.sender
            ))
            if (!persistMessages()) {
                chatMessages.removeAll { it.id == id }
                chatNotice = "NeaRer could not save this message on your phone. It was not sent."
                return false
            }
            trimChatMessages()
            var sent = messagingGateway?.sendMesh(meshRecipient.peerId, body, id, replyQuote) == true
            // Preserve the proven direct-chat path if the new recipient-encrypted route
            // cannot be used for a directly connected peer.
            if (!sent && meshRecipient.isDirect &&
                meshRecipient.peerId == hybridConnectedStableId && hybridConnectedEndpoint != null) {
                sent = messagingGateway?.sendDirect(body, id, hybridConnectedEndpoint!!, replyQuote) == true
            }
            if (!sent) {
                val index = chatMessages.indexOfFirst { it.id == id }
                if (index >= 0) chatMessages[index] = chatMessages[index].copy(delivery = "Queued")
                persistMessages()
                chatNotice = "No working secure route to ${meshRecipient.displayName}. Your message is saved and will retry when the route is ready."
                return true
            }
            chatNotice = if (meshRecipient.isDirect) {
                "Sent over the secure nearby link • waiting for final delivery."
            } else {
                "Queued for ${meshRecipient.displayName} through ${meshRecipient.hopCount} relay(s). Only that recipient can read it."
            }
            return true
        }
        // Never fall back to a different connected phone when the user selected
        // a remote mesh recipient whose route has disappeared.
        if (selectedMeshRecipientId != null && selectedMeshRecipientId != hybridConnectedStableId) {
            chatNotice = "That recipient is no longer reachable. NeaRer has not sent the message to someone else."
            return false
        }
        if (!chatReady) return false
        if (hybridConnected) {
            val targetEndpoint = hybridConnectedEndpoint
            if (targetEndpoint.isNullOrBlank()) {
                chatNotice = "Your private connection is not ready. Reconnect to the person before sending."
                return false
            }
            // Add the pending bubble before dispatch so a very fast receipt cannot race the UI.
            chatMessages.add(ChatMessage(
                id, body, outgoing = true, delivery = "Sending…",
                conversationId = messagingGateway?.stableIdentityForEndpoint(targetEndpoint).orEmpty(),
                conversationName = messagingGateway?.displayNameForEndpoint(targetEndpoint).orEmpty(),
                replyToMessageId = replyQuote?.messageId, replyToPreview = replyQuote?.preview,
                replyToSender = replyQuote?.sender
            ))
            if (!persistMessages()) {
                chatMessages.removeAll { it.id == id }
                chatNotice = "NeaRer could not save this message on your phone. It was not sent."
                return false
            }
            trimChatMessages()
            if (messagingGateway?.sendDirect(body, id, targetEndpoint, replyQuote) != true) {
                val index = chatMessages.indexOfFirst { it.id == id }
                if (index >= 0) chatMessages[index] = chatMessages[index].copy(delivery = "Queued")
                persistMessages()
                chatNotice = "Connection interrupted. Your message is saved and will retry when this person reconnects."
                return true
            }
            chatNotice = "Sent over the offline link • waiting for the recipient's NeaRer app to acknowledge it."
            return true
        }
        if (!LegacySocketChatPolicy.mayUseSocketChat()) {
            chatNotice = "This older Wi-Fi Direct link is not encrypted for chat. Your message was kept private. Reconnect through NeaRer Nearby Connections to send it securely."
            return false
        }
        // Deliberately no plaintext socket-chat implementation remains here.
        chatNotice = "Private chat requires an authenticated, encrypted Nearby Connections session."
        return false
    }


    /**
     * Retries locally queued one-to-one messages when a secure route to the same
     * stable NeaRer identity becomes available. The original message ID is reused
     * so the receiver's existing duplicate suppression remains effective.
     */
    private fun sendPendingChatMessages(peerId: String) {
        val stablePeerId = NeaRerIdentity.normalize(peerId) ?: return
        if (chatHistoryRestorePending) return
        val pending = ChatOutboxPolicy.pendingMessages(chatMessages.toList(), stablePeerId)
        pending.forEach { queued ->
            // A persisted Sending state is recoverable after process death, but must not
            // be dispatched twice while this process already has an accepted send in flight.
            if (!chatOutboxInFlight.add(queued.id)) return@forEach
            val index = chatMessages.indexOfFirst { it.id == queued.id }
            if (index < 0) {
                chatOutboxInFlight.remove(queued.id)
                return@forEach
            }
            val before = chatMessages[index]
            chatMessages[index] = before.copy(delivery = "Sending…")
            if (!persistMessages()) {
                chatMessages[index] = before
                chatOutboxInFlight.remove(queued.id)
                chatNotice = "A saved message is waiting. NeaRer could not update its retry state yet."
                return
            }
            val quote = if (
                before.replyToMessageId != null &&
                !before.replyToPreview.isNullOrBlank() &&
                !before.replyToSender.isNullOrBlank()
            ) {
                ChatReplyPolicy.Quote(
                    before.replyToMessageId,
                    before.replyToPreview,
                    before.replyToSender
                )
            } else null
            val meshRecipient = meshRecipients[stablePeerId]
            var sent = meshRecipient != null &&
                messagingGateway?.sendMesh(stablePeerId, before.body, before.id, quote) == true
            if (!sent && stablePeerId == hybridConnectedStableId && !hybridConnectedEndpoint.isNullOrBlank()) {
                sent = messagingGateway?.sendDirect(before.body, before.id, hybridConnectedEndpoint!!, quote) == true
            }
            if (!sent) {
                chatOutboxInFlight.remove(before.id)
                val currentIndex = chatMessages.indexOfFirst { it.id == before.id }
                if (currentIndex >= 0) chatMessages[currentIndex] = before.copy(delivery = "Queued")
                persistMessages()
            } else {
                chatNotice = "Retrying a saved message to " + before.conversationName + " over the secure nearby link."
            }
        }
    }

    /**
     * If a secure route disappears before a receipt arrives, release its local
     * in-flight guard and put the same message ID back in the durable outbox.
     * A late delivery of the original copy is safe because the receiver already
     * deduplicates message IDs.
     */
    private fun requeueInFlightChatMessages(peerId: String) {
        val stablePeerId = NeaRerIdentity.normalize(peerId) ?: return
        var changed = false
        chatMessages.indices.forEach { index ->
            val message = chatMessages[index]
            if (message.outgoing && NeaRerIdentity.normalize(message.conversationId) == stablePeerId &&
                message.delivery in setOf("Sending…", "Sending...")
            ) {
                chatOutboxInFlight.remove(message.id)
                chatMessages[index] = message.copy(delivery = "Queued")
                changed = true
            }
        }
        if (changed && !persistMessages()) {
            chatNotice = "Connection ended. Your pending message retry state could not be saved yet."
        }
    }

    private fun persistCommunityData(): Boolean {
        if (communityRestorePending) {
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
            ) }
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
                .putString("community_delivery_refs", deliveryRefs.toString())
                .commit()
            communityDataDirty = !saved
            saved
        } catch (_: Exception) {
            communityDataDirty = true
            false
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
                                add(CommunityGroup(
                                    item.getString("code"),
                                    item.optString("name"),
                                    (0 until members.length()).map { members.optString(it) },
                                    item.optString("ownerPeerId"),
                                    (0 until memberPeerIds.length()).map { memberPeerIds.optString(it) }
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
        if (messagingGateway?.sendDirect(body) == true) return true
        communityNotice = "Community and game messages require an authenticated, encrypted Nearby Connections session."
        return false
    }

    private fun sendCommunityToPeerIds(body: String, targetPeerIds: Set<String>): Boolean =
        messagingGateway?.sendToPeerIds(body, targetPeerIds) == true

    private fun sendCommunityToNames(body: String, targetNames: Set<String>): Boolean {
        if (messagingGateway?.sendToNames(body, targetNames) == true) return true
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
        val localPeerId = messagingGateway?.localIdentityId().orEmpty()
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
        val announced = messagingGateway?.sendDirect(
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
        val localPeerId = messagingGateway?.localIdentityId().orEmpty()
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
        val joinSent = messagingGateway?.sendDirect(
            "NR_COMMUNITY:" + JSONObject().put("type", "group_join").put("code", code).put("sender", displayName)
        ) == true
        communityNotice = if (joinSent) {
            "Group $code saved locally. Waiting for the verified group roster."
        } else {
            "Group $code saved locally. Connect through NeaRer Nearby to request verified membership."
        }
    }
    private fun sendGroupMembers(code: String, targetPeerIds: Set<String>? = null) {
        val group = communityGroups.firstOrNull { it.code == code } ?: return
        val localPeerId = messagingGateway?.localIdentityId().orEmpty()
        if (group.ownerPeerId != localPeerId) return
        val recipients = (targetPeerIds ?: group.memberPeerIds.toSet()) - localPeerId
        if (recipients.isEmpty()) return
        val packet = JSONObject()
            .put("type", "group_members")
            .put("code", code)
            .put("ownerPeerId", group.ownerPeerId)
            .put("members", JSONArray(group.members))
            .put("memberPeerIds", JSONArray(group.memberPeerIds))
        // A roster contains private membership metadata. Send only to authenticated
        // stable identities already recorded in this group's member roster.
        messagingGateway?.sendToPeerIds("NR_COMMUNITY:$packet", recipients)
    }

    private fun syncCommunityRostersForPeer(peerId: String) {
        if (peerId.isBlank()) return
        val localPeerId = messagingGateway?.localIdentityId().orEmpty()
        communityGroups
            .filter { it.ownerPeerId == localPeerId && peerId in it.memberPeerIds }
            .forEach { sendGroupMembers(it.code, setOf(peerId)) }
    }

    private fun sendCommunityGroupMessage(raw: String) {
        val code = selectedCommunityCode ?: return
        val group = communityGroups.firstOrNull { it.code == code } ?: return
        val body = raw.trim().take(1500)
        if (body.isBlank()) return
        val id = UUID.randomUUID().toString()
        val localPeerId = messagingGateway?.localIdentityId().orEmpty()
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
        if (transport == null || group.ownerPeerId.isBlank() || localPeerId !in group.memberPeerIds) {
            communityNotice = "Secure group messaging needs a synced identity roster. The message is saved on this phone."
            return
        }
        val targetPeerIds = group.memberPeerIds.filter { it != localPeerId }.toSet()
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
                            val localId = messagingGateway?.localIdentityId().orEmpty()
                            communityGroups[i] = old.copy(
                                members = (old.members + sender).distinct(),
                                ownerPeerId = owner,
                                memberPeerIds = (old.memberPeerIds + senderId + localId).filter { it.isNotBlank() }.distinct()
                            )
                            persistCommunityData()
                        }
                    }
                }
                "group_join" -> {
                    val i = communityGroups.indexOfFirst { it.code == code }
                    val senderId = NeaRerIdentity.normalize(senderPeerId)
                    val localId = messagingGateway?.localIdentityId().orEmpty()
                    if (i >= 0 && senderId != null && TrustedPeerKeyStore.hasPinnedPeer(this, senderId)) {
                        val old = communityGroups[i]
                        if (old.ownerPeerId == localId) {
                            if (old.memberPeerIds.size >= 100 && senderId !in old.memberPeerIds) {
                                communityNotice = "This community has reached its 100-member identity roster limit."
                            } else {
                                communityGroups[i] = old.copy(
                                    members = (old.members + sender).distinct(),
                                    memberPeerIds = (old.memberPeerIds + senderId).distinct()
                                )
                                if (persistCommunityData()) sendGroupMembers(code)
                            }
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
                        val localId = messagingGateway?.localIdentityId().orEmpty()
                        val validatedIds = if (claimedOwner == senderId && owner != null) {
                            CommunityRosterPolicy.validateRoster(owner, senderId, incomingIds, localId)
                        } else null
                        if (validatedIds != null) {
                            val namesArray = packet.optJSONArray("members") ?: JSONArray()
                            val members = (0 until namesArray.length()).map { namesArray.optString(it) }
                                .filter { it.isNotBlank() }.distinct()
                            val firstCoordinator = old.ownerPeerId.isBlank()
                            communityGroups[i] = old.copy(
                                members = members,
                                ownerPeerId = owner.orEmpty(),
                                memberPeerIds = validatedIds
                            )
                            if (persistCommunityData() && firstCoordinator) {
                                communityNotice = "Group identity roster anchored to $sender. Confirm this is the trusted person who shared the group code before sending private group messages."
                            }
                        }
                    }
                }
                "group_read_receipt" -> {
                    val group = communityGroups.firstOrNull { it.code == code }
                    val localPeerId = messagingGateway?.localIdentityId().orEmpty()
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
                    val invitedPeer = LudoInviteAdmissionPolicy.canAccept(game.restrictedInvitePeerIds, senderPeerId)
                    if (rosterOpen && invitedPeer && !alreadyJoined) {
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
                                remotePeerIds = remoteIds,
                                restrictedInvitePeerIds = LudoInviteAdmissionPolicy.afterAccept(
                                    game.restrictedInvitePeerIds, senderPeerId
                                )
                            )
                            activeGame = updated
                            sendLudoState(updated)
                            communityNotice = "$sender joined as ${nextColor.name}. ${expanded.players.size}/4 seats filled."
                        }
                    } else if (game.isHost && game.matchId == packet.optString("matchId") &&
                        !alreadyJoined) {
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
                            if (LudoNetworkStatePolicy.canApplySnapshot(state, game.localColor, assignedColor)) {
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
                        val action = packet.optString("action")
                        val token = packet.optInt("token", -1)
                        if (senderColor != null && LudoHostActionPolicy.canApply(
                                game.state, senderColor, packet.optLong("revision", -1L),
                                game.revision, action, token
                            )) {
                            applyHostLudoAction(game, action, token)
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
        val targetPeerId = pendingGameInvitePeerId?.takeIf { it.isNotBlank() }
        val targetName = pendingGameInvitePeerName?.takeIf { it.isNotBlank() }
        fun sendInvite(packet: JSONObject): Boolean {
            return if (targetPeerId != null) {
                sendLudoPacket(packet, targetName?.let { setOf(it) } ?: emptySet(), setOf(targetPeerId))
            } else {
                sendCommunityPacket(packet)
            }
        }
        fun clearTarget() {
            pendingGameInvitePeerId = null
            pendingGameInvitePeerName = null
        }

        val existing = activeGame
        if (existing != null) {
            val canAdd = existing.isHost && existing.state.players.size < 4 &&
                existing.state.turnNumber == 1L && existing.state.diceValue == null && !existing.state.isFinished
            if (!canAdd) {
                clearTarget()
                communityNotice = "This Ludo table is already playing or has four players."
                return
            }
            val sent = sendInvite(
                JSONObject().put("type", "ludo_invite")
                    .put("matchId", existing.matchId).put("sender", displayName)
            )
            if (sent && targetPeerId != null && existing.restrictedInvitePeerIds != null) {
                activeGame = existing.copy(restrictedInvitePeerIds = existing.restrictedInvitePeerIds + targetPeerId)
            }
            clearTarget()
            communityNotice = when {
                sent && targetName != null -> "Invitation sent to $targetName. ${existing.state.players.size}/4 seats filled."
                sent -> "Invitation sent. ${existing.state.players.size}/4 seats filled."
                targetName != null -> "$targetName is no longer connected. Open People to reconnect."
                else -> "No additional nearby players are connected."
            }
            return
        }
        if (targetPeerId == null && !hybridConnected && !chatReady) {
            clearTarget()
            communityNotice = "Connect to nearby NeaRer phones first."
            return
        }
        val id = UUID.randomUUID().toString()
        val initial = LudoEngine.newGame(mapOf(LudoColor.RED to displayName), playerColors = listOf(LudoColor.RED))
        activeGame = LudoNetworkMatch(
            id, initial, LudoColor.RED, true, "Waiting for players…", false,
            restrictedInvitePeerIds = targetPeerId?.let { setOf(it) }
        )
        gameChatMessages.clear()
        val sent = sendInvite(
            JSONObject().put("type", "ludo_invite").put("matchId", id).put("sender", displayName)
        )
        clearTarget()
        if (!sent) {
            activeGame = null
            communityNotice = if (targetName != null) {
                "$targetName is no longer connected. Open People to reconnect."
            } else {
                "No connected NeaRer phone could receive the invitation."
            }
        } else {
            communityNotice = if (targetName != null) {
                "Ludo invitation sent to $targetName."
            } else {
                "Ludo room opened. Invite up to three nearby players."
            }
        }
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
        return try {
            snapshot ?: return null
            val array = snapshot.optJSONArray("players") ?: return null
            if (array.length() !in 2..4) return null
            val players = (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                val color = LudoColor.valueOf(item.getString("color"))
                val tokenArray = item.getJSONArray("tokens")
                if (tokenArray.length() != 4) return null
                val tokens = (0 until 4).map { LudoToken(tokenArray.getInt(it)) }
                LudoPlayer(color, item.optString("name").trim().take(20), item.optBoolean("computer"), tokens)
            }
            val current = snapshot.optInt("current", -1)
            val rawDice = snapshot.optInt("dice", 0)
            if (rawDice !in 0..6) return null
            val winner = snapshot.optString("winner").takeIf { it.isNotBlank() }?.let { LudoColor.valueOf(it) }
            val state = LudoGameState(
                players = players,
                currentPlayerIndex = current,
                diceValue = rawDice.takeIf { it in 1..6 },
                winner = winner,
                turnNumber = snapshot.optLong("turn", 1L),
                consecutiveSixes = snapshot.optInt("sixes", 0)
            )
            state.takeIf(LudoNetworkStatePolicy::isValid)
        } catch (_: Exception) {
            null
        }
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
                messagingGateway?.sendToNames("NR_COMMUNITY:$syncPacket", setOf(game.opponentName)) == true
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
            if (payloadId != null && endpoint != null) transferGateway?.cancel(payloadId)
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
        val expectedGroupEndpoints = pendingGroupShareEndpoints.distinct()
        val groupShareRequested = expectedGroupEndpoints.isNotEmpty()
        val expectedSelectedPeerId = NeaRerIdentity.normalize(hybridConnectedStableId)
        if (groupShareRequested && expectedGroupEndpoints.none { it in connectedNearbyPeers }) {
            chatNotice = "The selected nearby person is no longer connected. Reconnect before sharing this folder."
            return
        }
        if (!groupShareRequested && !NearbyPeerDisconnectPolicy.isSelectedPeerDirectlyConnected(
                selectedMeshRecipientId, hybridConnectedStableId, hybridConnectedEndpoint, connectedNearbyPeers.keys
            )
        ) {
            chatNotice = "Connect directly to the selected person before sharing this folder."
            return
        }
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
                    if (nearbyQueueRestorePending || outgoingTransferId != null ||
                        pendingNearbyFileQueue.isNotEmpty() || currentNearbyQueuedFile != null ||
                        nearbyQueueMetadataLookupPending
                    ) {
                        chatNotice = "Finish or cancel the current transfer job before sharing this folder."
                        return@runOnUiThread
                    }
                    if (pendingGroupShareEndpoints.distinct() != expectedGroupEndpoints) {
                        chatNotice = "Your selected recipients changed while preparing the folder. Please choose it again."
                        return@runOnUiThread
                    }
                    if (groupShareRequested) {
                        val activeEndpoints = expectedGroupEndpoints.filter { it in connectedNearbyPeers }
                        if (activeEndpoints.isEmpty()) {
                            chatNotice = "The selected people are no longer connected. Reconnect and choose the folder again."
                            return@runOnUiThread
                        }
                        groupShareProgress.clear()
                        expectedGroupEndpoints.forEach { endpointId ->
                            val peerName = connectedNearbyPeers[endpointId] ?: "Nearby phone"
                            val status = if (endpointId in activeEndpoints) "Getting files ready" else "Not sent: phone disconnected"
                            groupShareProgress[endpointId] = SharePeerProgress(peerName, rootName, 0f, status, endpointId = endpointId)
                        }
                        val results = transferGateway?.sendBundleToPeers(activeEndpoints, rootName, sources).orEmpty()
                        val accepted = results.filterValues { it }.keys
                        expectedGroupEndpoints.filter { it !in accepted }.forEach { endpointId ->
                            val previous = groupShareProgress[endpointId] ?: SharePeerProgress(
                                connectedNearbyPeers[endpointId] ?: "Nearby phone", rootName, 0f, "Not sent", endpointId = endpointId
                            )
                            groupShareProgress[endpointId] = previous.copy(
                                status = if (endpointId !in activeEndpoints) "Not sent: phone disconnected" else "Not sent: could not start"
                            )
                        }
                        pendingGroupShareEndpoints = emptyList()
                        if (accepted.isNotEmpty()) {
                            outgoingTransferId = "group:preparing"
                            outgoingProgress = 0f
                            outgoingTransferPaused = false
                            chatNotice = "Preparing this folder for ${accepted.size} phones. Each phone has its own progress."
                        } else {
                            outgoingTransferId = null
                            chatNotice = "No folder was sent. Check the phones marked Not sent and try again."
                        }
                        return@runOnUiThread
                    }
                    val stillSelectedDirect = NearbyPeerDisconnectPolicy.isSelectedPeerDirectlyConnected(
                        selectedMeshRecipientId, hybridConnectedStableId, hybridConnectedEndpoint, connectedNearbyPeers.keys
                    )
                    val endpoint = hybridConnectedEndpoint
                    if (!stillSelectedDirect || endpoint == null ||
                        NeaRerIdentity.normalize(hybridConnectedStableId) != expectedSelectedPeerId
                    ) {
                        chatNotice = "Your selected person's connection changed while preparing the folder. Please choose it again."
                        return@runOnUiThread
                    }
                    val started = transferGateway?.sendBundle(endpoint, rootName, sources) == true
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

    /**
     * Drain a group share one recipient at a time. This avoids rejecting later
     * recipients when the device's safe transfer-concurrency window is one.
     * Each recipient still gets an independent transfer and saved/failed result.
     */
    private fun startNextGroupBundleRecipient() {
        if (groupBundleInFlightEndpoint != null) return
        while (pendingGroupBundleEndpoints.isNotEmpty()) {
            val endpoint = pendingGroupBundleEndpoints.removeFirst()
            val peerName = connectedNearbyPeers[endpoint]
            if (peerName.isNullOrBlank()) {
                groupShareProgress[endpoint]?.let {
                    groupShareProgress[endpoint] = it.copy(status = "Not sent: phone disconnected")
                }
                continue
            }
            groupShareProgress[endpoint]?.let {
                groupShareProgress[endpoint] = it.copy(
                    progress = 0f,
                    status = "Getting files ready",
                    paused = false,
                    canPause = false
                )
            }
            groupBundleInFlightEndpoint = endpoint
            val started = transferGateway?.sendBundle(
                endpoint,
                pendingGroupBundleName,
                pendingGroupBundleSources
            ) == true
            if (started) {
                outgoingTransferId = "group:preparing"
                outgoingProgress = 0f
                outgoingTransferPaused = false
                chatNotice = "Sending to $peerName. NeaRer will continue with the next person when this phone is saved."
                return
            }
            groupBundleInFlightEndpoint = null
            groupShareProgress[endpoint]?.let {
                groupShareProgress[endpoint] = it.copy(status = "Not sent: could not start")
            }
        }
        pendingGroupBundleSources = emptyList()
        groupBundleInFlightEndpoint = null
        outgoingTransferId = null
        outgoingProgress = 0f
        outgoingTransferPaused = false
        val saved = groupShareProgress.values.count { it.status == "Saved and verified" }
        val delivered = groupShareProgress.values.count { it.status.startsWith("Delivered ·") }
        val failed = groupShareProgress.values.count { it.status.startsWith("Not sent:") }
        chatNotice = when {
            failed == 0 && delivered == 0 -> "Files saved and verified on all selected phones."
            failed == 0 -> "Group share finished: $saved saved and verified; $delivered delivered, but receiver save was not confirmed."
            saved == 0 && delivered == 0 -> "No files were saved or delivered. Check the phones marked Not sent and try again."
            else -> "Group share finished: $saved saved and verified, $delivered delivered (save unconfirmed), $failed not sent."
        }
    }

    private fun sendFiles(uris: List<Uri>): Boolean {
        val selected = uris.distinct()
        if (selected.isEmpty()) return false
        if (fileSelectionCheckPending) {
            chatNotice = "NeaRer is still checking the previous file selection."
            return false
        }
        val expectedGroupEndpoints = pendingGroupShareEndpoints.distinct()
        val groupShareRequested = expectedGroupEndpoints.isNotEmpty()
        val connectedGroupEndpoints = expectedGroupEndpoints.filter { it in connectedNearbyPeers }
        if (groupShareRequested && connectedGroupEndpoints.isEmpty()) {
            chatNotice = "The selected nearby person is no longer connected. Reconnect to them before sending."
            return false
        }
        val selectedNearbyDirect = NearbyPeerDisconnectPolicy.isSelectedPeerDirectlyConnected(
            selectedMeshRecipientId, hybridConnectedStableId, hybridConnectedEndpoint, connectedNearbyPeers.keys
        )
        if (!groupShareRequested && NeaRerIdentity.normalize(selectedMeshRecipientId) != null && !selectedNearbyDirect) {
            chatNotice = "The selected person is not directly connected. Reconnect to them before sending."
            return false
        }
        // A general Nearby connection is not enough: non-group Share sends only
        // through the exact selected direct Chat route. Group Share uses only its
        // explicitly selected live endpoints and never falls back to another peer.
        val selectedForNearby = if (groupShareRequested) true else selectedNearbyDirect
        val expectedPeerId = if (groupShareRequested) {
            connectedGroupEndpoints.mapNotNull { endpoint ->
                NeaRerIdentity.normalize(hybridPeerStableIds[endpoint])
                    ?: NeaRerIdentity.normalize(messagingGateway?.stableIdentityForEndpoint(endpoint))
            }.firstOrNull()
        } else if (selectedForNearby) {
            hybridConnectedStableId
        } else {
            null
        }
        val expectedDirectSocket = if (selectedForNearby) null else peerSocket
        if (selectedForNearby) {
            if (nearbyQueueRestorePending) {
                chatNotice = "NeaRer is checking your saved transfer. Please try sending again in a moment."
                return false
            }
            if (outgoingTransferId != null || pendingNearbyFileQueue.isNotEmpty() ||
                currentNearbyQueuedFile != null || nearbyQueueMetadataLookupPending
            ) {
                chatNotice = "Finish or cancel the current transfer job first."
                return false
            }
            if (expectedPeerId.isNullOrBlank()) {
                chatNotice = "This phone's nearby identity is unavailable. Reconnect and try again before sending files."
                return false
            }
        } else {
            if (!chatReady) {
                chatNotice = "Connect to the other phone before sending files."
                return false
            }
            if (outgoingTransferId != null || directFileQueue.hasPending) {
                chatNotice = "Finish or cancel the current transfer job first."
                return false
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
                val canRead =
                    runCatching { contentResolver.openFileDescriptor(uri, "r")?.use { true } }.getOrNull()
                        ?: runCatching { contentResolver.openInputStream(uri)?.use { true } }.getOrNull()
                        ?: false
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
            val unavailableCount = selected.size - readable.size
            runOnUiThread {
                fileSelectionCheckPending = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                val groupSelectionUnchanged = pendingGroupShareEndpoints.distinct() == expectedGroupEndpoints
                val connectionStillValid = groupSelectionUnchanged && (
                    if (groupShareRequested) {
                        expectedGroupEndpoints.any { it in connectedNearbyPeers }
                    } else {
                        val stillSelectedNearbyDirect = NearbyPeerDisconnectPolicy.isSelectedPeerDirectlyConnected(
                            selectedMeshRecipientId, hybridConnectedStableId, hybridConnectedEndpoint, connectedNearbyPeers.keys
                        )
                        FilePreparationPolicy.sameConnection(
                            selectedForNearby, expectedPeerId, stillSelectedNearbyDirect, hybridConnectedStableId
                        )
                    }
                )
                if (!connectionStillValid) {
                    chatNotice = if (groupShareRequested && !groupSelectionUnchanged) {
                        "Your selected recipients changed while checking the files. Please choose the files again."
                    } else {
                        "Your nearby connection changed while checking the files. Please select them again."
                    }
                    return@runOnUiThread
                }
                if (readable.isEmpty()) {
                    chatNotice = "NeaRer could not access the selected files. Choose them again from a shareable location."
                    return@runOnUiThread
                }
                if (selectedForNearby) {
                    if (groupShareRequested) {
                        val endpoints = expectedGroupEndpoints
                        val activeEndpoints = endpoints.filter { it in connectedNearbyPeers }
                        groupShareProgress.clear()
                        endpoints.forEach { endpoint ->
                            val peerName = connectedNearbyPeers[endpoint] ?: "Nearby phone"
                            val status = if (endpoint in activeEndpoints) "Waiting for turn" else "Not sent: phone disconnected"
                            groupShareProgress[endpoint] = SharePeerProgress(peerName, "Shared files", 0f, status, endpointId = endpoint)
                        }
                        endpoints.filter { it !in activeEndpoints }.forEach { endpoint ->
                            groupShareProgress[endpoint]?.let {
                                groupShareProgress[endpoint] = it.copy(status = "Not sent: phone disconnected")
                            }
                        }
                        pendingGroupBundleEndpoints.clear()
                        activeEndpoints.forEach(pendingGroupBundleEndpoints::addLast)
                        pendingGroupBundleSources = bundleSources.toList()
                        pendingGroupBundleName = "Shared files"
                        pendingGroupShareEndpoints = emptyList()
                        if (pendingGroupBundleEndpoints.isNotEmpty()) {
                            chatNotice = "Group share ready. Sending to each selected phone in turn."
                            startNextGroupBundleRecipient()
                        } else {
                            pendingGroupBundleSources = emptyList()
                            outgoingTransferId = null
                            chatNotice = "No selected phone is connected. Reconnect and try again."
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
                        val started = transferGateway?.sendBundle(endpoint, "Shared files", bundleSources) == true
                        if (started) {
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
                    chatNotice = readable.size.toString() + " files queued for direct Wi-Fi sharing."
                    if (unavailableCount > 0) {
                        chatNotice += " " + unavailableCount + " unavailable file(s) were skipped."
                    }
                    startNextDirectQueuedFile()
                }
            }
        }
        // Accepted for asynchronous file-access preparation; this is not transfer delivery.
        return true
    }

    private fun startNextNearbyQueuedFile() {
        if (nearbyQueueRestorePending || outgoingTransferId != null || nearbyQueueMetadataLookupPending) return
        val uri = currentNearbyQueuedFile ?: pendingNearbyFileQueue.pollFirst()?.also { currentNearbyQueuedFile = it }
        // Keep the transfer illustration tied to the exact queue item now being offered.
        activeOutgoingPreviewUri = uri?.takeIf { queuedUri ->
            val mime = contentResolver.getType(queuedUri).orEmpty()
            mime.startsWith("image/") || mime.startsWith("video/")
        }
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
                    // Prefer the explicit offer/accept HyperTransfer path before any legacy
                    // Nearby payload route. This ensures the recipient sees the file offer
                    // before the sender opens the bulk-transfer socket.
                    val hyperPayloadId = nearbyServiceBinder?.sendHyperTransferTcpFile(currentEndpoint, uri, fileName)
                    if (hyperPayloadId != null) {
                        outgoingTransferId = "hyper:" + hyperPayloadId
                        outgoingProgress = 0f
                        outgoingTransferPaused = false
                        chatNotice = "Waiting for the recipient to approve " + fileName + "…"
                    } else {
                        // Fail closed: do not silently fall back to legacy Nearby FILE,
                        // whose receiver-side consent gate is not yet universal.
                        chatNotice = "A secure high-speed connection is unavailable. No file was sent. Reconnect and try again."
                    }
                }
            }
        }
    }

    private fun completeNearbyQueuedFileAfterDelivery(verifiedSave: Boolean) {
        val deliveredUri = currentNearbyQueuedFile ?: return
        val deliveredName = activeOutgoingFileName
        val deliveredBytes = activeOutgoingFileBytes
        val previousCompleted = nearbyQueueCompleted
        currentNearbyQueuedFile = null
        nearbyQueueCompleted = previousCompleted + 1
        persistNearbyFileQueue { saved ->
            if (NearbyQueuePersistencePolicy.mayDeleteRecoveryArchive(saved)) {
                val result = if (verifiedSave) "Saved and verified" else "Delivered · receiver save unconfirmed"
                recordNearbyTransfer("Sent", deliveredName, deliveredBytes, result)
                deleteGeneratedFolderArchive(deliveredUri)
                activeOutgoingFileName = "shared-file"
                activeOutgoingFileBytes = 0L
                if (nearbyQueueTotal > 0) startNextNearbyQueuedFile()
            } else {
                // Disk still contains the previous active item. Keep its source/archive and
                // restore the in-memory queue to match that durable recovery record.
                currentNearbyQueuedFile = deliveredUri
                nearbyQueueCompleted = previousCompleted
                chatNotice = if (verifiedSave) {
                    "The recipient confirmed the save, but NeaRer could not save queue progress. The source file was retained; do not resend until you review the transfer."
                } else {
                    "Nearby delivered the file payload, but NeaRer could not save queue progress. The source was retained; receiver save remains unconfirmed."
                }
            }
        }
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
            val discarded = nearbyServiceBinder?.discardPendingMessages(peerId) == true
            chatNotice = if (discarded) {
                "Contact request declined. Its held messages were removed from this phone."
            } else {
                "Contact request declined. Any held message remains encrypted and will not appear in Chats."
            }
        }
    }

    internal fun blockChatContactRequest(peerId: String) {
        if (ChatContactRequestStore.block(this, peerId)) {
            val discarded = nearbyServiceBinder?.discardPendingMessages(peerId) == true
            chatNotice = if (discarded) {
                "This person is blocked. Their held messages were removed from this phone."
            } else {
                "This person is blocked. Any held message remains encrypted and will not appear in Chats."
            }
        }
    }

    /**
     * Hold the first ordinary message from a verified, not-yet-accepted peer.
     * The service has already committed the encrypted inbox entry before this
     * callback; defer only releases its in-flight guard so approval can replay it.
     */
    private fun holdIncomingMessageForContactRequest(
        peerId: String,
        senderName: String,
        messageId: String,
        body: String,
        acknowledge: () -> Boolean
    ): Boolean {
        // Apply the same first-contact gate to protocol packets as ordinary
        // messages. Otherwise an unaccepted peer could bypass approval with NR_*.
        val normalized = NeaRerIdentity.normalize(peerId) ?: return false
        if (!TrustedPeerKeyStore.hasPinnedPeer(this, normalized)) {
            nearbyServiceBinder?.discardPendingMessages(normalized)
            acknowledge()
            chatNotice = "A message from an unverified nearby identity was rejected."
            return true
        }
        if (ChatContactRequestStore.isDeclinedOrBlocked(this, normalized)) {
            nearbyServiceBinder?.discardPendingMessages(normalized)
            acknowledge()
            chatNotice = "A message from a declined or blocked contact was discarded."
            return true
        }
        val requiresApproval = ChatContactRequestStore.shouldCreateRequest(this, normalized)
        if (body.startsWith("NR_TYPING:") && requiresApproval) {
            // Typing is transient, not a contact request. Ignore it until this peer
            // is accepted, then release its transport/inbox delivery callback.
            acknowledge()
            return true
        }
        if (!requiresApproval) return false
        val request = ChatContactRequestStore.upsert(this, normalized, senderName)
        nearbyServiceBinder?.deferPendingMessage(normalized, messageId)
        chatNotice = if (request != null) {
            "Message request from ${request.displayName} · NR-${request.peerId.takeLast(4)}. Review it before replying."
        } else {
            "A new message is safely held while NeaRer saves its contact request. It has not been added to Chats."
        }
        return true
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
                                val readable =
                                    runCatching { contentResolver.openFileDescriptor(uri, "r")?.use { true } }.getOrNull()
                                        ?: runCatching { contentResolver.openInputStream(uri)?.use { true } }.getOrNull()
                                        ?: false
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
        if (pendingGroupShareEndpoints.isNotEmpty()) {
            sendFiles(listOf(uri))
            return
        }
        val selectedNearbyDirect = NearbyPeerDisconnectPolicy.isSelectedPeerDirectlyConnected(
            selectedMeshRecipientId, hybridConnectedStableId, hybridConnectedEndpoint, connectedNearbyPeers.keys
        )
        if (selectedNearbyDirect) {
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
            // Never fall back to legacy Nearby FILE when the recipient-approved
            // HyperTransfer route is unavailable; that path still lacks universal
            // pre-payload consent enforcement.
            chatNotice = "A secure high-speed connection is unavailable. No file was sent. Reconnect and try again."
            return
        }
        if (NeaRerIdentity.normalize(selectedMeshRecipientId) != null) {
            chatNotice = "The selected person is not directly connected. Reconnect to them before sending a file."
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
                                outgoingTransferredBytes = sentBytes
                                outgoingTotalBytes = fileSize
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
                                                incomingTransferredBytes = transfer.receivedBytes
                                                incomingTotalBytes = transfer.expectedBytes.coerceAtLeast(0L)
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

@androidx.compose.runtime.Composable
private fun NeaRerHome(
    status: String,
    onlineMode: Boolean,
    onOnlineModeChange: (Boolean) -> Unit,
    onOpenGameForPeer: (String, String) -> Unit,
    onClearPendingGameInvite: () -> Unit,
    pendingGameInvitePeerId: String?,
    onChatBackupRestored: () -> Unit,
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
    hybridPeerStableIds: Map<String, String>,
    hybridPeerAvatarIds: Map<String, String>,
    nearbyDiscoverable: Boolean,
    onNearbyDiscoverableChange: (Boolean) -> Unit,
    messages: List<ChatMessage>,
    chatNotice: String,
    contactIdentitySharingEnabled: Boolean,
    contactPhoneNumber: String,
    onSaveContactPhoneNumber: (String) -> Unit,
    verifiedPeerPhoneNumbers: Map<String, String>,
    onContactIdentitySharingEnabledChange: (Boolean) -> Unit,
    incomingRateBytesPerSecond: Long,
    incomingAverageRateBytesPerSecond: Long,
    incomingPeakRateBytesPerSecond: Long,
    incomingTransferredBytes: Long,
    incomingTotalBytes: Long,
    outgoingTransferredBytes: Long,
    outgoingTotalBytes: Long,
    outgoingRateBytesPerSecond: Long,
    outgoingAverageRateBytesPerSecond: Long,
    outgoingPeakRateBytesPerSecond: Long,
    receivedFiles: List<ReceivedFile>,
    externalShareUris: List<Uri>,
    onExternalShareConsumed: () -> Unit,
    transferHistory: List<NearbyTransferRecord>,
    onSendMessage: (String, ChatMessage?) -> Boolean,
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
    onGameInvite: () -> Unit,
    onAcceptGameInvite: () -> Unit,
    onRejectGameInvite: () -> Unit,
    onGameMove: (String, Int) -> Unit,
    onGameChat: (String) -> Unit,
    onGameRematch: () -> Unit,
    onEndGame: () -> Unit,
    onSendFiles: (List<Uri>) -> Boolean,
    onSetGroupShareEndpoints: (List<String>) -> Unit,
    onSendFolder: (Uri) -> Unit,
    connectedNearbyPeers: Map<String, String>,
    hasGroupShareRecipients: Boolean,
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
    activeOutgoingPreviewUri: Uri?,
    onSetOutgoingPreviewUri: (Uri?) -> Unit,
    onPauseOutgoingTransfer: () -> Unit,
    onResumeOutgoingTransfer: () -> Unit,
    incomingTransferName: String?,
    incomingTransferPayloadId: Long?,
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
    nearbySearching: Boolean,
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
    var selectedOnlineConversationId by remember { mutableStateOf<String?>(null) }
    var selectedOnlineConversationTitle by remember { mutableStateOf("Online conversation") }
    var showOnlineNewChat by remember { mutableStateOf(false) }
    var onlineInboxRefreshKey by remember { mutableStateOf(0) }
    // Home and Chats use one persisted app-wide mode. Changing either control
    // updates onlineMode; the effect only clears an Online-only destination on exit.
    LaunchedEffect(onlineMode) {
        if (!onlineMode) {
            selectedOnlineConversationId = null
            showOnlineNewChat = false
        }
    }
    val primaryNavigationTabs = remember { NeaRerNavigation.destinations.map { it.label }.toSet() }
    val departmentBackStack = remember { mutableStateListOf<String>() }
    var lastObservedTab by remember { mutableStateOf(selectedTab) }
    var suppressNextTabPush by remember { mutableStateOf(false) }
    LaunchedEffect(selectedTab) {
        if (lastObservedTab != selectedTab) {
            if (suppressNextTabPush) {
                suppressNextTabPush = false
            } else {
                departmentBackStack.add(lastObservedTab)
            }
            lastObservedTab = selectedTab
        }
    }
    val returnToPreviousDepartment = {
        val destination = if (departmentBackStack.isNotEmpty()) {
            departmentBackStack.removeAt(departmentBackStack.lastIndex)
        } else {
            "More"
        }
        suppressNextTabPush = true
        selectedTab = destination
    }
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
    BackHandler(enabled = selectedTab == "Share" && shareSection in setOf("Files", "Received", "History")) { shareSection = "Hub" }
    // Every non-primary department returns to the tab that opened it, whether that was Home,
    // More, or another department. This keeps Back contextual instead of forcing users to More.
    BackHandler(enabled = selectedTab !in primaryNavigationTabs) { returnToPreviousDepartment() }
    var selectedConversationKey by remember { mutableStateOf<String?>(null) }
    val chatAttachmentGateway = remember(onSendFiles) { CallbackChatAttachmentGateway(onSendFiles) }
    val chatAttachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            chatAttachmentGateway.submit(
                ChatAttachmentRequest(uris.map(Uri::toString), ChatAttachmentOrigin.FILE_PICKER)
            )
        }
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
    var appSharePreparing by remember { mutableStateOf(false) }
    var appNotice by remember { mutableStateOf("Load installed apps to prepare a verified APK package.") }
    var pendingAppShare by remember { mutableStateOf<AppShareArchiveInfo?>(null) }
    var validatingAppPath by remember { mutableStateOf<String?>(null) }
    var openSendSession by remember { mutableStateOf<OpenSendSession?>(null) }
    var openSendNotice by remember { mutableStateOf("Choose files to create a temporary local Wi-Fi download page.") }
    val openSendClient = remember(context) { OpenSendServiceClient(context) }
    var openSendPermissionPending by remember { mutableStateOf(false) }
    var pendingOpenSendFiles by remember { mutableStateOf<List<OpenSendFile>?>(null) }

    val startOpenSendSession: (List<OpenSendFile>) -> Unit = { files ->
        openSendClient.start(files) { session, message ->
            openSendSession = session
            if (!message.isNullOrBlank()) {
                openSendNotice = message
            } else if (session != null) {
                openSendNotice = "NeaRer is ready to share. Give the receiver the Wi-Fi details and browser link."
            }
        }
    }

    val openSendPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            openSendNotice = "Preparing " + uris.size + " file(s) for local sharing…"
            Thread {
                val staged = runCatching {
                    val folder = File(context.cacheDir, "opensend/" + UUID.randomUUID()).apply {
                        if (!mkdirs()) throw IllegalStateException("Could not prepare OpenSend files.")
                    }
                    val namedUris = uris.mapIndexed { index, uri ->
                        val originalName = context.contentResolver.query(
                            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        }?.takeIf { it.isNotBlank() } ?: ("shared-file-" + (index + 1))
                        uri to originalName
                    }
                    val safeNames = TransferFileNamePolicy.uniqueNames(namedUris.map { it.second })
                    namedUris.mapIndexed { index, (uri, _) ->
                        val safeName = safeNames[index]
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
                        startOpenSendSession(files)
                    }.onFailure { error ->
                        openSendNotice = error.localizedMessage ?: "Could not prepare OpenSend files."
                    }
                }
            }.apply { isDaemon = true; start() }
        }
    }
    val openSendPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val shouldPick = openSendPermissionPending
        val queuedFiles = pendingOpenSendFiles
        openSendPermissionPending = false
        pendingOpenSendFiles = null
        if (granted && queuedFiles != null) startOpenSendSession(queuedFiles)
        else if (granted && shouldPick) openSendPicker.launch(arrayOf("*/*"))
        else if (!granted) openSendNotice = "Android's nearby Wi-Fi permission is required to start local sharing."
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
        if (appSharePreparing) {
            appNotice = "NeaRer is already preparing an app share. Please wait."
        } else {
            val selectedApps = shareableApps.filter { it.packageName in packageNames }
            if (selectedApps.isEmpty()) {
                appNotice = "Choose at least one available app to share."
            } else {
                appSharePreparing = true
                appNotice = "Preparing verified app package(s)…"
                try {
                    Thread {
                        val result = runCatching {
                            selectedApps.map { app ->
                                val prepared = appCatalog.preparePackage(app)
                                try {
                                    AppShareArchive(context).create(prepared)
                                } finally {
                                    // The verified .nearerapp archive is the transfer source;
                                    // discard duplicate staged APK copies immediately.
                                    prepared.files.firstOrNull()?.parentFile?.deleteRecursively()
                                }
                            }.map { file ->
                                androidx.core.content.FileProvider.getUriForFile(
                                    context,
                                    context.packageName + ".files",
                                    file
                                )
                            }
                        }
                        mainHandler.post {
                            appSharePreparing = false
                            result.onSuccess { uris ->
                                if (uris.isNotEmpty()) {
                                    onSendFiles(uris)
                                    appNotice = "Verified app archive(s) prepared. Check the transfer status to see whether sending started."
                                } else {
                                    appNotice = "No app files were prepared. Refresh the app list and try again."
                                }
                            }.onFailure { error ->
                                appNotice = error.localizedMessage ?: "Could not prepare the selected app package(s)."
                            }
                        }
                    }.apply { isDaemon = true; start() }
                } catch (error: Exception) {
                    appSharePreparing = false
                    appNotice = error.localizedMessage ?: "Could not start app preparation."
                }
            }
        }
    }
    val shareAppsToAnyPhone: (List<String>) -> Unit = { packageNames ->
        if (appSharePreparing) {
            appNotice = "NeaRer is already preparing an app share. Please wait."
        } else {
            val selectedApps = shareableApps.filter { it.packageName in packageNames }
            if (selectedApps.isEmpty()) {
                appNotice = "Choose at least one available app to share."
            } else {
                appSharePreparing = true
                appNotice = "Preparing APK attachments for Android sharing…"
                try {
                    Thread {
                        val result = runCatching {
                            selectedApps.map { app ->
                                if (app.packageFiles.size == 1) {
                                    // A normal APK is the most compatible attachment for Bluetooth,
                                    // Quick Share and social apps that accept APK documents.
                                    val prepared = appCatalog.preparePackage(app)
                                    try {
                                        require(prepared.files.size == 1) {
                                            "The app package changed while it was being prepared."
                                        }
                                        val namedDirectory = File(
                                            context.cacheDir,
                                            "appshare/${UUID.randomUUID()}"
                                        ).apply {
                                            check(mkdirs()) { "Could not prepare the APK attachment folder." }
                                        }
                                        val namedApk = File(
                                            namedDirectory,
                                            AppShareFileNamePolicy.standaloneApkFileName(
                                                app.label,
                                                app.packageName,
                                                app.versionCode
                                            )
                                        )
                                        var keepApk = false
                                        try {
                                            val sourceApk = prepared.files.single()
                                            sourceApk.copyTo(namedApk)
                                            check(namedApk.length() == sourceApk.length() && namedApk.length() > 0L) {
                                                "The APK attachment could not be copied completely."
                                            }
                                            val uri = androidx.core.content.FileProvider.getUriForFile(
                                                context,
                                                context.packageName + ".files",
                                                namedApk
                                            )
                                            keepApk = true
                                            uri to "application/vnd.android.package-archive"
                                        } finally {
                                            if (!keepApk) {
                                                namedApk.delete()
                                                namedDirectory.delete()
                                            }
                                        }
                                    } finally {
                                        // Keep only the named FileProvider copy that the
                                        // external sharing app will read.
                                        prepared.files.firstOrNull()?.parentFile?.deleteRecursively()
                                    }
                                } else {
                                    // Keep every declared split together in a NeaRer bundle.
                                    val exported = AndroidFileCatalog.exportInstalledApp(
                                        context,
                                        FileCentreItem(
                                            id = "installed-app:${app.packageName}",
                                            name = app.label,
                                            category = FileCentreCategory.APPS,
                                            packageName = app.packageName
                                        )
                                    )
                                    val uri = requireNotNull(exported.uri) {
                                        "The app bundle could not be shared."
                                    }
                                    uri to (exported.mimeType ?: "application/zip")
                                }
                            }
                        }
                        mainHandler.post {
                            appSharePreparing = false
                            result.onSuccess { preparedItems ->
                                val attachments = preparedItems.distinctBy { it.first }
                                if (attachments.isNotEmpty()) {
                                    val shareResult = runCatching {
                                        val shareIntent = AppShareIntentFactory.create(
                                            attachments.map { (uri, mimeType) -> AppShareAttachment(uri, mimeType) }
                                        )
                                        val chooserTitle = when {
                                            attachments.all { it.second == "application/vnd.android.package-archive" } ->
                                                "Share APK files"
                                            attachments.all { it.second == "application/zip" } ->
                                                "Share app bundles"
                                            else -> "Share app files"
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
                                        val standaloneCount = attachments.count { it.second == "application/vnd.android.package-archive" }
                                        val splitCount = attachments.count { it.second == "application/zip" }
                                        buildString {
                                            append("$standaloneCount standalone APK attachment(s) ready.")
                                            if (splitCount > 0) {
                                                append(" $splitCount split app bundle(s) are ZIP files and need a split-APK installer on the receiving phone.")
                                            }
                                            append(" Choose WhatsApp, Bluetooth, Quick Share or another available sharing app.")
                                        }
                                    }
                                    shareResult.onSuccess { message -> appNotice = message }
                                        .onFailure { error ->
                                            appNotice = error.localizedMessage ?: "Android could not open the sharing apps."
                                        }
                                } else {
                                    appNotice = "No app files were prepared. Refresh the app list and try again."
                                }
                            }.onFailure { error ->
                                appNotice = error.localizedMessage ?: "Could not prepare the selected app file(s)."
                            }
                        }
                    }.apply { isDaemon = true; start() }
                } catch (error: Exception) {
                    appSharePreparing = false
                    appNotice = error.localizedMessage ?: "Could not start app preparation."
                }
            }
        }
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
    androidx.compose.runtime.DisposableEffect(openSendClient) {
        openSendClient.attach { session, message ->
            openSendSession = session
            if (!message.isNullOrBlank()) openSendNotice = message
        }
        onDispose { openSendClient.close() }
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
    Surface(modifier = Modifier.fillMaxSize(), color = Midnight) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().then(if (!MainContentScrollPolicy.shouldUseParentVerticalScroll(selectedTab)) Modifier else Modifier.verticalScroll(rememberScrollState())).then(if (selectedTab == "Chats") Modifier.imePadding() else Modifier).padding(horizontal = if (selectedTab == "Share" && shareSection == "Files") 0.dp else if (selectedTab == "Share") 2.dp else if (selectedTab == "Chats") 0.dp else 20.dp, vertical = if (selectedTab == "Share" && shareSection == "Files") 0.dp else if (selectedTab == "Share") 8.dp else if (selectedTab == "Chats") 0.dp else 18.dp),
                verticalArrangement = Arrangement.spacedBy(if (selectedTab == "Share" && shareSection == "Files") 0.dp else if (selectedTab == "Chats") 8.dp else 16.dp)
            ) {
            if (selectedTab != "Chats" && !(selectedTab == "Share" && shareSection == "Files")) {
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
            if (selectedTab != "Chats" && !(selectedTab == "Share" && shareSection == "Files") && (outgoingTransferId != null || incomingTransferName != null)) {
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
                androidx.compose.material3.TextButton(onClick = { selectedTab = "Share"; shareSection = "Hub" }) {
                    Text("‹  Back to Share", color = Gold, fontWeight = FontWeight.Bold)
                }
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Panel) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("LARGE-FILE WI-FI SHARE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text("Send large files without mobile data.", color = White, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(R.drawable.nearer_logo),
                                contentDescription = "NeaRer logo",
                                modifier = Modifier.size(48.dp)
                            )
                        }
                        Text("Create a temporary local Wi-Fi connection and a private browser download page for another phone or computer.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        Button(
                            onClick = { fastSharePicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                        ) { Text("Choose large files", fontWeight = FontWeight.Bold) }
                        Text("No mobile data is used. The receiver joins your temporary Wi-Fi and downloads the selected files in a browser.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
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
                                Text("Clear history", color = Muted, fontSize = 10.sp, modifier = Modifier.clickable { fastShare.clearHistory() })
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
                                        Text("Stop sharing")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (selectedTab == "Home") {
                NeaRerHomeScreen(
                    displayName = displayName,
                    onlineMode = onlineMode,
                    onOnlineModeChange = onOnlineModeChange,
                    avatarId = profileAvatarId,
                    nearbyStatus = nearerHomeNearbyHint(
                        status = status,
                        connected = usingNearbyConnections || chatReady,
                        scanning = scanning
                    ),
                    onOpen = { destination ->
                        if (destination == "Flash") context.startActivity(Intent(context, FlashActivity::class.java))
                        else {
                            if (destination == "Share") shareSection = "Hub"
                            selectedTab = destination
                        }
                    }
                )
            }

            if (selectedTab == "People") {
                PeopleScreen(
                    meshRecipients = meshRecipients,
                    hybridPeers = hybridPeers,
                    hybridPeerStableIds = hybridPeerStableIds.toMap(),
                    hybridPeerAvatarIds = hybridPeerAvatarIds.toMap(),
                    connectedEndpointIds = connectedNearbyPeers.keys.toSet(),
                    nearbyDiscoverable = nearbyDiscoverable,
                    onNearbyDiscoverableChange = onNearbyDiscoverableChange,
                    scanning = nearbySearching,
                    onSelectMeshRecipient = onSelectMeshRecipient,
                    onOpenChat = {
                        // People always opens the selected local Nearby conversation,
                        // never a stale Online conversation left open earlier.
                        selectedOnlineConversationId = null
                        showOnlineNewChat = false
                        selectedTab = "Chats"
                    },
                    onFindNearby = onFindNearby,
                    onConnectNearby = onHybridConnect,
                    onOpenShare = { endpointId ->
                        onSetGroupShareEndpoints(listOf(endpointId))
                        shareSection = "Files"
                        selectedTab = "Share"
                    },
                    onPlayGame = { peerId, peerName ->
                        onOpenGameForPeer(peerId, peerName)
                        selectedTab = "Games"
                    }
                )
            }

            if (selectedTab == "Share") {
                // Never let a previous completion notice override a newer live transfer.
                val hasLiveShareTransfer = outgoingTransferId != null ||
                    incomingTransferName != null || groupShareProgress.isNotEmpty()
                val completedShareTransferName = when {
                    !hasLiveShareTransfer && chatNotice.startsWith("Received and saved: ") ->
                        chatNotice.substringAfter("Received and saved: ").substringBefore(". Tap it below").trim()
                    !hasLiveShareTransfer && chatNotice.startsWith("Received an app bundle: ") ->
                        chatNotice.substringAfter("Received an app bundle: ").substringBefore(". Review it").trim()
                    else -> NearbyTransferStatusPolicy.outgoingCompletionFileNameIfIdle(chatNotice, hasLiveShareTransfer).orEmpty()
                }
                val completedShareTransferIncoming =
                    chatNotice.startsWith("Received and saved: ") ||
                        chatNotice.startsWith("Received an app bundle: ")
                val outgoingShareTransferSentUnverified =
                    completedShareTransferName.isNotBlank() && !completedShareTransferIncoming &&
                        NearbyTransferStatusPolicy.isTransportOnlyOutgoingCompletion(chatNotice)
                if (shareSection != "Files") {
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
                        connected = chatReady || hasGroupShareRecipients,
                        initialCategory = requestedShareCategory,
                        onSendFiles = { selectedUris -> onSendFiles(selectedUris); Unit },
                        onSendFilesWithPreview = { uris, previewUri ->
                            onSetOutgoingPreviewUri(previewUri)
                            onSendFiles(uris)
                        },
                        onFindNearby = { selectedTab = "People"; onFindNearby() },
                        onBackToShareHome = { shareSection = "Hub" },
                        externalShareUris = externalShareUris,
                        onExternalShareConsumed = onExternalShareConsumed,
                        activeTransferName = when {
                            outgoingTransferId != null && outgoingTransferId?.startsWith("group:") != true -> activeOutgoingFileName
                            incomingTransferName != null -> incomingTransferName.orEmpty()
                            else -> completedShareTransferName
                        },
                        transferIdentity = when {
                            outgoingTransferId != null -> outgoingTransferId.orEmpty()
                            incomingTransferName != null -> "incoming:${incomingTransferPayloadId ?: incomingTransferName}"
                            completedShareTransferName.isNotBlank() && completedShareTransferIncoming ->
                                "completed:incoming:${completedShareTransferName}"
                            completedShareTransferName.isNotBlank() -> "completed:outgoing:$chatNotice"
                            else -> "idle"
                        },
                        transferPreviewUri = if (outgoingTransferId != null || (completedShareTransferName.isNotBlank() && !completedShareTransferIncoming)) activeOutgoingPreviewUri else null,
                        transferProgress = when {
                            completedShareTransferName.isNotBlank() -> 1f
                            outgoingTransferId != null -> outgoingProgress
                            else -> incomingProgress
                        },
                        transferStatus = chatNotice,
                        transferIsIncoming = if (completedShareTransferName.isNotBlank()) completedShareTransferIncoming else outgoingTransferId == null,
                        transferCompleted = completedShareTransferName.isNotBlank() && !outgoingShareTransferSentUnverified,
                        transferSentUnverified = outgoingShareTransferSentUnverified,
                        transferCurrentBytes = if (outgoingTransferId == null && (completedShareTransferName.isBlank() || completedShareTransferIncoming)) incomingTransferredBytes else outgoingTransferredBytes,
                        transferTotalBytes = if (outgoingTransferId == null && (completedShareTransferName.isBlank() || completedShareTransferIncoming)) incomingTotalBytes else outgoingTotalBytes,
                        transferCurrentRate = if (outgoingTransferId == null && (completedShareTransferName.isBlank() || completedShareTransferIncoming)) incomingRateBytesPerSecond else outgoingRateBytesPerSecond,
                        transferAverageRate = if (outgoingTransferId == null && (completedShareTransferName.isBlank() || completedShareTransferIncoming)) incomingAverageRateBytesPerSecond else outgoingAverageRateBytesPerSecond,
                        transferPeakRate = if (outgoingTransferId == null && (completedShareTransferName.isBlank() || completedShareTransferIncoming)) incomingPeakRateBytesPerSecond else outgoingPeakRateBytesPerSecond,
                        transferPaused = outgoingTransferPaused && completedShareTransferName.isBlank(),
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

            if (selectedTab == "Chats") {
                Column(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ChatsModeSwitcher(
                        onlineSelected = onlineMode,
                        onSelectNearby = {
                            onOnlineModeChange(nearerGlobalOnlineModeForChatsSelection("Nearby"))
                            selectedOnlineConversationId = null
                            showOnlineNewChat = false
                            onSelectMeshRecipient(null)
                        },
                        onSelectOnline = {
                            onOnlineModeChange(nearerGlobalOnlineModeForChatsSelection("Online"))
                            onSelectMeshRecipient(null)
                        }
                    )
                    if (!onlineMode) {
                        Text(
                            "Turn on Online mode on Home to use online chats. Nearby chats work without data.",
                            color = Muted, fontSize = 11.sp, lineHeight = 16.sp
                        )
                    }
                    if ((selectedOnlineConversationId != null || showOnlineNewChat) && onlineMode) {
                        OnlineChatsScreen(
                            onOpenHome = { selectedTab = "Home" },
                            onNearbyChats = { selectedTab = "People" },
                            initialConversationId = selectedOnlineConversationId,
                            initialConversationTitle = selectedOnlineConversationTitle,
                            newChatOnly = showOnlineNewChat,
                            onBackToInbox = {
                                selectedOnlineConversationId = null
                                showOnlineNewChat = false
                                onlineInboxRefreshKey++
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        PremiumChatsScreen(
                            meshRecipients = meshRecipients,
                            selectedMeshRecipientId = selectedMeshRecipientId,
                            onSelectMeshRecipient = { peerId ->
                                selectedOnlineConversationId = null
                                showOnlineNewChat = false
                                onSelectMeshRecipient(peerId)
                            },
                            connectedPeerStableId = connectedPeerStableId,
                            chatReady = chatReady,
                            connectedDeviceName = connectedDeviceName,
                            connectionMessage = connectionMessage,
                            usingNearbyConnections = usingNearbyConnections,
                            messages = messages,
                            chatNotice = chatNotice,
                            contactIdentitySharingEnabled = contactIdentitySharingEnabled,
                            contactPhoneNumber = contactPhoneNumber,
                            onSaveContactPhoneNumber = onSaveContactPhoneNumber,
                            verifiedPeerPhoneNumbers = verifiedPeerPhoneNumbers.toMap(),
                            onContactIdentitySharingEnabledChange = onContactIdentitySharingEnabledChange,
                            draft = draft,
                            onDraftChange = { draft = it.take(ChatEditPolicy.MAX_BODY_LENGTH) },
                            onSendMessage = { text, reply ->
                                val accepted = onSendMessage(text, reply)
                                if (accepted) draft = ""
                                accepted
                            },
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
                            onFindNearby = { selectedTab = "People"; onFindNearby() },
                            onBackToInbox = { onSelectMeshRecipient(null) },
                            onChooseFiles = { chatAttachmentPicker.launch(arrayOf("*/*")) },
                            onSendVoiceNote = { uri ->
                                chatAttachmentGateway.submit(
                                    ChatAttachmentRequest(listOf(uri.toString()), ChatAttachmentOrigin.VOICE_NOTE)
                                )
                            },
                            onlineMode = onlineMode,
                            onlineInboxRefreshKey = onlineInboxRefreshKey,
                            onSelectOnlineConversation = { conversationId, title ->
                                onSelectMeshRecipient(null)
                                showOnlineNewChat = false
                                selectedOnlineConversationId = conversationId
                                selectedOnlineConversationTitle = title
                            },
                            onStartOnlineChat = {
                                onSelectMeshRecipient(null)
                                selectedOnlineConversationId = null
                                showOnlineNewChat = true
                            },
                            profileDisplayName = displayName,
                            profileAvatarId = profileAvatarId,
                            profilePhotoPath = profilePhotoPath,
                            nearbyIdentityId = nearbyIdentityId,
                            onSaveProfile = onSaveProfile,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (selectedTab == "Share" && shareSection == "Hub") {
                NeaRerShareHub(
                    ownPackageName = context.packageName,
                    apps = shareableApps,
                    recentTransfers = shareHistoryItems.take(3).map { "${it.direction} · ${it.fileName} • ${it.sizeLabel} • ${it.result}" },
                    receivedFiles = receivedFiles.toList(),
                    onOpenReceivedFiles = { shareSection = "Received" },
                    onOpenTransferHistory = { shareSection = "History" },
                    onOpenFiles = { category -> requestedShareCategory = category; selectedTab = "Share"; shareSection = "Files" },
                    onOpenFastShare = { selectedTab = "Fast Share" },
                    onOpenNearbyShare = { requestedShareCategory = FileCentreCategory.ALL_FILES; selectedTab = "Share"; shareSection = "Files" },
                    onShareNeaRerLink = {
                        val inviteIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Join NeaRer")
                            putExtra(
                                Intent.EXTRA_TEXT,
                                NeaRerInvitationPolicy.invitationText() +
                                    "\n\nGet NeaRer: ${BuildConfig.NEARER_RELEASES_URL}"
                            )
                        }
                        context.startActivity(Intent.createChooser(inviteIntent, "Invite someone to NeaRer"))
                    },
                    appsLoading = appsLoading,
                    appsPreparingShare = appSharePreparing,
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
                        openSendClient.stop()
                        openSendSession = null
                        File(context.cacheDir, "opensend").deleteRecursively()
                        openSendNotice = "Sharing stopped. The temporary download page is closed."
                    },
                    connectedPeers = connectedNearbyPeers,
                    hybridPeerStableIds = hybridPeerStableIds.toMap(),
                    hybridPeerAvatarIds = hybridPeerAvatarIds.toMap(),
                    onOpenPeople = { selectedTab = "People" },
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
                    transferCurrentBytes = if (outgoingTransferId == null) incomingTransferredBytes else outgoingTransferredBytes,
                    transferTotalBytes = if (outgoingTransferId == null) incomingTotalBytes else outgoingTotalBytes,
                    transferCurrentRate = if (outgoingTransferId == null) incomingRateBytesPerSecond else outgoingRateBytesPerSecond,
                    transferAverageRate = if (outgoingTransferId == null) incomingAverageRateBytesPerSecond else outgoingAverageRateBytesPerSecond,
                    transferPeakRate = if (outgoingTransferId == null) incomingPeakRateBytesPerSecond else outgoingPeakRateBytesPerSecond,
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
                GamesHub(
                    invite = incomingGameInvite,
                    game = activeGame,
                    gameChat = gameChatMessages,
                    nearbyConnected = usingNearbyConnections || chatReady,
                    onInviteGame = onGameInvite,
                    onAccept = onAcceptGameInvite,
                    onReject = onRejectGameInvite,
                    onMove = onGameMove,
                    onGameChat = onGameChat,
                    onGameRematch = onGameRematch,
                    onEndGame = onEndGame,
                    localAvatarId = profileAvatarId,
                    autoInvitePeer = pendingGameInvitePeerId != null
                )
            }

            if (selectedTab == "Nearby") {
                Surface(
                    modifier = Modifier.fillMaxWidth().animateContentSize(),
                    shape = RoundedCornerShape(28.dp),
                    color = Midnight
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(15.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("NEARER  /  NEARBY SHARE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                                Text("Share with people\nclose to you.", color = White, fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    "Find another NeaRer phone and send files directly. No internet or mobile data needed.",
                                    color = Muted, fontSize = 12.sp, lineHeight = 18.sp
                                )
                            }
                            ShareConnectionRadar(
                                scanning = scanning,
                                connected = chatReady,
                                modifier = Modifier.size(104.dp)
                            )
                        }
                        Surface(shape = RoundedCornerShape(16.dp), color = Panel, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Surface(shape = CircleShape, color = if (chatReady) Mint.copy(alpha = 0.16f) else Gold.copy(alpha = 0.14f), modifier = Modifier.size(34.dp)) {
                                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                        Text(if (chatReady) "✓" else if (scanning) "…" else "•", color = if (chatReady) Mint else Gold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        when {
                                            chatReady -> "You're connected"
                                            scanning -> "Looking for nearby phones"
                                            else -> "Ready when you are"
                                        },
                                        color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        nearerHomeNearbyHint(
                                            status = status,
                                            connected = usingNearbyConnections || chatReady,
                                            scanning = scanning
                                        ),
                                        color = Muted, fontSize = 10.sp, lineHeight = 15.sp
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Button(
                                onClick = onFindNearby,
                                modifier = Modifier.weight(1f).height(50.dp),
                                enabled = !scanning,
                                shape = RoundedCornerShape(15.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
                            ) { Text(if (scanning) "Searching…" else "Find nearby phones", fontWeight = FontWeight.Bold) }
                            if (scanning) {
                                Button(
                                    onClick = onStopSearch,
                                    modifier = Modifier.height(50.dp),
                                    shape = RoundedCornerShape(15.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = White)
                                ) { Text("Stop") }
                            }
                        }
                        Text("Your phone name is visible to nearby NeaRer users while discovery is on. You choose who to connect with.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    }
                }

                if (chatReady || connectedDeviceName != null || pairingCode != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().animateContentSize(),
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF173C3A)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("YOUR CONNECTION", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                                Spacer(Modifier.weight(1f))
                                Surface(shape = RoundedCornerShape(50), color = Color(0xFF174B43)) {
                                    Text(if (chatReady) "CONNECTED" else "WAITING", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                                }
                            }
                            Text(connectedDeviceName?.let { "Connected to $it" } ?: connectionMessage, color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text(approvalMessage, color = Mint, fontSize = 11.sp, lineHeight = 16.sp)
                            pairingCode?.let { code ->
                                Surface(shape = RoundedCornerShape(15.dp), color = Midnight.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text("CHECK THAT BOTH PHONES SHOW THIS CODE", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                                        Text(code, color = Gold, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)
                                        Text("Only continue if the code matches on both phones and you recognise the person.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                                    }
                                }
                            }
                            if (connectedDeviceName != null || connectingAddress != null) {
                                Button(
                                    onClick = onDisconnect,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(13.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF633D4B), contentColor = White)
                                ) { Text("Disconnect", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth().animateContentSize(),
                    shape = RoundedCornerShape(24.dp),
                    color = Panel
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("PEOPLE NEAR YOU", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                                Text(
                                    if (hybridPeers.isEmpty()) "Your nearby circle" else "${hybridPeers.size} phones found",
                                    color = White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text("${devices.size} other devices", color = Muted, fontSize = 9.sp)
                        }
                        if (hybridPeers.isEmpty()) {
                            androidx.compose.foundation.layout.Box(
                                Modifier.fillMaxWidth().height(106.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(shape = CircleShape, color = Midnight, modifier = Modifier.size(76.dp)) {
                                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                        Text(if (scanning) "…" else "N", color = Gold, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                            Text(
                                if (scanning) "Searching for NeaRer phones… Keep this screen open for a moment."
                                else "No NeaRer phones are showing yet. Tap Find nearby phones to search again.",
                                color = Muted, fontSize = 11.sp, lineHeight = 16.sp
                            )
                        } else {
                            hybridPeers.entries.sortedBy { it.value.lowercase() }.forEach { (id, name) ->
                                val isConnected = connectedNearbyPeers.containsKey(id)
                                Surface(
                                    modifier = Modifier.fillMaxWidth().clickable(enabled = !isConnected) { onHybridConnect(id) },
                                    shape = RoundedCornerShape(17.dp),
                                    color = Midnight
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                                    ) {
                                        Surface(shape = RoundedCornerShape(14.dp), color = Panel, modifier = Modifier.size(43.dp)) {
                                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                                Text(name.trim().firstOrNull()?.uppercase() ?: "N", color = Gold, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(name, color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(if (isConnected) "Connected and ready" else "Nearby · ready to connect", color = if (isConnected) Mint else Muted, fontSize = 10.sp)
                                        }
                                        Text(if (isConnected) "Ready ✓" else "Connect  →", color = if (isConnected) Mint else Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        AnimatedVisibility(visible = recentlySeenPeers.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("SEEN BEFORE", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                recentlySeenPeers.values.sortedByDescending { it.lastSeenAt }.take(4).forEach { person ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(shape = CircleShape, color = Midnight, modifier = Modifier.size(32.dp)) {
                                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                                Text(person.name.trim().firstOrNull()?.uppercase() ?: "N", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Column(Modifier.weight(1f).padding(start = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(person.name, color = White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            Text("Not nearby right now", color = Muted, fontSize = 9.sp)
                                        }
                                        Text(seenAgo(person.lastSeenAt), color = Muted, fontSize = 9.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Panel
                ) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("OTHER CONNECTION OPTIONS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                            Spacer(Modifier.weight(1f))
                            Text("${devices.size} found", color = Muted, fontSize = 10.sp)
                        }
                        Text("If a phone does not appear above, you can try a direct Wi-Fi connection instead.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                        Button(
                            onClick = { showWifiDirectFallback = !showWifiDirectFallback },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(13.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = White)
                        ) { Text(if (showWifiDirectFallback) "Hide other phones" else "Show other phones") }
                        AnimatedVisibility(visible = showWifiDirectFallback) {
                            if (devices.isEmpty()) {
                                Text("No other phones found yet. Try searching again.", color = Muted, fontSize = 11.sp)
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    devices.forEach { device ->
                                        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = Midnight) {
                                            Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Text(device.deviceName.ifBlank { "Nearby Android device" }, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                    Text(deviceStatus(device.status), color = Muted, fontSize = 10.sp)
                                                }
                                                Button(
                                                    onClick = { onConnect(device) },
                                                    enabled = connectingAddress == null && connectedDeviceName == null && device.status != WifiP2pDevice.UNAVAILABLE,
                                                    shape = RoundedCornerShape(11.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                                                ) { Text(if (connectingAddress == device.deviceAddress) "Requesting…" else "Connect", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (selectedTab == "Community") {
                SocialWorkspaceScreen(onlineMode = onlineMode, onBack = { returnToPreviousDepartment() })
            }
            if (selectedTab == "Backup & Restore") {
                NeaRerBackupRestoreScreen(onBack = { returnToPreviousDepartment() }, onRestoreCompleted = onChatBackupRestored)
            }

            if (selectedTab == "More") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = Panel,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.18f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text("NEARER • MORE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                            Text("Explore what’s next", color = White, fontSize = 23.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold)
                            Text(
                                "Your everyday essentials stay on Home. This is where you’ll find the extra NeaRer departments as they become ready.",
                                color = Color(0xFFD4DCE8), fontSize = 13.sp, lineHeight = 19.sp
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("MORE FROM NEARER", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text("New departments are on the way", color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "These sections are being prepared. They are not active yet, so nothing here will open an unfinished feature.",
                            color = Color(0xFFD4DCE8), fontSize = 12.sp, lineHeight = 18.sp
                        )
                        val comingSoonDepartments = listOf(
                            "Business Center" to "Find businesses, skills and services.",
                            "NeaRer Academy" to "Learn useful skills and grow.",
                            "Library" to "Books, reading and reference tools.",
                            "Studio" to "Create and edit your media.",
                            "Wallet" to "NeaRer payments and account tools.",
                            "Health Scanner" to "Helpful everyday health tools."
                        )
                        comingSoonDepartments.chunked(2).forEach { departmentRow ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                departmentRow.forEach { department ->
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(17.dp),
                                        color = Color(0xFF17263B),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, White.copy(alpha = 0.07f))
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            Text(department.first, color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp)
                                            Text(department.second, color = Color(0xFFB9C6D8), fontSize = 11.sp, lineHeight = 15.sp)
                                            Surface(shape = RoundedCornerShape(50), color = Gold.copy(alpha = 0.12f)) {
                                                Text(
                                                    "COMING SOON",
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    color = Gold, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp
                                                )
                                            }
                                        }
                                    }
                                }
                                if (departmentRow.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }


                }
            }
            if (!(selectedTab == "Share" && shareSection == "Files")) {
                Spacer(modifier = Modifier.weight(1f, fill = false))
                Text("NEARER  •  ${selectedTab.uppercase()}", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
            }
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
                                modifier = Modifier.clickable {
                                    if (item.label != "Games") onClearPendingGameInvite()
                                    selectedTab = item.label
                                }.padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                NeaRerNavigationIcon(item.id, modifier = Modifier.size(25.dp), active = selected)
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
                    Text("Connect with $requester?", color = White)
                    Text("Both phones must tap Accept before NeaRer can connect. Compare the same six-digit code on both screens, and continue only if you recognise this person.", color = Muted)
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
private fun GamesHub(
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
    autoInvitePeer: Boolean
) {
    var showLudoGame by remember { mutableStateOf(game != null || invite != null) }

    // An incoming invite or an already-running match should take the user
    // straight to the game, not leave it hidden behind the landing card.
    LaunchedEffect(game?.matchId, invite?.matchId) {
        showLudoGame = game != null || invite != null
    }
    LaunchedEffect(autoInvitePeer) {
        if (autoInvitePeer && game == null && invite == null) {
            showLudoGame = true
            onInviteGame()
        }
    }

    if (showLudoGame) {
        LudoGamePanel(
            networkMatch = game,
            incomingInvite = invite,
            nearbyConnected = nearbyConnected,
            onInviteNearby = onInviteGame,
            onAcceptInvite = onAccept,
            onRejectInvite = onReject,
            onNetworkAction = onMove,
            gameChat = gameChat,
            onGameChat = onGameChat,
            onRematch = onGameRematch,
            onEndMatch = onEndGame,
            localAvatarId = localAvatarId,
            onBack = { showLudoGame = false }
        )
    } else {
        GamesLandingScreen(
            nearbyConnected = nearbyConnected,
            onPlayLudo = { showLudoGame = true }
        )
    }
}

@androidx.compose.runtime.Composable
private fun ClassicLudoArtwork() {
    Canvas(Modifier.fillMaxWidth().height(142.dp)) {
        val board = minOf(size.width * 0.54f, size.height * 0.88f)
        val left = (size.width - board) / 2f
        val top = (size.height - board) / 2f
        val cell = board / 3f
        val blue = Color(0xFF4D9BFF)
        val red = Color(0xFFFF737C)
        val green = Color(0xFF55D6A6)
        val yellow = Color(0xFFFFD12D)
        drawRect(Color(0xFF0F1B2D), Offset(left - 5.dp.toPx(), top - 5.dp.toPx()), Size(board + 10.dp.toPx(), board + 10.dp.toPx()))
        drawRect(blue, Offset(left, top), Size(cell, cell))
        drawRect(red, Offset(left + cell * 2f, top), Size(cell, cell))
        drawRect(green, Offset(left, top + cell * 2f), Size(cell, cell))
        drawRect(yellow, Offset(left + cell * 2f, top + cell * 2f), Size(cell, cell))
        val tokenRadius = cell * 0.105f
        val inset = cell * 0.27f
        val centers = listOf(
            Offset(left + inset, top + inset), Offset(left + cell - inset, top + inset),
            Offset(left + inset, top + cell - inset), Offset(left + cell - inset, top + cell - inset),
            Offset(left + cell * 2f + inset, top + inset), Offset(left + cell * 3f - inset, top + inset),
            Offset(left + cell * 2f + inset, top + cell - inset), Offset(left + cell * 3f - inset, top + cell - inset),
            Offset(left + inset, top + cell * 2f + inset), Offset(left + cell - inset, top + cell * 2f + inset),
            Offset(left + inset, top + cell * 3f - inset), Offset(left + cell - inset, top + cell * 3f - inset),
            Offset(left + cell * 2f + inset, top + cell * 2f + inset), Offset(left + cell * 3f - inset, top + cell * 2f + inset),
            Offset(left + cell * 2f + inset, top + cell * 3f - inset), Offset(left + cell * 3f - inset, top + cell * 3f - inset)
        )
        centers.forEachIndexed { index, center ->
            val color = when (index / 4) { 0 -> blue; 1 -> red; 2 -> green; else -> yellow }
            drawCircle(Color(0xFFF8FAFF), tokenRadius * 1.45f, center)
            drawCircle(color, tokenRadius, center)
        }
        val center = Offset(left + board / 2f, top + board / 2f)
        val diamond = Path().apply {
            moveTo(center.x, top + cell)
            lineTo(left + cell * 2f, center.y)
            lineTo(center.x, top + cell * 2f)
            lineTo(left + cell, center.y)
            close()
        }
        drawPath(diamond, Color(0xFFF4F6FB))
        drawCircle(Color(0xFFFFD12D), cell * 0.09f, center)
    }
}

@androidx.compose.runtime.Composable
private fun GamesLandingScreen(
    nearbyConnected: Boolean,
    onPlayLudo: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        NeaRerDepartmentHero(
            destinationId = "games",
            eyebrow = if (nearbyConnected) "FRIENDS CONNECTED" else "READY TO PLAY",
            title = "Games",
            subtitle = "Good games. Closer together. Play Classic Ludo offline or with a nearby friend.",
            accent = Color(0xFFB69AFF)
        )

        Text(
            "PLAY NOW",
            color = Gold,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.5.sp
        )
        Surface(
            Modifier.fillMaxWidth().clickable(onClick = onPlayLudo),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF1B304A),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB69AFF).copy(alpha = .38f))
        ) {
            Column(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    Modifier.fillMaxWidth().height(142.dp),
                    shape = RoundedCornerShape(19.dp),
                    color = Color(0xFF263D5C)
                ) {
                    ClassicLudoArtwork()
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            "CLASSIC LUDO",
                            color = White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "Solo • Pass-and-play • Nearby multiplayer",
                            color = Color(0xFFC4D1E0),
                            fontSize = 10.sp
                        )
                    }
                    Text("PLAY  →", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
                Text(
                    if (nearbyConnected) {
                        "A NeaRer friend is connected. You can invite them from the game."
                    } else {
                        "Start a solo game now, or connect with a friend for a nearby match."
                    },
                    color = Muted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

internal data class CommunityGroup(
    val code: String,
    val name: String,
    val members: List<String>,
    val ownerPeerId: String = "",
    val memberPeerIds: List<String> = emptyList(),
    val adminPeerIds: List<String> = emptyList()
)
private data class CommunityChatMessage(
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
    val deletedAt: Long = 0L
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

internal data class ReceivedFile(val displayName: String, val file: File, val isAppBundle: Boolean = false)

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
