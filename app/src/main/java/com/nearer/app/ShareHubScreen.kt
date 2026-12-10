package com.nearer.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Share inherits the app-wide royal palette so every department feels like one product.
private val ShareMidnight = NeaRerPalette.Midnight
private val SharePanel = NeaRerPalette.Panel
private val ShareGold = NeaRerPalette.Gold
private val ShareMint = NeaRerPalette.Mint
private val ShareWhite = NeaRerPalette.TextPrimary
private val ShareMuted = NeaRerPalette.TextMuted

internal data class ShareTransferHistoryItem(
    val direction: String,
    val fileName: String,
    val sizeLabel: String,
    val result: String,
    val timeLabel: String,
    val source: String
)



@Composable
internal fun ShareConnectionRadar(
    scanning: Boolean,
    connected: Boolean,
    modifier: Modifier = Modifier
) {
    if (scanning) {
        AnimatedShareConnectionRadar(connected = connected, searching = true, modifier = modifier)
    } else {
        DrawShareConnectionRadar(phase = 42f, connected = connected, searching = false, modifier = modifier)
    }
}

@Composable
private fun AnimatedShareConnectionRadar(
    connected: Boolean,
    searching: Boolean,
    modifier: Modifier
) {
    val transition = rememberInfiniteTransition(label = "share-radar")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar-sweep"
    )
    DrawShareConnectionRadar(phase = phase, connected = connected, searching = searching, modifier = modifier)
}

@Composable
private fun DrawShareConnectionRadar(
    phase: Float,
    connected: Boolean,
    searching: Boolean,
    modifier: Modifier
) {
    Canvas(modifier = modifier.size(124.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) * 0.44f
        val line = 2.dp.toPx()
        drawCircle(ShareGold.copy(alpha = 0.12f), radius, center, style = Stroke(line))
        drawCircle(ShareGold.copy(alpha = 0.17f), radius * 0.68f, center, style = Stroke(line))
        drawCircle(ShareGold.copy(alpha = 0.22f), radius * 0.36f, center, style = Stroke(line))
        rotate(phase, center) {
            drawArc(
                color = ShareGold.copy(alpha = 0.78f),
                startAngle = 0f,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        val centreColor = when {
            connected -> ShareMint
            searching -> ShareGold
            else -> ShareMuted
        }
        drawCircle(centreColor, 6.dp.toPx(), center)
        val peerDotColor = when {
            connected -> ShareMint
            searching -> ShareGold
            else -> ShareMuted
        }
        drawCircle(
            color = peerDotColor.copy(alpha = 0.9f),
            radius = 4.dp.toPx(),
            center = Offset(center.x + radius * 0.68f, center.y - radius * 0.48f)
        )
        if (connected) {
            drawCircle(
                color = ShareGold,
                radius = 3.dp.toPx(),
                center = Offset(center.x - radius * 0.68f, center.y + radius * 0.48f)
            )
        }
    }
}

private enum class ShareAdvancedTool { FOLDERS, NEARER, COMPUTER, APPS }

@Composable
internal fun NeaRerShareHub(
    ownPackageName: String,
    apps: List<ShareableApp>,
    recentTransfers: List<String>,
    receivedFiles: List<ReceivedFile>,
    onOpenReceivedFiles: () -> Unit,
    onOpenTransferHistory: () -> Unit,
    onOpenFiles: (FileCentreCategory) -> Unit,
    onOpenReceive: () -> Unit,
    appsLoading: Boolean,
    appNotice: String,
    onLoadApps: () -> Unit,
    onShareApps: (List<String>) -> Unit,
    onShareAppsToAnyPhone: (List<String>) -> Unit,
    onShareNeaRerViaHotspot: () -> Unit,
    openSendSession: OpenSendSession?,
    openSendNotice: String,
    onPickOpenSendFiles: () -> Unit,
    onBrowsePhoneFolders: () -> Unit,
    folderNotice: String,
    hasSavedFolder: Boolean,
    onForgetSavedFolder: () -> Unit,
    onStopOpenSend: () -> Unit,
    connectedPeers: Map<String, String>,
    discoveredPeers: Map<String, String>,
    onConnectDiscoveredPeer: (String) -> Unit,
    nearbySearching: Boolean,
    onStartNearbySearch: () -> Unit,
    onStopNearbySearch: () -> Unit,
    groupProgress: List<SharePeerProgress>,
    onChooseGroupFiles: (List<String>) -> Unit,
    onPauseGroupTransfer: (String) -> Unit,
    onResumeGroupTransfer: (String) -> Unit,
    activeTransferName: String,
    transferProgress: Float,
    transferStatus: String,
    transferIsIncoming: Boolean,
    transferCurrentBytes: Long,
    transferTotalBytes: Long,
    transferCurrentRate: Long,
    transferAverageRate: Long,
    transferPeakRate: Long,
    transferPaused: Boolean,
    canPauseTransfer: Boolean,
    canResumeTransfer: Boolean,
    onPauseTransfer: () -> Unit,
    onResumeTransfer: () -> Unit,
    pendingApp: AppShareArchiveInfo?,
    onInstallPendingApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var showMoreShareTools by remember { mutableStateOf(false) }
    var showReceiveScreen by remember { mutableStateOf(false) }
    var advancedTool by remember { mutableStateOf<ShareAdvancedTool?>(null) }
    val selectedAdvancedTool = if (openSendSession != null) ShareAdvancedTool.COMPUTER else advancedTool

    BackHandler(enabled = showReceiveScreen || (openSendSession == null && (advancedTool != null || showMoreShareTools))) {
        when {
            showReceiveScreen -> showReceiveScreen = false
            openSendSession == null && advancedTool != null -> advancedTool = null
            openSendSession == null && showMoreShareTools -> showMoreShareTools = false
        }
    }
    val filteredApps = remember(apps, search) {
        apps.filter { it.label.contains(search, true) || it.packageName.contains(search, true) }
    }
    val selectedApps = apps.filter { it.packageName in selected }
    val canSendToAnyAndroidPhone = selectedApps.isNotEmpty() && selectedApps.all { it.packageFiles.size == 1 }
    val ownNeaRerApp = apps.firstOrNull { it.packageName == ownPackageName }
    val ownNeaRerSingleApk = ownNeaRerApp?.packageFiles?.size == 1

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (showReceiveScreen) {
            ShareReceiveWorkspace(
                connectedPeers = connectedPeers,
                discoveredPeers = discoveredPeers,
                onConnectDiscoveredPeer = onConnectDiscoveredPeer,
                nearbySearching = nearbySearching,
                activeTransferName = activeTransferName,
                transferProgress = transferProgress,
                transferStatus = transferStatus,
                transferIsIncoming = transferIsIncoming,
                transferCurrentBytes = transferCurrentBytes,
                transferTotalBytes = transferTotalBytes,
                transferCurrentRate = transferCurrentRate,
                transferAverageRate = transferAverageRate,
                transferPeakRate = transferPeakRate,
                receivedFileCount = receivedFiles.size,
                onOpenReceivedFiles = onOpenReceivedFiles,
                onStartNearbySearch = onStartNearbySearch,
                onStopNearbySearch = onStopNearbySearch,
                onBack = { showReceiveScreen = false }
            )
        } else {
        Surface(shape = RoundedCornerShape(24.dp), color = ShareMidnight, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Share", color = ShareWhite, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text("Send and receive files nearby.", color = ShareMuted, fontSize = 12.sp, lineHeight = 17.sp)
                        Text("Before connecting, turn on Bluetooth and Wi-Fi. NeaRer will ask for Nearby devices permission when needed. Mobile data is not required.", color = ShareMuted, fontSize = 10.sp, lineHeight = 15.sp)
                        val discoveryColor = when {
                            connectedPeers.isNotEmpty() -> ShareMint
                            nearbySearching -> ShareGold
                            else -> ShareMuted
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(shape = RoundedCornerShape(50), color = discoveryColor.copy(alpha = 0.15f)) {
                                Text("●", color = discoveryColor, fontSize = 8.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                            }
                            Text(
                                when {
                                    connectedPeers.isNotEmpty() -> "${connectedPeers.size} phones connected"
                                    nearbySearching -> "Finding nearby phones…"
                                    else -> "Nearby search is off"
                                },
                                color = discoveryColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    ShareConnectionRadar(
                        scanning = nearbySearching,
                        connected = connectedPeers.isNotEmpty(),
                        modifier = Modifier.size(56.dp)
                    )
                }
                if (openSendSession == null && selectedAdvancedTool == null) {
                    NeaRerInvitationCard(compact = true)
                }
                val unconnectedNearbyPeers = discoveredPeers.entries
                    .filter { (endpointId, _) -> endpointId !in connectedPeers }
                    .sortedBy { it.value.lowercase() }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SharePanel,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Nearby phones", color = ShareWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(
                                when {
                                    unconnectedNearbyPeers.isNotEmpty() -> "${unconnectedNearbyPeers.size} found"
                                    nearbySearching -> "Searching"
                                    else -> "No phones yet"
                                },
                                color = when {
                                    unconnectedNearbyPeers.isNotEmpty() -> ShareMint
                                    nearbySearching -> ShareGold
                                    else -> ShareMuted
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(
                                onClick = if (nearbySearching) onStopNearbySearch else onStartNearbySearch,
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    if (nearbySearching) "Pause" else "Find phones",
                                    color = ShareGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (unconnectedNearbyPeers.isEmpty()) {
                            Text(
                                if (nearbySearching) "Keep NeaRer open. Nearby NeaRer phones will appear here."
                                else "Nearby search is off. Start looking for nearby phones.",
                                color = ShareMuted,
                                fontSize = 10.sp,
                                lineHeight = 15.sp
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                unconnectedNearbyPeers.forEach { (endpointId, peerName) ->
                                    Surface(
                                        modifier = Modifier.clickable { onConnectDiscoveredPeer(endpointId) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = ShareMidnight
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            Surface(shape = RoundedCornerShape(9.dp), color = ShareGold.copy(alpha = 0.13f)) {
                                                Text(
                                                    peerName.trim().firstOrNull()?.uppercase() ?: "N",
                                                    color = ShareGold,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                                                )
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                Text(
                                            peerName,
                                            color = ShareWhite,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                                Text("Tap to connect", color = ShareGold, fontSize = 9.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("●", color = ShareMint, fontSize = 8.sp)
                    Text(
                        "Share nearby without internet or mobile data.",
                        color = ShareMuted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier.weight(1f).height(88.dp).clickable { onOpenFiles(FileCentreCategory.ALL_FILES) },
                        shape = RoundedCornerShape(18.dp), color = ShareGold
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Surface(shape = RoundedCornerShape(14.dp), color = ShareMidnight.copy(alpha = 0.10f)) {
                                Text("↗", color = ShareMidnight, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Send", color = ShareMidnight, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text("Choose files", color = ShareMidnight.copy(alpha = 0.78f), fontSize = 10.sp)
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f).height(88.dp).clickable {
                            onOpenReceive()
                            showReceiveScreen = true
                        },
                        shape = RoundedCornerShape(18.dp), color = SharePanel
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Surface(shape = RoundedCornerShape(14.dp), color = ShareWhite.copy(alpha = 0.09f)) {
                                Text("↙", color = ShareMint, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Receive", color = ShareWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text("From a nearby phone", color = ShareMuted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }

        if (connectedPeers.isNotEmpty()) {
            var selectedGroupPeers by remember(connectedPeers.keys) {
                mutableStateOf(if (connectedPeers.size == 1) connectedPeers.keys else emptySet())
            }
            Surface(shape = RoundedCornerShape(22.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Share with nearby people", color = ShareWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (selectedGroupPeers.isEmpty()) "Choose one or more connected phones."
                                else "${selectedGroupPeers.size} of ${connectedPeers.size} phones selected",
                                color = ShareMuted,
                                fontSize = 11.sp
                            )
                        }
                        if (connectedPeers.size > 1) {
                            TextButton(
                                onClick = {
                                    selectedGroupPeers = if (selectedGroupPeers.size == connectedPeers.size) emptySet()
                                    else connectedPeers.keys
                                }
                            ) {
                                Text(
                                    if (selectedGroupPeers.size == connectedPeers.size) "Clear" else "Select all",
                                    color = ShareGold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        connectedPeers.toList().sortedBy { it.second }.forEach { (endpointId, peerName) ->
                            val peerSelected = endpointId in selectedGroupPeers
                            Surface(
                                modifier = Modifier.clickable {
                                    selectedGroupPeers = if (peerSelected) selectedGroupPeers - endpointId
                                    else selectedGroupPeers + endpointId
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (peerSelected) ShareGold.copy(alpha = 0.16f) else ShareMidnight
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Text(
                                        peerName.trim().firstOrNull()?.uppercase() ?: "N",
                                        color = ShareGold,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        peerName,
                                        color = ShareWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                    Text(
                                        if (peerSelected) "✓" else "+",
                                        color = if (peerSelected) ShareMint else ShareMuted,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = { onChooseGroupFiles(selectedGroupPeers.toList()) },
                        enabled = selectedGroupPeers.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ShareGold, contentColor = ShareMidnight)
                    ) {
                        Text(
                            if (selectedGroupPeers.size == 1) "Choose files for 1 phone"
                            else "Choose files for ${selectedGroupPeers.size} phones",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (groupProgress.isNotEmpty()) {
            var showAllGroupProgress by remember(groupProgress.size) { mutableStateOf(false) }
            val savedGroupCount = groupProgress.count { it.status.contains("saved", ignoreCase = true) }
            val failedGroupCount = groupProgress.count { it.status.startsWith("Not sent:", ignoreCase = true) }
            Surface(shape = RoundedCornerShape(20.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Group share", color = ShareGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                when {
                                    failedGroupCount > 0 -> "$savedGroupCount of ${groupProgress.size} saved • $failedGroupCount need attention"
                                    savedGroupCount == groupProgress.size -> "All ${groupProgress.size} phones have saved the files"
                                    else -> "Sending to ${groupProgress.size} phones"
                                },
                                color = ShareMuted,
                                fontSize = 10.sp
                            )
                        }
                        if (groupProgress.size > 2) {
                            TextButton(onClick = { showAllGroupProgress = !showAllGroupProgress }) {
                                Text(if (showAllGroupProgress) "Show less" else "All ${groupProgress.size}", color = ShareGold, fontSize = 10.sp)
                            }
                        }
                    }
                    groupProgress.take(if (showAllGroupProgress) groupProgress.size else 2).forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val saved = item.status.contains("saved", ignoreCase = true)
                                val failed = item.status.startsWith("Not sent:", ignoreCase = true)
                                Text(
                                    when { saved -> "✓"; failed -> "!"; else -> "↗" },
                                    color = if (saved) ShareMint else ShareGold,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                    Text(item.peerName, color = ShareWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(item.fileName, color = ShareMuted, fontSize = 10.sp, maxLines = 1)
                                }
                                Text(
                                    when { saved -> "Saved"; failed -> "Not sent"; else -> "${(item.progress.coerceIn(0f, 1f) * 100).toInt()}%" },
                                    color = if (saved) ShareMint else ShareGold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = item.progress.coerceIn(0f, 1f),
                                modifier = Modifier.fillMaxWidth().height(5.dp),
                                color = ShareGold,
                                trackColor = ShareMidnight
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    when {
                                        item.status.startsWith("Not sent:", ignoreCase = true) -> "Not sent. Check the connection and try again."
                                        item.status.contains("saved", ignoreCase = true) -> "Saved on this phone"
                                        item.status.contains("paused", ignoreCase = true) -> "Sending paused. Your progress is safe."
                                        item.status.contains("connection lost", ignoreCase = true) -> "Waiting for the phone to reconnect…"
                                        item.status.contains("prepar", ignoreCase = true) -> "Getting files ready…"
                                        item.status.contains("connect", ignoreCase = true) -> "Connecting…"
                                        item.status.contains("send", ignoreCase = true) -> "Sending…"
                                        else -> "Getting your files ready…"
                                    },
                                    color = ShareMuted,
                                    fontSize = 10.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!item.status.startsWith("Not sent:", ignoreCase = true) &&
                                    !item.status.contains("saved", ignoreCase = true) &&
                                    (item.canPause || item.paused)
                                ) {
                                    TextButton(
                                        onClick = {
                                            if (item.paused) onResumeGroupTransfer(item.endpointId)
                                            else onPauseGroupTransfer(item.endpointId)
                                        },
                                        enabled = item.endpointId.isNotBlank()
                                    ) { Text(if (item.paused) "Continue" else "Pause", color = ShareGold, fontSize = 10.sp) }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeTransferName.isNotBlank()) {
            ShareTransferProgressCard(
                fileName = activeTransferName,
                progress = transferProgress,
                status = transferStatus,
                incoming = transferIsIncoming,
                transferredBytes = transferCurrentBytes,
                totalBytes = transferTotalBytes,
                currentBytesPerSecond = transferCurrentRate,
                averageBytesPerSecond = transferAverageRate,
                peakBytesPerSecond = transferPeakRate,
                paused = transferPaused,
                canPause = canPauseTransfer,
                canResume = canResumeTransfer,
                onPause = onPauseTransfer,
                onResume = onResumeTransfer
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Choose what to share", color = ShareWhite, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("Your files, apps and media — all in their own places.", color = ShareMuted, fontSize = 12.sp)
            val categories = listOf(
                Triple("▧", "Photos", FileCentreCategory.PICTURES),
                Triple("▶", "Videos", FileCentreCategory.VIDEOS),
                Triple("♫", "Music", FileCentreCategory.MUSIC),
                Triple("APP", "Apps", FileCentreCategory.APPS),
                Triple("PDF", "Documents", FileCentreCategory.DOCUMENTS),
                Triple("↓", "Downloads", FileCentreCategory.DOWNLOADS),
                Triple("•••", "Other files", FileCentreCategory.OTHER),
                Triple("▦", "All files", FileCentreCategory.ALL_FILES)
            )
            // Four compact destinations per row keep the category shortcuts visible
            // while giving the actual file library most of the screen height.
            categories.chunked(4).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    rowItems.forEach { (symbol, label, category) ->
                        Surface(
                            modifier = Modifier.weight(1f).height(82.dp).clickable { onOpenFiles(category) },
                            shape = RoundedCornerShape(15.dp),
                            color = SharePanel
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(shape = RoundedCornerShape(10.dp), color = ShareMidnight) {
                                    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                                        ShareCategoryIcon(symbol)
                                    }
                                }
                                Text(
                                    label,
                                    color = ShareWhite,
                                    fontSize = 9.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SharePanel,
            modifier = Modifier.fillMaxWidth().clickable {
                showMoreShareTools = true
                advancedTool = ShareAdvancedTool.NEARER
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 17.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Surface(shape = RoundedCornerShape(14.dp), color = ShareMidnight) {
                    Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) {
                        Text("N", color = ShareGold, fontSize = 27.sp, fontWeight = FontWeight.Black)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("SEND NEARER TO A FRIEND", color = ShareGold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    Text("Send NeaRer APK", color = ShareWhite, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Share the app with another Android phone.", color = ShareMuted, fontSize = 11.sp)
                }
                Text("›", color = ShareGold, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
        }

        Surface(shape = RoundedCornerShape(20.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Recent transfers", color = ShareWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (recentTransfers.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("↗", color = ShareGold, fontSize = 18.sp)
                        Text("No transfers yet", color = ShareMuted, fontSize = 11.sp)
                    }
                } else {
                    recentTransfers.take(2).forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val received = item.startsWith("Received", ignoreCase = true)
                            Text(if (received) "↙" else "↗", color = if (received) ShareMint else ShareGold, fontSize = 15.sp)
                            Text(item, color = ShareMuted, fontSize = 10.sp, modifier = Modifier.padding(start = 8.dp), maxLines = 1)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenReceivedFiles),
                        shape = RoundedCornerShape(14.dp),
                        color = ShareMidnight
                    ) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("↓", color = ShareMint, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text("Received files", color = ShareWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("${receivedFiles.size} saved", color = ShareMuted, fontSize = 9.sp)
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenTransferHistory),
                        shape = RoundedCornerShape(14.dp),
                        color = ShareMidnight
                    ) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("↗", color = ShareGold, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text("Transfer history", color = ShareWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("All activity", color = ShareMuted, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SharePanel,
            modifier = Modifier.fillMaxWidth().clickable(enabled = openSendSession == null) {
                showMoreShareTools = !showMoreShareTools
                if (!showMoreShareTools) advancedTool = null
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("More ways to share", color = ShareWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("Folders, apps and computer", color = ShareMuted, fontSize = 10.sp)
                }
                Text(if (openSendSession != null) "Session active" else if (showMoreShareTools) "Less  ↑" else "More  ↓", color = ShareGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (showMoreShareTools || openSendSession != null) {
            if (selectedAdvancedTool == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShareAdvancedToolTile("Phone folders", "Choose what to share", Modifier.weight(1f)) {
                            advancedTool = ShareAdvancedTool.FOLDERS
                        }
                        ShareAdvancedToolTile("Computer", "Share through a browser", Modifier.weight(1f)) {
                            advancedTool = ShareAdvancedTool.COMPUTER
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShareAdvancedToolTile("Send NeaRer APK", "Bring the installer to another phone", Modifier.weight(1f)) {
                            advancedTool = ShareAdvancedTool.NEARER
                        }
                        ShareAdvancedToolTile("Share apps", "Choose installed apps", Modifier.weight(1f)) {
                            advancedTool = ShareAdvancedTool.APPS
                        }
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.TextButton(
                        onClick = { if (openSendSession == null) advancedTool = null },
                        enabled = openSendSession == null
                    ) {
                        Text("‹  More ways to share", color = ShareGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        when (selectedAdvancedTool) {
                            ShareAdvancedTool.FOLDERS -> "FOLDERS"
                            ShareAdvancedTool.NEARER -> "NEARER"
                            ShareAdvancedTool.COMPUTER -> "COMPUTER"
                            ShareAdvancedTool.APPS -> "APPS"
                            null -> ""
                        },
                        color = ShareMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                if (selectedAdvancedTool == ShareAdvancedTool.FOLDERS) {
        Surface(shape = RoundedCornerShape(22.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("FOLDERS ON YOUR PHONE", color = ShareGold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Pick files from a folder.", color = ShareWhite, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Pick a folder, then choose the files you want to share. NeaRer only reads what you select.",
                    color = ShareMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Button(
                    onClick = onBrowsePhoneFolders,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ShareGold, contentColor = ShareMidnight)
                ) { Text("Choose a folder", fontWeight = FontWeight.Bold) }
                if (folderNotice.isNotBlank()) {
                    Text(folderNotice, color = ShareMint, fontSize = 11.sp, lineHeight = 16.sp)
                }
                if (hasSavedFolder) {
                    Text("NeaRer can look at the folder you picked, but cannot change its files.", color = ShareMuted, fontSize = 10.sp)
                    androidx.compose.material3.TextButton(onClick = onForgetSavedFolder) {
                        Text("Stop using this folder", color = ShareGold)
                    }
                }
            }
        }
                }
                if (selectedAdvancedTool == ShareAdvancedTool.NEARER) {
        Surface(shape = RoundedCornerShape(24.dp), color = ShareMidnight, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("SEND NEARER APK", color = ShareGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                Text("Bring NeaRer to another Android phone.", color = ShareWhite, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("Send NeaRer to a phone that does not have it yet. Choose a direct Bluetooth / Quick Share hand-off, or create a private Wi-Fi hotspot download. Android always asks the other person before installation.", color = ShareMuted, fontSize = 12.sp, lineHeight = 18.sp)
                Button(
                    onClick = { if (apps.isEmpty()) onLoadApps() else onShareNeaRerViaHotspot() },
                    enabled = openSendSession == null && !appsLoading && (apps.isEmpty() || ownNeaRerSingleApk),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ShareGold, contentColor = ShareMidnight)
                ) {
                    Text(
                        when {
                            appsLoading -> "Finding NeaRer installer…"
                            apps.isEmpty() -> "Find NeaRer installer"
                            ownNeaRerApp == null -> "NeaRer installer not found"
                            !ownNeaRerSingleApk -> "Single-file installer needed"
                            else -> "Share NeaRer over Wi-Fi hotspot"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    when {
                        apps.isEmpty() -> "Load installed apps first. NeaRer can then prepare its installer for a nearby phone."
                        ownNeaRerApp == null -> "NeaRer was not found in the visible installed-app list. Check Android app visibility."
                        !ownNeaRerSingleApk -> "This installed copy has split APK parts. It can be shared to another NeaRer phone, but direct installation on a phone without NeaRer needs a universal single-file APK."
                        else -> "No mobile data is used. The receiver joins your temporary Wi-Fi and downloads NeaRer in a browser."
                    },
                    color = ShareMuted, fontSize = 10.sp, lineHeight = 15.sp
                )
                Button(
                    onClick = { if (apps.isEmpty()) onLoadApps() else onShareAppsToAnyPhone(listOf(ownPackageName)) },
                    enabled = !appsLoading && (apps.isEmpty() || ownNeaRerSingleApk),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263F61), contentColor = ShareWhite)
                ) {
                    Text(
                        when {
                            appsLoading -> "Finding NeaRer installer…"
                            apps.isEmpty() -> "Find NeaRer installer"
                            ownNeaRerApp == null -> "NeaRer installer not found"
                            !ownNeaRerSingleApk -> "Single-file installer needed"
                            else -> "Share NeaRer with Bluetooth / Quick Share"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                Text("Bluetooth opens Android’s sharing menu. Choose Bluetooth, Quick Share or another nearby sharing app. The other phone can receive the APK without NeaRer installed.", color = ShareMuted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }
                }
                if (selectedAdvancedTool == ShareAdvancedTool.COMPUTER) {
        Surface(shape = RoundedCornerShape(22.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Send files to a computer", color = ShareGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("You can send files from your phone to a computer too.", color = ShareWhite, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Create a temporary local link, then open it in the computer’s browser. This route can work without internet or mobile data.", color = ShareMuted, fontSize = 12.sp, lineHeight = 18.sp)
                Button(
                    onClick = onPickOpenSendFiles,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ShareGold, contentColor = ShareMidnight)
                ) { Text(if (openSendSession == null) "Choose files for computer" else "Replace shared files", fontWeight = FontWeight.Bold) }
                if (openSendSession != null) {
                    Text("1 · CONNECT THE COMPUTER", color = ShareMint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(openSendSession.ssid, color = ShareWhite, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    openSendSession.password?.let { Text("Password: $it", color = ShareMuted, fontSize = 12.sp) }
                    Text("Join this temporary Wi-Fi", color = ShareWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    OpenSendQrImage(OpenSendQrCode.wifiPayload(openSendSession.ssid, openSendSession.password), Modifier.align(Alignment.CenterHorizontally))
                    Text("2 · OPEN THE SHARE PAGE", color = ShareMint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("On the computer, scan this page code or type the address shown below.", color = ShareMuted, fontSize = 11.sp, lineHeight = 16.sp)
                    OpenSendQrImage(openSendSession.downloadUrl, Modifier.align(Alignment.CenterHorizontally))
                    Text(openSendSession.downloadUrl, color = ShareWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("${openSendSession.fileCount} file(s) • ${formatShareBytes(openSendSession.totalBytes)}", color = ShareMuted, fontSize = 11.sp)
                    Button(
                        onClick = onStopOpenSend,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF633D4B), contentColor = ShareWhite)
                    ) { Text("Stop sharing and close access") }
                }
                if (openSendNotice.isNotBlank()) Text(openSendNotice, color = ShareMuted, fontSize = 11.sp)
                Text("If scanning does not work, enter the Wi-Fi name, password and web address manually.", color = ShareMuted, fontSize = 11.sp, lineHeight = 16.sp)
                Text("Keep these details private. Anyone who has both the Wi-Fi access and web address may be able to download your selected files. Stop sharing as soon as you finish.", color = ShareMuted, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
                }
                if (selectedAdvancedTool == ShareAdvancedTool.APPS) {
        Surface(shape = RoundedCornerShape(22.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("SHARE APPS", color = ShareGold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Share an app from your phone.", color = ShareWhite, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Choose an app to share its install files. Some apps have more than one part; NeaRer keeps those parts together.", color = ShareMuted, fontSize = 12.sp, lineHeight = 18.sp)
                if (ownNeaRerApp != null) {
                    Surface(shape = RoundedCornerShape(17.dp), color = ShareMidnight, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("YOUR APP", color = ShareGold, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                            Text(if (ownNeaRerSingleApk) "NeaRer is ready to travel." else "Share every part of NeaRer safely.", color = ShareWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (ownNeaRerSingleApk) "Send the APK using Bluetooth or Quick Share. The receiving Android phone can install it without having NeaRer first."
                                else "This installed copy contains split APK parts. Send the complete verified package to another NeaRer phone; a universal single-file APK is needed for phones without NeaRer.",
                                color = ShareMuted, fontSize = 11.sp, lineHeight = 16.sp
                            )
                            Button(
                                onClick = {
                                    if (ownNeaRerSingleApk) onShareAppsToAnyPhone(listOf(ownNeaRerApp.packageName))
                                    else onShareApps(listOf(ownNeaRerApp.packageName))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263F61), contentColor = ShareWhite)
                            ) {
                                Text(
                                    if (ownNeaRerSingleApk) "Share NeaRer by Bluetooth / Quick Share"
                                    else "Share NeaRer to another NeaRer phone",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Button(
                    onClick = onLoadApps,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !appsLoading,
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263F61), contentColor = ShareWhite)
                ) { Text(if (appsLoading) "Loading installed apps…" else if (apps.isEmpty()) "Show my installed apps" else "Refresh installed apps") }
                if (apps.isNotEmpty()) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Search apps") },
                        placeholder = { Text("App name") }
                    )
                    Text("${filteredApps.size} app(s) • ${selected.size} selected", color = ShareMint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    filteredApps.take(60).forEach { app ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                selected = if (app.packageName in selected) selected - app.packageName else selected + app.packageName
                            }.padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = app.packageName in selected,
                                onCheckedChange = { checked -> selected = if (checked) selected + app.packageName else selected - app.packageName }
                            )
                            Column(Modifier.weight(1f)) {
                                Text(app.label, color = ShareWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("${app.versionName ?: "Version unknown"} • ${formatShareBytes(app.totalBytes)}", color = ShareMuted, fontSize = 10.sp)
                            }
                            Text(if (app.isSystemApp) "SYSTEM" else "APP", color = if (app.isSystemApp) ShareGold else ShareMint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (filteredApps.size > 60) Text("Showing the first 60 matches. Search to narrow the list.", color = ShareMuted, fontSize = 10.sp)
                    Button(
                        onClick = { onShareApps(selected.toList()) },
                        enabled = selected.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ShareGold, contentColor = ShareMidnight)
                    ) { Text("Send selected apps", fontWeight = FontWeight.Bold) }
                    if (selectedApps.any { it.packageFiles.size > 1 }) {
                        Text("Some apps come in several parts. NeaRer keeps those parts together. A phone without NeaRer can receive only apps that come as one file.", color = ShareGold, fontSize = 10.sp, lineHeight = 15.sp)
                    }
                    Button(
                        onClick = { onShareAppsToAnyPhone(selected.toList()) },
                        enabled = canSendToAnyAndroidPhone,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263F61), contentColor = ShareWhite)
                    ) { Text("Share single-file apps with Android phones", fontWeight = FontWeight.Bold) }
                }
                Text("NeaRer reads app names on this phone to make the list. The list stays here unless you choose an app to share. App accounts, chats, passwords and private data are never copied.", color = ShareMuted, fontSize = 10.sp, lineHeight = 15.sp)
                if (appNotice.isNotBlank()) Text(appNotice, color = ShareMuted, fontSize = 11.sp)
                Text("A phone without NeaRer can receive apps that come as one file. Apps with several parts need NeaRer on the receiving phone. Android always asks before installing.", color = ShareMuted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }
                }
            }
        }

        if (pendingApp != null) {
            Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFF173C3A), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("APP RECEIVED • READY FOR REVIEW", color = ShareMint, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Text(pendingApp.label, color = ShareWhite, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Version ${pendingApp.versionName ?: "not available"}", color = ShareMuted, fontSize = 11.sp)
                    Text("${pendingApp.apkFiles.size} app file(s) checked • ${formatShareBytes(pendingApp.totalBytes)}", color = ShareMuted, fontSize = 11.sp)
                    Button(onClick = onInstallPendingApp, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ShareGold, contentColor = ShareMidnight)) {
                        Text("Review and install with Android", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ShareReceiveWorkspace(
    connectedPeers: Map<String, String>,
    discoveredPeers: Map<String, String>,
    onConnectDiscoveredPeer: (String) -> Unit,
    nearbySearching: Boolean,
    activeTransferName: String,
    transferProgress: Float,
    transferStatus: String,
    transferIsIncoming: Boolean,
    transferCurrentBytes: Long,
    transferTotalBytes: Long,
    transferCurrentRate: Long,
    transferAverageRate: Long,
    transferPeakRate: Long,
    receivedFileCount: Int,
    onOpenReceivedFiles: () -> Unit,
    onStartNearbySearch: () -> Unit,
    onStopNearbySearch: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("← Back to Share", color = ShareGold, fontWeight = FontWeight.SemiBold)
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ShareMidnight,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("RECEIVE FILES", color = ShareGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text("Receive files from nearby NeaRer phones.", color = ShareWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        connectedPeers.isNotEmpty() -> "A NeaRer phone is connected. Ask the sender to choose files on their phone."
                        nearbySearching -> "NeaRer is looking for nearby phones. Keep this screen open while the sender opens Share."
                        else -> "Nearby search is off. Check Bluetooth and Wi-Fi on both phones, then start a search."
                    },
                    color = ShareMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Button(
                    onClick = if (nearbySearching) onStopNearbySearch else onStartNearbySearch,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (nearbySearching) SharePanel else ShareGold,
                        contentColor = if (nearbySearching) ShareWhite else ShareMidnight
                    )
                ) {
                    Text(
                        if (nearbySearching) "Stop searching" else "Find nearby phones",
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShareConnectionRadar(
                        scanning = nearbySearching,
                        connected = connectedPeers.isNotEmpty(),
                        modifier = Modifier.size(58.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            when {
                                connectedPeers.isNotEmpty() -> "${connectedPeers.size} phone(s) connected"
                                nearbySearching -> "Finding nearby phones…"
                                else -> "Waiting for nearby discovery"
                            },
                            color = if (connectedPeers.isNotEmpty()) ShareMint else if (nearbySearching) ShareGold else ShareMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("No internet or mobile data is needed for a nearby NeaRer transfer.", color = ShareMuted, fontSize = 10.sp)
                    }
                }
            }
        }

        if (activeTransferName.isNotBlank() && transferIsIncoming) {
            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF173C3A), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("RECEIVING NOW", color = ShareMint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(activeTransferName, color = ShareWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    ShareLiveSpeedPanel(
                        currentBytesPerSecond = transferCurrentRate,
                        averageBytesPerSecond = transferAverageRate,
                        peakBytesPerSecond = transferPeakRate,
                        transferredBytes = transferCurrentBytes,
                        totalBytes = transferTotalBytes,
                        progress = transferProgress,
                        incoming = true
                    )
                    LinearProgressIndicator(
                        progress = { transferProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = ShareMint,
                        trackColor = ShareMidnight
                    )
                    Text(transferStatus.ifBlank { "Receiving your file…" }, color = ShareMuted, fontSize = 10.sp, lineHeight = 15.sp)
                }
            }
        }

        Surface(shape = RoundedCornerShape(16.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Connected phones", color = ShareWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(connectedPeers.size.toString(), color = ShareMint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                if (connectedPeers.isEmpty()) {
                    Text("Once a sender connects, their phone will appear here. They can then choose the files to send.", color = ShareMuted, fontSize = 11.sp, lineHeight = 16.sp)
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        connectedPeers.values.sorted().forEach { peerName ->
                            Surface(
                                modifier = Modifier.widthIn(min = 132.dp, max = 176.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = ShareMint.copy(alpha = 0.10f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        peerName.trim().firstOrNull()?.uppercase() ?: "N",
                                        color = ShareMint,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(peerName, color = ShareWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Text("Connected", color = ShareMint, fontSize = 9.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val notConnectedPeers = discoveredPeers.entries
            .filter { (endpointId, _) -> endpointId !in connectedPeers }
            .sortedBy { it.value.lowercase() }
        if (notConnectedPeers.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(16.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Nearby NeaRer phones", color = ShareWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${notConnectedPeers.size} found", color = ShareGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        notConnectedPeers.forEach { (endpointId, peerName) ->
                            Surface(
                                modifier = Modifier.widthIn(min = 148.dp, max = 188.dp),
                                shape = RoundedCornerShape(15.dp),
                                color = ShareMidnight
                            ) {
                                Column(
                                    modifier = Modifier.padding(11.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = ShareGold.copy(alpha = 0.12f)) {
                                            Text(
                                                peerName.trim().firstOrNull()?.uppercase() ?: "N",
                                                color = ShareGold,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                            )
                                        }
                                        Text(peerName, color = ShareWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    }
                                    Button(
                                        onClick = { onConnectDiscoveredPeer(endpointId) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = ShareGold, contentColor = ShareMidnight)
                                    ) { Text("Connect", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(shape = RoundedCornerShape(16.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenReceivedFiles).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Received files", color = ShareWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (receivedFileCount == 1) "1 file saved on this phone" else "$receivedFileCount files saved on this phone",
                        color = ShareMuted,
                        fontSize = 10.sp
                    )
                }
                Text("Open  →", color = ShareGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ShareAdvancedToolTile(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.height(76.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(17.dp),
        color = SharePanel
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(title, color = ShareWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, color = ShareMuted, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun ShareCategoryIcon(symbol: String) {
    Canvas(Modifier.size(30.dp)) {
        val ink = ShareGold
        val stroke = 1.8.dp.toPx()
        val left = 4.dp.toPx()
        val top = 4.dp.toPx()
        val right = size.width - left
        val bottom = size.height - top
        when (symbol) {
            "▧" -> {
                drawRect(ink, Offset(left, top), Size(right - left, bottom - top), style = Stroke(stroke))
                drawCircle(ink, 2.dp.toPx(), Offset(size.width * 0.34f, size.height * 0.34f), style = Stroke(stroke))
                drawLine(ink, Offset(left + 2.dp.toPx(), bottom - 3.dp.toPx()), Offset(size.width * 0.43f, size.height * 0.55f), stroke, cap = StrokeCap.Round)
                drawLine(ink, Offset(size.width * 0.43f, size.height * 0.55f), Offset(right - 2.dp.toPx(), bottom - 3.dp.toPx()), stroke, cap = StrokeCap.Round)
            }
            "▶" -> {
                drawRect(ink, Offset(left, top + 2.dp.toPx()), Size(right - left, bottom - top - 4.dp.toPx()), style = Stroke(stroke))
                drawLine(ink, Offset(size.width * 0.43f, size.height * 0.34f), Offset(size.width * 0.43f, size.height * 0.66f), stroke, cap = StrokeCap.Round)
                drawLine(ink, Offset(size.width * 0.43f, size.height * 0.34f), Offset(size.width * 0.69f, size.height * 0.5f), stroke, cap = StrokeCap.Round)
                drawLine(ink, Offset(size.width * 0.69f, size.height * 0.5f), Offset(size.width * 0.43f, size.height * 0.66f), stroke, cap = StrokeCap.Round)
            }
            "♫" -> {
                drawLine(ink, Offset(size.width * 0.48f, top), Offset(size.width * 0.48f, bottom - 4.dp.toPx()), stroke, cap = StrokeCap.Round)
                drawLine(ink, Offset(size.width * 0.48f, top), Offset(size.width * 0.78f, top + 2.dp.toPx()), stroke, cap = StrokeCap.Round)
                drawLine(ink, Offset(size.width * 0.78f, top + 2.dp.toPx()), Offset(size.width * 0.78f, bottom - 6.dp.toPx()), stroke, cap = StrokeCap.Round)
                drawCircle(ink, 3.dp.toPx(), Offset(size.width * 0.36f, bottom - 3.dp.toPx()))
                drawCircle(ink, 3.dp.toPx(), Offset(size.width * 0.66f, bottom - 5.dp.toPx()))
            }
            "APP" -> {
                val cell = 7.dp.toPx()
                val gap = 3.dp.toPx()
                val startX = (size.width - (cell * 2f + gap)) / 2f
                val startY = (size.height - (cell * 2f + gap)) / 2f
                for (row in 0..1) for (column in 0..1) {
                    drawRect(ink, Offset(startX + column * (cell + gap), startY + row * (cell + gap)), Size(cell, cell), style = Stroke(stroke))
                }
            }
            "PDF" -> {
                drawRect(ink, Offset(left + 2.dp.toPx(), top), Size(right - left - 4.dp.toPx(), bottom - top), style = Stroke(stroke))
                for (line in 0..2) {
                    val y = size.height * (0.38f + line * 0.17f)
                    drawLine(ink, Offset(size.width * 0.32f, y), Offset(size.width * 0.68f, y), stroke, cap = StrokeCap.Round)
                }
            }
            else -> {
                listOf(0.28f, 0.5f, 0.72f).forEach { x ->
                    drawCircle(ink, 2.dp.toPx(), Offset(size.width * x, size.height * 0.5f))
                }
            }
        }
    }
}


@Composable
private fun ShareLiveSpeedPanel(
    currentBytesPerSecond: Long,
    averageBytesPerSecond: Long,
    peakBytesPerSecond: Long,
    transferredBytes: Long,
    totalBytes: Long,
    progress: Float,
    incoming: Boolean
) {
    val history = remember { androidx.compose.runtime.mutableStateListOf<Float>() }
    androidx.compose.runtime.LaunchedEffect(currentBytesPerSecond) {
        history.add(currentBytesPerSecond.coerceAtLeast(0L).toFloat())
        while (history.size > 32) history.removeAt(0)
    }
    val remaining = (totalBytes - transferredBytes).coerceAtLeast(0L)
    val etaSeconds = if (currentBytesPerSecond > 0L && totalBytes > 0L) {
        (remaining / currentBytesPerSecond).coerceAtLeast(0L)
    } else -1L
    val timeLabel = when {
        etaSeconds < 0L -> "Calculating…"
        etaSeconds >= 3600L -> "${etaSeconds / 3600}h ${(etaSeconds % 3600) / 60}m left"
        etaSeconds >= 60L -> "${etaSeconds / 60}m ${etaSeconds % 60}s left"
        else -> "${etaSeconds}s left"
    }
    Surface(
        color = ShareMidnight.copy(alpha = 0.78f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("LIVE TRANSFER SPEED", color = ShareGold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            if (currentBytesPerSecond >= 1_000_000L) String.format(java.util.Locale.US, "%.2f", currentBytesPerSecond / 1_000_000.0)
                            else if (currentBytesPerSecond >= 1_000L) String.format(java.util.Locale.US, "%.0f", currentBytesPerSecond / 1_000.0)
                            else "0",
                            color = if (incoming) ShareMint else ShareGold,
                            fontSize = 29.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(if (currentBytesPerSecond >= 1_000_000L) "MB/s" else if (currentBytesPerSecond >= 1_000L) "KB/s" else "MB/s", color = ShareWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("TIME LEFT", color = ShareMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(timeLabel, color = ShareWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Canvas(Modifier.fillMaxWidth().height(42.dp)) {
                if (history.size > 1) {
                    val maxRate = (history.maxOrNull() ?: 1f).coerceAtLeast(1f)
                    val step = size.width / (history.size - 1).toFloat()
                    val points = history.mapIndexed { index, rate ->
                        Offset(index * step, size.height - (rate / maxRate) * (size.height * 0.86f) - size.height * 0.06f)
                    }
                    for (i in 0 until points.lastIndex) {
                        drawLine(
                            color = if (incoming) ShareMint else ShareGold,
                            start = points[i],
                            end = points[i + 1],
                            strokeWidth = 2.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("AVERAGE", color = ShareMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Text(formatShareRate(averageBytesPerSecond), color = ShareWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Column(Modifier.weight(1f)) {
                    Text("PEAK", color = ShareMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Text(formatShareRate(peakBytesPerSecond), color = ShareWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("TRANSFERRED", color = ShareMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Text(formatShareDashboardBytes(transferredBytes), color = ShareWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("TOTAL FILE SIZE", color = ShareMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Text(if (totalBytes > 0L) formatShareDashboardBytes(totalBytes) else "Calculating…", color = ShareWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (totalBytes > 0L) {
                Text("${(progress.coerceIn(0f, 1f) * 100f).toInt()}% complete", color = ShareMuted, fontSize = 9.sp)
            }
        }
    }
}

private fun formatShareRate(bytesPerSecond: Long): String = when {
    bytesPerSecond >= 1_000_000L -> String.format(java.util.Locale.US, "%.2f MB/s", bytesPerSecond / 1_000_000.0)
    bytesPerSecond >= 1_000L -> String.format(java.util.Locale.US, "%.0f KB/s", bytesPerSecond / 1_000.0)
    else -> "Starting…"
}

private fun formatShareDashboardBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(java.util.Locale.US, "%.2f GB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000L -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1_000_000.0)
    bytes >= 1_000L -> String.format(java.util.Locale.US, "%.0f KB", bytes / 1_000.0)
    else -> "${bytes.coerceAtLeast(0L)} B"
}

@Composable
internal fun ShareTransferProgressCard(
    fileName: String,
    progress: Float,
    status: String,
    incoming: Boolean,
    transferredBytes: Long,
    totalBytes: Long,
    currentBytesPerSecond: Long,
    averageBytesPerSecond: Long,
    peakBytesPerSecond: Long,
    paused: Boolean,
    canPause: Boolean,
    canResume: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        label = "share-transfer-progress"
    )
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SharePanel,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (incoming) Color(0xFF244D4A) else ShareMidnight,
                    modifier = Modifier.size(46.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(if (incoming) "↓" else "↑", color = ShareGold, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        when {
                            paused -> "Transfer paused"
                            status.contains("saved", ignoreCase = true) -> "Transfer complete"
                            incoming -> "Receiving"
                            else -> "Sending"
                        },
                        color = ShareWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(fileName, color = ShareMuted, fontSize = 11.sp, maxLines = 1)
                }
                Text("${(animatedProgress * 100).toInt()}%", color = ShareGold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(
                progress = animatedProgress,
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = ShareGold,
                trackColor = ShareMidnight
            )
            ShareTransferFlowAnimation(incoming = incoming, active = !paused && progress < 1f && !status.contains("saved", ignoreCase = true) && !status.contains("failed", ignoreCase = true) && !status.contains("not sent", ignoreCase = true) && !status.contains("lost", ignoreCase = true) && !status.contains("stopped", ignoreCase = true))
            ShareLiveSpeedPanel(
                currentBytesPerSecond = currentBytesPerSecond,
                averageBytesPerSecond = averageBytesPerSecond,
                peakBytesPerSecond = peakBytesPerSecond,
                transferredBytes = transferredBytes,
                totalBytes = totalBytes,
                progress = animatedProgress,
                incoming = incoming
            )
            Text(
                when {
                    paused -> "Your saved progress is safe. Continue when you are ready."
                    status.contains("saved", ignoreCase = true) -> if (incoming) {
                        "Your files are saved on this phone."
                    } else {
                        "Your files are saved on the other phone."
                    }
                    status.contains("verif", ignoreCase = true) -> "Checking the files before they are saved…"
                    status.contains("prepar", ignoreCase = true) -> "Getting your files ready…"
                    status.contains("continu", ignoreCase = true) -> "Picking up where we stopped…"
                    status.contains("connection lost", ignoreCase = true) || status.contains("lost", ignoreCase = true) ->
                        "The connection was interrupted. NeaRer is waiting to continue safely."
                    status.contains("failed", ignoreCase = true) || status.contains("not sent", ignoreCase = true) ->
                        "This transfer could not finish. Check the connection and try again."
                    status.contains("stopped", ignoreCase = true) ->
                        "This transfer was stopped before it finished."
                    status.contains("connect", ignoreCase = true) -> "Connecting to the other phone…"
                    else -> status.take(110)
                },
                color = ShareMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
            if (!incoming && (canPause || canResume)) {
                Button(
                    onClick = if (canResume) onResume else onPause,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (canResume) ShareGold else Color(0xFF263F61),
                        contentColor = if (canResume) ShareMidnight else ShareWhite
                    )
                ) {
                    Text(if (canResume) "Continue sending" else "Pause sending", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}


@Composable
private fun ShareTransferFlowAnimation(incoming: Boolean, active: Boolean) {
    if (active) {
        val flow = rememberInfiniteTransition(label = "share-data-flow")
        val phase by flow.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "share-data-particles"
        )
        ShareTransferFlowCanvas(incoming = incoming, active = true, phase = phase)
    } else {
        ShareTransferFlowCanvas(incoming = incoming, active = false, phase = 0f)
    }
}

@Composable
private fun ShareTransferFlowCanvas(incoming: Boolean, active: Boolean, phase: Float) {
    Canvas(Modifier.fillMaxWidth().height(15.dp)) {
        val start = 7.dp.toPx()
        val end = size.width - 7.dp.toPx()
        val centerY = size.height / 2f
        drawLine(
            color = ShareMuted.copy(alpha = 0.24f),
            start = Offset(start, centerY),
            end = Offset(end, centerY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        repeat(3) { index ->
            val step = (phase + index * 0.34f) % 1f
            val travel = if (incoming) 1f - step else step
            val position = if (active) start + (end - start) * travel else start + (end - start) * (index + 1) / 4f
            drawCircle(
                color = ShareGold.copy(alpha = if (active) 0.35f + (1f - step) * 0.65f else 0.42f),
                radius = 2.6f.dp.toPx(),
                center = Offset(position, centerY)
            )
        }
    }
}

private fun formatShareBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}


@Composable
internal fun NeaRerReceivedFilesScreen(files: List<ReceivedFile>, onBack: () -> Unit, onOpenFile: (ReceivedFile) -> Unit) {
    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    var sortMode by remember { mutableStateOf("Newest") }
    val photoExtensions = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "bmp")
    val videoExtensions = setOf("mp4", "mkv", "webm", "3gp", "mov", "avi")
    val audioExtensions = setOf("mp3", "m4a", "aac", "wav", "ogg", "flac", "opus")
    val documentExtensions = setOf("pdf", "doc", "docx", "txt", "rtf", "xls", "xlsx", "ppt", "pptx", "epub")
    val knownMediaExtensions = photoExtensions + videoExtensions + audioExtensions + documentExtensions
    fun matchesCategory(item: ReceivedFile): Boolean {
        if (category == "All") return true
        if (category == "Apps") return item.isAppBundle
        if (item.isAppBundle) return false
        val extension = item.file.extension.lowercase()
        return when (category) {
            "Photos" -> extension in photoExtensions
            "Videos" -> extension in videoExtensions
            "Audio" -> extension in audioExtensions
            "Documents" -> extension in documentExtensions
            "Other" -> extension !in knownMediaExtensions
            else -> true
        }
    }
    val visibleFiles = remember(files, search, category, sortMode) {
        files.filter { matchesCategory(it) && (search.isBlank() || it.displayName.contains(search.trim(), ignoreCase = true)) }
            .let { items ->
                when (sortMode) {
                    "Name" -> items.sortedBy { it.displayName.lowercase() }
                    "Largest" -> items.sortedByDescending { if (it.file.exists()) it.file.length() else -1L }
                    else -> items.sortedByDescending { if (it.file.exists()) it.file.lastModified() else -1L }
                }
            }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Button(onClick = onBack, shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = SharePanel, contentColor = ShareWhite)) { Text("←  Back to Share") }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("YOUR RECEIVED FILES", color = ShareGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Text("Files on this phone.", color = ShareWhite, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("Open files saved by NeaRer. They stay on this phone.", color = ShareMuted, fontSize = 12.sp, lineHeight = 18.sp)
        }
        if (files.isEmpty()) {
            Surface(shape = RoundedCornerShape(22.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = RoundedCornerShape(18.dp), color = ShareMidnight) { Text("↓", color = ShareMint, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)) }
                    Text("Nothing received yet", color = ShareWhite, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("When someone sends you a file and it is saved on this phone, you will find it here.", color = ShareMuted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        } else {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text("Search received files", color = ShareMuted) },
                label = { Text("Find a file") }
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                listOf("All", "Photos", "Videos", "Audio", "Apps", "Documents", "Other").forEach { option ->
                    Surface(
                        modifier = Modifier.clickable { category = option },
                        shape = RoundedCornerShape(12.dp),
                        color = if (category == option) ShareGold.copy(alpha = 0.17f) else SharePanel
                    ) {
                        Text(option, color = if (category == option) ShareGold else ShareMuted,
                            fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${visibleFiles.size} of ${files.size} files", color = ShareMint, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Sort", color = ShareMuted, fontSize = 10.sp)
                listOf("Newest", "Name", "Largest").forEach { option ->
                    TextButton(onClick = { sortMode = option }) {
                        Text(option, color = if (sortMode == option) ShareGold else ShareMuted, fontSize = 10.sp,
                            fontWeight = if (sortMode == option) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            if (visibleFiles.isEmpty()) {
                Surface(shape = RoundedCornerShape(18.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
                    Text("No files match this filter. Try another category or search.", color = ShareMuted, fontSize = 12.sp, modifier = Modifier.padding(17.dp))
                }
            }
            visibleFiles.forEach { item ->
                val exists = item.file.exists() && item.file.isFile
                val fileSize = if (exists) formatShareBytes(item.file.length()) else "File is no longer available here"
                val modified = if (exists && item.file.lastModified() > 0L) {
                    java.text.SimpleDateFormat("d MMM yyyy · HH:mm", java.util.Locale.getDefault())
                        .format(java.util.Date(item.file.lastModified()))
                } else null
                Surface(shape = RoundedCornerShape(17.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                        Surface(shape = RoundedCornerShape(12.dp), color = ShareMidnight) {
                            Text(if (item.isAppBundle) "▣" else "▤", color = ShareGold, fontSize = 20.sp, modifier = Modifier.padding(11.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(item.displayName, color = ShareWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            Text(fileSize, color = if (exists) ShareMuted else ShareGold, fontSize = 10.sp)
                            if (modified != null) Text(modified, color = ShareMuted, fontSize = 9.sp)
                        }
                        Button(onClick = { onOpenFile(item) }, enabled = exists, shape = RoundedCornerShape(11.dp), colors = ButtonDefaults.buttonColors(containerColor = ShareGold, contentColor = ShareMidnight)) { Text("Open") }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NeaRerTransferHistoryScreen(transfers: List<ShareTransferHistoryItem>, onBack: () -> Unit) {
    var search by remember(transfers) { mutableStateOf("") }
    var directionFilter by remember(transfers) { mutableStateOf("All") }
    val visibleTransfers = remember(transfers, search, directionFilter) {
        transfers.filter { item ->
            (directionFilter == "All" || item.direction == directionFilter) &&
                (search.isBlank() ||
                    item.fileName.contains(search.trim(), ignoreCase = true) ||
                    item.source.contains(search.trim(), ignoreCase = true) ||
                    item.direction.contains(search.trim(), ignoreCase = true))
        }
    }
    val receivedCount = transfers.count { it.direction == "Received" }
    val sentCount = transfers.size - receivedCount
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Button(onClick = onBack, shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = SharePanel, contentColor = ShareWhite)) { Text("←  Back to Share") }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("YOUR ACTIVITY", color = ShareGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Text("Transfer history.", color = ShareWhite, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("A simple record of sending and receiving on this phone.", color = ShareMuted, fontSize = 12.sp, lineHeight = 18.sp)
        }
        if (transfers.isEmpty()) {
            Surface(shape = RoundedCornerShape(22.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = RoundedCornerShape(18.dp), color = ShareMidnight) { Text("◷", color = ShareGold, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)) }
                    Text("No sharing activity yet", color = ShareWhite, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Your sent and received transfers will appear here when there is activity to show.", color = ShareMuted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp), color = SharePanel) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("SENT", color = ShareGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text("$sentCount", color = ShareWhite, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp), color = SharePanel) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("RECEIVED", color = ShareMint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text("$receivedCount", color = ShareWhite, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("All", "Sent", "Received").forEach { option ->
                    Surface(
                        modifier = Modifier.weight(1f).clickable { directionFilter = option },
                        shape = RoundedCornerShape(12.dp),
                        color = if (directionFilter == option) ShareGold.copy(alpha = 0.16f) else SharePanel
                    ) {
                        Text(option, color = if (directionFilter == option) ShareGold else ShareMuted,
                            fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 10.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text("Search by file name or sharing type", color = ShareMuted) },
                label = { Text("Search history") }
            )
            Text("Showing ${visibleTransfers.size} of ${transfers.size} records", color = ShareMint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (visibleTransfers.isEmpty()) {
                Surface(shape = RoundedCornerShape(18.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
                    Text("No transfer matches that search. Try another file name.", color = ShareMuted, fontSize = 12.sp, modifier = Modifier.padding(17.dp))
                }
            }
            visibleTransfers.forEach { entry ->
                val received = entry.direction == "Received"
                Surface(shape = RoundedCornerShape(16.dp), color = SharePanel, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                        Surface(shape = RoundedCornerShape(12.dp), color = ShareMidnight) {
                            Text(if (received) "↙" else "↗", color = if (received) ShareMint else ShareGold, fontSize = 20.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(entry.direction, color = ShareWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text(entry.timeLabel, color = ShareMuted, fontSize = 10.sp)
                            }
                            Text(entry.fileName, color = ShareWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            val resultLooksComplete = entry.result.contains("saved", ignoreCase = true) ||
                                entry.result.contains("complete", ignoreCase = true) ||
                                entry.result.contains("success", ignoreCase = true)
                            Text("${entry.sizeLabel} · ${entry.result}", color = if (resultLooksComplete) ShareMint else ShareMuted, fontSize = 10.sp, maxLines = 2)
                            Text(entry.source, color = if (received) ShareMint else ShareGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
