# NeaRer Online / GiftRush integration boundary

## Purpose

NeaRer remains offline-first. The Home mode selector only selects the preferred operating mode; Android network availability is detected independently. Local chats, nearby discovery, local voice notes and file transfer remain usable without a network.

When a person chooses to connect an existing GiftRush account, NeaRer can use the existing GiftRush server API. The Android app must not connect with a Supabase service-role key or bypass GiftRush's account authorization.

## Existing GiftRush services confirmed in the server/API code

- Account login and current-account lookup: `POST /api/auth/login`, `GET /api/auth/me`.
- Online contacts and conversations: `GET /api/chat/contacts`, `GET /api/chat/conversations`, `POST /api/chat/conversations`.
- Online messages: `POST /api/chat/conversations/:id/messages`.
- Private chat media: `POST /api/media/upload-ticket` issues a short-lived signed upload capability for the private `giftrush-chat-media` bucket. The Android client streams voice recordings directly to Supabase Storage's TUS endpoint; audio bytes do not pass through Vercel. The authorized conversation fetch creates a fresh seven-day signed playback URL.
- Voice/video call signalling: `/api/calls` routes. Signalling is not the same as a complete real-time audio/video calling client; WebRTC media transport still needs to be integrated in Android.

## Android bridge added in this change

- `GiftRushOnlineApi` calls only the existing HTTPS GiftRush API host and uses the caller's bearer token.
- It includes login, current account, online contacts, conversations, text/voice message submission, direct TUS voice-note upload and call-session/signalling methods.
- Voice uploads are constrained to the existing 15 MB server limit and the private chat-media bucket.
- `NeaRerOnlineSessionStore` encrypts the optional access/refresh token pair with an Android Keystore AES-GCM key. Passwords are never stored; the refresh token is rotated through GiftRush's authenticated server boundary when an online request receives HTTP 401.
- The online account is optional; a NeaRer local identity/ID remains valid without a GiftRush account. The login card includes a Forgot Password path that uses GiftRush's existing email reset flow; it does not create a second password system.
- Home displays the optional GiftRush account-linking card only while Online mode is selected. Login is offered only in Online mode and only when Android reports validated internet. The card is mounted in the actual Home composition. The password is held only in the dialog state and cleared after success; the returned bearer token is stored using the Keystore-backed session store.
- Chats now has separate Nearby and Online views. Nearby continues to use the existing local peer transport; Online loads GiftRush conversations and contacts through the existing authenticated API.
- Online Chats reuses the native voice-note recorder, copies each recording into a durable app-private outbox before attempting upload, requests a short-lived server-authorised upload ticket, and streams the file directly to the private GiftRush chat-media bucket using the Supabase TUS protocol in 6 MiB chunks. It then posts the storage path as a voice-note message; the authorized conversation fetch creates a fresh signed playback URL. Failed sends remain queued across app restarts and can be retried or deleted by the user. The existing Nearby voice-note transfer flow remains unchanged.

## Online Community workspace added

- Home exposes a Community shortcut and the Android navigation opens a dedicated community workspace.
- When Online mode is selected and a valid optional GiftRush session is connected, the workspace loads the authenticated social feed (first page, 25 posts), allows text-only post creation, and supports Like, Love, and comment read/write actions.
- The client uses the existing GiftRush contracts: `GET /api/social/feed`, `POST /api/social/posts`, `POST /api/social/posts/:id/like`, `POST /api/social/posts/:id/love`, `GET /api/social/posts/:id/comments`, and `POST /api/social/posts/:id/comments`.
- The screen does not upload local files, profile photos, contacts, or local chat history. It does not attempt feed access while Offline mode is selected or when no online account is connected.
- Text stories are also supported through `GET /api/stories`, `POST /api/stories`, and the story view endpoint. The first Android story composer is text-only; image/video story uploads and deletion controls are not exposed yet.
- Realtime feed updates, pagination controls, post deletion, and push delivery are not included in this first community batch. Media uploads remain excluded until upload and moderation rules are validated end to end.

## Remaining integration work

- Mapping between a local NeaRer peer/ID and a verified GiftRush account UUID.
- The online chat screen supports direct conversations, contact search and basic group creation. Full group administration, realtime updates and notification delivery remain separate follow-up work. GiftRush's group conversation read route now fails closed if membership verification errors.
- GiftRush call-session creation, accept/decline/end and signalling API methods are exposed to Android. Actual WebRTC audio/video capture and media transport are not yet implemented.
- Realtime message subscriptions, push notifications, and actual WebRTC audio/video media transport.
- Other online departments (Business Center, online AI, global directory, cloud Library sync, community) require a feature-by-feature mapping to existing GiftRush APIs and data contracts. Do not assume similarly named GiftRush tables automatically match NeaRer models.
- Supabase production schema and credentials were not modified by this change.

## Data boundaries

- Do not upload local chat history, contacts, files, voice notes, profile details or location automatically.
- Upload voice notes only after the user chooses an online conversation and sends the recording.
- Online voice notes are first copied into a private app-files outbox with a stable queue ID and conversation binding. Failed/interrupted uploads remain on the phone across app restarts and appear in that conversation with explicit Retry and Delete actions. A retry creates a fresh short-lived upload ticket; it never silently sends without the user choosing Retry.
- Never treat a local NeaRer ID as proof of GiftRush account ownership.


## Voice-note recovery validation

- `OnlineVoiceNoteQueueTest` verifies that a queued recording is restored by a new queue instance, retains its conversation and duration metadata, and is removed from local storage only after an explicit successful-send cleanup or user deletion.
- The queue stores audio bytes only in NeaRer's app-private files directory. It does not expose recordings to public storage or upload them in the background.
- Upload retries are user-triggered and request a fresh ticket. Automatic background retries are intentionally not enabled.
