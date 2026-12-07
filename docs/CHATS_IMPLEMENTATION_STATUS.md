# NeaRer Chats implementation status

This file tracks what the current Chats feature branch actually implements. It is not a claim that the work has shipped or passed device testing.

## Implemented in this branch

### Direct conversations
- Message actions include reply, edit (for the sender), reactions, save/remove saved, copy, delete for me, and delete for everyone where the existing delivery rules allow it.
- Forward creates a new message body without copying the original message ID or conversation ID. The user chooses another saved conversation, reviews the prepared text in the composer, and taps Send.
- The original message remains unchanged.

### Voice notes
- The composer requests microphone permission only when the user starts recording.
- Recording uses a local M4A file and the existing file-transfer path.
- The user can stop, preview, send, or delete the recording.
- Recording is cancelled and its temporary file removed when the app goes into the background or the composer is disposed.
- A maximum duration is enforced by the existing voice-note metadata policy.
- Received audio files can be played in the conversation.

Remaining voice-note gaps:
- The recording composer draws a live amplitude waveform while recording and reviewing. Samples are temporary UI state; a waveform is not yet reconstructed for received recordings.
- Recording validation now reads the actual duration from the saved M4A container when available, and received playback reads the media duration for seeking. A separate duration field is not yet stored in the chat message/attachment record.

### Privacy and notifications
- Read receipts can be turned on or off from the conversation menu.
- Outgoing typing indicators can be disabled from the conversation menu; disabling them sends a final typing-off signal.
- Private notification content is generic by default.
- The alert settings action requests Android 13+ notification permission when needed, then opens Android's app notification settings.
- Existing stable-ID mute and blocked-peer policy helpers have tests.

Implemented privacy and notification behavior:
- Block and unblock choices are stored locally by stable NeaRer peer ID. The foreground transport service rejects incoming direct and mesh messages from blocked or unverified identities before saving them to the durable inbox or showing notifications. It releases the pending transport key without sending a delivery acknowledgement, so the sender is never told the blocked message was delivered.
- Outgoing direct messages are stopped for blocked peers, and previously queued messages are retired without a Delivered receipt when their retry path sees the block. Blocked peers are filtered from group message delivery, roster sync, community routes and group read receipts. Nearby file and stream payloads, file resumes and HyperTransfer offers are also rejected for blocked or unverified peers. New and queued outgoing file sends are stopped, and active transfers are cancelled when the service sees the peer has been blocked.
- Each direct conversation and group has its own mute choice. The foreground service checks the direct peer ID or group code before posting a new-message alert.
- The direct-chat header shows the blocked state and offers block/unblock and mute/unmute controls. Group information has its own mute/unmute alert control.
- Voice-note recording can be reviewed before sending. Playback and review now include seeking and 1×, 1.5× and 2× speed controls.

Additional privacy and safety work now present on this branch:
- Verified unknown peers who are not already trusted are held in the existing durable nearby inbox and represented by local contact-request cards. Accept adds the stable ID to the saved People list and replays the held message; decline discards held messages; block updates the blocked-ID list and discards them.
- Contact requests now include a local report action with reasons for spam, harassment, impersonation, unsafe content or other. Reports are saved on this phone only; there is no remote reporting service or moderator inbox.
- Profile-photo and About visibility choices can be saved locally as Everyone, Contacts or Nobody. Profile sharing does not yet publish/enforce these choices on other devices.
- A default disappearing-message duration can be saved for new direct messages. New messages store a local expiry time, and expired messages are removed from local history when the app resumes. This does not delete the other person's copy, and there is no remote expiry acknowledgement.
- Group information shows member identities and gives the verified owner a Remove control. The owner saves the roster, queues an authenticated removal notice for the removed stable peer ID in the transport's encrypted durable outbox, and queues the updated roster for remaining members. Known offline members can receive the queued control packet after that same trusted identity reconnects. The removed phone deletes its local group and group history only after accepting the authenticated notice.
- Shared media and files filters received files on this phone into photos, videos, audio and other files. It can be opened directly from an individual chat and starts filtered to that peer; the same screen also supports switching conversations or viewing all received files. Older files without sender identity remain under All chats.
- Group membership is filtered for blocked peers at delivery time; blocking does not automatically rewrite every saved group roster.
- Group removal notices and owner roster updates use durable peer-ID delivery rather than best-effort live-endpoint sends. Queue acceptance is reported separately from recipient acknowledgement; do not describe a queued notice as already received.

### People
- One search field filters saved NeaRer IDs, nearby discoveries, trusted people and local phone contacts.
- Phone contacts remain optional; denying the permission does not block ID-based or nearby use.
- Saved NeaRer IDs can be copied.
- Available saved/trusted people can be opened directly in Chats.
- No second contact store or online directory is created.

### Calls
- Voice/video call buttons and call history are intentionally absent.
- Nearby messaging is not a live call transport. Do not add call controls until real voice/video transport, permission handling, interruption recovery and physical-device tests exist.

## Offline and architecture rules
- Reuse the existing identity, trusted peer, message history, nearby transport and file-transfer systems.
- Do not add Firebase, Supabase, Vercel, a cloud chat backend, or a second messaging/contact store.
- Do not recompress or alter user files.
- Never label a message Delivered without the authenticated recipient acknowledgement.
- Do not claim delivery to people who are unreachable.
- Do not claim physical-device validation unless it has been performed.

## Validation
- The feature branch must pass Android CI and relevant JVM tests before merge.
- Physical-phone checks are still required for recording permission, audio focus/interruption, seek/speed behavior, mute delivery, block/unblock on both direct and mesh paths, and battery/background behavior.
- APK generation and physical-phone testing are separate from code review and are not claimed by this document.


## Additional policy foundation added on 2026-12-04

The branch contains focused tests for contact-request eligibility and transitions, profile visibility, local expiry and owner-only group member removal. The UI and local persistence integrations listed above are implemented on the feature branch. Reports are device-local only; profile visibility is not yet enforced by profile sync; expiry is local-only and does not delete another person's copy. Group removal notices and owner roster updates are now placed in the transport's encrypted durable outbox, but queueing is not proof that the remote device has received or processed the notice. Keep these boundaries visible during review.

## Build issues found and corrected on 2026-12-04

The first full JVM/manifest CI attempt reached Kotlin compilation and exposed five source errors: the group-removal callback and local identity were accessed from outside the Activity boundary, and the voice-note waveform lacked the `fillMaxWidth` import. The callback is now passed through `NeaRerHome`, the screen uses its already supplied stable local identity, and the missing layout import is present. A new exact-head validation run is required to confirm these corrections; no passing result is claimed here.


## Additional work on 2026-12-04

- Added a profile-sharing policy gate that requires a verified stable viewer identity and rejects blocked viewers before applying Everyone / Contacts / Nobody visibility. This is policy groundwork only: no profile-photo/About sync protocol currently sends these fields to other phones, so cross-device privacy enforcement is still outstanding.
- Voice-note review and playback use a shared duration formatter. Received M4A files are identified by their voice-note filename, measured with MediaMetadataRetriever, and their duration plus sender conversation ID are stored in the versioned received-file catalogue. The shared-media list displays that saved duration. This is file-catalog metadata, not a separate ChatMessage attachment row; received waveform reconstruction now runs from the received audio and is persisted with the file catalogue. The decoder is bounded to 48 waveform buckets and a 10-minute voice-note limit; codec/device validation is still required.
- Added JVM tests for the verified/blocked profile-sharing gate and voice-note duration formatting boundaries. The latest Android and SQLite validation attempts were cancelled during Android SDK setup before Gradle or JVM tests started. No test result was produced; this is not a pass or a source-code failure.


## Additional Chats integration on 2026-12-04

- Added a **Media** action to the active direct-chat header. It opens the existing received-media library pre-filtered to that conversation, and Back returns to the same chat. The library still supports switching to other conversations or All chats.
- Verified the received-file path already carries the authenticated stable sender identity into the local file catalogue. The catalogue's current version persists sender conversation ID and measured voice-note duration; restored files rebuild these fields from saved metadata and, for legacy voice notes, from the media container when possible.
- Voice-note duration and a 48-point waveform reconstructed from the received M4A audio are saved in the versioned received-file catalogue and shown in the per-conversation media gallery. This metadata belongs to the received-file catalogue, not a separate ChatMessage attachment record, because nearby files are currently transferred and catalogued independently from message history.
- Profile photo storage and display name exist locally, but there is no About value or profile-photo/About exchange protocol in the nearby transport. The verified/unblocked visibility gate remains policy groundwork only. Do not claim cross-device profile privacy enforcement until a real authenticated profile exchange is implemented and tested.
- The latest Android validation attempt was cancelled before producing a test result. It is not a pass. No physical-phone testing has been performed.

## Message attachments and Online Mode — 2026-12-04

- The direct-chat composer now has a category-based Attach menu for photos, videos, documents, music/audio and other files. Each category opens Android's document picker with matching MIME filters; the existing file-send path remains the transport owner.
- Apps can be selected from the installed-app list inside the chat. NeaRer reuses `AndroidFileCatalog.exportAppBundle` to package the app's base APK and split APK parts, then hands the resulting file URI to the existing chat sender. Private app data, accounts and settings are not included. The recipient still has to approve the transfer and Android controls installation.
- The Chats inbox now displays an Online Mode card labelled **COMING SOON**. It is informational only; it does not enable internet messaging, remote delivery, cloud sync or online presence.
- These UI changes are on the existing Chats feature branch / PR #496, not on `main`. Exact-head Android validation is required before merge. No physical-phone result is claimed.


## Received voice-note waveform and conversation media — 2026-12-04

- Received files now keep the authenticated stable sender ID in the local catalogue, so the shared-media screen can filter by the correct direct conversation. Older catalogue versions are migrated; legacy files without sender identity remain in All chats rather than being assigned to the wrong person.
- Received voice notes are identified by NeaRer's voice-note filename and M4A container. Their actual duration is read from the media container. A bounded Android MediaCodec decoder rebuilds a 48-point amplitude waveform from the received audio on an IO thread. The waveform and duration are saved in catalogue version 4 and restored on later launches.
- The per-conversation Media action in a direct chat opens the gallery with that peer selected. The gallery can switch to another saved conversation or All chats, and displays the received voice-note duration and reconstructed waveform.
- The received-file catalogue remains separate from ChatMessage history. The gallery currently lists received files; sent-file history and a unified attachment row in each message are not yet implemented.
- Profile photo/About sharing is still not implemented by Nearby transport. The shared privacy gate checks verified identity, blocked state and the saved visibility rule, but no photo/About packet is sent. No About value currently exists. Do not describe this as completed cross-device privacy enforcement.
- Decoder correctness and device codec support must be confirmed by exact-head Android CI and physical-phone testing. No physical-phone result is claimed.
## Group reliability hardening — 2026-12-06

- Owner-side member removal now commits the reduced local roster before queuing the private removal control packet. If the private packet cannot be durably queued, the original roster is restored. The owner then checks whether the updated roster was queued to the remaining intended recipients and reports queue failure separately; queue acceptance is not remote acknowledgement.
- The group_members sender now returns an outcome so callers can distinguish a queued roster from a failed or filtered delivery. The owner retries roster sync when a known member reconnects.
- Incoming group removal now preserves the previous group and its local messages if the removal cannot be persisted, rather than leaving the in-memory UI half-removed.
- Incoming group_created, group_join and group_members changes restore the previous roster if local persistence fails. Join handling avoids duplicate stable identities and reports a failed roster queue separately.
- Group member removal no longer guesses which display-name row belongs to a peer when the legacy name and identity lists differ in size or contain duplicate normalized IDs. Stable peer IDs remain authoritative; ambiguous legacy labels are preserved.
- Added JVM tests for mismatched legacy name/identity lists and duplicate normalized identity rows.
- These changes are on feature/chats-inbox-redesign, not main.

## Exact-head validation checkpoint — 2026-12-06

- At commit b2b131dc0538269b9e9c4a4ae089d7cebcb7c637, Android JVM tests/manifest validation and Android instrumentation-source compilation completed successfully; Android lint and debug APK build were still running when inspected.
- At the same checkpoint, the standalone SQLite/Robolectric JVM workflow completed successfully.
- Word/content validation completed successfully for the original-language lexicons, Bible-pack tooling, BSB word alignment and Princeton WordNet offline dictionary.
- Subsequent group-policy/test commits were added after that checkpoint. They require a fresh exact-head CI run; the earlier passing jobs do not validate those later commits.
- No merge, physical-phone test, or release readiness is claimed.

## Inbound group identity hardening — 2026-12-06

- Inbound `group_created`, `group_join`, `group_removed`, `group_read_receipt` and `group_message` authorization now uses normalized stable NeaRer peer identities instead of case-sensitive raw-string comparisons.
- Group removal additionally rejects missing or malformed owner/member identities before comparing them, so two absent values cannot accidentally compare as a valid match.
- This closes a consistency gap between the already-normalized owner/member checks used by outbound group management and the inbound control-packet validation path.
- Exact-head CI is required for these latest changes. No merge or physical-phone test is claimed.


## Stable peer identity input hardening — 2026-12-06

- `ChatPrivacyPolicy.normalizePeerId` now rejects ISO control characters in addition to whitespace, blank values and overlong IDs. Protocol identity comparisons and profile/contact-request policy therefore cannot accept embedded NUL, DEL or other control characters as stable peer identifiers.
- Added JVM policy coverage for case normalization, surrounding whitespace, embedded NUL, DEL, newline and overlong identities.
- This is defensive input validation; it does not add profile sync, remote disappearing-message deletion, or a unified sent/received media catalogue.


## Delete-for-everyone event validation hardening — 2026-12-06

- Incoming delete-for-everyone events now compare the conversation peer and authenticated actor through the shared stable peer-ID normalizer, rather than raw case-sensitive strings. Invalid identities (including whitespace/control characters) are rejected.
- Delete event message IDs now reject embedded ISO control characters as well as blank/oversized values.
- Added JVM policy coverage for case-normalized peer identity matching and malformed actor/conversation IDs and message IDs.
- This strengthens validation only; it does not add a remote deletion acknowledgement protocol or guarantee deletion from offline recipients.


## Read-receipt validation hardening — 2026-12-06

- Direct read-receipt message IDs now reject ISO control characters as well as blank and oversized values.
- Receipt packet timestamps now validate future clock skew without an overflow-prone `now + tolerance` calculation.
- Mark-read, retry-send and apply-receipt decisions compare stable peer IDs through the shared normalizer, so harmless case differences are accepted while malformed identities are rejected.
- Added JVM policy coverage for control characters, timestamp boundaries, normalized peer IDs and invalid actor identities.
- This is policy/input hardening; it does not change the transport acknowledgement protocol or prove remote receipt delivery. Exact-head CI is still required.


## Mainline integration audit — 2026-12-06 (latest check)

- Audited the current PR head `e308b768de177490c87aeae3444f6aa0f5ee586d` against `main` at `8174ab8b2338d7e91aad8579d69e195c34c25389`.
- The branch is 243 commits ahead and 5 commits behind `main`; the merge base is `b4d420cbb2f112fb7969207ac92340021f6521d6`. The earlier note that this branch had zero commits behind main is no longer current.
- Four files changed on both sides since the merge base and require a deliberate three-way merge: `MainActivity.kt`, `NearbyConnectionsTransport.kt`, `NearbyTransportService.kt` and `PremiumChatsScreen.kt`. These overlap current Share transfer/recovery and Chats UI/transport work; replacing either side wholesale would risk losing functionality.
- The other 38 changed paths on the Chats branch do not overlap the five mainline commits by path, but they still require integrated build/test validation after conflict resolution.
- No pull-request or push workflow run was returned for this exact head during this audit. Earlier CI results do not validate this head. No merge, APK, emulator run or physical-device validation is claimed.
- The branch remains open and unmerged. Do not mark Chats complete until the four-file integration is resolved, exact-head Android/JVM/manifest checks pass, and the outstanding profile sync, recipient-bound expiry, unified sent/received media and group-admin protocol work is addressed.


## Share/mainline integration completed on the Chats branch — 2026-12-07

- Created merge commit `bb0c1eff3ea6fa0a26c6082ba939a0a908dcee52` with both current `main` (`ae4d0d13ba6c8884930134977a4753539d4474d5`) and the previous Chats head (`00b1fdb3fc9479c92ce9af2e599cdb3ee328bce5`) as parents.
- Preserved the Share changes while retaining Chats work in the four overlapping files: `MainActivity.kt`, `NearbyConnectionsTransport.kt`, `NearbyTransportService.kt` and `PremiumChatsScreen.kt`.
- The Nearby transport and foreground service Share patches applied cleanly. The MainActivity group-share selection logic was reconciled with Chats' selected-recipient/block checks. Premium Chats retained its received-media previews, transfer history and voice-note UI while adding Share pause/resume state and controls.
- The merge commit tree started from current main and overlaid the Chats branch's 42 changed paths, using reconciled content for the four overlapping files. This keeps the six mainline Share/Studio commits and all Chats branch additions in one ancestry.
- The branch now compares as 246 commits ahead and 0 behind current `main`; GitHub reports the PR mergeable, but its merge state is unstable because no checks were returned for the merge commit.
- Exact-head Android/JVM/manifest tests have not yet run or returned results for `bb0c1eff`. No build pass, APK, emulator run, or physical-device validation is claimed. Keep PR #496 draft/unmerged until fresh validation and remaining cross-device features are complete.

## Profile photo and About sync re-audit — 2026-12-07

The earlier 2026-12-04 note saying profile photo/About sync was not implemented is superseded by the current code on this branch. A fresh source inspection found the following integration:

- `MainActivity.syncChatProfileToTrustedPeers()` builds a bounded profile packet containing the display name, optional About text, optional small photo thumbnail, field-visibility flags and a monotonically increasing revision.
- Visibility is checked separately for photo and About. Everyone is limited to currently authenticated nearby peers; Contacts is limited to pinned/trusted identities; blocked identities are excluded. Previously shared peers are considered when visibility is revoked, and the revocation packet removes the previously shared field on receipt.
- The sender uses durable peer-ID delivery for pinned peers and the authenticated current endpoint for other connected peers. Queue acceptance is not proof of remote receipt.
- Both direct and relayed inbound message paths recognize the profile packet and call `applyIncomingChatProfile` with the authenticated sender identity. The receiver validates owner identity, block state, packet bounds and revision before saving the profile locally.
- Photo input is reduced to a small thumbnail; the receiver bounds the decoded image dimensions and stores it in the app's private files area. Profile fields are removed locally when a valid visibility revocation is received.
- `ChatProfileSyncPolicyTest` covers authenticated-owner matching, blocked senders, malformed photos, explicit visibility revocation and revision ordering.

This verifies that a profile-sync protocol and its integration now exist on this branch. It does not prove every reconnection/revocation timing case on physical phones, nor does it prove that every Chats surface displays the saved remote photo. Those remain integration/device-UX checks. The older 2026-12-04 statement above should be read as historical status, not current status.
