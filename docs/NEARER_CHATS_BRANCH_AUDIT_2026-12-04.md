# NeaRer Chats — Off-main branch audit

Date: 2026-12-04
Repository: `giftrush30-hub/Nearer`
Base reviewed: `main`
Purpose: identify Chats work outside main without reintroducing stale or duplicate code.

## Summary

The repository already contains a meaningful Messaging foundation. The Chats redesign must build on it rather than replace it. Several old Messaging branches are hundreds of commits behind current main and overlap code that has since been integrated. One newer branch, `feature/chats-forwarding-and-conversation-polish`, is only two commits behind main and contains a small set of unique, potentially useful policies.

No branch in this audit is approved for wholesale merging. A branch name or successful historical PR check is not evidence that its code is compatible with today's main.

## Branch comparison findings

| Branch | Compare with main | Finding | Decision |
|---|---:|---|---|
| `feature/chats-forwarding-and-conversation-polish` | 21 ahead, 2 behind | Adds conversation-search, mute, and saved-message policy files/tests; also changes MainActivity, NearbyTransportService, PremiumChatsScreen, and notifications. | Best selective-port candidate. Review and port the three small policies/tests first. Reconcile UI and service changes separately. |
| `feature/chat-background-notifications` | 39 ahead, 485 behind | Old UI/service/notification changes; PR #210 is closed and unmerged. | Do not merge. Main already has notification and receipt policy foundations; compare only any clearly missing behaviour. |
| `feature/messaging-a-sync` | 50 ahead, 478 behind | Old direct/group receipt and typing work; PR #216 is closed and unmerged. | Do not merge. Main already has receipt and typing policy foundations; audit end-to-end UI/retry semantics on current code. |
| `feature/messaging-inbox-search-pins` | 65 ahead, 612 behind | Carries old inbox, People, and policy changes; PR #140 is closed and unmerged. | Do not merge. Current main already contains the inbox/action policy foundations and People screen. |
| `feature/messaging-people-chat-inbox` | 4 ahead, 612 behind | Older People and inbox UI snapshot. | Do not merge; current main has newer People and Chats code. |
| `feature/people-discovery-screen` | 17 ahead, 614 behind | Older People and discovery UI snapshot. | Do not merge; use only as historical reference. |
| `feature/chat-share-product-upgrade` | 5 ahead, 618 behind | Older onboarding and People changes. | Do not merge; reconcile against current onboarding and People code only if a specific missing requirement is found. |

## Specific selective-port candidates

The following files exist on `feature/chats-forwarding-and-conversation-polish` but were not found on `main` during this audit:

- `ChatConversationSearchPolicy.kt` — filters a conversation's messages by text and quoted reply preview without changing history order.
- `ChatMutePolicy.kt` — stores mute choices by stable peer ID rather than temporary radio endpoint.
- `SavedChatMessagePolicy.kt` — stores local saved-message marks without changing the message itself.
- Matching JVM tests for all three policies.

These are small, self-contained candidates and should be ported to a fresh branch from current main with their tests. This audit did not run those tests and does not mark them validated.

## Files that must not be copied wholesale

The same newer branch modifies:

- `MainActivity.kt`
- `PremiumChatsScreen.kt`
- `NearbyTransportService.kt`
- `PrivateMessageNotification.kt`
- `BlockedPeerPolicy.kt`
- `ChatForwardPolicy.kt`

These files have changed on main since the branch was created. Their changes must be compared line by line and adapted to current transport, UI, and state ownership. Do not replace current main files with older snapshots.

## Already integrated or present on main

The current integration register records:
- PR #133: People and Chats experience.
- PR #150: inbox/search/pin and message-action policy foundations.
- PR #153: forwarding and voice-note metadata policy foundations.
- PR #184: restart delivery-state recovery.
- PR #258: service-owned Nearby transport and durable incoming recovery.

Current main also contains direct/group read-receipt policy files, typing policy, notification policy, and the current People screen. Their presence does not prove that every associated interaction is fully wired or device-verified.

PR #210 and PR #216 are closed and unmerged. PR #140 is also closed and unmerged. Do not reopen or merge those stale PRs as a shortcut.

## UI audit observations

The current `PremiumChatsScreen.kt` contains both the conversation and inbox UI. The existing inbox already has local search text, All/Unread/Nearby/Via others/Offline/Archived filters, pinned conversations, archive, unread count, and a new-chat/nearby action.

The current screen still needs a full design pass against the approved Chats direction:
- Make the message history use the available screen height instead of a small fixed-height panel.
- Give the inbox a clear, calm hierarchy and reduce technical labels.
- Use the selected navy header, warm cream light-theme content, and restrained gold accents.
- Add a proper conversation search and shared-media entry point.
- Keep People as the shared contact source.
- Move group management into a clear Group information screen.
- Do not expose call controls until a real call transport is implemented.
- Make offline and delivery wording consistent with the actual durable queue and authenticated receipts.

These are design findings, not claims that the UI changes have already been implemented.

## Next safe work

1. Create a fresh current-main-based feature branch for the three unique policies and JVM tests from `feature/chats-forwarding-and-conversation-polish`.
2. Run focused JVM tests and the repository's no-APK Android validation workflow.
3. Review the current Chats UI and implement the approved visual layout in existing screen ownership boundaries.
4. Port only UI/service improvements that still apply after reviewing current main.
5. Keep the design-only documentation branch separate from functional code changes.
6. Open focused PRs and merge only after review and checks pass.

## Validation limits

- This was a targeted comparison of named Messaging branches, not a line-by-line audit of every repository branch.
- No JVM or Android build was run as part of this documentation audit.
- No APK was built or uploaded.
- No physical-device test is claimed.


## Expanded repository-wide branch comparison

A second pass compared every returned Chats/Messaging-related branch against the current `main` commit `709bb7473c094b5a7e464cb0ded3af018898ac05`. The following results supersede older ahead/behind counts in the targeted notes above.

| Branch | Ahead | Behind | Decision |
|---|---:|---:|---|
| `feature/chats-inbox-redesign` | 97 | 0 | Active implementation PR #496; keep as the single functional integration path. |
| `feature/chats-forwarding-and-conversation-polish` | 21 | 7 | Do not merge wholesale. Its conversation-search, stable-ID mute, and saved-message policy helpers and tests are already present in the active Chats branch. |
| `design/nearer-chats-complete` | 4 | 5 | Superseded by clean documentation PR #501, based directly on current main. |
| `feature/chat-background-notifications` | 39 | 490 | Stale; do not merge. |
| `feature/messaging-a-sync` | 50 | 483 | Stale; current main and active Chats branch contain newer receipt/typing work. |
| `feature/messaging-inbox-search-pins` | 65 | 617 | Stale; do not merge. |
| `feature/messaging-service-owned-nearby` | 13 | 469 | Historical foundation; service-owned transport is already integrated. |
| `feature/messaging-service-owned-nearby-v2` | 20 | 465 | Historical foundation; do not merge over current transport. |
| `work/messaging-chat-controls-receipts-delete` | 15 | 445 | Stale; compare only if a specific missing behavior is discovered. |
| `work/messaging-background-notifications-voice-notes` | 2 | 446 | Stale; current Chats work is newer. |
| `work/messaging-outgoing-recovery` | 17 | 448 | Historical recovery work; current main already owns the service/inbox path. Do not transplant without a fresh source-level gap. |
| `work/messaging-receipt-presence-policy-core` | 1 | 447 | Stale; policy work is already represented on main. |
| `security/require-encrypted-nearby-chat` | 12 | 498 | Historical security work; current main already contains the encrypted-only chat boundary. |
| `fix/chat-interrupted-state-recovery` | 4 | 508 | Stale; do not merge. |
| `fix/chat-retry-while-peer-remains-connected` | 3 | 495 | Stale; do not merge. |
| `litecore/async-chat-history-restore` | 4 | 107 | Older than current storage and recovery architecture; no wholesale merge. |
| `fix/bounded-chat-history-v1` | 4 | 1123 | Very stale; do not merge. |
| `fix/chat-history-metadata-persistence` | 1 | 1126 | Very stale; do not merge. |
| `fix/chat-restart-delivery-state-v1` | 3 | 1120 | Very stale; do not merge. |
| `fix/durable-chat-dedupe-v1` | 6 | 1119 | Very stale; do not merge. |
| `fix/save-chat-before-send-v1` | 1 | 1123 | Very stale; do not merge. |
| `fix/save-chat-before-send-v2` | 1 | 1122 | Very stale; do not merge. |
| `improve/chat-retry-backoff-v1` | 4 | 1118 | Very stale; do not merge. |
| `feat/chat-stable-peer-threads` | 2 | 1126 | Very stale; do not merge. |
| `feat/chat-stable-peer-threads-v2` | 2 | 1124 | Very stale; do not merge. |
| `feature/chat-share-product-upgrade` | 5 | 623 | Old onboarding/People snapshot; do not merge. |
| `feature/messaging-forwarding-voice-foundations` | 5 | 586 | Old policy snapshot; do not merge. |
| `feature/messaging-onboarding-port` | 2 | 619 | Old onboarding snapshot; do not merge. |
| `feature/messaging-people-chat-inbox` | 4 | 612 | Old People/inbox snapshot; do not merge. |
| `feature/messaging-inbox-search-pins` | 65 | 617 | Old inbox snapshot; do not merge. |
| `chore/messaging-first-organisation-alignment` | 3 | 438 | Documentation history only; do not merge over current docs. |
| `chore/messaging-first-organisation-current-main` | 2 | 435 | Documentation history only; do not merge. |
| `chore/messaging-first-organisation-main-71268` | 19 | 434 | Historical tests/docs; no current-main code port justified yet. |
| `chore/messaging-first-organisation-main-sync` | 4 | 436 | Documentation history only; do not merge. |
| `docs/messaging-current-state-and-acceptance` | 1 | 444 | Old README-only snapshot; do not merge. |
| `product/messaging-first-blueprint` | 2 | 1136 | Very stale product docs; do not merge. |
| `integration/messaging-forward-port` | 0 | 588 | Fully behind; no unique commits to port. |
| `work/messaging-service-owned-nearby` | 0 | 448 | Fully behind; no unique commits to port. |

### Audit conclusion

The only active code integration path is PR #496. The only useful selective-port set found on the older conversation-polish branch is already present in that active branch. No other old branch is approved for merging based on its historical commit count. The clean design documentation is tracked separately in PR #501. The audit is based on branch comparisons and file lists; it is not a line-by-line proof that every historical commit was reviewed.
