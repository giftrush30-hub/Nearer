# NeaRer Chats implementation status

This file tracks what the current Chats feature branch actually implements. It is not a claim that the work has shipped or passed device testing.

## Implemented in this branch

### Direct conversations
- Message actions include reply, edit (for the sender), reactions, save/remove saved, copy, delete for me, and delete for everyone where the existing delivery rules allow it.
- Forward creates a new message body without copying the original message ID or conversation ID. The user chooses another saved conversation, reviews the prepared text in the composer, and taps Send.
- The original message remains unchanged.

### Voice notes
- The composer requests microphone permission only when the user starts recording.
- Recording uses a local M4A file and the existing file-transfer path.
- The user can stop, preview, send, or delete the recording.
- Recording is cancelled and its temporary file removed when the app goes into the background or the composer is disposed.
- A maximum duration is enforced by the existing voice-note metadata policy.
- Received audio files can be played in the conversation.

Remaining voice-note gaps:
- The recording composer now draws a live amplitude waveform from Android's microphone level and keeps that preview visible while the user reviews the recording. The samples are temporary UI state; they are not stored in chat history or reconstructed for received recordings.
- The duration currently comes from the recording timer; it is not yet stored as a first-class attachment field in chat history.

### Privacy and notifications
- Read receipts can be turned on or off from the conversation menu.
- Outgoing typing indicators can be disabled from the conversation menu; disabling them sends a final typing-off signal.
- Private notification content is generic by default.
- The alert settings action requests Android 13+ notification permission when needed, then opens Android's app notification settings.
- Existing stable-ID mute and blocked-peer policy helpers have tests.

Implemented privacy and notification behavior:
- Block and unblock choices are stored locally by stable NeaRer peer ID. The foreground transport service rejects incoming direct and mesh messages from blocked or unverified identities before saving them to the durable inbox or showing notifications. It releases the pending transport key without sending a delivery acknowledgement, so the sender is never told the blocked message was delivered.
- Outgoing direct messages are stopped for blocked peers, and previously queued messages are retired without a Delivered receipt when their retry path sees the block. Blocked peers are filtered from group message delivery, roster sync, community routes and group read receipts. Nearby file and stream payloads, file resumes and HyperTransfer offers are also rejected for blocked or unverified peers. New and queued outgoing file sends are stopped, and active transfers are cancelled when the service sees the peer has been blocked.
- Each direct conversation and group has its own mute choice. The foreground service checks the direct peer ID or group code before posting a new-message alert.
- The direct-chat header shows the blocked state and offers block/unblock and mute/unmute controls. Group information has its own mute/unmute alert control.
- Voice-note recording can be reviewed before sending. Playback and review now include seeking and 1×, 1.5× and 2× speed controls.

Remaining privacy/product work:
- A local metadata store now records pending contact requests, supports accept/decline/block transitions, and adds accepted peer IDs to the existing saved-People list. However, incoming-message routing does not yet place unknown senders into this store, and there is no unknown-sender request screen or report workflow. Do not describe contact requests as complete.
- Profile photo/About visibility controls and disappearing-message timers are not complete.
- Group membership is filtered for blocked peers at delivery time; the underlying saved group roster is not automatically rewritten when a member is blocked.

### People
- One search field filters saved NeaRer IDs, nearby discoveries, trusted people and local phone contacts.
- Phone contacts remain optional; denying the permission does not block ID-based or nearby use.
- Saved NeaRer IDs can be copied.
- Available saved/trusted people can be opened directly in Chats.
- No second contact store or online directory is created.

### Calls
- Voice/video call buttons and call history are intentionally absent.
- Nearby messaging is not a live call transport. Do not add call controls until real voice/video transport, permission handling, interruption recovery and physical-device tests exist.

## Offline and architecture rules
- Reuse the existing identity, trusted peer, message history, nearby transport and file-transfer systems.
- Do not add Firebase, Supabase, Vercel, a cloud chat backend, or a second messaging/contact store.
- Do not recompress or alter user files.
- Never label a message Delivered without the authenticated recipient acknowledgement.
- Do not claim delivery to people who are unreachable.
- Do not claim physical-device validation unless it has been performed.

## Validation
- The feature branch must pass Android CI and relevant JVM tests before merge.
- Physical-phone checks are still required for recording permission, audio focus/interruption, seek/speed behavior, mute delivery, block/unblock on both direct and mesh paths, and battery/background behavior.
- APK generation and physical-phone testing are separate from code review and are not claimed by this document.


## Additional policy foundation added on 2026-12-04

The branch now contains `ChatPrivacyPolicy` and focused JVM tests for:
- placing only verified, unknown, non-blocked peers into a contact-request state;
- allowing a pending request to transition once to an accepted, declined or blocked state;
- separate profile-photo and About visibility rules for everyone, trusted contacts or nobody;
- local disappearing-message expiry windows of 24 hours, 7 days or 90 days, measured from local receive time with overflow protection.

**Integration boundary:** these are tested policy foundations, not finished user-facing features. They are not yet connected to persistent request storage, the unknown-sender inbox/report UI, profile settings, message-history expiry, or automatic cleanup. No remote deletion or cross-device expiry guarantee is claimed. Keep Chats open until those integrations and their end-to-end tests are complete.
