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
    scanning: Boolean,
    onSelectMeshRecipient: (String) -> Unit,
    onOpenChat: () -> Unit,
    onFindNearby: () -> Unit,
    onConnectNearby: (String) -> Unit,
    onOpenShare: (String) -> Unit,
    onPlayGame: (String, String) -> Unit
) {
    val context = LocalContext.current
    val savedPeople = remember { mutableStateListOf<NeaRerPerson>() }
    var search by remember { mutableStateOf("") }

    BackHandler(enabled = search.isNotBlank()) { search = "" }

    // Entering People starts discovery automatically. The activity owns radio,
    // permission and lifecycle handling; this screen only presents the result.
    LaunchedEffect(Unit) {
        savedPeople.clear()
        savedPeople.addAll(NeaRerPeopleDirectory.saved(context))
        onFindNearby()
    }

    LaunchedEffect(hybridPeerStableIds, meshRecipients) {
        savedPeople.clear()
        savedPeople.addAll(NeaRerPeopleDirectory.saved(context))
    }

    val nearbyStableIds = hybridPeerStableIds.values
        .mapNotNull { NeaRerIdentity.normalize(it) }
        .toSet()
    val nearby = hybridPeers.entries
        .filter { (endpointId, name) ->
            search.isBlank() || name.contains(search, true) ||
                hybridPeerStableIds[endpointId].orEmpty().contains(search.removePrefix("NR-"), true)
        }
        .sortedBy { it.value.lowercase() }

    val connectedCount = connectedEndpointIds.size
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

        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = if (connectedCount > 0 || scanning) NeaRerPalette.Mint.copy(alpha = .15f) else NeaRerPalette.Gold.copy(alpha = .14f),
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Text(if (connectedCount > 0) "✓" else "⌁", color = NeaRerPalette.Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(statusTitle, color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(statusSubtitle, color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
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

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Let people find you", color = NeaRerPalette.TextMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
            Switch(checked = nearbyDiscoverable, onCheckedChange = onNearbyDiscoverableChange)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PEOPLE NEARBY", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.weight(1f))
                Text("\${nearby.size} found", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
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
                val route = normalizedId?.let { peerId ->
                    meshRecipients.firstOrNull { NeaRerIdentity.normalize(it.peerId) == peerId }
                }
                val directlyConnected = endpointId in connectedEndpointIds
                val canChat = directlyConnected || route != null
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeaRerProfileAvatar(hybridPeerAvatarIds[endpointId], 44)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(peerName, color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (normalizedId != null) "NR-$normalizedId" else "NeaRer profile", color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                            Text(
                                if (directlyConnected) "Connected · ready to use" else if (canChat) "Reachable through NeaRer" else "Nearby · not connected yet",
                                color = if (canChat) NeaRerPalette.Mint else NeaRerPalette.Gold,
                                fontSize = 9.sp
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (canChat && normalizedId != null) {
                                        onSelectMeshRecipient(normalizedId)
                                        onOpenChat()
                                    } else {
                                        onConnectNearby(endpointId)
                                    }
                                },
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 13.dp, vertical = 8.dp)
                            ) {
                                Text(if (canChat) "Chat" else "Connect", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            if (directlyConnected && normalizedId != null) {
                                Text(
                                    "Play Ludo",
                                    color = NeaRerPalette.Gold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { onPlayGame(normalizedId, peerName) }.padding(horizontal = 5.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
                if (directlyConnected) {
                    Text(
                        "Share",
                        color = NeaRerPalette.Mint,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onOpenShare(endpointId) }.padding(start = 58.dp, top = 1.dp, bottom = 3.dp)
                    )
                }
            }
        }

        val savedOnly = savedPeople.filter { person ->
            person.peerId !in nearbyStableIds &&
                (search.isBlank() || person.displayName.contains(search, true) ||
                    person.peerId.contains(search.removePrefix("NR-"), true))
        }
        if (savedOnly.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SAVED PEOPLE", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                savedOnly.forEach { person ->
                    val endpoint = hybridPeerStableIds.entries.firstOrNull { (id, stable) ->
                        id in connectedEndpointIds && NeaRerIdentity.normalize(stable) == person.peerId
                    }?.key
                    Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            NeaRerProfileAvatar(person.avatarId, 40)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(person.displayName, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("NR-\${person.peerId}", color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                                Text(if (endpoint != null) "Connected nearby" else "Saved", color = if (endpoint != null) NeaRerPalette.Mint else NeaRerPalette.TextMuted, fontSize = 9.sp)
                            }
                            Text(
                                "Chat",
                                color = NeaRerPalette.Gold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    onSelectMeshRecipient(person.peerId)
                                    onOpenChat()
                                }.padding(7.dp)
                            )
                            if (endpoint != null) {
                                Text(
                                    "Share",
                                    color = NeaRerPalette.Mint,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { onOpenShare(endpoint) }.padding(5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
