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

Known voice-note gaps:
- No waveform is shown because no real waveform renderer is connected.
- Preview seeking and playback-speed controls are not yet implemented.
- The duration currently comes from the recording timer; it is not yet stored as a first-class attachment field in chat history.

### Privacy and notifications
- Read receipts can be turned on or off from the conversation menu.
- Outgoing typing indicators can be disabled from the conversation menu; disabling them sends a final typing-off signal.
- Private notification content is generic by default.
- The alert settings action requests Android 13+ notification permission when needed, then opens Android's app notification settings.
- Existing stable-ID mute and blocked-peer policy helpers have tests.

Known privacy/notification gaps:
- The mute policy is not yet connected to an end-to-end per-conversation notification delivery path.
- Blocked-peer identity policy is not yet enforced across every incoming message and group-membership path.
- Contact-request controls, unknown-sender inbox and report workflows are not complete.
- Profile photo/About visibility controls and disappearing-message timers are not complete.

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
- APK generation and physical-phone testing are separate from code review and are not claimed by this document.
