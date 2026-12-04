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
