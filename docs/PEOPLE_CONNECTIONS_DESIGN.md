# NeaRer People — connection-centred design

## Product decision

People is NeaRer's personal connection centre. Its primary discovery mode is nearby discovery only. It is not a public member directory and must not run a global online member search.

The People screen must not call the legacy GiftRush online-contacts search endpoint, perform network lookups as the user types, or display raw server/IP/stack-trace errors.

## Discovery and identity sources

1. **Nearby discovery** — discover NeaRer devices with the existing Nearby Connections and Wi-Fi Direct foundations. This is the only live scanning/search mode in People. It uses Wi-Fi and Bluetooth; mobile data is not required.
2. **Saved people** — stable NeaRer IDs saved locally after an authenticated connection or explicit save. Keep the person in the directory when they are no longer nearby. Never persist ephemeral endpoint IDs as a person's identity.
3. **Phone contacts (nearby-only matching)** — the existing authenticated Nearby message exchange first establishes mutual opt-in. Only then may a peer disclose their own phone number. The People screen asks for Android Contacts permission only when the user taps Match, reads contacts locally, and compares them in memory against numbers disclosed by currently connected peers. The address book is never uploaded, persisted, or sent to Supabase. Results disappear when the peer disconnects or withdraws consent. Ambiguous duplicate-number matches are suppressed; names are labels, not identity proof.
4. **NeaRer ID** — exact text filtering is limited to nearby discoveries and the local saved directory. Do not call the legacy online contacts API, query Supabase, or invoke any online/global member search from People. The public ID remains a local identity until an explicit future account-binding contract is designed; it is not a server lookup key today.
5. **Previously connected people** — use the same saved identity record. Do not require the other phone to be nearby just to open its existing local conversation history.

## Connection actions across departments

A saved or connected person should be a reusable identity, not a new contact copy in each department.

- **Chats:** open the local conversation by stable NeaRer ID even when the peer is not currently nearby. Queue/retry behavior remains governed by the existing authenticated Nearby transport and the user's selected Chats mode. Do not silently switch Nearby/Online modes.
- **Share:** pass the live Nearby endpoint to Share only while a valid direct connection exists. If the person is saved but offline, keep the action visibly unavailable and explain that both phones must connect nearby first.
- **Games:** pass the stable peer ID and display name to Games. Only send an invitation when a valid peer connection is available; otherwise explain that the person must reconnect nearby.
- **Profile:** show the verified local identity details that NeaRer actually has. Do not invent online status, phone details, profile fields, or a remote profile fetch.
- **Future departments:** add shortcuts only when that department can accept a stable person identity and has a clear availability/consent model.

Every shortcut must preserve the selected person's stable ID. It must not merely open a department landing page and force the user to search again.

## Nearby search lifecycle and UX

- Starting a search must be idempotent. Repeated taps must not start overlapping discovery sessions or invalidate an active session.
- Search text filters the current nearby results and local saved people only; typing must never trigger a network request or restart radio discovery.
- Show clear states: ready/paused, starting, searching, found, no people found, permission needed, Wi-Fi/Bluetooth off, and search failed.
- Never display raw exception messages, hostnames, IP addresses, ports, or stack traces in the People UI.
- Keep the scan bounded and foreground-driven. Stop discovery when the user stops searching or the screen/app lifecycle requires it, without tearing down an already authenticated connection.
- Keep the discoverability switch separate from whether this phone is currently scanning. Explain that it controls whether other NeaRer users can see this profile nearby.

## Identity and privacy requirements

- Stable NeaRer ID is the cross-department identity. Ephemeral endpoint IDs are transport handles only.
- Treat a discovered advertisement as unverified until the authenticated connection/identity handshake succeeds.
- Save a person only after authenticated connection or an explicit user action tied to a verified stable identity.
- Do not upload contact names or the address book as a side effect of nearby discovery.
- Contact matching is a local comparison against phone numbers disclosed by currently connected, authenticated peers after mutual opt-in. It must not become an online lookup.
- Ask for Android Contacts permission only after the user taps Match; keep contact rows in memory only and do not persist or transmit them.
- Canonicalize Nigerian local and international phone formats before exact comparison. Suppress ambiguous duplicate-number matches; never use fuzzy suffix matching.
- Remove contact-match results when the peer disconnects or either side opts out.
- Do not infer real-world identity from a display name, avatar, or phone number alone.
- Do not expose whether an arbitrary NeaRer ID or phone number belongs to an account to unauthenticated callers.

## Existing implementation boundaries

The local `NeaRerPeopleDirectory` already stores saved people by normalized stable NeaRer ID and deliberately excludes ephemeral endpoint IDs. Its merge policy preserves a user's saved display name and keeps saved people when they are not nearby.

The app already has authenticated Nearby Connections, a local chat identity model, and a separate Online/Offline switch in Chats. Those foundations must remain intact. The People redesign must not change the Chats switch, message transport security, Share transfer implementation, Games invitation protocol, or the disabled mesh-relay safety gate.

## Implementation sequence

1. Remove the global online People search and its automatic query-on-keystroke behavior.
2. Make nearby search restart-safe and keep local search filtering separate from radio discovery.
3. Make saved people a durable list with stable-ID Chat access and connection-gated Share/Games actions.
4. Add explicit, privacy-reviewed phone-contact matching and exact NeaRer ID resolution only after the relevant backend/API contract and Android permission flow are implemented.
5. Add instrumentation/unit coverage for search re-entry, saved identity continuity, navigation target identity, and permission/error states.
6. Verify with two physical Android phones: discover, authenticate, save, disconnect, reopen the local chat, reconnect, share, and invite to Ludo. CI success alone is not device acceptance.

## Research references

- Android Contacts Provider and permission/privacy guidance: https://developer.android.com/identity/providers/contacts-provider
- Android permission minimization: https://developer.android.com/privacy-and-security/security-best-practices
- Android Nearby Connections discovery lifecycle: https://developers.google.com/nearby/connections/android/discover-devices
- Android Nearby Connections permission requirements: https://developers.google.com/nearby/connections/android/get-started
- WhatsApp privacy explanation of contact discovery and address-book matching: https://www.whatsapp.com/legal/privacy-policy
