# Batch 5 — NeaRer Share reliability and experience

**Status:** Active implementation. Media catalog reliability, single-workspace Share, app attachment sharing, File Centre scan reporting, large-grid presentation, and bounded single-scroll browsing have merged. No APK built.

## Product goal

Make the existing Share department feel like one coherent, dependable Xender-level experience while retaining NeaRer's offline-first identity. Upgrade what is already in `main`; do not create a second Share department, file catalog, connection manager, identity store or transfer engine.

## Protected product decisions

- Share remains one of the four active destinations: Home, Chats, Share and Games.
- The app-wide Nearby connection and stable peer identity remain authoritative. Share may display discovery and connected states but must not create a second scanner or trust store.
- Nearby phone-to-phone sharing must work without mobile data or a hosted account.
- Preserve original files. No automatic recompression, resizing or transcoding.
- Receiver approval precedes payload transfer. Preserve the authenticated peer and first-contact approval flow.
- Reuse `SharedTransferGateway`, `NearbyConnectionsTransport`, HyperTransfer and existing integrity/resume receipts. Do not duplicate transport state or claim resume guarantees beyond the implemented lifecycle.
- Keep one clear Send/Receive experience. Do not add more top-level navigation or duplicate connection controls.
- Apps includes user-selected installable APK/split-APK artifacts only; private app data, accounts and settings are never exported. Installation remains a separate Android-approved action.
- No APK build unless the user explicitly requests one. Physical-device results must not be inferred from CI.

## Current-main inventory

The main branch already contains:
- `NeaRerShareHub` with Send/Receive workspaces, category entry points, nearby radar and discovered/connected peer strips.
- `FileCentreScreen` with MediaStore indexing, SAF document/folder selection, app catalog, favourites/recent, search/sort, multi-select and a persistent send basket.
- `FileCentreIndexCache` for metadata-only warm indexing.
- `SharedTransferGateway` and the existing Nearby/HyperTransfer sender/receiver implementation.
- OpenSend local hotspot/browser transfer, Fast Share local browser upload/download, received-file catalog, transfer history, group progress and integrity checks.
- A large set of focused JVM tests for transfer codecs, gates, resume policies, ledgers and stream handling.

Historical Share branches and PRs are not safe to merge wholesale: the Share blueprint documents that many are far behind main and that multiple old implementations are already present in newer form. Compare exact changed files and tests before selectively reusing anything.

## Batch 5 sequence

### 5.1 — Phone media catalog reliability (current PR scope)
- Use Android's merged external MediaStore volume on API 29+ so media on attached shared-storage volumes is included, while retaining the legacy external collection on API 26–28.
- Keep category-specific runtime permissions and Android 14 partial visual-media access.
- Add JVM/Robolectric coverage for the API-level collection selection.
- Preserve the existing cache, metadata-only behavior, SAF grants and user selection.

### 5.2 — File-grid and picker acceptance audit
- Trace the exact count-to-visible-item path and reproduce the reported case where the count appears but file tiles do not.
- Validate lazy-grid measurement/scroll ownership, category changes, partial media permission, empty/provider-error states and thumbnail decoding.
- Fix only a demonstrated rendering or state defect; do not replace the picker or add another catalog.
- Keep large catalogs bounded in memory and decode thumbnails off the main thread.

### 5.3 — One coordinated send/receive flow
- Keep the send basket across navigation and connection steps.
- Make review, recipient selection, approval and transfer progress a single understandable sequence.
- Keep Receive focused: discovered phone, incoming offer, accept/decline, measured progress, verified saved result.
- No bytes before recipient approval; no false connected, sent or completed labels.

### 5.4 — Speed and reliability
- Display current speed only from measured samples; estimate remaining time only after stable samples.
- Retain bounded concurrency, cancellation, safe names, file integrity and exact-peer resume checks.
- Test large files, interrupted streams, provider-backed URIs, storage exhaustion and low-memory behavior.
- Do not label a transport Fast Mode unless the selected route is actually active and tested. Any fast/normal choice must map to a real supported profile, not a cosmetic switch.

### 5.5 — Apps and NeaRer APK
- Verify installed-app discovery and base/split APK export for supported package layouts.
- Keep the NeaRer APK entry inside Share > Apps.
- Show package/version and split information before sending; never imply private app data is included.
- Receiver must approve and explicitly install through Android's package installer.

### 5.6 — Device acceptance
- Two physical Android phones: discover, authenticate, approve, send/receive photos, videos, audio, documents and APK bundles.
- Repeat with mobile data disabled.
- Verify interruption, retry, large files, low storage, screen lock/background and both Android 10/12-era and current Android behavior where available.
- Record actual device, Android version, network/radio state, file size, elapsed time and observed speed. Do not publish unmeasured performance claims.

## First implementation in this branch

`AndroidFileCatalog.mediaCollectionUri` now chooses:
- `MediaStore.VOLUME_EXTERNAL` collection URIs on API 29+, which Android documents as a merged read view across all attached external shared-storage volumes.
- Existing `EXTERNAL_CONTENT_URI` collections on API 26–28.

A focused Robolectric test covers all three media categories and both API paths. This does not yet prove the reported tile-rendering issue is fixed; that requires tracing the count and visible grid on the actual screen and physical-device validation.

## Merge gates

- Android source validation and relevant JVM tests pass on the exact PR head.
- Manifest validation passes; no new broad storage permissions are introduced.
- Existing Chat attachment and Nearby connection behavior remains unchanged.
- No duplicate scanner, file picker, identity store or transfer engine.
- No claim of physical performance, universal compatibility or guaranteed process-death resume without device evidence.
- No APK build unless explicitly requested.


## Additional verified app-package safeguard — 12 December 2026

The installed-app catalog previously filtered unreadable/missing split APK paths out of a package set. That could silently turn an incomplete split installation into a ZIP that looked ready to share but would not contain every required APK. The catalog now rejects the whole package entry when any split is missing or unreadable, and keeps the base APK first followed by all readable splits in their original order. A focused JVM policy test covers complete split sets, missing splits, single-APK packages, duplicate paths, and the cache-retention boundary. Old NeaRer-generated APK copies are now pruned after seven days when another package is prepared; recent share-sheet attachments are left available. This prevents incomplete exports and unbounded accumulation of old generated copies; it does not guarantee that every third-party social app accepts ZIP attachments or that every recipient has a compatible split-APK installer.


## HyperTransfer cancellation race safeguard — 12 December 2026

The Wi-Fi Direct TCP manager previously created its cancellation token only after a queued worker began executing. If a user cancelled while that worker was waiting in the executor queue, cancellation could remove the transfer state before a token existed; the worker could then proceed to consume approval and open a socket. Each transfer state now owns its cancellation token from creation. The worker checks cancellation before consuming approval, again before opening the link, before blocking in server accept, and immediately after socket attachment. This closes the queued-worker race and the server-publication race while preserving one-shot approval, peer binding, encrypted transfer, and integrity verification. Focused tests cover cancellation both before and after socket attachment. No transport profile or Fast/Normal UI control is introduced; that remains gated on real profile negotiation and device evidence.
