package com.nearer.app

import androidx.activity.compose.BackHandler
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun NeaRerProfileAvatar(avatarId: String?, size: Int = 42) {
    val variant = when (avatarId) {
        "aurora" -> 0
        "spark" -> 1
        "wave" -> 2
        "sun" -> 3
        "bloom" -> 4
        "leaf" -> 5
        "star" -> 6
        else -> 7
    }
    val backdrops = listOf(
        Color(0xFF294A78), Color(0xFF654879), Color(0xFF23616A), Color(0xFF80603B),
        Color(0xFF70475B), Color(0xFF42644D), Color(0xFF46558A), Color(0xFF3B5670)
    )
    val skinTones = listOf(
        Color(0xFFE9B995), Color(0xFFB97854), Color(0xFFD99A72), Color(0xFF8F583F),
        Color(0xFFE4B18B), Color(0xFFA96F50), Color(0xFFD18D69), Color(0xFFC58B68)
    )
    val hairTones = listOf(
        Color(0xFF20243B), Color(0xFF30212B), Color(0xFF172B35), Color(0xFF3A2520),
        Color(0xFF34202D), Color(0xFF1E3028), Color(0xFF29243D), Color(0xFF292A31)
    )
    val backdrop = backdrops[variant]
    val skin = skinTones[variant]
    val hair = hairTones[variant]

    Surface(
        color = backdrop,
        shape = CircleShape,
        modifier = Modifier.size(size.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        androidx.compose.foundation.Canvas(Modifier.padding((size * 0.055f).dp)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            // Soft halo and shoulders create a compact, friendly portrait.
            drawCircle(Color.White.copy(alpha = 0.08f), w * 0.43f, Offset(cx, h * 0.43f))
            drawRoundRect(
                color = hair.copy(alpha = 0.96f),
                topLeft = Offset(w * 0.13f, h * 0.68f),
                size = androidx.compose.ui.geometry.Size(w * 0.74f, h * 0.48f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.28f)
            )
            drawRoundRect(
                color = skin,
                topLeft = Offset(w * 0.43f, h * 0.61f),
                size = androidx.compose.ui.geometry.Size(w * 0.14f, h * 0.19f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.05f)
            )
            drawCircle(skin, w * 0.265f, Offset(cx, h * 0.43f))
            // Hair cap and side locks vary subtly by chosen avatar.
            drawArc(
                color = hair,
                startAngle = 180f,
                sweepAngle = if (variant % 2 == 0) 180f else 205f,
                useCenter = false,
                topLeft = Offset(w * 0.235f, h * 0.15f),
                size = androidx.compose.ui.geometry.Size(w * 0.53f, h * 0.48f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.105f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
            if (variant == 1 || variant == 4 || variant == 6) {
                drawCircle(hair, w * 0.075f, Offset(w * 0.27f, h * 0.43f))
                drawCircle(hair, w * 0.075f, Offset(w * 0.73f, h * 0.43f))
            }
            // Eyes and a gentle smile stay readable at small sizes.
            drawCircle(Color(0xFF292633), w * 0.025f, Offset(w * 0.405f, h * 0.445f))
            drawCircle(Color(0xFF292633), w * 0.025f, Offset(w * 0.595f, h * 0.445f))
            val smile = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.425f, h * 0.535f)
                cubicTo(w * 0.465f, h * 0.59f, w * 0.535f, h * 0.59f, w * 0.575f, h * 0.535f)
            }
            drawPath(
                smile,
                Color(0xFF8B4C45),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.022f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
            // Tiny highlights give the portraits a finished illustrated feel.
            drawCircle(Color.White.copy(alpha = 0.75f), w * 0.018f, Offset(w * 0.395f, h * 0.435f))
            drawCircle(Color.White.copy(alpha = 0.75f), w * 0.585f, Offset(w * 0.435f, h * 0.435f))
        }
    }
}




@Composable
private fun PeopleAvatarWithPresence(avatarId: String?, size: Int, active: Boolean) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier.size((size + 5).dp),
        contentAlignment = Alignment.Center
    ) {
        NeaRerProfileAvatar(avatarId, size)
        if (active) {
            Surface(
                color = NeaRerPalette.Mint,
                shape = CircleShape,
                border = BorderStroke(2.dp, NeaRerPalette.Panel),
                modifier = Modifier.align(Alignment.BottomEnd).size(13.dp)
            ) {}
        }
    }
}

@Composable
private fun PresenceMetric(value: String, label: String, active: Boolean, modifier: Modifier = Modifier) {
    Surface(
        color = if (active) NeaRerPalette.Mint.copy(alpha = .12f) else Color.White.copy(alpha = .055f),
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, if (active) NeaRerPalette.Mint.copy(alpha = .24f) else Color.White.copy(alpha = .08f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, color = if (active) NeaRerPalette.Mint else NeaRerPalette.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(label, color = NeaRerPalette.TextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
        }
    }
}

@Composable
private fun PeopleTab(label: String, selected: Boolean, count: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(color = if (selected) NeaRerPalette.Gold else Color.Transparent, shape = RoundedCornerShape(11.dp), modifier = modifier.sizeIn(minHeight = 48.dp).clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = if (selected) NeaRerPalette.Midnight else NeaRerPalette.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.size(6.dp))
            Text(count.toString(), color = if (selected) NeaRerPalette.Midnight.copy(alpha = .72f) else NeaRerPalette.TextMuted, fontSize = 9.sp)
        }
    }
}

@Composable
internal fun PeopleScreen(
    hybridPeers: Map<String, String>,
    hybridPeerStableIds: Map<String, String>,
    hybridPeerAvatarIds: Map<String, String>,
    connectedEndpointIds: Set<String>,
    nearbyDiscoverable: Boolean,
    onNearbyDiscoverableChange: (Boolean) -> Unit,
    scanning: Boolean,
    onSelectMeshRecipient: (String) -> Unit,
    onOpenChat: () -> Unit,
    onFindNearby: () -> Unit,
    onConnectNearby: (String) -> Unit,
    onOpenShare: (String) -> Unit,
    onPlayGame: (String, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val savedPeople = remember { mutableStateListOf<NeaRerPerson>() }
    var search by remember { mutableStateOf("") }
    var disconnectNotice by remember { mutableStateOf("") }
    var directoryNotice by remember { mutableStateOf("") }
    var previousConnectedPeers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showSavedPeople by remember { mutableStateOf(false) }

    fun refreshSavedPeople() {
        val healthy = NeaRerPeopleDirectory.storageHealthy(context)
        directoryNotice = if (healthy) "" else
            "Saved people could not be read. Your existing list has been kept safe."
        savedPeople.clear()
        savedPeople.addAll(NeaRerPeopleDirectory.saved(context))
    }

    BackHandler(enabled = search.isNotBlank() || showSavedPeople) {
        if (search.isNotBlank()) search = "" else showSavedPeople = false
    }

    // Entering People starts discovery automatically. The activity owns radio,
    // permission and lifecycle handling; this screen only presents the result.
    LaunchedEffect(Unit) {
        refreshSavedPeople()
        onFindNearby()
    }

    LaunchedEffect(hybridPeerStableIds, connectedEndpointIds) {
        refreshSavedPeople()
    }

    // Compare authenticated live connections, not mere advertisements. This makes
    // a dropped direct connection visible immediately without treating a scan miss
    // as proof that a person has gone offline.
    LaunchedEffect(connectedEndpointIds, hybridPeerStableIds, hybridPeers) {
        val currentConnected = connectedEndpointIds.mapNotNull { endpointId ->
            val id = NeaRerIdentity.normalize(hybridPeerStableIds[endpointId]) ?: return@mapNotNull null
            id to (NeaRerPeopleDirectory.find(context, id)?.displayName ?: hybridPeers[endpointId]?.takeIf { it.isNotBlank() } ?: "Someone")
        }.toMap()
        val disconnected = previousConnectedPeers.filterKeys { it !in currentConnected }
        if (disconnected.isNotEmpty()) {
            disconnectNotice = "${disconnected.values.first()} disconnected"
        }
        previousConnectedPeers = currentConnected
    }

    LaunchedEffect(disconnectNotice) {
        if (disconnectNotice.isNotBlank()) {
            delay(5_000)
            disconnectNotice = ""
        }
    }

    val nearbyMatches = hybridPeers.entries.filter { (endpointId, name) ->
        search.isBlank() || name.contains(search, true) ||
            hybridPeerStableIds[endpointId].orEmpty().contains(search.removePrefix("NR-"), true)
    }
    // Collapse multiple authenticated transport endpoints for one stable identity.
    // Unverified advertisements remain separate until their identity is proven.
    val verifiedNearbyGroups = nearbyMatches
        .filter { (endpointId, _) ->
            endpointId in connectedEndpointIds && NeaRerIdentity.normalize(hybridPeerStableIds[endpointId]) != null
        }
        .groupBy { (endpointId, _) -> NeaRerIdentity.normalize(hybridPeerStableIds[endpointId])!! }
    val verifiedEndpointCountByPeer = verifiedNearbyGroups.mapValues { it.value.size }
    val verifiedNearbyRepresentatives = verifiedNearbyGroups.values.map { group -> group.minBy { it.key } }
    val unverifiedNearby = nearbyMatches.filter { (endpointId, _) ->
        endpointId !in connectedEndpointIds || NeaRerIdentity.normalize(hybridPeerStableIds[endpointId]) == null
    }
    val nearby = (verifiedNearbyRepresentatives + unverifiedNearby).sortedBy { it.value.lowercase() }
    val savedMatches = savedPeople.filter { person ->
        search.isBlank() || person.displayName.contains(search, true) ||
            person.peerId.contains(search.removePrefix("NR-"), true)
    }

    val connectedCount = connectedEndpointIds.mapNotNull { NeaRerIdentity.normalize(hybridPeerStableIds[it]) }.distinct().size
    val statusTitle = when {
        connectedCount > 0 -> "Connected · ready to use"
        scanning -> "Finding NeaRer users nearby"
        else -> "Turn on Wi-Fi and Bluetooth"
    }
    val statusSubtitle = when {
        connectedCount > 0 -> "Chats and Share can use your nearby connection."
        scanning -> "Keep NeaRer open on both phones. People appear here automatically."
        else -> "Allow Nearby permissions and switch on Wi-Fi and Bluetooth. NeaRer will search automatically."
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("PEOPLE", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text("Find people nearby", color = NeaRerPalette.TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text("Connect once. Chat and share in NeaRer.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
        }

        Surface(
            color = NeaRerPalette.Midnight,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = .28f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.background(Brush.linearGradient(listOf(Color(0xFF17345A), Color(0xFF101D35), Color(0xFF17283E)))).padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("YOUR NEARBY NETWORK", color = NeaRerPalette.Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.25.sp)
                        Text(statusTitle, color = NeaRerPalette.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(statusSubtitle, color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
                    }
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.size(58.dp).background(NeaRerPalette.Mint.copy(alpha = .10f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Text(if (connectedCount > 0) "●" else "⌁", color = NeaRerPalette.Mint, fontSize = 25.sp) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    PresenceMetric(connectedCount.toString(), "ACTIVE", true, Modifier.weight(1f))
                    PresenceMetric(nearby.size.toString(), "NEARBY", false, Modifier.weight(1f))
                    PresenceMetric(savedPeople.size.toString(), "SAVED", false, Modifier.weight(1f))
                }
            }
        }

        if (directoryNotice.isNotBlank()) {
            Text(directoryNotice, color = Color(0xFFFFC7A8), fontSize = 10.sp, modifier = Modifier.fillMaxWidth())
        }

        if (disconnectNotice.isNotBlank()) {
            Surface(
                color = Color(0xFF382A2A),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Surface(color = Color(0xFFFF7777), shape = CircleShape, modifier = Modifier.size(8.dp)) {}
                    Text(disconnectNotice, color = Color(0xFFFFDADA), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("×", color = Color(0xFFFFDADA), fontSize = 17.sp, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clickable { disconnectNotice = "" })
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Search people") },
            placeholder = { Text("Name or NeaRer ID") },
            shape = RoundedCornerShape(16.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth().background(NeaRerPalette.Panel, RoundedCornerShape(15.dp)).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PeopleTab("Nearby", !showSavedPeople, nearby.size, Modifier.weight(1f)) { showSavedPeople = false }
            PeopleTab("Saved", showSavedPeople, savedPeople.size, Modifier.weight(1f)) { showSavedPeople = true }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Let people find you", color = NeaRerPalette.TextMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
            Switch(checked = nearbyDiscoverable, onCheckedChange = onNearbyDiscoverableChange)
        }

        if (!showSavedPeople) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PEOPLE NEARBY", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.weight(1f))
                Text("${nearby.size} found", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
            }
            if (nearby.isEmpty()) {
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (search.isNotBlank()) "No nearby match. Try another name or ID."
                        else if (scanning) "Searching… NeaRer users will appear here automatically."
                        else "Switch on Wi-Fi and Bluetooth on both phones, then keep NeaRer open.",
                        color = NeaRerPalette.TextMuted, fontSize = 11.sp, modifier = Modifier.padding(14.dp)
                    )
                }
            } else nearby.forEach { (endpointId, peerName) ->
                val stableId = hybridPeerStableIds[endpointId].orEmpty()
                val normalizedId = NeaRerIdentity.normalize(stableId)
                val secureLinkCount = normalizedId?.let { verifiedEndpointCountByPeer[it] } ?: 1
                // Only authenticated endpoint IDs can unlock person-level actions.
                // An unverified advertisement must not borrow a saved or mesh identity.
                val directlyConnected = endpointId in connectedEndpointIds && normalizedId != null
                val canChat = directlyConnected
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PeopleAvatarWithPresence(if (directlyConnected) hybridPeerAvatarIds[endpointId] else null, 44, directlyConnected)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(peerName, color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (directlyConnected) "NR-$normalizedId" else "Nearby profile · not verified", color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    if (directlyConnected) {
                                        Surface(color = NeaRerPalette.Mint, shape = CircleShape, modifier = Modifier.size(7.dp)) {}
                                    }
                                    Text(
                                        if (directlyConnected) "Active now · connected" else "Nearby · not verified",
                                        color = if (directlyConnected) NeaRerPalette.Mint else NeaRerPalette.Gold,
                                        fontSize = 9.sp,
                                        fontWeight = if (directlyConnected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                                if (directlyConnected && secureLinkCount > 1) {
                                    Text("$secureLinkCount secure links", color = NeaRerPalette.TextMuted, fontSize = 8.sp)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (directlyConnected && normalizedId != null) {
                                    val saved = savedPeople.any { it.peerId == normalizedId }
                                    if (saved || NeaRerPeopleDirectoryPolicy.maySaveFromNearbyCard(stableId, directlyConnected)) {
                                        Text(
                                            if (saved) "★ Saved" else "☆ Save",
                                            color = if (saved) NeaRerPalette.Mint else NeaRerPalette.Gold,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.sizeIn(minWidth = 56.dp, minHeight = 48.dp).clickable {
                                                val changed = if (saved) {
                                                    NeaRerPeopleDirectory.forget(context, normalizedId)
                                                } else {
                                                    NeaRerPeopleDirectory.savePerson(context, normalizedId, peerName, avatarId = hybridPeerAvatarIds[endpointId])
                                                }
                                                if (changed) {
                                                    refreshSavedPeople()
                                                } else {
                                                    directoryNotice = if (!NeaRerPeopleDirectory.storageHealthy(context)) {
                                                        "Saved people could not be read. Your existing list has been kept safe."
                                                    } else if (saved) {
                                                        "Could not remove this person. Please try again."
                                                    } else {
                                                        "Could not save this person. Your saved list was not changed."
                                                    }
                                                }
                                            }.padding(horizontal = 5.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (canChat && normalizedId != null) {
                                            onSelectMeshRecipient(normalizedId)
                                            onOpenChat()
                                        } else {
                                            onConnectNearby(endpointId)
                                        }
                                    },
                                    enabled = normalizedId != null,
                                    shape = RoundedCornerShape(11.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 13.dp, vertical = 8.dp)
                                ) {
                                    Text(if (canChat) "Chat" else "Connect", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (directlyConnected) {
                            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Share",
                                    color = NeaRerPalette.Mint,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clickable { onOpenShare(endpointId) }.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                                if (normalizedId != null) {
                                    Text(
                                        "Play Ludo",
                                        color = NeaRerPalette.Gold,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.sizeIn(minWidth = 72.dp, minHeight = 48.dp).clickable { onPlayGame(normalizedId, peerName) }.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showSavedPeople) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("YOUR SAVED PEOPLE", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.weight(1f))
                    Text("${savedMatches.size} saved", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                }
                if (savedMatches.isEmpty()) {
                    Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("☆", color = NeaRerPalette.Gold, fontSize = 28.sp)
                            Text("Your people, always within reach", color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("Save someone from Nearby and they'll stay here, even when disconnected.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                        }
                    }
                }
                savedMatches.forEach { person ->
                    val endpoint = hybridPeerStableIds.entries
                        .filter { (id, stable) -> id in connectedEndpointIds && NeaRerIdentity.normalize(stable) == person.peerId }
                        .minByOrNull { it.key }?.key
                    val nearbyEndpoint = hybridPeerStableIds.entries
                        .filter { (id, stable) -> id in hybridPeers.keys && NeaRerIdentity.normalize(stable) == person.peerId }
                        .minByOrNull { it.key }?.key
                    Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, Color.White.copy(alpha = .055f)), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PeopleAvatarWithPresence(person.avatarId, 44, endpoint != null)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(person.displayName, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("NR-${person.peerId}", color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        if (endpoint != null) Surface(color = NeaRerPalette.Mint, shape = CircleShape, modifier = Modifier.size(7.dp)) {}
                                        Text(
                                            when { endpoint != null -> "Active now"; nearbyEndpoint != null -> "Unverified match"; else -> "Disconnected" },
                                            color = when { endpoint != null -> NeaRerPalette.Mint; nearbyEndpoint != null -> NeaRerPalette.Gold; else -> NeaRerPalette.TextMuted },
                                            fontSize = 9.sp, fontWeight = if (endpoint != null) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        // Chats owns local history and delivery retry state.
                                        onSelectMeshRecipient(person.peerId)
                                        onOpenChat()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                                ) { Text("Chat", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (nearbyEndpoint != null && endpoint == null) {
                                    Text("Connect", color = NeaRerPalette.Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.sizeIn(minWidth = 64.dp, minHeight = 48.dp).clickable { onConnectNearby(nearbyEndpoint) }.padding(horizontal = 6.dp, vertical = 5.dp))
                                }
                                if (endpoint != null) {
                                    Text("Share", color = NeaRerPalette.Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clickable { onOpenShare(endpoint) }.padding(horizontal = 6.dp, vertical = 5.dp))
                                    Text("Play Ludo", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.sizeIn(minWidth = 72.dp, minHeight = 48.dp).clickable { onPlayGame(person.peerId, person.displayName) }.padding(horizontal = 6.dp, vertical = 5.dp))
                                }
                                Spacer(Modifier.weight(1f))
                                Text("Remove", color = NeaRerPalette.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Medium,
                                    modifier = Modifier.sizeIn(minWidth = 64.dp, minHeight = 48.dp).clickable {
                                        if (NeaRerPeopleDirectory.forget(context, person.peerId)) {
                                            refreshSavedPeople()
                                        } else {
                                            directoryNotice = if (!NeaRerPeopleDirectory.storageHealthy(context)) {
                                                "Saved people could not be read. Your existing list has been kept safe."
                                            } else {
                                                "Could not remove this person. Please try again."
                                            }
                                        }
                                    }.padding(horizontal = 6.dp, vertical = 5.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
