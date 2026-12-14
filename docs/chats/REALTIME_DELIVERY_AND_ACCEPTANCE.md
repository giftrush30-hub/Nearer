# NeaRer Chats — real-time delivery and acceptance plan

## Product promise

A member should be able to find someone, open one conversation, send a message, and see the reply in that conversation without hunting through People, Nearby, requests, or manual refresh controls.

## Online delivery

1. Android writes messages through the existing authenticated NeaRer chat API. The database remains the source of truth.
2. An INSERT into `public.messages` invokes `broadcast_nearer_chat_message()` in the proposed migration.
3. The trigger emits a private `message_created` Broadcast to:
   - `nearer-chat:<conversation-id>` for the open conversation;
   - `nearer-chat-inbox:<user-id>` for each conversation participant's inbox.
4. The payload contains identifiers and a timestamp only. It does not carry message text, voice-note URLs, profile data, or other private message content.
5. Android joins using the member's current access token and a publishable project key. Realtime RLS checks conversation membership or the exact signed-in inbox owner.
6. A Broadcast is only a wake-up signal. Android reloads the canonical conversation/inbox through the existing authenticated API. This prevents socket payloads from becoming trusted message history and recovers messages after a dropped connection.
7. Channels are active only while the relevant Chats screen is RESUMED. The client sends Phoenix heartbeats, reconnects with bounded backoff, and reloads after a successful join.
8. The existing three-second online refresh remains as a recovery fallback while the socket is unavailable and as a periodic reconciliation path. The Broadcast should make new messages visible sooner than the fallback interval.

## Nearby delivery

Nearby is a separate, encrypted device-to-device transport and must remain independent of Supabase or mobile data. The current Nearby Connections listener already:
- receives incoming messages on the main/UI thread;
- validates message and peer identity;
- inserts the incoming bubble into the observable chat list;
- persists the message locally before acknowledging delivery;
- deduplicates message IDs and requeues pending messages after reconnect.

Previously trusted peers reconnect without a repeated approval prompt after their pinned identity is verified. A first-time peer still needs a one-time connection approval; removing that security boundary would let unknown nearby devices message members without consent. The UI should make this a clear one-time action, not a repeated acceptance step for every message.

## Inbox and People flow

- The unified Chats inbox remains the one place for Nearby and Online conversations.
- Incoming Online events refresh the unified inbox; opening a conversation switches to its private conversation channel.
- Online people search now filters as the member types, without a separate Search button. Tapping a person opens or creates the conversation.
- Remove manual refresh actions from the ordinary inbox/conversation path. Keep search and profile access available without crowding the message composer.
- Do not create a second inbox or duplicate the Nearby message store.

## Supabase security and deployment gates

- The migration is feature-branch-only. It has not been applied to the live GiftRush Supabase database.
- Before deployment, disable public Realtime channel access in the Supabase project settings. The Android client joins private channels only.
- Review the migration against current production RLS, confirm the Vercel chat API inserts as the expected privileged server role, apply only through the approved migration process, and run Supabase security/performance advisors.
- Never put a service-role or secret key in Android. The client uses the existing signed-in member JWT and the project's publishable key.
- Existing `public.messages` publication membership is not removed; the new private Broadcast path is separate and avoids exposing raw message rows to clients.

## Required validation

### Automated
- Android compile, unit tests, manifest checks, lint and exact-head CI.
- Protocol tests for private joins, heartbeats, valid/invalid event payloads, inbox ownership matching, and join rejection.
- Database migration review and Supabase RLS/security advisor checks after deployment to a non-production environment.

### Two-phone acceptance
1. Sign in as two different members on two physical Android phones.
2. Start a new Online conversation from People; verify it appears in the other member's unified Chats inbox without leaving Chats or manually refreshing.
3. Send text in both directions while each phone has the conversation open; verify the bubble appears in the correct thread promptly and exactly once.
4. Send while the recipient is on the inbox screen; verify the correct conversation moves to the top and unread state updates.
5. Background one phone, send a message, resume it; verify the missed message is recovered from the API.
6. Drop and restore mobile data; verify the socket reconnects and history catches up without duplicate bubbles.
7. Repeat with a group conversation and with a signed-out/expired session.
8. Pair two nearby phones once; send in both directions with mobile data disabled; verify incoming bubbles appear immediately, persist locally, and queued messages deliver after reconnect.
9. Verify a previously trusted Nearby peer reconnects without another approval prompt, while a genuinely new peer still receives one clear first-time approval.
10. Verify blocked peers remain blocked and no chat event is visible to a non-member.

Chats is not release-ready until the automated checks pass and the two-phone scenarios are completed on the actual supported devices.
