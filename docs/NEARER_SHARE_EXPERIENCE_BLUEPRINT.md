# NeaRer Share — Premium Experience and Integration Blueprint

**Status:** Product/engineering specification for the Share department  
**Base:** `main`  
**Design decision:** Premium royal home, hybrid connection motion, bottom navigation  
**Product promise:** Move anything. Stay connected.

This document turns the approved Share brainstorm into one source of truth for the next implementation batches. It is not a claim that every screen or capability described here is already implemented.

## 1. Product principles

1. **Easy first:** a first-time user should understand Send, Receive and file selection without a tutorial.
2. **Offline first:** phone-to-phone local sharing must not require an account, cloud service, mobile data or internet.
3. **Advanced under the hood:** hide radio, socket, protocol, peer-discovery and checksum terms from normal users.
4. **Original files stay original:** do not resize, recompress, transcode or rewrite user files. Any optional conversion must be explicit and off by default.
5. **Honest progress:** show measured bytes, measured speed and a time estimate only when enough recent samples exist. Never invent a speed or promise a fixed maximum.
6. **Consent and trust:** the receiver sees sender identity, item count and total size before accepting. No payload bytes are accepted before approval.
7. **Reliable recovery:** resume only when the source, recipient identity, transfer identity and verified checkpoint still match.
8. **Works on modest phones:** bounded memory, background thumbnail decoding, low-RAM fallbacks, battery-aware scanning and motion that can be reduced.
9. **One Share system:** Chat attachments, Share Hub and received files reuse the same catalog, transfer services and local history; no duplicate transfer engine or contact store.
10. **No cloud dependency for the offline MVP:** do not introduce Supabase, Firebase, Vercel or a hosted account requirement.

## 2. Visual system

### Palette and surfaces

- Primary background: deep royal navy.
- Main action/highlight: warm royal gold.
- Reading surfaces: clean white in light mode and deep navy/slate in dark mode.
- Supporting surfaces: soft ivory and restrained slate.
- Success: accessible green; warning and error use clear semantic colours, not decorative gold.
- Preserve the approved NeaRer mark and wordmark. Do not redraw or replace the logo.

Gold is reserved for the main action, selected state and important progress. Do not paint every card navy or gold. Use whitespace and subtle borders to keep the screen calm.

### Type and words

Use the existing app type scale and a clean Android sans-serif/Roboto-like face. Follow WhatsApp's readability: natural short labels, strong but simple headings, legible message previews and restrained bold text.

Use plain words:
- “Find nearby phones”, not “peer discovery”.
- “Connect”, not “pairing handshake”.
- “Sending stopped”, not “transmission failed”.
- “Continue sending”, not “resume transfer”.
- “Check your files”, not “integrity verification”.
- “Folder”, not “storage directory”.
- “Phone”, not “destination device”.

Engineering names stay in code, logs and developer documentation only.

### Motion

Use a hybrid visual language:
- a soft radar ring while looking for nearby phones;
- small nearby-device markers that appear as devices are actually discovered;
- a light trail between the two phones after a connection is accepted;
- a restrained gold pulse when the secure connection is ready;
- a flowing particle/line cue during transfer, tied to real progress rather than a fake speed animation;
- a calm completion sweep after verified receipt.

Motion must never block controls or delay sending. Respect Android animator duration scale and provide a reduced-motion/static state. Keep effects lightweight; no full-screen 3D scene or continuous GPU-heavy particles.

## 3. Share navigation and information architecture

Use the app's existing bottom-navigation system and add Share as a clear destination without duplicating the global brand header.

Share home order:
1. Page title “Share” and short helper “Send and receive anything”.
2. Two dominant actions: **Send** and **Receive**.
3. “Find what you want to share” categories: Photos, Videos, Music, Apps, Documents and Other files.
4. Recent transfers with status and a “See all” action.
5. A small connection status / help entry where needed, not a wall of technical settings.

Do not add a second bottom navigation inside Share. Sub-pages use a clear back action and retain the user's selection when returning.

Suggested destinations within Share:
- Send / Choose files
- Nearby phones / Connect
- Review and send
- Receive / Incoming request
- Transfer in progress
- Transfer complete / failed
- Recent transfers
- Received files
- Connection help and settings

Group sharing and computer sharing are entry points within the same Send/Receive flow, not competing primary buttons on the home screen.

## 4. File and app selection

### Categories

- Photos: image thumbnails, name, size, selected state.
- Videos: bounded video thumbnail, name, duration when available, size.
- Music: album art when available, otherwise a clear audio icon; name, artist when available, size.
- Apps: installed app icon and display name, package/version details in a secondary information sheet, and an explicit “Share app file” action.
- Documents: PDF and common document icons, file name and size.
- Other files: safe type icon, name, size and source folder when available.

### Selection behaviour

- Use Android document providers and media access APIs rather than scanning private app data.
- Search, sort, multi-select, select all, clear selection and folder selection.
- Keep selection across category changes when the selected URIs remain valid.
- Keep the send basket when the user leaves Share to find/connect to a nearby phone, then returns to finish sending.
- Select apps by their installed-app entry and prepare the install files only when the user actually sends; this avoids slow work during browsing and lets the basket survive a connection step.
- Show a sticky bottom summary: item count, total size and Continue.
- Display a friendly message when a provider no longer grants access; ask the user to choose the file again.
- Thumbnail creation must happen off the main thread, be size-bounded and cache-aware. Never decode full-resolution videos or photos just to draw a list.
- Use actual file metadata. If size or duration is unknown, say so rather than guessing.

### App sharing safety

Share only installable package artifacts that Android makes available to the app (base APK and required split APKs). Do not claim to share private app data, account data, settings or a complete app backup. Preserve package identity and split relationships in a validated bundle. The receiving phone must show the app name, publisher/signing-certificate information when available, version and requested install size before the user chooses to install. Installation is a separate Android-approved action; never silently install. Clearly explain when an app cannot be exported or installed.

## 5. Connection experience

### Preferred route

Attempt the existing supported nearby connection route first. Reuse the existing trusted-peer identity and connection state; do not invent a parallel contact identity or a second trust store.

The UI should show only meaningful states:
1. Ready to share
2. Looking for nearby phones
3. Phone found
4. Waiting for the other person
5. Connecting
6. Connected
7. Sending / Receiving
8. Finished, stopped or needs attention

Do not expose raw endpoint names as verified identities. Use the saved display name only after binding it to the authenticated stable peer identity. For first contact, retain the existing user-visible trust/authentication approval flow; do not bypass or weaken it for a prettier animation.

### Alternative connection methods

- Nearby: default and easiest route.
- QR code: optional way to help two users find the same local session.
- Short connection code: optional manual alternative.
- Bluetooth: fallback only when a supported and tested transfer route exists; clearly communicate that it may be slower.
- Computer: local browser flow where the phone and computer can reach each other on the same local network or user-enabled hotspot.
- Group: one sender and several individually approved recipients.

Do not show a method as available until the corresponding transport path is implemented and tested on supported devices. Android does not allow NeaRer to silently turn on every radio, join arbitrary Wi-Fi networks or force a hotspot on another device. Explain the one action the user needs to take.

## 6. Send and receive flows

### Send

1. User chooses files/apps.
2. Review screen shows exact items, count and total bytes.
3. User chooses a nearby phone or group.
4. The recipient sees the sender and transfer summary.
5. After approval, transfer starts.
6. Show actual progress, current speed only when measured, and a time estimate only when stable.
7. Offer Pause/Continue only if the active transport can safely pause and resume. Otherwise label the action accurately (for example, Stop).
8. On success, show “Everything arrived safely” only after the receiver's verified completion acknowledgement.

### Receive

1. Keep discovery passive until the user opens Receive or an incoming request is received.
2. Incoming request shows sender, item count, total size and a safe preview of file types/names.
3. User chooses Accept or Decline.
4. No file bytes are accepted before approval.
5. Save to the chosen/default NeaRer received-files location using safe names and collision handling.
6. Verify the whole file or bundle before publishing it to the visible received-files list.
7. Show the final save location and an Open/Share action where supported.

Unknown senders, blocked peers, stale approvals, mismatched sender identities and expired requests must be rejected safely.

## 7. Transfer progress and history

A transfer card should show:
- file name or bundle title;
- transferred bytes / total bytes;
- progress percentage when total size is known;
- current measured speed, with a sampling window and no fabricated values;
- estimated remaining time only after enough samples;
- current state and a clear action;
- per-file status for multi-file sends and per-recipient status for groups.

History states: Waiting, Connecting, Sending, Receiving, Paused, Finished, Stopped and Needs attention. Persist useful history locally without storing file contents in the history database. Keep history bounded and allow users to clear it without deleting received files.

On reconnect, restore a transfer only when its journal and source can be revalidated and it is bound to the same authenticated stable peer. A completed receipt must prevent duplicate publication if the sender retries after losing the final acknowledgement. Never label a queued request as delivered.

## 8. Group sharing

- Show each recipient as a separate row with their own approval and progress.
- Never assume approval from one recipient applies to another.
- Allow the sender to remove a recipient before that recipient's transfer begins.
- Clearly distinguish “sent to 2 of 4 phones” from “sent to everyone”.
- Bound concurrent transfers based on memory, thermal and network conditions; queue the rest.
- Avoid copying one huge file into memory for fan-out. Reuse a validated source and stream each recipient's transfer.
- Do not claim group share is ready until multiple physical phones are tested, including one recipient declining or disconnecting.

## 9. Phone-to-computer and no-app receive

The goal is a local browser page, not a cloud upload:
- user explicitly starts a local session;
- NeaRer shows a local address and QR code;
- computer opens the address on the same local network/hotspot;
- user approves the computer/session on the phone;
- files stream locally with bounded buffers and safe names;
- session has a short expiry and a visible Stop button;
- no public internet exposure, remote account, cloud storage or silent background server.

The computer route must be independently security-reviewed before release. Do not reuse an unauthenticated legacy socket for private file transfer. Explain that the phone and computer may need to be on the same Wi-Fi or hotspot.

## 10. NeaRer Flash boundary

NeaRer Flash is a future nearby-message/relay experience, not a hidden Share transfer mode. It must use the existing recipient-addressed, encrypted and consent-controlled relay design. Relay stays disabled until security review, expiry rules, trust/key rotation, storage limits and multi-phone delivery tests are complete. Do not promise that every phone will relay or that a message can reach an offline recipient without a verified route.

## 11. Chat attachment integration

Chat attachments should call the same Share picker and transfer service:
- categories: Photos, Videos, Documents, Music/Audio, Apps and Other files;
- preserve the current conversation and return to it after selection;
- show a compact attachment preview in the message composer before Send;
- use the existing chat's authenticated peer and block/privacy rules;
- keep chat message delivery separate from file-transfer completion so a message is not marked delivered merely because an offer was queued;
- do not create a second file catalog, contact database or transfer engine.

The current open Chats work (PR #496) describes category-based attachments and app selection on its branch, not in `main` at the time of this blueprint. Coordinate with that owner/branch and avoid reimplementing the same picker. Integrate only after exact-head validation and review.

## 12. Existing Share foundations and integration boundaries

The current `main` README describes a Share Hub / OpenSend foundation and Nearby Connections file transfer with progress, cancellation and integrity checks. It also explicitly says physical-device testing is still required for large files, interrupted transfers and OpenSend hotspot compatibility.

Relevant off-main work discovered during the initial audit:
- PR #250: durable HyperTransfer sender/receiver recovery and manifest-backed folder/multi-file bundles; latest expanded validation was described as awaiting CI, and process-kill/OEM/SAF/low-storage/two-phone checks remain.
- PR #482: receiver-startup retry and binding received byte count to the approved offer; its focused JVM regression test is described in the PR. It must be checked against current main and exact-head CI before integration.
- PR #294: adaptive TCP buffering and progress callback tuning; benchmark/device results must not be inferred from buffer changes.
- PR #223: adaptive buffering wired to STREAM receives and bundle receive extraction; its description explicitly leaves the bundle manifest/fragment/session flow incomplete in the live Nearby route.
- PR #291: cross-platform LAN stream adapter; the PR describes it as isolated, not connected to production Nearby or current HyperTransfer UI, and leaves physical cross-platform testing outstanding.
- Numerous `share/*`, `feature/fast-share-*`, `feature/fastshare-*`, `integration/fast-share-*`, `test/fast-share-*` and `ui/fast-share-*` branches exist. They must be compared individually against current `main`; do not merge a branch wholesale or assume a branch name means it is complete.
- PR #496 includes Chat-side attachment work on its feature branch. It is not a substitute for a unified Share destination and is not merged into main at this audit point.

This blueprint intentionally does not merge any of those branches or claim their code is already on main.

## 13. Additional branch sweep — 4 December 2026

A branch-name search returned 59 Share-related or shared-utility branches. A focused comparison of the Share/fast-share families against current `main` shows that most older branches are heavily behind and must not be merged wholesale. Examples from the comparison:

| Branch | Ahead | Behind | Comparison result |
|---|---:|---:|---|
| `feature/opensend-appshare-foundation` | 69 | 1,333 | Diverged |
| `feature/fastshare-browser-upload` | 36 | 1,109 | Diverged |
| `feature/fast-share-safe-filenames` | 24 | 1,153 | Diverged |
| `feature/fast-share-live-multi-transfer-progress` | 21 | 1,153 | Diverged |
| `feature/fast-share-multiple-files` | 11 | 1,229 | Diverged |
| `feature/fastshare-download-all-archive` | 17 | 1,113 | Diverged |
| `integration/fastshare-browser-upload` | 6 | 578 | Diverged |
| `ui/fast-share-blue-gold-polish` | 2 | 1,138 | Diverged |
| `share/save-received-files-to-downloads` | 3 | 1,113 | Diverged |

The current main branch already contains key files from several older efforts, including `ShareHubScreen.kt`, `OpenSendSessionManager.kt`, `FastShareController.kt`, `FastShareDownloadCatalog.kt`, `FastShareDownloadGate.kt` and `FastShareTransferLedger.kt` with its tests. For example, the old blue/gold polish branch changes the download catalog and its test, both of which already exist on main. This is a reason to compare actual file changes, not infer missing features from branch names.

The remaining unique commits on stale branches may still contain useful fixes or tests. Review each commit against current main, identify whether its behavior is already present, then selectively reapply only the missing, safe change on a fresh main-based branch. Do not merge a branch that is hundreds or thousands of commits behind just to retrieve one or two useful commits.

PR #250 is a particularly important off-main candidate: its diff adds `OutgoingHyperTransferStore`, `VerifiedTransferReceiptStore` and `TransferBundleArchive`, which were not found at those paths on main during this audit. Main has the bundle manifest codec, but the durable sender/receiver journals and archive integration described in #250 are still separate work. Keep this candidate unmerged until its exact head passes CI, is reconciled with current main and the transfer integration is reviewed. PR #482's approved-size binding and bounded Wi-Fi Direct receiver-start retry are also not present in the current main versions of the two inspected transport files. Do not claim these protections are integrated yet.

This sweep is a comparison snapshot, not a declaration that every one of the 59 branches has been fully code-reviewed. The next integration pass must inspect the relevant diffs and tests for each candidate before deciding whether to cherry-pick, close as superseded or retain.

## 14. Implementation batches and acceptance gates

### Batch A — source inventory and safe integration
- Map current Share Hub/OpenSend screens, navigation, state owners, file catalog, picker, transfer coordinator, receiver save path and tests.
- Compare every relevant off-main branch and open PR against the current main head.
- Mark each change as already integrated, still useful, superseded, conflicting or unsafe.
- Reuse current identity, permissions, trust, encryption and transfer services.
- Produce a source-to-screen map before editing large coordinators.

**Gate:** no duplicate picker, identity store, transfer engine or file catalog; no security downgrade.

### Batch B — premium Share shell
- Add Share to bottom navigation using the existing navigation architecture.
- Build the home screen, category tiles, recent transfers and received-files entry.
- Apply navy/gold/white theme tokens, readable typography, plain-language labels, accessibility labels and reduced-motion support.
- Keep UI state separate from transfer internals.

**Gate:** Compose previews/unit tests for state mapping, navigation/back behaviour, dark/light theme and small-screen layouts.

### Batch C — file picker and review
- Add visual category browsing, bounded thumbnails, search, sorting and multi-select.
- Reuse AndroidFileCatalog and the existing SAF/media permission strategy.
- Add app export summary and clear split-APK limitations.
- Add a sticky selected-items summary and review step.

**Gate:** provider permission loss, duplicate names, unknown sizes, large media, split APKs and low-memory thumbnail tests.

### Batch D — connection and transfer experience
- Implemented: state-driven animated radar during nearby discovery.
- Implemented: animated progress, measured speed, safe estimates and verified completion status.
- Implemented in this batch: user pause/continue for resumable Nearby sends, durable sender staging and restore for the same authenticated peer, receiver save receipts, and manifest-backed multi-file/folder bundles. User-paused state is saved with the transfer journal and remains paused after process restart until the user continues it.
- Implemented in this batch: approved-offer byte-count binding and bounded Wi-Fi Direct receiver-start retries.

**Still required:** forced process-death recovery tests, real radio interruption, low-storage and permission-revocation tests, and two-phone acceptance. CI does not prove these device behaviours.

### Batch E — receive library and history
- Build received-files categories, preview cards, search, safe open/share actions and bounded local history.
- Keep file content separate from history metadata.
- Add cleanup controls that never delete files unexpectedly.

**Gate:** migrations, stale URI, low storage, collisions, corrupt payload and history-clear tests.

### Batch F — group and computer sharing
- Implemented in this batch: choose multiple already-connected phones and send the same bundle to each, with a separate progress bar and save result per phone.
- Improved: every selected phone remains visible in the result, including phones that disconnect or fail to start; these are clearly marked as not sent instead of silently disappearing.
- Added per-phone pause and continue controls for active group transfers. A disconnected phone is shown as waiting to reconnect; its row is not given a false pause control.
- Existing phone-to-computer sharing is available through the temporary local OpenSend Wi-Fi/browser download page and QR flow, with explicit start/stop.
- Group sharing does not silently connect to unapproved phones. The local browser page is not end-to-end encrypted and is intended only for trusted nearby users.

**Still required:** several physical Android phones, decline/disconnect cases, local-network security review and Android background limits.

### Batch G — Chat and Flash integration
- Implemented: Chat's existing attachment picker reuses the same `sendFiles` callback and transfer system; multi-file selections use the same manifest-backed bundle path.
- Refined the Share and File Centre wording to use short, familiar words; group progress shows simple statuses such as Getting files ready, Sending, Saved on this phone, or Not sent.
- Flash remains separate and disabled until relay security and delivery acceptance are signed off.

**Still required:** full chat block/mute/trust policy parity, no false delivery receipt, and relay security review.

### Batch H — release quality
- Run exact-head JVM/unit tests, Android manifest validation, lint review and debug APK assembly.
- Record all failed/cancelled jobs accurately.
- Perform two-physical-phone checks for discovery, accept/decline, photos, videos, large files, folder bundles, apps, interrupted transfer, process death, low storage and background restrictions.
- Test on an older supported Android device and a low-RAM phone.
- Do not claim release-ready from CI alone.

## 15. Non-goals for this release

- Cloud backup or online file hosting.
- Public transfer links accessible from the internet.
- Automatic file compression or conversion.
- Silent installation of apps.
- Unverified “7× faster” or fixed MB/s claims.
- Mesh relay enabled by default.
- A second contact/identity system.
- A new transfer protocol merely to animate the UI.
- A feature presented as ready before its transport and device checks exist.

## 16. Definition of done

Share is ready for release only when the home, picker, connection, send/receive, history and received-files flows are implemented as one coherent experience; all file bytes use the approved secure transfer route; user consent, size/hash verification and safe publication are covered by tests; relevant off-main work is reconciled; exact-head CI passes; and physical-device checks are recorded. Group and computer routes remain clearly labelled as unavailable until their separate gates pass.


## 17. Premium interaction design — full screen choreography

This section locks the experience details so the implementation feels like one carefully designed product rather than a collection of separate utilities.

### 17.1 First visit and everyday return

- First visit opens directly on Share home. Do not force a tour, account creation, phone-number entry, QR scan or connection setup.
- A small one-time helper under the main actions explains: “Send files to a nearby phone, or receive files from someone close by.”
- Permission requests happen only after the user chooses an action that needs them. Explain the reason in one sentence before the Android permission prompt; never ask for every permission on launch.
- Returning users land on Share home with the latest useful transfer state and their selected send basket restored when its source permissions are still valid.
- Do not automatically start discovery on every app launch. Start it when the user taps Send/Find nearby or enters the relevant connection step. Receive stays passive until opened or an incoming request is shown.
- Keep the main screen calm when no phones are nearby. Never make an empty radar look like a failure.

### 17.2 Home screen visual hierarchy

1. A compact brand/header area with the approved NeaRer mark and the title “Share”.
2. A warm one-line promise: “Send and receive anything”.
3. Two large, equally understandable action cards: “Send” and “Receive”. Send uses the primary gold emphasis; Receive uses a quieter contrasting surface so both remain clear.
4. Six category shortcuts: Photos, Videos, Music, Apps, Documents and Other files. Keep icons consistent, labels short and tap targets generous.
5. A compact “Recent transfers” preview with meaningful status, not a wall of technical details.
6. A clear route to “Received files” and “See all”.
7. Connection help appears contextually, not as a permanent technical dashboard.

Avoid repeating the logo, title or bottom navigation on nested screens. Use the app's existing bottom navigation only once.

### 17.3 Send flow — selection to approval

- The user can start with Send or tap a category directly. Both lead into the same File Centre and selection model.
- Category changes preserve valid selections. A persistent basket shows the number of chosen items and total size when known.
- The basket has a clear “Review” step before connection. Show file names, thumbnails/icons, sizes and a remove action; do not make users guess what they selected.
- The user can then choose “Find nearby phones” or a supported group/computer destination. Nearby is the default route.
- A found phone card shows a friendly name only after the name is bound to the authenticated peer. Show a simple “Connect” action and a clear waiting state.
- Before any bytes move, the receiver must approve the sender and transfer summary.
- The sender sees “Waiting for [person] to accept” with a calm cancel action. Do not show fake progress while waiting.
- Once accepted, transition into the live transfer card. Keep the file list reachable without interrupting the transfer.
- Back navigation must not silently cancel or discard the send basket. If leaving would stop a transport, explain and ask before stopping it.

### 17.4 Receive flow — safe and reassuring

- Receive opens a ready screen with a simple explanation: “Keep this screen open while someone sends files to you” only when the active transport really requires it.
- An incoming request is a distinct, attention-clear card or sheet, not a silent auto-accept.
- Display sender, item count, total size, and a readable list of file names/types. Warn clearly about installable app files before the user accepts them.
- Use two unambiguous actions: “Accept” and “Decline”. Do not hide Decline in an overflow menu.
- Show “Getting files ready”, “Receiving” and “Checking your files” as separate states. Never imply a file is saved before verification succeeds.
- After verified save, show “Saved on this phone”, the actual save location and supported “Open” / “Share” actions.
- If a save fails, keep the transfer recoverable where safe and explain whether the file is incomplete, already saved, or needs another attempt.

### 17.5 Nearby discovery and connection motion

- Idle state: a still, low-contrast radar illustration and the action “Find nearby phones”.
- Searching state: slow radar sweep with a short caption “Looking for nearby phones…”. Animate only while a real discovery session is active.
- Found state: device markers appear only when actual devices are discovered. Each device card enters gently and can be selected.
- Connecting state: a restrained line connects the two device markers. Copy says “Connecting…” and changes only when the underlying state changes.
- Approval state: show “Waiting for the other phone…” without implying that the other person has accepted.
- Connected state: a small gold pulse confirms the real authenticated connection.
- Empty state: “No phones found yet” with practical guidance such as moving closer or checking that the other phone has opened Share.
- Permission or radio state: explain the one action the user needs to take. Never fake a found device or silently switch to an unimplemented transport.

### 17.6 Live transfer card

The active card should prioritize:
- a clear file or bundle name and recipient/sender;
- actual transferred amount and total size, e.g. “240 MB of 1.2 GB”;
- a readable progress bar driven by actual bytes;
- speed only when measured over a useful sample window;
- remaining time only when stable enough to be meaningful;
- Pause / Continue only when the current route supports safe pause and resume;
- Stop or Cancel with a confirmation when stopping would discard recoverable work;
- a secondary “Details” area for per-file progress, not technical protocol fields.

Use motion as feedback, not decoration: a subtle moving gold data cue follows real progress. If progress has not advanced, the animation must not pretend that data is moving.

For multiple files, show overall bundle progress and expandable per-file rows. For group sends, show one independent row per recipient and a truthful aggregate such as “Saved on 2 of 3 phones”.

### 17.7 Completion and interruption states

- Verified success: “Everything arrived safely” only after the receiver's verified receipt is confirmed.
- Sender finished but acknowledgement missing: say “Sent — checking that it was saved” or the truthful equivalent; do not claim saved.
- User pause: “Sending paused. Your progress is safe.” Continue is the primary action.
- Connection lost: “Connection lost. Your files are safe here. Reconnect to continue.” Only say this if durable source and checkpoint are actually preserved.
- Not sent: “Not sent. Check the connection and try again.” Keep the item and recipient visible.
- Partial group result: clearly identify which phones saved the files and which did not. Never collapse partial success into a green all-done state.
- Corrupt or mismatched content: “We couldn't verify this file, so it wasn't saved.” Do not publish it to Received files.
- Storage full: explain that the phone needs more free space and retain a retryable source when the implementation can safely do so.
- Missing source permission: ask the user to choose the file again; never silently substitute another file with the same name.

### 17.8 Recent transfers and received files

- Recent transfers is a history of activity, not a second file browser.
- Each row shows direction, person, date/time, item count or filename, and a simple state: Sending, Receiving, Paused, Saved, Not sent or Needs attention.
- Tapping a row opens details and available safe actions. Retry is offered only when the original source and recipient binding remain valid.
- Received files is the place to browse actual saved content. It has the same friendly categories as selection, plus search and sorting.
- Clearing history removes history records only. It must never delete received files.
- Deleting a received file is a separate explicit action with the filename shown in the confirmation.
- Avoid duplicating the phone's whole storage tree. Show only files NeaRer has actually received or that the user explicitly selected through Android's file picker.

## 18. Visual polish and accessibility acceptance

### Layout and components

- Use a consistent spacing scale, corner radius family, icon size family and card elevation. Avoid mixing unrelated card styles.
- Keep important actions reachable on smaller Android phones and with larger system font sizes.
- Use responsive grids that fall back cleanly to fewer columns on narrow screens.
- Use stable skeletons or short loading labels; never leave a blank panel while catalog or history loads.
- Keep selected, pressed, disabled, focused, loading, empty and error states designed for every interactive component.
- Use thumbnails with rounded corners and a quiet neutral backing. Preserve recognizable app icons and avoid stretching image previews.
- Avoid excessive gradients, glass effects, glow, particle clouds and decorative borders. The premium feel comes from hierarchy, spacing, restrained gold and excellent feedback.

### Accessibility and motion

- Every icon-only control has a spoken label and useful content description.
- Maintain readable contrast for muted text, selected chips, progress bars and disabled actions.
- Respect Android font scaling and animator duration scale.
- Reduced-motion mode uses static radar rings and direct state changes; no essential information depends on animation.
- Progress is communicated with text as well as colour or motion.
- Touch targets should be comfortably large and spaced to avoid accidental selection or cancellation.

### Language standard

Use one short sentence per instruction. Explain what will happen before a permission, connection, receive or delete action. Avoid terms such as endpoint, handshake, checksum, archive extraction, socket, manifest and peer in the customer interface.

Approved examples:
- “Choose what you want to send.”
- “Your files are ready.”
- “Find nearby phones.”
- “Waiting for the other phone to accept.”
- “Sending your files…”
- “Sending paused. Your progress is safe.”
- “Saved on this phone.”
- “Not sent. Try again when the phones are connected.”
- “We couldn't check this file, so we didn't save it.”

## 19. Design completion checklist

The design is not complete until each of these has a defined screen, state, copy and interaction:

- [ ] Share home: first visit, normal return, empty history, active transfer and partial group result.
- [ ] File Centre: all six categories, search, sort, grid/list, permission denied, empty category, loading and invalid source.
- [ ] Send basket: add, remove, clear, preserve across navigation, unknown size and lost provider permission.
- [ ] Review: single file, multi-file, folder, app package and large bundle.
- [ ] Nearby: idle, searching, found, no devices, permission needed, connecting, approval pending, connected and disconnected.
- [ ] Receive: ready, incoming request, accept, decline, receiving, checking, saved, failed and low storage.
- [ ] Transfer: active, paused, continued, stopped, interrupted, recovered, retryable, not retryable and verified complete.
- [ ] History: all, sent, received, paused, not sent, details, clear history and empty history.
- [ ] Received files: category browsing, search, sort, open, share, delete confirmation and unavailable file.
- [ ] Group: recipient selection, independent approvals, progress, decline, disconnect, partial success and all saved.
- [ ] Computer: start, QR/local address, approve, connected, download, stop, expire and security explanation.
- [ ] Chat handoff: open picker from a conversation, select, preview, return to the same conversation and send through the shared transfer system.
- [ ] Accessibility: large text, screen reader labels, contrast, reduced motion and small-screen layout.
- [ ] Trust: unknown sender, blocked sender, identity mismatch, expired approval and duplicate completion receipt.

A checkbox is not complete merely because a screen exists. The relevant UI state must be wired to real app state, the action must work, and tests must cover the important transitions.

## 20. Design-versus-release status

This specification describes the intended product. The current implementation branch contains the premium Share home and File Centre refinements, animated discovery/progress, pause/continue wiring, multi-file/folder bundles, durable sender staging, verified receipts and initial group/computer routes.

Still separate from visual design completion:
- The exact current branch must be synchronized with the latest main before integration.
- Receive library/history presentation and all failure/empty/accessibility states need a full screen-by-screen review in the actual app.
- Computer sharing remains a temporary local HTTP flow and is not end-to-end encrypted.
- Group sending is limited to already-connected, individually trusted phones.
- Physical-device tests remain necessary for radio behaviour, process death, large transfers, low storage, background restrictions and multi-phone acceptance.
- No fixed speed or “faster than Xender” claim is approved without controlled tests on real devices.

The next design pass should close the checklist above in the actual Compose screens, not merely mark this document complete.


## 21. Receive destination — dedicated visual design

The Receive experience must be designed as its own destination, not as a side effect of opening Nearby discovery. This section defines the UI only; it does not claim that navigation or transfer behaviour has been implemented.

### 21.1 Receive landing screen

- Header: back navigation, title “Receive files”, and a small shield/lock visual with the caption “You choose what gets saved”.
- Main hero: a calm, softly illuminated receiving illustration with a central phone silhouette and a subtle gold receiving halo. Do not animate a fake incoming transfer.
- Main instruction: “Ready when someone sends you files.”
- Supporting line: “Keep NeaRer open while you receive. You can accept or decline every request.”
- A simple status pill reflects only the real state: “Ready”, “Waiting for a request”, “Request received”, “Receiving” or “Needs attention”.
- A small “How receiving works” expandable card uses three short steps: someone chooses your phone; you review the files; you accept before anything is saved.
- Recent received items appear below as a compact preview, with a clear “Received files” route only when that destination is available.
- Do not show a QR code on the normal phone-to-phone receive screen. QR remains a separate computer-sharing route.

### 21.2 Incoming request sheet

Use a prominent bottom sheet with a dimmed but still recognizable Receive screen behind it. The sheet must feel important without resembling a system error.

Visual order:
1. Small incoming arrow and the title “Someone wants to send you files”.
2. Sender display name and a small nearby-device illustration. Only show a trusted identity when the transport has authenticated it; otherwise use the honest unverified/unknown label.
3. Bundle summary: item count, total size and readable file names.
4. File rows with file-type icon or thumbnail, filename and size. Long names wrap or truncate without pushing the action buttons off-screen.
5. A short safety note for installable apps or unfamiliar file types when relevant.
6. Two full-width actions: “Accept files” in gold and “Decline” in a quieter but clearly visible outlined/secondary style.
7. No preselected acceptance, no hidden decline action and no auto-save.

The sheet must handle one file, many files, folders, unknown file size, a sender that disconnects, an expired request and a duplicate request. When the sender disconnects, replace the actions with a plain explanation and a close action; do not leave a dead Accept button.

### 21.3 Receiving progress screen

- The title identifies the sender: “Receiving from [name]”.
- A compact bundle preview shows the current file and total item count.
- A large progress ring or horizontal progress bar is paired with explicit text such as “240 MB of 1.2 GB”.
- Per-file progress is available in an expandable list.
- Use “Receiving”, “Checking files” and “Saving” as distinct truthful stages.
- Do not display a made-up speed or remaining time. Show those only if supplied by reliable measurements.
- If the receiver cannot pause the current transport, do not render a Pause button. Do not make a decorative button look interactive.
- A close/back action must explain whether leaving the screen affects the current receive session.
- When the transfer is idle, no moving data particles should be shown.

### 21.4 Receive completion

Success is a quiet, satisfying confirmation:
- A restrained gold-to-mint success mark.
- Heading: “Your files are here”.
- Supporting line: “NeaRer checked the files and saved them on this phone.” Only use this wording after successful verification and save.
- Summary of the number of items saved and total size.
- Main action “View received files”.
- Secondary action “Done”.
- If only some items saved, say “Some files were saved” and list the ones that need attention. Never show an all-green success screen for partial success.
- If receipt acknowledgement is not available, use a truthful intermediate status rather than claiming that the sender knows the files arrived.

## 22. Received Files — library design

Received Files is a focused collection of content actually received by NeaRer. It is not a duplicate of the phone's entire storage browser.

### 22.1 Library home

- Title: “Received files”.
- Subtitle: “Everything people have sent to this phone.”
- Summary strip: number of received items and total storage used only when those values are available and accurate.
- Search field: “Search received files”.
- Category shortcuts: Photos, Videos, Music, Apps, Documents and Other.
- Filter chips: All, Recent, Large files and Favourites only when those filters are backed by real metadata.
- Grid/list switch is visually clear and retains the user's choice.
- Each item card shows a real thumbnail or a consistent file-type icon, filename, size and received date.
- App packages use an app icon where available and a clear “App file” label. Do not imply an app is installed.
- Empty state: “Nothing received yet” with the friendly explanation “When someone sends you a file, it will appear here.”
- Search empty state: “No files match that search. Try another name.”
- Storage or permission issue state: explain what the user can do without implying the file was deleted.

### 22.2 File detail view

- A large preview or type icon, filename, file type, size and received date.
- A simple source line: “Received from [sender]” only if sender information is available and safe to display.
- Main action “Open”.
- Secondary action “Share”.
- Destructive action “Delete from this phone” separated visually from normal actions.
- If Android has no app that can open the file, say “No app on this phone can open this file yet” and retain Share/Delete where valid.
- If a received file is missing from storage, show “This file is no longer on your phone” and remove stale preview affordances.

### 22.3 Delete and history separation

- Deleting a file is a deliberate, file-specific action. Confirmation includes the exact filename.
- The copy must say “This removes the file from this phone” rather than “Clear”.
- Clearing transfer history must never delete the received file.
- Removing a history entry must never silently delete its associated content.
- Never imply a remote sender's original file is deleted when the receiver deletes their local copy.

## 23. Transfer history — visual system

History should make it easy to answer three questions: what happened, who was involved and what can I do now?

### 23.1 History list

- Screen title: “Transfer history”.
- Top filters: All, Sent, Received and Needs attention.
- Each row includes a direction icon, filename or bundle name, sender/recipient when known, date/time, and one clear state label.
- States have both colour and words: Sending, Receiving, Paused, Saved, Not sent, Partly saved and Needs attention.
- Avoid relying on red/green alone. Use icons and text labels.
- Group transfers show a recipient summary such as “Saved on 2 of 3 phones” only when confirmed.
- Empty history: “Your sharing history will appear here.”
- Search is optional until it can search the actual history data.

### 23.2 History detail

- Show the exact transfer summary and timeline: prepared, accepted, transfer started, verification and save acknowledgement, but only for events actually recorded.
- For sent files, distinguish “Sent” from “Saved on their phone”.
- For received files, distinguish “Received” from “Verified and saved”.
- Retry appears only when the source file and destination are still valid.
- “View file” appears only if the saved file still exists.
- “Remove from history” changes the history record only.
- Error details use everyday language, with technical details hidden behind an optional “More details” affordance.

## 24. Share design language — component and motion tokens

### Colour roles

- Midnight navy: primary hero and high-emphasis surfaces.
- Deep panel navy: cards and grouped content.
- Warm gold: primary action, selected state and important progress.
- Soft mint: completed/verified state only.
- Cool white: primary text.
- Muted blue-grey: supporting text, never for essential instructions when contrast is insufficient.
- Error colour: reserved for a real error, paired with an explicit message and icon.

### Shape and spacing

- Main hero corners: 24–28 dp.
- Primary action cards: 20–22 dp.
- Standard content cards: 16–20 dp.
- Small chips and controls: 11–14 dp.
- Use a consistent 4 dp spacing rhythm; prefer 8, 12, 16 and 24 dp gaps.
- Keep important buttons at least 48 dp high and avoid tiny text for key actions.

### Typography

- Use the existing app sans-serif typography, familiar Android/Roboto-like proportions.
- Hero title: bold and short, with a maximum of two lines.
- Section title: strong but smaller than the hero.
- File names: medium weight and easy to scan.
- Supporting instructions: natural language, short sentences and readable line height.
- Avoid all-caps for long customer-facing labels; reserve it for tiny section eyebrows only.

### Motion rules

- Radar motion runs only while actual discovery is active.
- Data-flow animation runs only while bytes are actually progressing.
- A pause freezes progress motion. A disconnected state does not keep animating as if connected.
- Success motion is short, restrained and never blocks the next action.
- Respect Android's reduced-motion/animator settings.
- Never use motion to imply that a request was accepted, a device was found, or a file was saved when the underlying state does not confirm it.

### Design-only implementation boundary

This batch is visual design work: hierarchy, typography, card treatments, labels, empty-state direction and interaction presentation. It must not be described as completing transport logic, identity security, persistence, permissions, navigation wiring, test coverage or physical-device validation. Those are separate engineering/release tasks.


## 25. The complete send journey — one calm, guided path

The sender should always understand what happens next. Keep the journey in this order:

1. **Choose files** — the File Centre opens in the category the user selected. Keep the send basket visible and persistent.
2. **Review your selection** — show file names, type, individual size where available, total size, and a clear remove action. Explain that the original files are not changed.
3. **Choose who receives it** — nearby phones are the easiest route. Group sharing is a deliberate secondary choice. Computer sharing stays in its own clearly labelled route.
4. **Wait for the other person** — show the selected recipient's name and a simple waiting state. Never show a progress bar before the recipient accepts.
5. **Confirm the share** — the sender sees the recipient and file summary. The receiver sees who is sending, what is being offered and the total size before accepting.
6. **Send** — show real progress, not decorative motion. For multiple files, show the current file and the overall batch state.
7. **Finish clearly** — distinguish “Saved on their phone” from “Sent” or “Request delivered”. A completion screen must be backed by a verified receipt.
8. **Next step** — offer “Send more”, “View received files” or “Back to Share”, according to the direction of the transfer.

The primary action should be one clear button at each stage. Do not place several equally bright buttons side by side. Back navigation should preserve a valid selection, but a cancelled or expired session must be described honestly.

## 26. Nearby discovery — visual states and trust

Design the nearby panel as a friendly invitation, not a technical scanner.

- **Ready:** quiet radar illustration, “Ready to find nearby phones”, and one obvious “Find nearby phones” action.
- **Looking:** soft expanding rings and a short line: “Looking for phones nearby…”. Animate only while discovery is genuinely active.
- **Found:** each phone appears as a distinct rounded row with a readable device name, a simple device symbol and a “Connect” action. Avoid exposing raw endpoint IDs.
- **Connecting:** keep the chosen phone visible and say “Connecting to [device]…”. Do not imply that the other person has accepted a file offer.
- **Connected:** show a restrained mint status and “Ready to share”. Do not use a green success treatment for a connection that is only tentative.
- **Nothing found:** “No phones found yet” with practical hints: keep both phones nearby, keep NeaRer open, and try again.
- **Connection lost:** freeze the discovery/transfer illusion and explain that the phone is no longer connected. Offer a genuine retry action only where the existing state owner supports it.
- **Permission needed:** name the permission in ordinary words, explain why it is needed, and offer the Android permission action. Never disguise a permission block as an empty nearby list.

A nearby phone is not automatically trusted. Keep the sender/receiver confirmation step visible and separate from discovery.

## 27. Group sharing — one person at a time, one clear overview

The group experience has two levels:

**Before sending**
- Show a heading such as “Share with a group” and explain that each person can accept or decline.
- List connected people with readable names, selection controls and a visible selected count.
- Keep “Choose files” disabled until at least one person is selected.
- Before starting, show the final recipient list and the file summary. Let the sender remove a person from the list.

**During sending**
- Give each person an individual card with their name, current state, progress and relevant action.
- Use distinct plain-language states: “Waiting for them”, “Declined”, “Connecting”, “Sending”, “Paused”, “Saved” and “Not sent”.
- One person's failure must not make the whole group look failed. One person's success must not imply that everyone received the files.
- Keep a compact group summary above the individual rows: for example, “2 of 3 people saved the files” only when those results are confirmed.
- Never make the user guess which recipient a Pause, Continue or Retry action affects.

**After sending**
- Present a per-person result list and an honest overall summary.
- A declined or disconnected person remains visibly separate from recipients whose files were saved.
- Offer a retry only for recipients and transfer states that the existing implementation can safely retry.

## 28. Phone-to-computer — a guided, security-conscious presentation

Keep this as a separate route within Share, not a competing home-screen action.

The screen should teach the user in two numbered steps:

1. **Connect the computer:** show the temporary Wi-Fi name, password when present, and a large scannable Wi-Fi code. Include a manual fallback.
2. **Open the share page:** show the local web address as readable text and a separate large page code. Explain that the computer must be able to reach the phone over the temporary Wi-Fi or supported local network.

Before opening access, show which files are being shared and how many. While the session is active, keep a prominent “Stop sharing” action and a clear active-session indicator. After stopping, return to a calm closed state.

Security copy must be readable and visible before the user shares: people with the required network access and page address may be able to download the selected files. Do not call the route private, encrypted, authenticated or secure unless the actual implementation has been reviewed and proves those properties. QR codes are a convenience, not a security boundary. Never imply that the computer route works over the public internet.

## 29. Empty, loading, blocked and recovery states — final screen coverage

Every Share destination needs a designed state for each condition that can occur:

| Area | Empty / first use | Loading / waiting | Problem / recovery |
|---|---|---|---|
| File Centre | No matching files; explain how to add or locate files | “Looking through selected files…” only while loading | Permission or storage issue with a clear Android/settings route |
| Nearby | No phones found with practical hints | Discovery indicator tied to real discovery | Connection lost, permission blocked, retry only when supported |
| Send basket | “No files chosen yet” and a route back to categories | Preparing selected files | Missing or moved source file; ask the user to choose it again |
| Recipient approval | Explain that no request has arrived yet | Waiting for the other person | Declined, expired or cancelled request shown distinctly |
| Transfer | No active transfer | Actual measured progress | Paused, interrupted, failed or verification issue with honest next steps |
| Group share | No recipients selected | Separate waiting/progress per person | One recipient failing must not hide other outcomes |
| Computer share | No active computer session | Creating/opening a session only while that is true | Session stopped, expired, unsupported Wi-Fi or permission issue |
| Received Files | “Files you receive will appear here” | Reading the local received-file list | File missing, unavailable or unable to open; preserve delete vs history distinctions |
| History | “Your recent shares will appear here” | Loading saved local history | History unavailable is not the same as no history |

### Final visual quality gate

- Every important action is easy to tap and has a clear verb.
- Every screen has one obvious heading and one obvious next action.
- Selected, disabled, waiting, active, paused, complete and failed states are visually distinct.
- Text remains readable on smaller Android phones and does not depend on colour alone.
- Gold is reserved for primary actions and meaningful emphasis; mint is reserved for confirmed positive states.
- Empty states teach the next step instead of showing a blank panel.
- Motion stops or becomes still when the related activity stops.
- No screen promises a capability that its underlying state does not confirm.

This is a design specification and presentation pass. It does not certify transport security, cross-device compatibility, QR/session behaviour, file persistence, permissions, or release readiness.


## 30. Receive landing — final screen composition

Build the screen from top to bottom in this order:

1. **Top bar:** back action, “Receive files”, and a compact “How it works” help action.
2. **Welcome panel:** a simple receiving illustration, “Ready to receive?”, and one sentence explaining that the user decides what gets saved.
3. **Current state:** one large, readable state label. Only one state is primary at a time:
   - Ready: “Ready when you are”.
   - Waiting: “Waiting for someone to send a request”.
   - Request: “Review this request”.
   - Receiving: “Receiving [file name]”.
   - Checking: “Checking your file”.
   - Finished: “File saved on this phone”.
   - Attention: “We need your attention”.
4. **Safety reminder:** “You can say no. Nothing is saved until you accept.”
5. **Recent activity:** at most a few recent received items, with a separate link to the full Received Files library.
6. **Help footer:** short, collapsible help for keeping both phones nearby and keeping NeaRer open when the current route requires it.

Do not display a permanent scanning radar when Receive is idle. A quiet still illustration is more honest and less tiring.

## 31. Incoming request — approval and decline details

The request must be understandable in a quick glance.

**Request card hierarchy**
- Friendly title: “Someone wants to share with you”.
- Sender: readable display name; if unavailable, say “Nearby phone” rather than exposing an internal identifier.
- File list: names and file types, with a clear count for multi-file offers.
- Total size: formatted in familiar units.
- Safety note: “NeaRer checks files before saving them.”
- Two clear actions: “Accept” and “Decline”.

**After the decision**
- While accepting: disable repeat taps and show “Accepting request…”.
- If acceptance succeeds: “You accepted. Getting the transfer ready…”.
- If the decision cannot be sent: keep the failure distinct from a decline and explain that the sender may need to try again.
- If declined: “You declined this request. Nothing was saved.”
- If the request expires or the sender cancels: explain that the request is no longer available.
- If another request arrives while one is open, never silently replace the first request.

Do not show an install action inside a generic file request. App installation is a separate, explicit Android review step after the app package has been received and checked.

## 32. Received Files — finished library and item details

**Library top area**
- Title and a short description: “Files people have sent to this phone”.
- Search field with a clear empty-search result.
- Category filters: All, Photos, Videos, Music, Apps and Documents; show a category only when the data model can identify it reliably.
- Sort control: Newest first, Oldest first, Name and Size only when each sort is actually supported.
- A compact storage summary only when the app has accurate values.

**File cards**
- Thumbnail for a real image/video preview, otherwise a consistent type icon.
- Full readable filename, size and received date.
- Small sender label only when a reliable sender name was saved.
- One clear tap target to open the item detail. Avoid tiny secondary icon clusters.

**Item detail**
- Large preview or file-type illustration.
- Filename, type, size and received date.
- Sender attribution only when known.
- Main action: “Open file”.
- Secondary actions: “Share a copy” and “Save to Downloads” only when those operations are supported.
- Destructive action: “Delete from this phone”, visually separated from normal actions.
- If Android cannot open the type, explain that another app may be needed; do not call the file damaged unless verification actually failed.

**Empty and unavailable**
- Empty: “Nothing received yet” and “Files people send you will appear here.”
- No search match: “No files match that search.”
- Missing file: “This file is no longer on your phone.”
- Cannot open: “We couldn't open this file. It may need another app.”
- Storage failure: “We couldn't save this file. Free up some space and ask the sender to try again.” Use only when low storage is the confirmed cause.

## 33. Transfer history — clear outcomes, not a second file browser

**History overview**
- Title: “Sharing history”.
- Filters: All, Sent, Received and Needs attention.
- A compact date grouping such as Today, Yesterday and Earlier.
- Each row shows direction, filename or bundle label, other person when known, date/time and one plain-language outcome.
- Keep history rows compact and scannable. The actual received-file library remains the place to browse content.

**Outcome language**
- “Saved on their phone” only when the sender has a verified completion receipt.
- “Saved on this phone” only after the receiver has saved and verified the file.
- “Waiting for approval” while a request is pending.
- “Paused” when the transfer is genuinely paused.
- “Not sent” when it failed before successful completion.
- “Stopped” when the user cancelled.
- “Needs attention” when the app cannot determine a safe final outcome.

**History detail**
- Direction and other person, when known.
- File names and sizes.
- Start date/time and completion date/time when available.
- Final outcome and a short explanation.
- A route to open the local received file only if it still exists.
- “Remove from history” is separate from “Delete file from this phone”.

**Clear history confirmation**
- Title: “Clear sharing history?”
- Explain: “This removes the activity list only. Files already received stay on your phone.”
- Actions: “Keep history” and “Clear history”.
- Never place a destructive history action beside the normal Open or Share action.

## 34. Final Share design audit — screen-by-screen acceptance list

Use this as the final review checklist. A check is earned only after the screen is inspected in the actual app at phone size.

### Share home
- [ ] First visit explains Send and Receive without a long tutorial.
- [ ] Returning visit does not falsely show discovery as active.
- [ ] Active transfer is visible without overwhelming the home screen.
- [ ] Group progress keeps each recipient independent.
- [ ] Recent activity has a useful empty state and does not pretend to be a file library.
- [ ] Small-screen layout does not clip cards or force horizontal scrolling.

### File selection and send review
- [ ] All six categories have consistent icon, label and tap treatment.
- [ ] Search, sort, grid/list and empty results are clear.
- [ ] Selection count and total size are understandable.
- [ ] Removing one item is easy and does not accidentally clear the whole basket.
- [ ] Review shows the exact files and intended recipient before sending.
- [ ] Missing or moved files have a recovery explanation.

### Nearby and connection
- [ ] Ready, looking, found, connecting, connected, empty, blocked and lost states are distinct.
- [ ] No motion implies discovery or connection when inactive.
- [ ] Device names are readable and internal IDs are not exposed.
- [ ] Connection is not confused with consent to receive files.

### Send and receive
- [ ] Sender and receiver see a clear summary before transfer begins.
- [ ] Accept and Decline are equally understandable.
- [ ] Waiting for approval is not shown as transfer progress.
- [ ] Receiving, verifying, saved, paused, failed and stopped states are visually distinct.
- [ ] Completion wording matches the actual verified result.
- [ ] Low-storage, permission and source-file failures explain what to do next.

### Group sharing
- [ ] Recipient selection is clear and the selected count is visible.
- [ ] Each recipient has independent approval and result.
- [ ] One failed recipient does not mask successful recipients.
- [ ] Group summary counts only confirmed results.
- [ ] Pause, Continue and Retry clearly identify the affected person.

### Received Files and history
- [ ] Received Files shows only content actually received or explicitly selected by the user.
- [ ] Search, filters, sorting and empty results are designed.
- [ ] Item details distinguish open, share, save and delete.
- [ ] Missing content has no misleading preview/open affordance.
- [ ] History is activity, not a duplicate storage browser.
- [ ] Clearing history never implies that received files are deleted.

### Computer sharing
- [ ] The two QR codes have separate labels and purposes.
- [ ] Manual network and web-address fallback is readable.
- [ ] Access warning is visible before the user shares.
- [ ] Active session and Stop sharing are prominent.
- [ ] Stopped/expired session does not look active.

### Visual and accessibility
- [ ] Navy, gold, mint and error colours follow their documented roles.
- [ ] Text contrast is sufficient and state is never communicated by colour alone.
- [ ] Tap targets are comfortable on a small Android phone.
- [ ] Motion respects paused, stopped, failed and reduced-motion states.
- [ ] Copy uses everyday language and avoids raw technical terms.
- [ ] Back navigation and destructive confirmations are consistent.

### Evidence boundary
This checklist defines the design acceptance standard. It is not evidence that every destination is currently wired, rendered or tested. Actual-app screenshots, small-screen inspection, accessibility checks and device validation must be recorded separately before the Share design can be called visually signed off.
## 35. Latest presentation pass — received files and activity

The actual Share Hub and chat surfaces now have a further presentation pass:

- Share Hub's Recent sharing panel remains visible before the first transfer and explains, in plain language, where activity will appear. It does not fabricate a transfer row or imply that discovery is running.
- In an active direct conversation, received items are grouped under “Received files” with a clear “Saved on this phone” caption, readable file names, actual file sizes and an obvious open action. Audio items retain their existing inline player.
- Recent file activity is visually grouped into a quiet panel. Direction, file name, byte size, status and recorded time remain visible; completed/saved status uses the existing mint success colour while other states retain a neutral/gold treatment.
- These are compact in-context previews, not a claim that a dedicated full Received Files browser or full Transfer History destination has been implemented. The complete standalone library/history designs remain specified in sections 22–24 and require separate navigation/render review.
- No transfer, storage, discovery or history business logic was changed in this presentation pass.

### Evidence boundary after this pass

The two Compose files were updated on the Share design branch and their resulting source was fetched back for inspection. This confirms the source edits, not a successful Android build, screenshot review, accessibility audit or physical-phone visual sign-off. Share remains a draft PR and must not be described as merged to main or release-ready.
## 36. Live transfer cards — in-chat presentation

The in-chat send and receive states now use matching compact cards rather than loose progress text:

- A clear direction marker and plain-language heading distinguish sending from receiving.
- The file name is shown on incoming transfers, and the live percentage is displayed beside the heading.
- Progress bars are clamped to the 0–100% display range so unexpected values cannot visually overrun the track.
- Current and average transfer rates remain available as supporting detail; peak rate remains visible for outgoing transfers.
- Pause/Continue and Cancel remain grouped with the outgoing transfer they affect. Paused copy stays explicit.
- Incoming and outgoing cards use the existing NeaRer panel, mint and gold palette.

This is a presentation-only change. It does not change transport progress, transfer persistence, pause/resume behavior, cancellation semantics or completion verification. The displayed percentage is the current progress value supplied by the existing transfer state; it is not an independent verification of saved receipt.
## 37. Share Hub activity direction

Recent activity now retains the record direction in its display text. Sent and received entries use distinct directional marks and the existing gold/mint colour roles, so a user can tell which way a file moved without opening chat. The activity remains a compact preview of the latest records, not a full history browser.


## 38. Dedicated Received Files destination

The Share Hub now links to a dedicated Received Files screen backed by the current on-device received-file list. Each row shows the received display name, current local file size when available, and an Open action. The Open action is disabled when the referenced file no longer exists; the screen does not describe a missing file as ready or saved. The empty state explains that only files actually received and listed on this phone appear here. This screen is a presentation of the existing received-file catalogue, not a new storage or receipt-verification mechanism.

## 39. Dedicated Transfer History destination

The Share Hub now links to a full Transfer History destination backed by the existing unified transfer-history entries. The screen distinguishes sent and received entries, presents the file summary and recorded outcome, and has a friendly empty state. It does not invent timestamps, recipient names, delivery confirmations, or transfer states that are absent from the existing history data. Android Back and the in-screen back action return to the Share Hub.

## 40. Current implementation and validation boundary

The Received Files and Transfer History destinations are now wired into Share navigation and use existing app state. The Share Hub exposes both destinations and the received-file count. This is a UI/navigation integration only: no transport protocol, transfer persistence, or receipt semantics were changed. CI must complete against the latest commit before build validation can be claimed. Visual inspection on a physical Android phone, narrow-screen review, accessibility review, and real transfer testing remain separate release checks.


## 41. Received Files and History usability pass

The Received Files destination now supports filename search, reports how many results match, and distinguishes an empty library from a search with no matches. File actions remain disabled when the underlying local file is missing. The screen receives a fresh snapshot of the received-file list so changes in the app's state can be reflected in the search results.

The Transfer History destination now uses structured display records rather than parsing a preformatted text string. Each record shows its normalized sent/received direction, file name, size, recorded outcome, source (Nearby or Fast Share), and recorded date/time. Search can filter by file name, direction, or source, and summary counts show sent versus received records.

## 42. History direction correction

The unified history adapter now keeps Fast Share's direction in the direction field and labels its source separately as Fast Share. This corrects the earlier reversed mapping that could make the UI display an incoming Fast Share record as sent. Direction normalization recognizes the app's recorded incoming/received values; any unknown direction currently falls back to Sent, so future new direction labels must be added to the normalization mapping before release. The history display does not alter transfer records or claim delivery beyond their recorded result.


## 43. Transfer History quick filters and outcome hierarchy

The Transfer History screen now offers one-tap All, Sent and Received filters in addition to its filename/source search. The visible record count reflects both controls. Recorded outcomes that explicitly contain saved, complete or success receive the mint positive-state treatment; other outcomes remain neutral rather than being presented as successful. The filter does not change or delete transfer records.



## 44. Current Share implementation audit — 7 December 2026

This section updates the dated 4 December branch sweep above. Sections 12 and 13 remain useful as historical records, but some of their “not on main” statements were superseded by later integration.

### Foundations now present on main

PR #502 was merged after the earlier audit. The current main tree now contains:
- `OutgoingHyperTransferStore.kt` and its JVM tests for durable outgoing-transfer records.
- `VerifiedTransferReceiptStore.kt` and its tests for verified completion receipts.
- `TransferBundleArchive.kt` and its archive/manifest tests.
- `FileCentreIndexCache.kt`.
- The existing Nearby transport's `TransferSpeedMeter` integration and measured progress snapshots.

Do not re-merge PR #250 or old branches wholesale to retrieve those files. Review any remaining PR #250 commits individually against current main; only genuinely missing, safe changes may be reapplied.

### Older branches reviewed against current main

- `feature/instant-share-index-latest-main`: its `FileCentreIndexCache.kt` is byte-for-byte the same as current main. Its older File Centre UI is superseded by the current main implementation.
- `feature/file-centre-bulk-selection` and `feature/file-centre-selection-polish`: both are far behind and their older File Centre code lacks current main's broader category model, persisted send basket, contact handling and approved-folder access. Do not merge.
- `feature/live-transfer-speed-telemetry`: its older speed-meter algorithm is superseded by the bounded rolling-window implementation on main. Current MainActivity already receives measured speed snapshots and formats current rate/peak/ETA when enough samples exist. Do not cherry-pick the older implementation.
- `feat/fast-share-retry-guidance`: its controller shape is older than the current Fast Share controller and conflicts with later browser upload, history and active-transfer features. Do not merge it wholesale.

This is a focused comparison of the named candidates, not a claim that every historical Share branch has been fully audited.

### Current presentation batch

The current Share-only presentation work is isolated in draft PR #577:
- compact Share home with short plain-language labels;
- six compact file-category tiles with consistent lightweight line icons;
- recent transfers, received files and history shortcuts combined into one activity panel;
- advanced folder, computer, app and NeaRer hand-off options grouped under one “More ways to share” disclosure;
- the expanded tools disclosure now presents a four-tile launcher and one focused detail panel at a time; a live nearby-search state drives the connection radar and short status label;
- group-share recipients now appear as a horizontal selectable phone strip instead of a long vertical device list; the send action shows the selected recipient count;
- expanded advanced options now open as a compact four-tile launcher (Phone folders, Computer, Share NeaRer, Share apps), with only the selected detail panel shown; active computer-sharing sessions remain visible;
- File Centre categories grouped into common and secondary sets, with sorting collapsed until requested;
- a compact file-selection header and persistent send basket, with a review step showing selected files and sizes before sending.

Only Share home and File Centre presentation are changed by the code batch. The existing transfer engine, trust flow, approval, resume, measured throughput, receipt verification, received-file storage and local history are reused rather than duplicated.

### Evidence and release boundary

PR #577 is draft and not merged. Exact-head validation must pass before merge. Its Android PR validation is limited to JVM tests, manifest validation and lint; no APK build is requested or permitted. The automated workflow's APK step is skipped for pull requests. Physical two-phone tests, narrow-screen visual review, accessibility review, reduced-motion review, and OEM Wi-Fi/hotspot compatibility checks remain outstanding. No transfer-speed benchmark or physical-device success is claimed.



## 45. Discovered nearby peers in Share — 7 December 2026

The Share home now receives the existing app-wide discovery map from MainActivity. It shows a compact list of discovered, not-yet-connected NeaRer endpoints, with a direct Connect action. The list is derived from live discovery callbacks and the transport's replayed discovered-peer snapshot; it does not fabricate devices or treat discovery as an authenticated connection.

Selecting Connect calls the existing NearbyConnectionsTransport request path. First-time pairing still uses the existing authentication-code comparison and user approval flow. Previously trusted peers continue to use the existing trusted-key reconnect policy. Connected peers are excluded from the discovered-only list and remain available through the existing connected-recipient controls.

This is a Share presentation and entry-point enhancement only: it does not create another discovery scanner, connection engine, identity store, or transfer protocol. Discovered peers appear in a compact horizontal strip that can be swiped when several phones are nearby. The Share screen invokes the Activity-owned connection callback, so it does not access or own the Android transport service. The connected-recipient strip is available for one or more phones: a single connected phone is preselected for a quicker hand-off, while multi-phone selection offers Select all / Clear and a live selected-recipient count before the user chooses files. Exact-head Android/JVM validation remains pending; no APK build or physical two-phone validation is claimed.


## 46. Compact discovery and send-basket presentation — 7 December 2026

The Share presentation now treats nearby discovery as a truthful, always-visible status rather than a decorative green indicator:
- The status dot and label use the same state colour: mint for connected, gold for active discovery, muted for paused discovery.
- The nearby-phone area remains visible even when no peers have appeared. It explains whether NeaRer is searching or search is paused without inventing devices.
- Discovered peers appear as a horizontal strip of compact connect cards rather than a tall list. Each card still invokes the existing authenticated Nearby connection request; discovery alone is never presented as a trusted connection.
- The persistent File Centre send basket is now compact by default. Its summary keeps the selected count and known total size visible; the user can expand item chips to inspect/remove individual entries, clear the basket, or open the exact-file review dialog.
- Basket contents remain persisted using the existing local preference store. The review dialog remains the final point where file names and sizes are checked before the existing preparation/send flow runs.

These are presentation changes only. They do not create a second discovery service, change identity/trust policy, alter transport, claim transfer completion, or remove the existing file review and integrity controls. Exact-head CI and visual/device review remain required.


## 47. Multi-phone progress and transfer-state clarity — 7 December 2026

- The Share home and File Centre now summarize multi-phone transfer progress first, showing how many recipients have saved their files and whether any need attention.
- Long group-transfer lists are collapsed to the first two recipients by default, with an explicit expand/collapse control for the full recipient list. This prevents group transfers from pushing the primary Share actions far down the screen.
- The shared transfer-progress card now distinguishes a paused transfer from an active send/receive and labels a saved transfer as complete.
- Completion copy is direction-aware: an incoming transfer says the files are saved on this phone; an outgoing transfer says they are saved on the other phone. This removes the previous ambiguous/wrong destination wording.
- Connection interruption, failure and stopped states receive plain-language explanations rather than exposing raw transport status strings.
- These are presentation and wording improvements over the existing transfer state. They do not claim that a transfer succeeded unless the underlying status reports it as saved, and they do not alter transport or recovery logic.


## 48. First-class Receive workspace — 7 December 2026

The Receive action now stays inside the Share destination instead of sending the user away to the separate Nearby page. It opens a focused receive workspace with:
- an honest live discovery/connection state and a radar that reflects the Activity-owned search state;
- a real “Find nearby phones” action when discovery is paused, wired to the existing Nearby search callback rather than a second scanner;
- connected-phone status and a direct connect action for discovered, not-yet-connected NeaRer peers;
- an incoming-transfer progress panel when an incoming file is actually active;
- a shortcut to the existing received-files library, showing the locally saved item count.

Connection approval remains global so a first-time request is not missed while the user is in Share. The workspace does not duplicate or bypass the authentication-code check, trust policy, transfer queue, receipt verification or received-file storage. It does not pretend a transfer is active while there is no incoming transfer. The legacy Nearby page remains available for its broader connection diagnostics and settings.

Validation boundary: this UI batch is committed to the draft Share PR. Exact-head Android/JVM checks and visual/device testing must complete before merge; no APK build is requested or permitted.


## 49. Additional Share branch sweep against current main — 7 December 2026

A second focused sweep checked the saved-file, contact-export, OpenSend and Fast Share branches against the current main. These comparisons are evidence for selective reuse only; they are not a claim that every historical branch has been reviewed.

### Received-file save and forward

- share/received-files-save-forward-v3: 1 commit ahead and 1,189 behind main.
- share/save-received-files-to-device-v2: 2 commits ahead and 1,190 behind.
- share/save-received-files-to-downloads-v2: 1 commit ahead and 1,190 behind.

The current main already contains the received-file forward action and the Android Downloads save implementation, wired into the app's received-file screen. The older branches contain earlier copies of the same MainActivity.kt implementation. Do not merge or cherry-pick these stale Activity snapshots.

### Contacts export

- feature/share-contacts-vcard is 6 commits ahead and 1,188 behind.
- VCardFormatPolicy.kt and VCardFormatPolicyTest.kt have the same Git blob IDs on the branch and current main.

The vCard formatting policy and tests are already integrated. No reapplication is needed.

### Local browser / hotspot sharing

- feature/share-nearer-app-bluetooth-hotspot is 48 commits ahead and 47 behind.
- integration/share-offline-hotspot-clean-mainline is 15 commits ahead and 43 behind.

Current main already contains the OpenSend hotspot, HTTP server, service client, address policy and associated tests. The branch's OpenSendHttpServer.kt and OpenSendHttpServerTest.kt blobs exactly match main; its older OpenSendHotspot.kt differs and should not be copied over the newer mainline version.

### Fast Share

- feature/fast-share-live-multi-transfer-progress is 21 commits ahead and 1,232 behind. Its FastShareTransferLedger.kt is byte-identical to main. Its older FastShareController.kt is materially shorter (629 lines versus 946 on main) and lacks current main's newer history-loading, upload-control and receive-side paths. Do not merge it wholesale.
- feature/fast-share-browser-upload is 3 commits ahead and 1,182 behind. Main already has FastShareUploadReceiver.kt, but its current API and implementation differ from the older branch. Do not transplant the old receiver without a current-main security and integration review.

**Outcome:** this sweep found no missing feature that should be copied wholesale into the current Share PR. The remaining task is to continue on the current Share branch, validate the latest head, and use physical devices for transport claims. Historical branches remain available as references, not merge candidates.

## 50. Receive workspace compact peer strips — 7 December 2026

The Receive workspace now keeps both connected and discovered phones in horizontal, swipeable strips rather than expanding into a tall vertical list as more phones appear. Each discovered phone retains its own Connect action and continues through the existing Activity-owned authenticated connection request. Connected peers remain visually distinct from discovered-only peers. The heading shows the current discovered-phone count. This is a presentation-only change: it does not alter discovery, trust, approval, transfer routing or received-file storage.

## 48. Receive discovery control — 8 December 2026

The Receive workspace now exposes an explicit discovery control while the user is on that screen:
- When the existing Nearby discovery state is active, the action is **Pause nearby search** and calls the app's existing discovery-stop operation.
- When discovery is paused, the action is **Find nearby phones** and calls the existing start operation.
- The state label and radar continue to reflect the actual discovery flags supplied by MainActivity; the button does not simulate a searching state.
- This is a user-controlled battery/privacy affordance for the Receive screen. It does not change transport selection, peer authentication, connection approval, incoming-offer approval, or file-save behavior.
- The control is presentation/orchestration only. It still needs exact-head Android validation and physical-device verification that pausing and restarting discovery behaves correctly across supported Android vendors.

- The received-files screen now supports type filters (All, Photos, Videos, Audio, Apps, Documents and Other files), search, and sorting by newest, name or largest.
- Each available file shows its real size and local modified date; missing files remain visibly unavailable and cannot be opened.
- Category matching is based on the local file extension and app-bundle marker. Unknown extensions remain visible under All rather than being misclassified.
- These controls reorganize the existing local received-file catalog only; they do not move, delete, rewrite or re-compress user files.


## Approved product correction — 12 December 2026

The latest user-approved Share brainstorm supersedes the older Send/Receive-first layout described above:

- Share is one continuous workspace, not two separate Send and Receive modes. Do not present Send and Receive as competing primary cards, tabs or screens.
- The user chooses files/categories and people from the same Share workspace. Incoming requests and receiving activity are handled in that same workspace; the receiver still explicitly approves each incoming transfer before bytes are accepted.
- Show one nearby-people surface containing both connected people and discovered-but-not-yet-connected phones. Do not duplicate the connection list in a second Receive screen.
- Discovery and connection are different: finding a phone may be automatic when the Share experience is active, but NeaRer must not silently trust or connect a new person. Keep the existing identity verification and user approval.
- Wi-Fi-first local sharing remains the goal. Bluetooth fallback is shown only when a supported, tested transfer route is actually available. No mobile data is needed for a supported local transfer.
- Keep one file catalogue and one persistent selection basket. The user should not need to choose a Send mode before selecting files.
- Keep the NeaRer APK invitation in Share > Apps / app-sharing area, not as another competing primary action.
- Preserve measured transfer progress, integrity checks, exact-peer recovery and truthful status. Do not display invented MB/s, ETA, completion or resume claims.
- This correction does not authorize a second transfer engine, automatic acceptance of incoming files, private app-data export, or a claim that Wi-Fi Direct TCP is already the production route.


## Share and app invitation placement — 12 December 2026

- Home contains the single compact NeaRer invitation card. It offers an invite/share link and routes users into Share for the installer; do not add another APK/link card elsewhere on Home or More.
- Share contains one Apps & NeaRer area. This is the only in-app location for sharing the installed NeaRer package and the official public download link.
- Do not repeat NeaRer APK buttons in a Share hero card, Fast Share, More, or a second app tile.
- Large-file Wi-Fi sharing is an advanced Share tool reachable from Share, not a separate More-directory destination. Its screen has one file-selection action; normal NeaRer-to-NeaRer transfers remain in the unified Share workspace.
- The regular file catalogue and send basket remain the default way to choose files. Do not add separate generic one-file and multi-file chooser buttons beside them.


- The advanced “Any phone” entry opens the large-file Wi-Fi tool inside the Share journey and provides a clear Back to Share route. It is not listed as a separate Home/More department.
- The large-file tool has one file picker. Nearby discovery, general file picking and NeaRer APK sharing stay in their proper Share areas rather than being repeated inside this tool.

## Actual app-file sharing to social apps and other phones — 12 December 2026

The Apps & NeaRer destination must support both an actual install file and the official download link. A link is an additional route, never a replacement for the app file.

- The installed NeaRer package is listed in Apps & NeaRer automatically when the destination opens. The owner can share its actual APK through Android's system Sharesheet, including WhatsApp and other compatible document-sharing targets, Bluetooth, and Quick Share.
- A single-file installed package is shared as an APK attachment (application/vnd.android.package-archive).
- An installed package made of a base APK plus split APKs is exported as one ZIP bundle containing every APK component and an installation note. It must not be mislabelled as a standalone APK. NeaRer-to-NeaRer transfer continues to use the verified .nearerapp archive and its package/signature validation flow.
- Other installed apps use the same two routes: select one or more apps, then share their APK attachment(s) or split-package ZIP bundle(s) through Android's Sharesheet. The existing File Centre app export remains the source of the split-package ZIP.
- Sharing sends installation files only. It never copies app accounts, chats, passwords, preferences, private databases, or cache.
- Android grants temporary read access to the selected sharing target. The receiving phone remains responsible for opening/reviewing the file and approving installation. WhatsApp and other third-party apps can impose their own attachment size/type limits; the app cannot override those restrictions.
- The official download-link action remains separate and visible beside the actual app-file action.
- Acceptance must verify that WhatsApp receives the APK/ZIP as an attachment (not a URL), Bluetooth/Quick Share can transfer it to another phone, the receiver can locate the file, and Android presents its expected installation flow. A split APK bundle additionally needs a compatible split-package installer or NeaRer receiver.
