# NeaRer Chats — Off-main branch audit

Date: 2026-12-04
Repository: `giftrush30-hub/Nearer`
Base reviewed: `main`
Purpose: identify useful Chats work outside main without reintroducing stale or duplicate code.

## Current integration position

- Functional Chats work is in PR #496, branch `feature/chats-inbox-redesign`.
- At head `5ee506f03f92de20a0b0907cfdf58d4f58317ad1`, the branch is 99 commits ahead and 0 behind `main`. It remains a draft PR and is not merged.
- PR #496 contains the conversation-search, mute, and saved-message policy files and JVM tests that were previously identified on `feature/chats-forwarding-and-conversation-polish`. Those files must not be ported a second time.
- The latest UI layout pass is also on PR #496. Exact-head Android validation is running; no passing result is claimed yet.
- Design documents are in PR #501 on `docs/nearer-chats-complete-main`, which is 4 commits ahead and 0 behind `main`. Older PR #494 was closed as superseded by #501.

No off-main branch in this audit is approved for wholesale merging. A branch name, ahead count, or historical green check is not proof that its current code is compatible with today's main.

## Branch comparison findings

| Branch | Ahead / behind main | Finding | Decision |
|---|---:|---|---|
| `feature/chats-inbox-redesign` | 99 / 0 | Current functional Chats integration; includes direct/group UI, blocking, mute, voice controls, and policy tests. | Continue on PR #496; merge only after exact-head CI and review pass. |
| `feature/chats-forwarding-and-conversation-polish` | 21 / 7 | Contains conversation-search, mute, and saved-message policies/tests plus overlapping UI and service changes. | Do not merge or cherry-pick separately; the three policy/test sets are already in PR #496. Compare any newly discovered behaviour against #496 before porting. |
| `feature/chat-background-notifications` | 39 / 490 | Old notification, receipt, UI, and service snapshot. | Do not merge. Main and PR #496 contain newer notification and receipt handling. |
| `feature/messaging-a-sync` | 50 / 483 | Old direct/group receipt, typing, and community ingress snapshot. | Do not merge. Current main contains later receipt/typing foundations; test current end-to-end behaviour instead. |
| `feature/messaging-inbox-search-pins` | 65 / 617 | Old inbox, People, and policy implementation. | Do not merge. Current main and PR #496 contain newer inbox/actions. |
| `feature/messaging-people-chat-inbox` | 4 / 617 | Old People and inbox UI snapshot. | Do not merge. |
| `feature/chat-share-product-upgrade` | 5 / 623 | Old onboarding and People changes. | Do not merge. Revisit only a specific missing requirement against current onboarding. |
| `feature/messaging-service-owned-nearby` | 13 / 469 | Old service-owned transport and inbox snapshot. | Do not merge. PR #258 already brought the service-owned Nearby work into main. |
| `feature/messaging-service-owned-nearby-v2` | 20 / 465 | Another older service-owned transport snapshot. | Do not merge. |
| `work/messaging-chat-controls-receipts-delete` | 15 / 445 | Older controls, receipts, deletion, notification, and voice changes. | Do not merge. Compare only a specific behaviour absent from current main and PR #496. |
| `work/messaging-outgoing-recovery` | 17 / 448 | Older outgoing recovery and service changes. | Do not merge. Current main already includes later durable incoming/outgoing recovery work. |
| `litecore/async-chat-history-restore` | 4 / 107 | Earlier async chat-history restore implementation. | Do not merge wholesale. Main has a newer restore implementation (commit `be4e37cb`); inspect only a concrete regression or missing test. |
| `security/require-encrypted-nearby-chat` | 12 / 498 | Earlier encrypted-session and legacy-socket boundary changes. | Do not merge wholesale. Current main contains later encrypted Nearby session and legacy plaintext-blocking work. |
| `ui/premium-chats-experience` | 2 / 1130 | Very old screen snapshot. | Do not merge. |
| `feat/chat-stable-peer-threads` / `feat/chat-stable-peer-threads-v2` | 2 / 1126; 2 / 1124 | Very old endpoint/thread changes. | Do not merge. |
| `fix/bounded-chat-history-v1`, `fix/chat-history-metadata-persistence`, `fix/chat-restart-delivery-state-v1`, `fix/durable-chat-dedupe-v1`, `fix/save-chat-before-send-v1`, `fix/save-chat-before-send-v2`, `improve/chat-retry-backoff-v1` | 1–6 ahead; 1118–1126 behind | Old single-purpose fixes against a much older codebase. | Do not merge snapshots. Verify each behaviour against current history, retry, dedupe, and persistence code before considering a new focused fix. |
| `fix/chat-interrupted-state-recovery`, `fix/chat-retry-while-peer-remains-connected` | 4 / 508; 3 / 495 | Older recovery and retry policies. | Do not merge wholesale; current main has later recovery and retry work. |
| `feature/messaging-forwarding-voice-foundations`, `work/messaging-background-notifications-voice-notes` | 5 / 586; 2 / 446 | Older forwarding and voice-note foundations. | Do not merge; compare any specific missing behaviour against PR #496. |
| `work/messaging-receipt-presence-policy-core` | 1 / 447 | Older receipt, typing, and notification policy snapshot. | Do not merge. |
| `work/messaging-service-owned-nearby` | 0 / 448 | Entirely behind main. | No work to port. |
| `feature/messaging-onboarding-port`, `docs/messaging-current-state-and-acceptance`, `product/messaging-first-blueprint` | 2 / 619; 1 / 444; 2 / 1136 | Old onboarding or planning snapshots. | Do not merge into Chats. |

The branch sweep also checked the People-related discovery branch. It is an older UI snapshot and is not a safe replacement for the current People screen.

## Files already included in PR #496

The following small policies and their tests were previously identified as selective-port candidates. They are now included in the current Chats PR and must not be duplicated:

- `ChatConversationSearchPolicy.kt` and `ChatConversationSearchPolicyTest.kt`
- `ChatMutePolicy.kt` and `ChatMutePolicyTest.kt`
- `SavedChatMessagePolicy.kt` and `SavedChatMessagePolicyTest.kt`

The same PR also contains the current versions of the related blocked-peer, notification, community-group, People, voice-note, and transport changes. Do not replace these with older branch snapshots.

## Current UI audit

The approved design calls for a calm navy header, warm cream reading area, restrained gold actions, simple language, and a message history that uses the available screen height.

The latest UI pass on PR #496:
- Gives Chats its own screen space rather than scrolling the entire app destination as one long page.
- Removes the duplicate global brand header while Chats is open; the Chats screen supplies its own header.
- Lets direct-chat and group-chat history use the remaining available height instead of fixed 360dp and 310dp panels.
- Keeps the inbox and group list scrollable when they contain many entries.
- Keeps Calls hidden because a real call transport is not implemented.

This UI change is committed but still requires exact-head Android validation and physical-phone review. Do not call it validated until the workflow passes.

Remaining design/implementation work identified from the full Chats specification:
- Contact requests and an unknown-sender inbox with safe report/block actions.
- Profile photo and About visibility controls.
- Disappearing-message timers with honest offline expiry behaviour.
- First-class voice-note duration metadata and a real waveform based on audio samples.
- A proper shared-media entry point that reuses the existing file centre and does not create a second file store.
- A fuller Group information/member-management experience; current groups reuse the existing nearby group system and do not yet implement every planned admin, invite, poll, event, and moderation control.
- Real voice/video calls remain out of scope until a supported transport, interruption handling, permissions, and physical-device validation exist.

## Next safe work

1. Finish exact-head Android/JVM validation for PR #496 and address any real failures.
2. Continue the remaining Chats features in focused, tested batches without introducing a second identity, contacts, message, or file store.
3. Review current service, persistence, delivery, and notification paths against the design; do not revive stale branches.
4. Merge PR #496 only after checks and code review pass.
5. Merge the separate design-only PR #501 when reviewed; it does not ship app functionality.

## Validation limits

- Branch comparisons identify stale/diverged work; they do not prove every historical change was merged.
- The latest PR #496 UI changes are awaiting exact-head CI.
- No physical-device testing is claimed.
- No user-downloadable APK is claimed.

### Outstanding review from PR #489

The older conversation-polish branch also changes received-file rows to call a `ReceivedMediaPreview` helper for photo thumbnails. The active PR #496 currently shows file names and inline audio playback but does not call that preview helper. The helper's source and its thread-safety / thumbnail-size behavior were not located in the targeted file review, so this part is **not** considered ported or validated. Keep PR #489 available for review until this small media-preview difference is resolved; do not merge its older `MainActivity.kt`, `NearbyTransportService.kt`, or full `PremiumChatsScreen.kt` snapshots over current main. A safe port should add bounded background thumbnail decoding and retain the original file unchanged.
