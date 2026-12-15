# NeaRer People — connection-centred design

People is NeaRer's personal connection centre. Nearby discovery is its primary live discovery mode. It is not a public member directory and must not run a global online member search.

## Shared identity across departments

A saved or connected person is one reusable identity, not a separate contact copy in each department.

- **Chats:** open the local conversation by stable NeaRer ID even when the peer is not currently nearby. Keep the Home Online/Offline switch as the master default for Chats.
- **Share:** pass the live Nearby endpoint to Share only while a valid direct connection exists. If the person is saved but offline, keep the action unavailable and explain that both phones must connect nearby first.
- **Games:** pass the stable peer ID and display name to Games. Only send an invitation when a valid peer connection is available.
- **Profile:** show only verified local identity details. Do not invent online status or trigger a remote profile fetch.

Every shortcut must preserve the selected person's stable ID. It must not merely open a department landing page and force the user to search again.

## Live presence and saved people

- Show a green **Active now** dot only while a verified direct Nearby connection is established. A nearby advertisement alone is not proof that the person is connected or available.
- When a previously connected endpoint disconnects, show a short in-screen notice naming the person and immediately reflect the saved person's state as **Disconnected**. The activity connection callback remains the source of truth and persists unavailable state in the local directory.
- A discovered but not connected peer is labelled **Nearby · not connected**; never label it active.
- Saved identities remain in the local directory after disconnect and are searchable without starting a global lookup. A discovery advertisement is not authenticated identity: a nearby card may be saved only after a direct authenticated connection, and the directory is always keyed by stable NeaRer ID, never a temporary endpoint ID.
- Keep the visual indicator accessible: pair the green dot with the words **Active now**, and use text as well as colour for disconnected and nearby states.
- Presence is a live local connection state, not a promise that the person is using the app generally. Do not imply global online presence or expose a last-seen timestamp that the app cannot verify.

## Discovery and privacy

- Nearby discovery uses the existing Nearby Connections and Wi-Fi Direct foundations. Mobile data is not required.
- Search text filters nearby discoveries and the local saved directory only; typing must never trigger a global online lookup.
- Stable NeaRer IDs are cross-department identity. Ephemeral endpoint IDs are transport handles only.
- Treat an advertisement as unverified until the authenticated connection/identity handshake succeeds.
- Do not upload contact names or an address book as a side effect of nearby discovery.
- Ask for Android Contacts permission only after an explicit user action. Keep contact rows in memory only and never transmit the address book.
- Do not expose whether an arbitrary NeaRer ID or phone number belongs to an account to unauthenticated callers.

## Multi-peer route ownership and recovery

- The selected stable NeaRer ID owns the Chat direct route. The most recently connected endpoint must never silently replace the selected person.
- When another person connects, keep the existing selection if that person is still directly connected. When the selected person connects, bind the route to that person's endpoint.
- If the selected person is not directly connected, keep any other existing transport alive for its in-flight work, but do not let Chat files or voice notes borrow that other person's connection.
- When one endpoint disconnects, preserve all other authenticated endpoints. Pause a Ludo match only if the lost stable ID is a participant/host in that match; clear an incoming invitation only if its sender disconnected; pause a queued transfer only when its exact recipient disconnected.
- If the Nearby service dies or is rebound, clear all ephemeral endpoint/route state and mark affected saved people disconnected. Keep saved identities and local Chat history so the same people can reconnect.
- A discovery-only loss must not clear an authenticated connection. A direct connection loss must clear that peer's connected state even when other peers remain connected.

## Multi-phone acceptance checks

1. Connect phones A and B to one host. Select A in People/Chats, then connect B. Confirm Chat file/voice actions still address A, not whichever phone connected last.
2. Select B and confirm the direct route changes to B. Disconnect A; B must remain connected and usable.
3. Start a Ludo match with A and receive an unrelated invite from B. Disconnect B; A's match must continue and B's invite must clear only if B was its sender.
4. Queue a single file, a multi-file batch, and a folder to A. Disconnect B and confirm none is redirected to B or paused by B's loss. Disconnect A and confirm A's own transfer is safely paused. For group Share, disconnect one selected recipient during preparation and confirm only the remaining selected recipients receive the files.
5. Force the Nearby service to restart. Confirm all live presence disappears, saved people remain, and Chat history is preserved.
6. Discover an unconnected advertisement. Confirm it cannot be saved as a trusted person until the direct identity handshake succeeds.

## Accessibility and small-screen usability

- Every compact action in People (save, dismiss, chat, connect, share, play, and tab selection) must provide at least a 48dp touch target.
- Keep the visible status words alongside the green active indicator; never communicate presence by colour alone.
- Keep person names and stable IDs readable at narrow phone widths; allow names to truncate rather than pushing actions off-screen.
- Verify the People screen with TalkBack and Android Accessibility Scanner on a physical phone. Automated source checks do not replace this manual check.

## Acceptance checks
- A person can be saved only after the direct identity handshake succeeds. An unverified discovery advertisement alone must not enter the trusted saved directory.
- Saved-person actions remain readable on narrow screens: Chat is primary, context actions sit on a separate row, and Remove is always available.
- Saving a nearby person preserves their selected profile avatar in the local directory, including after rediscovery.
- Android Back first clears People search, then returns from Saved to Nearby before leaving the department.
- Removing a saved person works even while that person is disconnected and does not delete the Chats conversation history.
- Nearby cards keep the relevant actions inside one grouped card. Save is available only after a verified direct connection; Chat may use the selected person's valid direct/mesh route; Share and Play Ludo appear only for a verified direct connection.

1. Discover a nearby phone and authenticate its identity.
2. Save the person and confirm the stable identity remains after disconnect.
3. Open the same local conversation from People and Chats. If an Online conversation was open earlier, verify People opens the selected Nearby person instead of that stale Online conversation.
4. Reconnect and open Share for the same person.
5. Send a targeted Games invitation and verify it reaches the selected peer.
6. Confirm Home mode changes select the corresponding Chats default.
7. Verify People search never queries a global online directory.
