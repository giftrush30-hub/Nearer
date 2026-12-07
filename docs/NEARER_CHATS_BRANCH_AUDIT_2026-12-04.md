# NeaRer Chats — Off-main branch audit

Date: 2026-12-04
Repository: `giftrush30-hub/Nearer`
Comparison base: current `main` at `dd9addae505c2aed725e2f8f4b9905daccdf28f1`
Purpose: find useful Chats work outside main without reintroducing stale or duplicate code.

## Current integration position

- Functional Chats work is in PR #496, branch `feature/chats-inbox-redesign`.
- Current PR head: `210f1166c096f2e08bd8c5010346414b3d4020f7`; 109 commits ahead and 0 behind `main` at the latest comparison.
- PR #496 remains a draft and is not merged.
- The complete Chats design and screen blueprint are now in `main` through commit `dd9addae` (PR #501 design documentation). PR #494 was superseded.
- The exact-head Android, Library JVM, and Word workflows are running for the latest PR #496 head. Do not claim a pass until each relevant job completes.
- No physical-phone test or user-downloadable APK is claimed.

## Off-main branch findings

No branch in this review is safe to merge wholesale. The most relevant candidates were compared with current main and checked for overlap:

| Branch | Ahead / behind | Finding and decision |
|---|---:|---|
| `feature/chats-inbox-redesign` | 109 / 0 | Current functional Chats integration. Continue here; merge only after exact-head checks and review pass. |
| `feature/chats-forwarding-and-conversation-polish` | 21 / 8 | Contains older forwarding, search, mute, saved-message and photo-preview work. Search/mute/saved policies are already in PR #496. The bounded received-photo preview helper has now been ported into PR #496; do not merge the old branch. |
| `feature/chat-background-notifications` | 39 / 491 | Old notification/receipt/service snapshot. Do not merge; current main and PR #496 have newer handling. |
| `feature/messaging-a-sync` | 50 / 484 | Old direct/group receipt and typing implementation. Do not merge. |
| `feature/messaging-inbox-search-pins` | 65 / 618 | Old inbox/People implementation. Do not merge. |
| `feature/messaging-people-chat-inbox` | 4 / 618 | Old People/inbox snapshot. Do not merge. |
| `feature/chat-share-product-upgrade` | 5 / 624 | Old onboarding/People snapshot. Do not merge. |
| `feature/messaging-service-owned-nearby` | 13 / 470 | Old service-owned transport snapshot; PR #258 already brought the newer service-owned work into main. Do not merge. |
| `feature/messaging-service-owned-nearby-v2` | 20 / 466 | Older service-owned transport snapshot. Do not merge. |
| `work/messaging-chat-controls-receipts-delete` | 15 / 446 | Older controls, receipts, deletion and voice implementation. Compare only a specific missing behaviour; no wholesale merge. |
| `work/messaging-outgoing-recovery` | 17 / 449 | Older outgoing recovery snapshot. Current main contains later recovery work. Do not merge. |
| `litecore/async-chat-history-restore` | 4 / 108 | Earlier restore implementation. Main has a newer restore path; do not merge wholesale. |
| `security/require-encrypted-nearby-chat` | 12 / 499 | Earlier encrypted-session boundary. Main has newer encrypted Nearby session and legacy plaintext-blocking work. Do not merge wholesale. |
| `ui/premium-chats-experience` | 2 / 1131 | Very old screen snapshot. Do not merge. |
| `feat/chat-stable-peer-threads` / `feat/chat-stable-peer-threads-v2` | 2 / 1127; 2 / 1125 | Very old endpoint/thread changes. Do not merge. |
| `fix/bounded-chat-history-v1`, `fix/chat-history-metadata-persistence`, `fix/chat-restart-delivery-state-v1`, `fix/durable-chat-dedupe-v1`, `fix/save-chat-before-send-v1`, `fix/save-chat-before-send-v2`, `improve/chat-retry-backoff-v1` | 1–6 ahead; 1119–1127 behind | Old single-purpose fixes against a much older codebase. Verify the current behaviour before considering a new focused fix. |
| `fix/chat-interrupted-state-recovery`, `fix/chat-retry-while-peer-remains-connected` | 4 / 509; 3 / 496 | Older recovery/retry snapshots. Do not merge wholesale. |
| `feature/messaging-forwarding-voice-foundations`, `work/messaging-background-notifications-voice-notes` | 5 / 587; 2 / 447 | Older forwarding/voice and background notification snapshots. Do not merge. |
| `work/messaging-receipt-presence-policy-core` | 1 / 448 | Older receipt/typing policy snapshot. Do not merge. |
| `work/messaging-service-owned-nearby` | 0 / 449 | Entirely behind main. Nothing to port. |
| `feature/messaging-onboarding-port`, `docs/messaging-current-state-and-acceptance`, `product/messaging-first-blueprint` | 2 / 620; 1 / 445; 2 / 1137 | Old onboarding or planning snapshots. Do not merge into Chats. |
| `feature/people-discovery-screen` | 17 / 620 | Older People UI snapshot. Keep current People ownership; do not replace it. |
| `chore/messaging-first-organisation-alignment`, `chore/messaging-first-organisation-current-main`, `chore/messaging-first-organisation-main-71268`, `chore/messaging-first-organisation-main-sync` | 3 / 439; 2 / 436; 19 / 435; 4 / 437 | Old ownership/source-boundary documentation and characterization tests. Do not merge snapshots; current main already contains the newer ownership direction. |
| `integration/messaging-forward-port` | 0 / 589 | Entirely behind main. Nothing to port. |
| `litecore/messaging-first-startup` | 16 / 110 | Contains old startup and file-catalog changes. Its `ReceivedFileCatalogPolicy.kt`, tests, and `FastShareController.kt` match current main; its remaining `MainActivity.kt` changes are older startup/file-queue code. No safe Chats port identified. |
| `design/nearer-chats-complete` | 4 / 6 | Older design branch. Current design documents are already in main. |
| `docs/nearer-chats-complete-main` | 7 / 1 | Documentation branch with later audit edits; not needed as a separate code merge. |

The review found no additional safe code branch that should be merged into PR #496. A branch's ahead count or old green check is not proof that its implementation is compatible with current main.

## Already included in PR #496

- Conversation-search, mute, saved-message and favourite policies, with JVM tests.
- Direct and group inbox redesign, message actions, forwarding, voice-note seek/speed, block/unblock, direct/group mute, and group delivery protections.
- The received-photo preview helper from PR #489. It decodes a bounded thumbnail on an IO dispatcher, uses a small sample size, and does not modify or recompress the original file.
- A dedicated Saved Messages screen instead of treating saved messages as a conversation filter.
- Favourite conversation filtering and local stable-ID persistence.
- Full-height direct and group message areas instead of fixed 360dp/310dp message panels.

Do not copy these features from older branches a second time.

- The direct-chat Attach menu now covers photos, videos, documents, music/audio and other files, and the Apps picker reuses the mainline installed-app catalogue and split-APK bundle exporter through the existing file sender.
- The Chats inbox now labels Online Mode as **COMING SOON**. This is a future-facing notice only; internet messaging and remote delivery are not implemented by this UI.

## Remaining Chats work

- Contact requests and an unknown-sender inbox with safe report/block actions.
- Profile photo and About visibility controls.
- Disappearing-message timers, with honest offline expiry behaviour.
- First-class voice-note duration metadata in chat history and a waveform based on real audio samples.
- A proper shared-media screen that reuses existing received-file ownership and opens the original message.
- Fuller Group information/member management. Current groups reuse the nearby group system but do not yet implement every planned admin, invitation, poll, event and moderation feature.
- Calls remain hidden until real voice/video transport, permission and interruption handling, and physical-device validation exist.

## Next safe work

1. Complete exact-head Android/JVM validation for PR #496 and fix any real failures.
2. Continue remaining Chats features in connected, tested batches without creating a second identity, contact, message, or file store.
3. Review the service, persistence, delivery and notification paths against the main design documents.
4. Merge PR #496 only after required checks and code review pass.
5. Test on physical Android phones separately; CI alone is not device validation.

## Validation limits

- Branch comparisons show divergence, not proof that every historical behaviour was merged.
- Exact-head CI is pending for the latest PR #496 commit.
- No physical-device testing is claimed.
- No user-downloadable APK is claimed.


## Follow-up off-main branch inventory — 2026-12-07

A fresh branch-name search and comparison against both `main` and `feature/chats-inbox-redesign` checked 19 older Chats-related branches: design/docs branches, stable-peer-thread branches, background-notification and forwarding branches, bounded-history and restart-recovery branches, retry/backoff branches, durable-deduplication branches, save-before-send branches, and the encrypted-chat branch.

- The approved complete Chats design and screen blueprint are already present on `main` and the active Chats branch with matching file content. The design-only branches do not contain a missing design deliverable that should be merged again.
- The older implementation branches are substantially behind current main/Chats history and modify core files such as `MainActivity.kt`, `NearbyConnectionsTransport.kt`, and `PremiumChatsScreen.kt`. They must not be merged wholesale.
- Their useful standalone policy work is already represented in the active Chats branch/base: forwarding policy and tests, bounded chat history, process/restart recovery, retry/backoff, message-ID deduplication, notification policy, and encrypted-chat fallback policy. The current branch versions include later refinements in several cases (for example restart recovery reconciles queued and delivered IDs; retry policy includes connected-session behavior).
- No additional old branch was found that is safe to merge as a complete branch. This inventory does not replace the outstanding three-way integration of the four files changed by both current Chats work and the latest mainline Share integration.

## Current release blockers remain

1. Three-way integrate `MainActivity.kt`, `NearbyConnectionsTransport.kt`, `NearbyTransportService.kt`, and `PremiumChatsScreen.kt` with the current Share changes, preserving both departments.
2. Implement and validate authenticated, consent-aware cross-device profile photo/About exchange.
3. Implement recipient-bound disappearing-message expiry/deletion acknowledgement; local expiry alone is not remote deletion.
4. Index sent as well as received media with stable conversation ownership and safe reopening.
5. Finish authenticated group invitations, roles/admin controls, polls, events and moderation.
6. Obtain fresh exact-head Android/JVM/manifest validation; physical-phone checks remain separate.
