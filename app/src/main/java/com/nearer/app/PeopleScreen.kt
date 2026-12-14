package com.nearer.app

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
internal fun NeaRerProfileAvatar(avatarId: String?, size: Int = 42) {
    val symbol = when (avatarId) {
        "aurora" -> "🌌"
        "spark" -> "✨"
        "wave" -> "🌊"
        "sun" -> "☀️"
        "bloom" -> "🌸"
        "leaf" -> "🍃"
        "star" -> "⭐"
        else -> "🪐"
    }
    Surface(color = NeaRerPalette.AccentBlue, shape = CircleShape, modifier = Modifier.size(size.dp)) {
        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
            Text(symbol, fontSize = (size * 0.48f).sp)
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
    onlineMode: Boolean,
    onOpenOnlineChat: (String, String) -> Unit,
    onOpenShare: (String) -> Unit,
    onOpenGames: (String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedPeople = remember { mutableStateListOf<NeaRerPerson>() }
    var search by remember { mutableStateOf("") }
    var onlinePeople by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var onlineLoading by remember { mutableStateOf(false) }
    var onlineNotice by remember { mutableStateOf("") }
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

    LaunchedEffect(onlineMode, search) {
        if (!onlineMode) {
            onlinePeople = emptyList()
            onlineNotice = "Turn on Online mode to find people far away."
            return@LaunchedEffect
        }
        delay(350)
        val token = NeaRerOnlineSessionStore(context).readToken()
        if (token.isNullOrBlank()) {
            onlinePeople = emptyList()
            onlineNotice = "Sign in to find NeaRer members anywhere."
            return@LaunchedEffect
        }
        onlineLoading = true
        try {
            val response = GiftRushOnlineApi.getOnlineContacts(token, search)
            onlinePeople = response.optJSONArray("contacts").let { array ->
                if (array == null) emptyList() else (0 until array.length()).mapNotNull { array.optJSONObject(it) }
            }
            onlineNotice = if (onlinePeople.isEmpty()) {
                if (search.isBlank()) "No matching members to show yet." else "No matching members found."
            } else ""
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            onlineNotice = error.message ?: "Could not load members."
        } finally {
            onlineLoading = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeaRerNavigationIcon("people", modifier = Modifier.size(22.dp), active = true)
                Text("PEOPLE", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            }
            Text("Your people, all in one place", color = NeaRerPalette.TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text("Find someone once. Use that connection across NeaRer.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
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

        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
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
                        Text(if (scanning) "⌁" else "⌕", color = NeaRerPalette.Gold, fontSize = 21.sp)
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

        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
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
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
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
                                    onClick = { if (route != null) { onSelectMeshRecipient(route.peerId); onOpenChat() } else notice = "This person is not connected nearby right now." },
                                    enabled = route != null,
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

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("PEOPLE ANYWHERE", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Find NeaRer members", color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Text(if (!onlineMode) "OFFLINE MODE" else if (onlineLoading) "SEARCHING" else "ONLINE SEARCH", color = if (onlineMode) NeaRerPalette.Mint else NeaRerPalette.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            if (onlinePeople.isEmpty()) {
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(if (onlineLoading) "Finding members…" else onlineNotice, color = NeaRerPalette.TextMuted, fontSize = 10.sp, modifier = Modifier.padding(13.dp))
                }
            } else onlinePeople.take(20).forEach { person ->
                val userId = person.optString("id")
                val name = person.optString("fullName").ifBlank { person.optString("username", "NeaRer member") }
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        NeaRerProfileAvatar(null, 38)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(name, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(person.optString("username").takeIf { it.isNotBlank() }?.let { "@$it" } ?: "NeaRer member", color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                        }
                        Button(
                            onClick = {
                                val token = NeaRerOnlineSessionStore(context).readToken()
                                if (token.isNullOrBlank()) notice = "Sign in to start an online chat."
                                else scope.launch {
                                    onlineLoading = true
                                    try {
                                        val response = GiftRushOnlineApi.startConversation(token, userId)
                                        val conversationId = response.optJSONObject("conversation")?.optString("id").orEmpty()
                                        if (conversationId.isNotBlank()) onOpenOnlineChat(conversationId, name)
                                        else notice = "Could not start that chat. Try again."
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (error: Exception) {
                                        notice = error.message ?: "Could not start that chat."
                                    } finally { onlineLoading = false }
                                }
                            },
                            enabled = userId.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text("Chat", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        if (notice.isNotBlank()) Text(notice, color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
        Spacer(Modifier.height(6.dp))
    }
}
