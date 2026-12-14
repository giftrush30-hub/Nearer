package com.nearer.app

import androidx.activity.compose.BackHandler
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Small illustrated profile portraits. The avatar ID selects a coordinated
 * palette and hair silhouette; no emoji or remotely loaded image is needed.
 */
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
internal fun PeopleScreen(
    meshRecipients: List<MeshRecipient>,
    hybridPeers: Map<String, String>,
    hybridPeerStableIds: Map<String, String>,
    hybridPeerAvatarIds: Map<String, String>,
    connectedEndpointIds: Set<String>,
    nearbyDiscoverable: Boolean,
    onNearbyDiscoverableChange: (Boolean) -> Unit,
    verifiedPeerPhoneNumbers: Map<String, String>,
    scanning: Boolean,
    onSelectMeshRecipient: (String) -> Unit,
    onOpenChat: () -> Unit,
    onFindNearby: () -> Unit,
    onConnectNearby: (String) -> Unit,
    onOpenShare: (String) -> Unit,
    onOpenGames: (String, String) -> Unit
) {
    val context = LocalContext.current
    val savedPeople = remember { mutableStateListOf<NeaRerPerson>() }
    var search by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }

    BackHandler(enabled = search.isNotBlank()) { search = "" }

    LaunchedEffect(Unit) {
        savedPeople.clear()
        savedPeople.addAll(NeaRerPeopleDirectory.saved(context))
        if (!scanning) onFindNearby()
    }
    LaunchedEffect(hybridPeerStableIds, meshRecipients) {
        savedPeople.clear()
        savedPeople.addAll(NeaRerPeopleDirectory.saved(context))
    }

    val nearbyStableIds = hybridPeers.keys.mapNotNull { endpointId ->
        hybridPeerStableIds[endpointId]?.takeIf { it.isNotBlank() }?.let { NeaRerIdentity.normalize(it) }
    }.toSet()

    val nearby = hybridPeers.entries
        .filter { (endpointId, name) ->
            search.isBlank() || name.contains(search, true) ||
                hybridPeerStableIds[endpointId].orEmpty().contains(search.removePrefix("NR-"), true)
        }
        .sortedBy { it.value.lowercase() }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NeaRerDepartmentHero(
            destinationId = "people",
            eyebrow = "NEARBY CONNECTIONS",
            title = "People",
            subtitle = "Find nearby NeaRer members and connect once.",
            accent = Color(0xFF55D6A6)
        )

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Search people") },
            placeholder = { Text("Name or NeaRer ID") },
            shape = RoundedCornerShape(16.dp)
        )

        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, NeaRerPalette.Border), modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = if (scanning) NeaRerPalette.Mint.copy(alpha = .15f) else NeaRerPalette.Gold.copy(alpha = .14f),
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        NeaRerNavigationIcon("people", modifier = Modifier.size(22.dp), active = true)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (scanning) "Looking nearby" else "Nearby search is paused", color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(if (scanning) "Discoverable NeaRer profiles appear below." else "Search again to find people around you.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                }
                if (!scanning) {
                    Button(
                        onClick = onFindNearby,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 13.dp, vertical = 8.dp)
                    ) { Text("Search", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Wi-Fi + Bluetooth", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("· Nearby search uses no mobile data", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
        }

        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(19.dp), border = BorderStroke(1.dp, NeaRerPalette.Border), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 13.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Let people find you", color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Share your NeaRer name, ID and avatar nearby.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                }
                Switch(checked = nearbyDiscoverable, onCheckedChange = onNearbyDiscoverableChange)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("NEARBY", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.weight(1f))
                Text("${nearby.size} found", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
            }
            if (nearby.isEmpty()) {
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(19.dp), border = BorderStroke(1.dp, NeaRerPalette.Border), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (search.isNotBlank()) "No nearby match. Try another name or ID." else "People will appear here when their NeaRer profile is discoverable nearby.",
                        color = NeaRerPalette.TextMuted, fontSize = 11.sp, modifier = Modifier.padding(14.dp)
                    )
                }
            } else nearby.forEach { (endpointId, peerName) ->
                val stableId = hybridPeerStableIds[endpointId].orEmpty()
                val route = meshRecipients.firstOrNull {
                    stableId.isNotBlank() && NeaRerIdentity.normalize(it.peerId) == NeaRerIdentity.normalize(stableId)
                }
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NeaRerProfileAvatar(hybridPeerAvatarIds[endpointId], 42)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(peerName, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (stableId.isNotBlank()) "NR-$stableId" else "NeaRer profile not verified", color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                            Text(if (route != null) "Connected · ready to use" else "Available nearby", color = if (route != null) NeaRerPalette.Mint else NeaRerPalette.Gold, fontSize = 9.sp)
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Button(
                                onClick = { if (route != null) { onSelectMeshRecipient(route.peerId); onOpenChat() } else onConnectNearby(endpointId) },
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                            ) { Text(if (route != null) "Chat" else "Connect", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                            if (route != null && endpointId in connectedEndpointIds) {
                                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Text(
                                        "Share",
                                        color = NeaRerPalette.Mint,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { onOpenShare(endpointId) }.padding(3.dp)
                                    )
                                    Text(
                                        "Play",
                                        color = NeaRerPalette.Gold,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { onOpenGames(route.peerId, peerName) }.padding(3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (savedPeople.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SAVED PEOPLE", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                savedPeople.filter {
                    it.peerId !in nearbyStableIds &&
                        (search.isBlank() || it.displayName.contains(search, true) || it.peerId.contains(search.removePrefix("NR-"), true))
                }.forEach { person ->
                    val route = meshRecipients.firstOrNull {
                        it.peerId.equals(person.peerId, true) || NeaRerIdentity.normalize(it.peerId) == person.peerId
                    }
                    val endpoint = hybridPeerStableIds.entries.firstOrNull { (id, stable) ->
                        NeaRerIdentity.normalize(stable) == person.peerId && id in connectedEndpointIds
                    }?.key
                    Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            NeaRerProfileAvatar(person.avatarId, 40)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(person.displayName, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("NR-${person.peerId}", color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                                Text(if (route != null) "Available now" else "Not available now", color = if (route != null) NeaRerPalette.Mint else NeaRerPalette.TextMuted, fontSize = 9.sp)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Button(
                                    onClick = {
                                        // A saved stable identity can open its local conversation history
                                        // even when the person is not currently nearby.
                                        onSelectMeshRecipient(person.peerId)
                                        onOpenChat()
                                    },
                                    enabled = true,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight, disabledContainerColor = NeaRerPalette.RaisedPanel, disabledContentColor = NeaRerPalette.TextMuted),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) { Text("Chat", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    if (endpoint != null) {
                                        Text("Share", color = NeaRerPalette.Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable { onOpenShare(endpoint) }.padding(4.dp))
                                    }
                                    if (endpoint != null) {
                                        Text("Play", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable { onOpenGames(person.peerId, person.displayName) }.padding(4.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = NeaRerPalette.Panel,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color(0xFF55D6A6).copy(alpha = 0.18f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.size(38.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF55D6A6).copy(alpha = 0.12f)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        NeaRerNavigationIcon("people", modifier = Modifier.size(22.dp), active = true)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Nearby only", color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("Discovery uses Wi-Fi and Bluetooth, not mobile data.", color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 15.sp)
                }
            }
        }

        if (notice.isNotBlank()) Text(notice, color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
        Spacer(Modifier.height(6.dp))
    }
}
