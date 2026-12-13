# Final People and Connection Experience

## Product experience

NeaRer has five primary destinations, in this order:

1. Home
2. Chats
3. Share
4. Games
5. People

People is the discovery and search home. Nearby discovery is started by the app's existing always-ready discovery lifecycle and is checked again when People opens. The screen makes the live search state visible, shows a searchable list of discovered NeaRer profiles, and keeps saved people visible when they are no longer nearby.

## One identity across departments

- A stable NeaRer peer ID is the identity key.
- Temporary Nearby Connections endpoint IDs are used only while a transport route exists; they are never treated as a saved person's identity.
- The existing NeaRer People Directory remains the local source of truth for saved names and avatars.
- Chats continues to select a person by stable peer ID.
- Share can be opened for a person only when a live direct endpoint is available.
- Games opens the existing multiplayer Ludo room flow. The room creator is the host and invites connected people; the host controls when the table starts.

The existing first-time pairing approval and key verification remain in place. This batch does not weaken trust checks or silently connect unknown people.

## Nearby and online discovery

Nearby results come from NeaRer's own profile discovery, not from listing arbitrary Wi-Fi SSIDs or hotspot names. Wi-Fi and Bluetooth help the supported nearby transport find NeaRer devices, but neither radio exposes every phone or hotspot to every app. The app must not present unrelated network names as people.

When Online mode is enabled and a saved NeaRer account session is available, People uses the existing authenticated online-contacts endpoint to search NeaRer members. Selecting a result starts an online conversation and opens it in the shared Chats area.

The online-contacts endpoint is a member search/contact source, not a verified live-presence feed. The UI therefore identifies results as NeaRer members and does not invent an online/away status.

## Current capability boundaries

- Nearby People discovery and saved identity reuse are local/offline-capable when the required radio permissions and radios are available.
- Remote member discovery and remote chat require Online mode, a signed-in account and internet access.
- Remote online members are not automatically available for nearby file transfer or the current nearby multiplayer transport.
- Android and iOS apply different discovery and background limits. Continuous background scanning is not promised.
- Distance and signal strength are not displayed unless a supported, reliable measurement is available.

## Validation expectations

- Bottom navigation contains exactly five unique destinations in the agreed order.
- People search filters nearby names and stable NeaRer IDs, saved people and phone contacts.
- A saved person remains visible when unavailable.
- Direct Share is offered only for a currently connected direct endpoint.
- Online member search is used only when Online mode is enabled and a valid account session is present.
- Existing secure first-time pairing and trusted reconnect behavior remain unchanged.
- Physical two-phone checks are still required for live discovery, direct Share and multiplayer Ludo.
