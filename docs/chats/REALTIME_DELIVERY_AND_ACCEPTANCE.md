# NeaRer Chats — real-time delivery and acceptance plan

## Product promise

A member should be able to find someone, open one conversation, send a message, and see the reply in that conversation without hunting through People, Nearby, requests, or manual refresh controls.

## Online delivery

1. Android writes messages through the existing authenticated NeaRer chat API. The database remains the source of truth.
2. An INSERT into `public.messages` invokes `broadcast_nearer_chat_message()` in the proposed migration.
3. The trigger emits a private `message_created` Broadcast to `nearer-chat:<conversation-id>` and to each participant's `nearer-chat-inbox:<user-id>` topic.
4. The payload contains identifiers and a timestamp only; it does not carry message text, voice-note URLs, profile data, or other private message content.
5. Android joins with the current member access token and the project's publishable key. Realtime RLS checks conversation membership or the exact signed-in inbox owner.
6. Broadcasts are wake-up signals only. Android reloads canonical history through the authenticated API, so socket payloads never become trusted message history and dropped events are recovered.
7. Channels run only while the relevant Chats screen is RESUMED. The client sends Phoenix heartbeats, reconnects with bounded backoff, and reloads after a successful join.
8. The 10-second open-conversation and 30-second inbox refreshes remain as recovery and reconciliation fallbacks; both pause when the app is backgrounded.

## Nearby delivery

Nearby remains encrypted device-to-device transport and must not depend on Supabase or mobile data. The current Nearby Connections listener already receives incoming messages on the UI thread, validates peer identity, inserts the bubble into the observable chat list, persists locally before acknowledging delivery, deduplicates IDs, and requeues pending messages after reconnect.

Previously trusted peers reconnect without repeating approval after their pinned identity is verified. A genuinely new peer still needs one clear first-time approval; this is not a repeated acceptance step for each message.

## Inbox and People flow

- Keep one unified Chats inbox for Nearby and Online conversations.
- Incoming Online events refresh the unified inbox; opening a conversation switches to its private conversation channel.
- Online People search filters as the member types; tapping a person opens or creates the conversation.
- No manual refresh action in the ordinary inbox or conversation path.
- Do not create a second inbox or duplicate the Nearby message store.

## Supabase deployment and security status

- The private Realtime migration is applied to the existing GiftRush Supabase project as migration version `20261216040724`.
- Production verification confirmed the `nearer chat participants receive private broadcasts` SELECT policy on `realtime.messages` and the `nearer_chat_message_broadcast` INSERT trigger on `public.messages`.
- The trigger runs as the inserting server role, emits private broadcasts containing identifiers only, and is best-effort so a Realtime outage cannot block a durable message insert.
- Android joins with `private: true`, the current member JWT and the publishable key. The server-side API uses the existing privileged backend credential; no service-role or secret key is shipped in Android.
- The project-wide public-channel setting was not changed. These NeaRer topics are private and RLS-authorized; disabling public access globally requires a separate audit of every existing GiftRush Realtime consumer.
- Existing `public.messages` publication membership is not removed.
- Supabase security advisors were checked after deployment. No Chats-specific warning was reported; remaining warnings concern other product areas and are not changed by this Chats migration.

## Required validation

Automated: Android compile, JVM tests, manifest checks, lint, exact-head CI, protocol tests, migration review, and Supabase RLS/security advisors in a non-production environment.

Two physical Android phones:
1. Sign in as two different members.
2. Start a new Online conversation from People; verify it appears in the other member's unified Chats inbox without navigating away or manually refreshing.
3. Send messages both ways while the conversation is open; verify the correct thread updates promptly and exactly once.
4. Send while the recipient is on the inbox; verify the conversation moves to the top and unread state updates.
5. Background one phone, send a message, resume it; verify missed messages are recovered.
6. Drop and restore mobile data; verify reconnect and catch-up without duplicates.
7. Repeat with a group conversation and an expired session.
8. Pair two nearby phones once, disable mobile data, and send both ways; verify immediate display, local persistence, and queued delivery after reconnect.
9. Verify trusted Nearby peers reconnect without repeated approval and new peers get one clear first-time approval.
10. Verify blocked peers remain blocked and non-members receive no chat events.

Chats is not release-ready until automated checks pass and two-phone acceptance is completed on the supported physical devices.


## Background notification acceptance

- Nearby message alerts are local Android notifications emitted after the encrypted incoming inbox has been persisted. The notification deep-link now carries the stable peer ID so tapping it opens that Nearby conversation.
- Online Realtime subscriptions are lifecycle-aware and pause when the app is no longer in the foreground. The current app/backend has no Firebase Cloud Messaging service or other OS push provider configured, so an incoming Online message is not guaranteed to raise an Android notification while the app is backgrounded or terminated.
- Do not keep a permanent foreground Realtime socket solely to simulate push; that would impose battery and background-service costs. Online background push remains a production acceptance item requiring an explicitly approved push provider and device-token lifecycle. No Firebase/FCM integration or paid push service is introduced by this Chats audit.
