# NeaRer People — connection-centred design

People is NeaRer's personal connection centre. Nearby discovery is its primary live discovery mode. It is not a public member directory and must not run a global online member search.

## Shared identity across departments

A saved or connected person is one reusable identity, not a separate contact copy in each department.

- **Chats:** open the local conversation by stable NeaRer ID even when the peer is not currently nearby. Keep the Home Online/Offline switch as the master default for Chats.
- **Share:** pass the live Nearby endpoint to Share only while a valid direct connection exists. If the person is saved but offline, keep the action unavailable and explain that both phones must connect nearby first.
- **Games:** pass the stable peer ID and display name to Games. Only send an invitation when a valid peer connection is available.
- **Profile:** show only verified local identity details. Do not invent online status or trigger a remote profile fetch.

Every shortcut must preserve the selected person's stable ID. It must not merely open a department landing page and force the user to search again.

## Discovery and privacy

- Nearby discovery uses the existing Nearby Connections and Wi-Fi Direct foundations. Mobile data is not required.
- Search text filters nearby discoveries and the local saved directory only; typing must never trigger a global online lookup.
- Stable NeaRer IDs are cross-department identity. Ephemeral endpoint IDs are transport handles only.
- Treat an advertisement as unverified until the authenticated connection/identity handshake succeeds.
- Do not upload contact names or an address book as a side effect of nearby discovery.
- Ask for Android Contacts permission only after an explicit user action. Keep contact rows in memory only and never transmit the address book.
- Do not expose whether an arbitrary NeaRer ID or phone number belongs to an account to unauthenticated callers.

## Acceptance checks

1. Discover a nearby phone and authenticate its identity.
2. Save the person and confirm the stable identity remains after disconnect.
3. Open the same local conversation from People and Chats.
4. Reconnect and open Share for the same person.
5. Send a targeted Games invitation and verify it reaches the selected peer.
6. Confirm Home mode changes select the corresponding Chats default.
7. Verify People search never queries a global online directory.
