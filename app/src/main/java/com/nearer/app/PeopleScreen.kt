package com.nearer.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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

@Composable
internal fun PeopleScreen(
    meshRecipients: List<MeshRecipient>,
    hybridPeers: Map<String, String>,
    hybridPeerStableIds: Map<String, String>,
    hybridPeerAvatarIds: Map<String, String>,
    connectedEndpointIds: Set<String>,
    verifiedPeerPhoneNumbers: Map<String, String>,
    nearbyDiscoverable: Boolean,
    onNearbyDiscoverableChange: (Boolean) -> Unit,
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

    // Entering People starts discovery automatically. The Activity handles
    // permissions and the Android-controlled Wi-Fi/Bluetooth prompts.
    LaunchedEffect(Unit) {
        savedPeople.clear()
        savedPeople.addAll(NeaRerPeopleDirectory.saved(context))
        if (!scanning) onFindNearby()
    }
    LaunchedEffect(hybridPeerStableIds, meshRecipients) {
        savedPeople.clear()
        savedPeople.addAll(NeaRerPeopleDirectory.saved(context))
    }
    BackHandler(enabled = search.isNotBlank()) { search = "" }

    val nearbyStableIds = hybridPeers.keys.mapNotNull { endpointId ->
        hybridPeerStableIds[endpointId]?.takeIf { it.isNotBlank() }?.let(NeaRerIdentity::normalize)
    }.toSet()

    val nearby = hybridPeers.entries
        .filter { (endpointId, name) ->
            search.isBlank() || name.contains(search, true) ||
                hybridPeerStableIds[endpointId].orEmpty().contains(search.removePrefix("NR-"), true)
        }
        .sortedBy { it.value.lowercase() }

    val visibleSavedPeople = savedPeople.filter { person ->
        person.peerId !in nearbyStableIds &&
            (search.isBlank() || person.displayName.contains(search, true) ||
                person.peerId.contains(search.removePrefix("NR-"), true))
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("NEARBY", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Text("Find people around you", color = NeaRerPalette.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("NeaRer looks for nearby phones automatically.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Search people") },
            placeholder = { Text("Name or NeaRer ID") },
            shape = RoundedCornerShape(15.dp)
        )

        Surface(
            color = NeaRerPalette.Panel,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, NeaRerPalette.Gold.copy(alpha = 0.24f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Surface(
                    color = if (scanning) NeaRerPalette.Mint.copy(alpha = 0.14f) else NeaRerPalette.Gold.copy(alpha = 0.14f),
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Text(if (scanning) "⌁" else "⌕", color = NeaRerPalette.Gold, fontSize = 22.sp)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        if (scanning) "Searching nearby…" else "Turn on Wi-Fi and Bluetooth",
                        color = NeaRerPalette.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (scanning) "Keep NeaRer open. Nearby members will appear here." else
                            "NeaRer will start finding people when your phone is ready. No mobile data needed.",
                        color = NeaRerPalette.TextMuted,
                        fontSize = 10.sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Let people find you", color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("You can hide your profile at any time.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                }
                Switch(checked = nearbyDiscoverable, onCheckedChange = onNearbyDiscoverableChange)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PEOPLE NEARBY", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.weight(1f))
                Text("${nearby.size} found", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
            }
            if (nearby.isEmpty()) {
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (search.isNotBlank()) "No match found. Try another name or ID." else
                            if (scanning) "No NeaRer phones found yet. Keep this screen open while the other phone searches too." else
                                "Nearby people will appear here when discovery is ready.",
                        color = NeaRerPalette.TextMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else nearby.forEach { (endpointId, peerName) ->
                val stableId = hybridPeerStableIds[endpointId].orEmpty()
                val route = meshRecipients.firstOrNull {
                    stableId.isNotBlank() && NeaRerIdentity.normalize(it.peerId) == NeaRerIdentity.normalize(stableId)
                }
                val connected = endpointId in connectedEndpointIds && route != null
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeaRerProfileAvatar(hybridPeerAvatarIds[endpointId], 42)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(peerName, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (stableId.isNotBlank()) "NR-$stableId" else "Verifying NeaRer ID…", color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                            Text(if (connected) "Connected" else "Nearby · not connected", color = if (connected) NeaRerPalette.Mint else NeaRerPalette.Gold, fontSize = 9.sp)
                        }
                        Button(
                            onClick = {
                                if (connected && route != null) {
                                    onSelectMeshRecipient(route.peerId)
                                    onOpenChat()
                                } else {
                                    onConnectNearby(endpointId)
                                }
                            },
                            shape = RoundedCornerShape(11.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 13.dp, vertical = 8.dp)
                        ) {
                            Text(if (connected) "Chat" else "Connect", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (visibleSavedPeople.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SAVED PEOPLE", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                visibleSavedPeople.forEach { person ->
                    val endpoint = hybridPeerStableIds.entries.firstOrNull { (id, stable) ->
                        NeaRerIdentity.normalize(stable) == person.peerId && id in connectedEndpointIds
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
                                Text("NR-${person.peerId}", color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                                Text(if (endpoint != null) "Nearby now" else "Saved", color = if (endpoint != null) NeaRerPalette.Mint else NeaRerPalette.TextMuted, fontSize = 9.sp)
                            }
                            Button(
                                onClick = { onSelectMeshRecipient(person.peerId); onOpenChat() },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                            ) { Text("Chat", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
    }
}
