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
