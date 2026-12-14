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
import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var notice by remember { mutableStateOf("") }
    var searchStarting by remember { mutableStateOf(false) }
    var contactMatches by remember { mutableStateOf<List<NearbyContactMatch>>(emptyList()) }
    var contactMatchStatus by remember { mutableStateOf("") }
    var contactMatchLoading by remember { mutableStateOf(false) }
    val contactMatchScope = rememberCoroutineScope()

    val refreshContactMatches: () -> Unit = {
        contactMatchScope.launch {
            contactMatchLoading = true
            try {
                val contacts = withContext(Dispatchers.IO) {
                    val rows = mutableListOf<NearbyContactEntry>()
                    context.contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER
                        ),
                        null,
                        null,
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE NOCASE ASC"
                    )?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                        val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        while (cursor.moveToNext()) {
                            val name = if (nameIndex >= 0) cursor.getString(nameIndex).orEmpty() else ""
                            val number = if (numberIndex >= 0) cursor.getString(numberIndex).orEmpty() else ""
                            if (number.isNotBlank()) rows += NearbyContactEntry(name, number)
                        }
                    }
                    rows
                }
                val nearbyNames = hybridPeerStableIds.entries.mapNotNull { (endpointId, rawId) ->
                    val peerId = NeaRerIdentity.normalize(rawId) ?: return@mapNotNull null
                    val peerName = hybridPeers[endpointId]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    peerId to peerName
                }.toMap()
                contactMatches = NearbyContactMatcher.match(
                    contacts = contacts,
                    verifiedPeerPhones = verifiedPeerPhoneNumbers,
                    nearbyPeerNames = nearbyNames
                )
                contactMatchStatus = if (contactMatches.isEmpty()) {
                    "No matching contacts nearby yet. Matches appear when both people connect and opt in."
                } else {
                    "${contactMatches.size} contact match${if (contactMatches.size == 1) "" else "es"} found nearby."
                }
            } catch (_: SecurityException) {
                contactMatches = emptyList()
                contactMatchStatus = "Contacts access is off. Allow it to match nearby people."
            } catch (_: Exception) {
                contactMatches = emptyList()
                contactMatchStatus = "NeaRer couldn't read your contacts. Please try again."
            } finally {
                contactMatchLoading = false
            }
        }
    }

    val contactPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) refreshContactMatches()
        else {
            contactMatches = emptyList()
            contactMatchStatus = "Contacts permission was not allowed. Nearby search still works."
        }
    }

    val visibleContactMatches = contactMatches.filter { match ->
        match.peerId in verifiedPeerPhoneNumbers.keys.mapNotNull { NeaRerIdentity.normalize(it) } &&
            hybridPeerStableIds.values.any { NeaRerIdentity.normalize(it) == match.peerId }
    }

    LaunchedEffect(verifiedPeerPhoneNumbers, hybridPeerStableIds) {
        val allowedIds = verifiedPeerPhoneNumbers.keys.mapNotNull { NeaRerIdentity.normalize(it) }.toSet()
        val stillNearbyIds = hybridPeerStableIds.values.mapNotNull { NeaRerIdentity.normalize(it) }.toSet()
        val retained = contactMatches.filter { it.peerId in allowedIds && it.peerId in stillNearbyIds }
        if (retained.size != contactMatches.size) {
            contactMatches = retained
            if (retained.isEmpty()) {
                contactMatchStatus = "A nearby connection ended or contact sharing was turned off."
            }
        }
    }

    BackHandler(enabled = search.isNotBlank()) { search = "" }

    LaunchedEffect(Unit) {
        savedPeople.clear()
        savedPeople.addAll(NeaRerPeopleDirectory.saved(context))
        if (!scanning) onFindNearby()
    }
    LaunchedEffect(scanning) { if (scanning) searchStarting = false }
    LaunchedEffect(searchStarting) {
        if (searchStarting) {
            delay(2_500L)
            if (!scanning) searchStarting = false
        }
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
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("PEOPLE", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text("Your people, all in one place", color = NeaRerPalette.TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text("Find people nearby, save them, and reach them across NeaRer.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Find your people") },
            placeholder = { Text("Search nearby or saved people") },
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
                    Text(if (scanning) "Searching nearby" else if (searchStarting) "Starting nearby search…" else "Nearby search is paused", color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(if (scanning) "Discoverable NeaRer profiles appear below." else "Use Wi-Fi and Bluetooth to find people around you.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                }
                if (!scanning) {
                    Button(
                        onClick = { if (!searchStarting) { searchStarting = true; onFindNearby() } },
                        enabled = !searchStarting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 13.dp, vertical = 8.dp)
                    ) { Text(if (searchStarting) "Starting…" else "Search", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Wi-Fi + Bluetooth", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("· No mobile data needed", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
        }

        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 13.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Let people find you", color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Let nearby members see your name, ID and avatar.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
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
                        if (search.isNotBlank()) "No nearby match. Try another name or ID." else "People appear here when their NeaRer profile is discoverable nearby.",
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

        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("MATCH YOUR CONTACTS", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("See which contacts are nearby", color = NeaRerPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Your address book stays on this phone. Nothing is uploaded.", color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                    }
                    Button(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                                refreshContactMatches()
                            } else {
                                contactPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                            }
                        },
                        enabled = !contactMatchLoading,
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 11.dp, vertical = 7.dp)
                    ) { Text(if (contactMatchLoading) "Checking…" else "Match", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
                Text(
                    contactMatchStatus.ifBlank {
                        "Only connected nearby members who both choose to share their number can match."
                    },
                    color = NeaRerPalette.TextMuted,
                    fontSize = 9.sp,
                    lineHeight = 13.sp
                )
                visibleContactMatches.forEach { match ->
                    Row(
                        Modifier.fillMaxWidth().padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NeaRerProfileAvatar(
                            hybridPeerAvatarIds.entries.firstOrNull { (endpoint, stable) ->
                                NeaRerIdentity.normalize(stable) == match.peerId && endpoint in connectedEndpointIds
                            }?.key?.let { hybridPeerAvatarIds[it] },
                            32
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(match.contactName, color = NeaRerPalette.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("NeaRer · NR-${match.peerId}", color = NeaRerPalette.TextMuted, fontSize = 9.sp)
                        }
                        Text(
                            "Chat",
                            color = NeaRerPalette.Gold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                onSelectMeshRecipient(match.peerId)
                                onOpenChat()
                            }.padding(6.dp)
                        )
                    }
                }
            }
        }

        if (savedPeople.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MY PEOPLE", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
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
                                Text(if (endpoint != null) "Nearby · ready to chat" else "Saved · history available", color = if (endpoint != null) NeaRerPalette.Mint else NeaRerPalette.TextMuted, fontSize = 9.sp)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Button(
                                    // PremiumChatsScreen can open the stable-ID local thread while
                                    // the person is offline; transport availability is handled there.
                                    onClick = { onSelectMeshRecipient(person.peerId); onOpenChat() },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) { Text("Chat", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text("Share", color = if (endpoint != null) NeaRerPalette.Mint else NeaRerPalette.TextMuted,
                                        fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable(enabled = endpoint != null) { endpoint?.let(onOpenShare) }.padding(4.dp))
                                    Text("Play", color = if (endpoint != null) NeaRerPalette.Gold else NeaRerPalette.TextMuted,
                                        fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable(enabled = endpoint != null) { onOpenGames(person.peerId, person.displayName) }.padding(4.dp))
                                }
                            }
                        }
                    }
                }
            }
        }


        if (savedPeople.isEmpty()) {
            Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
                Text("People you connect with or save will stay here, even when they are no longer nearby.",
                    color = NeaRerPalette.TextMuted, fontSize = 11.sp, modifier = Modifier.padding(14.dp))
            }
        }
        if (notice.isNotBlank()) Text(notice, color = NeaRerPalette.TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
        Spacer(Modifier.height(6.dp))
    }
}
