# NeaRer Chats — Complete Product and Screen Design

Status: design baseline for the Chats department
Branch: `design/nearer-chats-complete`
Base: `main`
Last updated: 2026-12-04

> This document records the complete Chats brainstorm as one product design. It is a design specification, not proof that every listed feature is implemented. Existing code and verified capabilities are identified separately from planned UI or future transport work.

## 1. Product promise

**NeaRer Chats keeps people close, even when mobile data is unavailable.**

Chats should feel familiar from the first use, with the clarity of WhatsApp, but retain NeaRer's own identity and nearby-first purpose. It must be easy for a first-time smartphone user, fast on modest Android phones, private by default, and honest about connection state.

Core rules:

- A person can start with a display name and a locally created NeaRer ID. A phone number is optional.
- Do not require an email address, password, cloud account, or phone number to use nearby messaging.
- Use the existing NeaRer identity, trust store, conversation history, encrypted queues, Nearby transport service, and file-transfer system. Do not create a second identity or messaging engine.
- Do not promise delivery to an unreachable person. Do not call a message delivered until the recipient's authenticated acknowledgement confirms durable receipt.
- A delivery acknowledgement is not a read receipt.
- Nearby chat can work without mobile data when a supported peer-to-peer route exists. Remote messaging across the internet is not implied.
- Never claim that group calls, mesh relay, or full process-death recovery work unless those features have been separately implemented and tested.
- Keep the experience useful when the phone is offline: saved conversations and local history remain readable.

## 2. Visual identity and design system

### Chosen direction

Use the selected second Chats direction:

- Deep navy for the top app area and strong brand surfaces.
- Warm cream or soft ivory for the main reading area in the light theme.
- Gold/yellow for the main action, selected state, important highlights, and NeaRer identity.
- White and deep navy text with strong contrast.
- Mint/green only for a real positive state such as connected or delivered; never use it as decoration.
- The original NeaRer logo remains unchanged. Do not redraw, replace, or invent a new logo.

The app-wide palette already exists in `NeaRerDesignSystem.kt`. New Chats surfaces should use shared tokens and add carefully named tokens only when needed. Do not add random blues, bright gradients, or a different colour system inside Chats.

### Light and dark themes

Light theme:
- Navy top bar.
- Warm cream conversation canvas.
- White or very light message cards.
- Sent messages use a pale gold tint with dark text.
- Received messages use white with dark text.
- Gold is used for selected controls, not large blocks behind paragraphs.

Dark theme:
- Midnight navy canvas.
- Raised navy surfaces.
- Warm gold action colour.
- White primary text and muted blue-grey supporting text.
- Keep message bubbles easy to tell apart without relying on colour alone.

### Writing and type

- Use Android's default sans-serif / Roboto-like font.
- Keep text natural, short, and friendly.
- Use clear headings and readable message previews.
- Avoid all-caps labels except small section labels where they genuinely help.
- Avoid technical terms in the user interface. Use plain words such as “Not connected”, “Waiting to send”, “Delivered”, and “Try again”.
- Body text should normally be at least 14sp; supporting labels should remain readable and not become tiny.
- Do not bold every line. Use bold only for names, titles, and important actions.

### Shape, spacing and motion

- Use rounded cards and message bubbles with a consistent corner system.
- Keep tap targets comfortable for thumbs.
- Use short, calm transitions. No long entrance animation, constant pulsing, or distracting effects.
- Avoid large shadows and excessive cards inside cards.
- Support small screens and font scaling without clipping.
- Use lazy lists for long inboxes and message histories.

## 3. Chats navigation and screen map

Chats is a main app destination. Preserve the current five app destinations unless a separate app-wide navigation decision is made:

1. Home
2. Chats
3. Share
4. People
5. More

Chats opens by default after onboarding.

Within Chats, use a simple top-level switch between **Messages** and **Calls** only when the Calls screen is ready. Do not add many nested tabs. Search and filters remain easy to reach.

The People destination owns the full address book and discovery tools. Chats may provide shortcuts to start a new conversation, open a person's profile, or add a new person, but must not create a competing contacts store.

### Main screen map

- Chats inbox
- Search
- New chat / choose a person
- One-to-one conversation
- Group conversation
- Group information and member list
- Shared media and files
- Pinned messages
- Saved messages
- Message information
- Calls list and call detail (when call support is implemented)
- Chat and privacy settings

## 4. Chats inbox

### Header

- NeaRer identity and “Chats” title.
- Search button or search field.
- New chat action.
- Optional overflow menu for settings and archived chats.
- Keep the original NeaRer logo treatment.

### Quick access

- Pinned conversations appear first.
- Favourites may appear as a small, optional row; they must not push the conversation list too far down.
- Unread counts must be clear and must not be shown as decorative badges.
- Archived conversations stay out of the main list until opened from Archive or a new-message rule explicitly returns them.

### Conversation rows

Each row shows:
- Avatar or simple initials.
- Display name.
- Last message preview or a clear media label such as “Photo”, “Voice message”, or “Document”.
- Time or date.
- Unread count where relevant.
- A subtle pin or mute mark when relevant.
- Honest pending/offline state when the latest outgoing message has not been delivered.

Do not show a fake online status or imply that a remote person is currently reachable merely because their conversation is saved.

### Filters

Provide simple filters:
- All
- Unread
- Groups
- Favourites
- Archived

Muted chats remain in All but do not make noise. Saved messages is a separate destination, not a fake conversation filter.

### Inbox actions

Swipe or long-press actions:
- Pin / unpin.
- Mark unread / read.
- Mute / unmute.
- Archive.
- Delete conversation from this phone.
- Open chat details.

Destructive actions require a clear confirmation and explain whether they affect only this phone or every participant.

### Search

Search can cover:
- Names.
- NeaRer IDs.
- Message text.
- Group names.
- Shared file names.
- Dates and media types.

Search must work on locally stored data while offline. If a feature needs an online directory or remote lookup, show that it is unavailable instead of pretending local search failed.

### Empty and connection states

- New user: “Your chats will appear here. Start a conversation with someone nearby.”
- No results: “No chats found. Try another name or word.”
- Offline but history exists: keep the inbox visible and show a small “Offline — saved chats are still here” note.
- No route to a person: “Not connected. Your message will wait here until NeaRer can reach them.” Only show this waiting state if the message was actually saved to the outgoing queue.
- Never use a global warning banner that makes the entire app look broken when only one peer is unavailable.

## 5. One-to-one conversation

### Conversation header

Show:
- Back button.
- Avatar.
- Display name.
- NeaRer ID inside profile details, not as a long noisy subtitle.
- Connection state such as “Nearby”, “Not connected”, or “Reconnecting”.
- Voice/video call actions only when that call type is actually supported.
- Overflow menu for profile, search, mute, media, and privacy settings.

Do not show last-seen or online presence unless the person has enabled it and the state is genuinely known.

### Message bubbles

- Received messages use a neutral light surface.
- Sent messages use a soft gold-tinted surface.
- Keep timestamps small but readable.
- Keep delivery state separate from the message body.
- Long messages wrap naturally.
- Consecutive messages from one person may group visually while keeping time and sender context clear.
- Support links, plain text, emoji, photos, videos, documents, and audio attachments.
- Preserve original media. Do not silently shrink, crop, recompress, or change a file.

### Message states

Use these meanings consistently:
- **Sending** — the phone is trying to send.
- **Waiting** — saved locally and waiting for a route.
- **Delivered** — the other device acknowledged durable receipt.
- **Read** — the other person opened the conversation and read receipts are enabled.
- **Failed** — sending failed and the user can retry.

Do not treat a Nearby send callback as proof of delivery. Do not use the same icon or label for Delivered and Read.

### Message actions

Long-press a message to show only relevant actions:
- Reply.
- Copy.
- Forward.
- Save.
- React.
- Edit (only for the sender and within the allowed edit window).
- Delete for me.
- Delete for everyone (only where sender and protocol rules permit).
- Message info.
- Report.

Delete for me removes the local copy only. Delete for everyone is a new authenticated event and cannot erase screenshots, exports, or copies outside NeaRer. Explain this clearly.

### Replies and reactions

- A reply shows a compact preview of the original message.
- Tapping the preview jumps to the original.
- Reactions sit below the message and show who reacted when opened.
- Keep the main message list uncluttered.
- Do not create complicated multi-level threads for ordinary one-to-one chats.

### Composer

The message composer contains:
- Attachment button.
- Emoji button.
- Text field.
- Send button when text is present.
- Microphone button when the field is empty and voice-note support is ready.

Composer behavior:
- Text stays in the draft if the user changes screens and returns.
- Send is disabled for empty or whitespace-only text.
- Keyboard should not cover the newest message.
- Attachments open a simple chooser: Photos, Videos, Music/Audio, Documents, and Other files.
- Never make QR pairing a requirement for ordinary chat.

### Voice notes

The intended experience:
- Tap and hold or tap to start recording, with one clear interaction pattern.
- Show recording time and a visible recording state.
- Allow lock-to-record, cancel, preview, send, and playback.
- Show a waveform only when it can be drawn from actual audio data.
- Playback controls: play/pause, seek, and 1x / 1.5x / 2x where supported.
- Stop and release recording safely when cancelled, when permission is lost, or when the user leaves the composer.
- Voice notes are file attachments sent through the existing transfer system, not huge encoded message packets.
- Never record silently in the background.

Current code has voice-note metadata/policy foundations and a composer helper, but the complete visible recording, playback, and transfer flow must be audited before it is called finished.

### Media and documents

- Show a clear preview for images, videos, audio, and documents.
- Show file name, type, size, and transfer state.
- Let the receiver open or save the original file.
- Keep downloads and received files connected to the existing Share/File Centre rather than making another storage system.
- Interrupted transfer recovery must reflect what the transfer engine really supports.
- Never claim unlimited practical file size: there is no app-level fixed cap, but storage, Android providers, memory, and connection stability still apply.

### Chat tools

- Search within this conversation.
- View shared media and files.
- View pinned messages.
- Save important messages.
- Mute notifications.
- Change wallpaper only if this can be done without adding a large asset burden.
- Set disappearing messages: Off, 1 day, 7 days, or 90 days.
- Block or report a person.
- Open profile and privacy settings.

Disappearing messages:
- Explain the timer before enabling it.
- Show a visible notice in the chat.
- Do not retroactively change old messages.
- Expiry is best-effort across devices; offline devices may not receive the expiry event immediately.
- Do not promise that expiry removes screenshots or exported copies.

## 6. People and contacts connection

People remains the owner of contacts and discovery. Chats must use the same stable NeaRer identity and saved contact labels.

People screen areas:
- All contacts.
- Add by NeaRer ID.
- My ID / copy ID.
- My QR code (optional shortcut, never required).
- Contact requests.
- Nearby people.
- Contact labels.
- Blocked people.
- Unknown senders.

Rules:
- NeaRer ID is the main identity; phone number is optional.
- Phone contact permission is optional. Denying it must not block NeaRer.
- Local labels such as Family, Friends, School, Work, Church, and Business are private to the user.
- A contact card shares only the fields the sender chooses.
- Nearby discovery is opt-in, temporary, and must not expose exact location.
- A person is not added automatically just because they are discovered.
- Unknown senders are separated from saved contacts.
- Contact requests can be accepted, declined, blocked, or reported.
- Do not reveal phone numbers to group members by default.

## 7. Group messaging

### Group creation

Create a group with:
- Group name.
- Optional group picture.
- Short description.
- Selected contacts or entered NeaRer IDs.
- Optional group type/label: Family, Friends, School, Church, Business, Community, or Project.

The group should be usable without a picture. Do not force the user to choose one.

### Roles and permissions

Roles:
- Owner.
- Admin.
- Member.

Owner controls ownership and appoints/removes admins. Admins manage everyday group settings within the owner's rules. Members can chat and share according to group permissions.

Permission choices:
- Who can send messages: everyone / admins only.
- Who can edit group details: admins / everyone.
- Who can add members: admins / everyone.
- Who can pin messages: admins / everyone.
- Who can start group calls: everyone / admins only (only when calling is implemented).

All role changes must be visible in group activity. An admin must not silently take ownership.

### Invites and join requests

Ways to invite:
- Select saved contacts.
- Enter a NeaRer ID.
- Share an invite link.
- Show a QR invite as an optional shortcut.

Invite link controls:
- Turn link on or off.
- Regenerate link.
- Set expiry.
- Set a join limit.
- Require admin approval.
- Cancel link immediately.

Cancelled and expired links must stop working. Before joining, show group name, picture if any, description, and enough membership information to help the person recognise the group.

Join requests show the person's name, avatar, NeaRer ID, invitation route, and request date. Pending requests must not be duplicated during slow or offline delivery.

### Announcements and mentions

Announcements:
- Admins can publish an announcement.
- Announcements are visually distinct but still part of the group history.
- Members can react.
- Replies can be allowed or disabled.
- Announcements can be pinned.
- Notifications respect mute settings.
- An announcements-only group mode may be offered for schools, churches, and organisations.

Mentions:
- Typing @ opens a member list.
- Mention one person or several people.
- @everyone is restricted to admins or a group setting.
- Mentioned people receive alerts only if their notification preferences allow it.
- Tapping a name opens the member profile.

### Replies and polls

Replies:
- Show a small preview of the original message.
- Tap to jump to the original.
- Keep replies in the main timeline by default.
- Do not force users into a complicated thread system.
- Allow reactions on individual replies.

Polls:
- Question and at least two choices.
- Single-choice or multiple-choice.
- Optional anonymous voting.
- Optional closing time.
- Live result count.
- Change vote only when the creator's poll rules allow it.
- Creator or authorised admin can close the poll.
- Results must not count duplicate retries twice.
- If votes are created offline, sync them safely and show that results may be waiting to update.

### Group events

A group event may include:
- Name.
- Date and time.
- Optional place or meeting link.
- Description.
- Organiser.
- Going / Not going / Maybe responses.
- Optional reminder.

Events should stay simple. Do not build a full calendar inside Chats.

### Shared group media

Group information includes a shared area with:
- Photos.
- Videos.
- Documents.
- Audio.
- Links.
- Pinned messages.

Allow search, sort by date, filter by sender, open the original message, and save a file locally. Keep original file bytes and reuse the existing file-transfer and file-centre systems.

### Member list and activity

Member list:
- Search members.
- View admins.
- View roles.
- View pending join requests.
- Add or remove members when permitted.
- Open a member's profile.

Activity history records only important changes:
- Group created.
- Member joined or left.
- Admin appointed or removed.
- Group details changed.
- Permissions changed.
- Invite link reset.
- Group closed.

Do not fill this history with every ordinary chat message.

### Group moderation and safety

- Remove a member where authorised.
- Restrict posting where supported.
- Report a message, member, or group.
- Block a person without pretending this removes them from every shared space.
- Explain what blocking changes inside a group.
- Keep moderation actions visible and record important changes.
- Do not silently erase other people's local copies.
- A slow-mode setting may be considered for very large groups, but it must not make normal small groups harder to use.

### Leaving, closing, and ownership

- A member can leave without asking.
- If the owner leaves, require ownership transfer first.
- Closing a group is an owner action and must be clearly confirmed.
- Remaining members see that the group has closed.
- Local history remains on a person's phone unless that person chooses to delete it.
- Deleting a group from one phone must not pretend to delete every participant's copy.

### Group disappearing messages

- Group timer options: Off, 1 day, 7 days, 90 days.
- Show a visible system notice when the timer changes.
- Do not apply a new timer retroactively.
- Offline devices may process expiry later when they reconnect.
- Do not promise deletion of screenshots, exports, or copies saved outside the app.

### Group notifications

Choices:
- All messages.
- Mentions and replies only.
- Muted.

Optional custom sound and quiet hours may be added if the controls remain simple. Mentions, replies, and announcements must obey the user's selected rules.

### Small and large groups

Small groups should feel like a normal conversation. Large groups need:
- Member search.
- Clear admin labels.
- Pinned group information.
- Announcements.
- Join approval.
- Better mute controls.
- Bounded list loading.
- Spam and reporting tools.

Do not add separate complicated group products for school, church, business, or NYSC. Use optional group labels and permissions.

## 8. Calls

Calls should have a familiar, calm design, but must not be shown as working until a real call transport exists.

Call screen design:
- Person or group name.
- Clear voice or video call label.
- Connecting / ringing / connected / reconnecting / ended state.
- Mute.
- Speaker.
- Camera on/off.
- Switch camera.
- Participant list for group calls.
- Leave/end call.
- Clear network quality and permission messages.

Call history:
- Incoming.
- Outgoing.
- Missed.
- Declined.
- Call duration only when a call actually connected.
- Tap a record to call again only when supported.

Important limits:
- Nearby messaging does not automatically provide live voice calling.
- Internet calls require a working internet route.
- Local nearby voice communication is a separate feature and needs its own design, permission, transport, and device testing.
- Never show a call button that appears active if it is not wired to a supported call feature.
- Do not claim that calls work offline until a tested local voice transport is actually available.

## 9. Privacy, safety, and user control

- Read receipts can be switched off.
- Typing indicators are short-lived and should not be saved as messages.
- Last-seen/online visibility is optional and must reflect real knowledge.
- Profile photo and About visibility need clear choices.
- Contact requests can be limited.
- Nearby discovery is off unless the user starts it.
- Block and report are easy to find.
- Unknown senders do not become contacts automatically.
- Private message notifications should hide message content by default where the user chooses.
- Do not expose a person's phone number or contact list to other members.
- Do not claim that screenshots can be prevented.
- Security codes and first-contact approval must remain separate from a public NeaRer ID.

## 10. Offline-first behaviour and honest delivery

### What should work without internet

When a suitable nearby route exists:
- Discover nearby NeaRer devices.
- Ask for connection approval.
- Send direct messages.
- Send group messages to currently reachable group members, within the current verified group transport limits.
- Exchange supported files through the existing nearby transfer path.
- Read locally saved conversation history.
- Search local messages and saved contacts.
- Draft messages while offline.

### What must not be overstated

- A saved NeaRer ID cannot find a person across the internet by itself.
- A nearby group message does not guarantee delivery to members who are not currently reachable.
- Current nearby group fan-out and direct encrypted delivery must not be described as global cloud sync.
- Mesh relay remains disabled unless separately enabled after its security gates.
- Live calls are not included in the existing nearby chat transport.
- Durable queueing does not guarantee survival of force-stop, every OEM battery policy, radio shutdown, or storage failure.

### Message lifecycle

1. Create a stable message ID.
2. Save the outgoing message and attachment reference locally.
3. Attempt delivery through the existing authenticated route.
4. Show Sending while the send is in progress.
5. If no route is available, show Waiting only after local persistence succeeds.
6. Accept Delivered only after the authenticated recipient acknowledgement.
7. Show Read only after a separate valid read receipt and only when enabled.
8. On retry, preserve the same message ID and prevent duplicate bubbles.
9. If delivery fails permanently, show a useful reason and a Retry action.

### Group lifecycle

- Group membership and permissions need stable versioned changes.
- A delayed or duplicate membership event must not add or remove a member twice.
- A message must be checked against the correct group membership and sender identity.
- Delivery state is per recipient, not one group-wide green tick.
- Conflicting admin changes need a safe, visible resolution rule.
- Offline group changes must not silently overwrite newer accepted changes.

## 11. Accessibility, performance, and storage

- Support Android 8+ as the current minimum; do not raise the minimum for decorative UI.
- Keep screens usable on narrow phones and with larger system text.
- Provide content descriptions for icons and controls.
- Do not use colour alone to explain delivery or connection state.
- Keep animations optional and short.
- Use lazy rendering for long lists.
- Load thumbnails only when needed.
- Avoid keeping full-size photos, videos, or audio files in memory.
- Keep message history bounded and preserve the existing history retention policy.
- Save drafts and local preferences safely.
- Do not duplicate received media into multiple app folders.
- Keep the app responsive on low-memory devices and while the phone is on battery saver.
- Do not add a large default sticker/GIF pack. Let people add packs or use small built-in items.

## 12. Plain-language interface wording

Preferred wording:

| Situation | User-facing wording |
|---|---|
| No saved chats | “Your chats will appear here.” |
| No route to a person | “Not connected” |
| Saved outgoing message | “Waiting to send” |
| Send in progress | “Sending…” |
| Authenticated receipt | “Delivered” |
| Valid read receipt | “Read” |
| Connection lost | “Connection lost. Your saved chats are still here.” |
| Nearby search active | “Looking for people nearby…” |
| Contact not found locally | “This ID is saved. NeaRer has not found this person nearby yet.” |
| File transfer paused | “Transfer paused” |
| Retry available | “Try again” |
| Empty search | “No results found.” |
| Read receipts disabled | “Read receipts are off.” |

Avoid wording such as “peer endpoint”, “fan-out”, “transport”, “mesh route”, “acknowledgement”, or “deduplication” in normal user screens.

## 13. Current implementation: what exists and what remains

This section prevents the design from being mistaken for shipped functionality.

### Already represented in main (per the existing Messaging integration register and README)

- Native Kotlin / Jetpack Compose app.
- Nearby discovery, connection approval, and authenticated encrypted direct messages.
- Encrypted durable direct-message outbox and authenticated delivery acknowledgements.
- Local recent-message history and encrypted pending-message storage.
- Service-owned Nearby transport and durable incoming inbox.
- Existing inbox/search/pin and message-action policy foundations.
- Reply, edit, reaction, delete, delivery-label, retry, and recovery policy foundations.
- Read-receipt and typing policy files are present; their complete end-to-end UI and lifecycle behaviour still needs verification.
- Nearby group creation/joining, locally stored membership/history, and group messaging foundations.
- People screen and saved NeaRer ID foundations.
- Nearby file transfer with progress, cancellation, and integrity checks.
- Private notification policy and background-notification work require end-to-end audit before claiming full coverage.
- Voice-note metadata/policy foundations exist; the complete recording, playback, and send experience is not yet proven complete.

### Not to be claimed complete without further work

- Complete polished Chats inbox and all filter/search interactions.
- Full contact request, QR, labels, unknown-sender, and blocked-user experience.
- Complete group invitations, join approval, roles, announcements, mentions, polls, events, media gallery, moderation, and group lifecycle UI.
- Fully wired forwarding and voice-note recording/playback.
- Real group voice/video calls.
- Global online directory or cloud sync.
- Guaranteed background availability on every Android device.
- Physical multi-phone acceptance.

### Existing source areas to reuse

- `PremiumChatsScreen.kt` — current Chats and conversation UI.
- `PeopleScreen.kt` — current People and local contact UI.
- `NeaRerDesignSystem.kt` — palette, typography, spacing, and app navigation.
- `MainActivity.kt` — current app routing and transport/UI integration.
- Existing chat policy, inbox, outbox, identity, Nearby service, community, notification, and transfer classes.

Do not create a second chat screen, second contact store, second identity store, or second file-transfer engine. Any redesign must be integrated into these existing ownership boundaries.

## 14. Design acceptance checklist

### Visual
- [ ] Selected navy + warm cream + gold direction is used consistently.
- [ ] Original NeaRer logo is preserved.
- [ ] Roboto-like Android sans-serif remains readable.
- [ ] Light and dark themes both work.
- [ ] No decorative colour overload or excessive cards.
- [ ] Small screens and large text do not clip.

### Inbox and direct chat
- [ ] Inbox rows show name, preview, time, unread state, and honest delivery state.
- [ ] Search and filters work on local data.
- [ ] Pin, archive, mute, mark unread, and delete actions have clear outcomes.
- [ ] Direct chat has clear connection and message states.
- [ ] Reply, reaction, edit, forward, save, and delete actions follow permission rules.
- [ ] Composer preserves drafts and handles keyboard safely.
- [ ] Attachments preserve original files.
- [ ] Voice-note controls are only shown when fully wired.

### People
- [ ] NeaRer ID remains primary and phone number remains optional.
- [ ] Contact permission can be declined without blocking the app.
- [ ] Discovery is user-controlled and does not expose exact location.
- [ ] Contact requests and unknown senders are separate.
- [ ] Labels and blocks are local and clear.

### Groups
- [ ] Group creation and invitations are understandable.
- [ ] Owner, admin, and member roles are clear.
- [ ] Join requests and invite links have safe controls.
- [ ] Permissions, announcements, mentions, polls, and events behave predictably.
- [ ] Shared media reuses existing file handling.
- [ ] Member removal, leaving, ownership transfer, and group closure are clear.
- [ ] Group delivery is shown per reachable recipient where supported.
- [ ] Offline changes do not create duplicate or conflicting membership state.

### Calls
- [ ] Call UI is hidden or clearly marked unavailable until a real call transport is ready.
- [ ] Voice/video permission prompts are clear.
- [ ] Internet and local-call requirements are not confused.
- [ ] Call history records only real call events.

### Offline, privacy, and quality
- [ ] No false Delivered or Read status.
- [ ] No cloud, internet, or mesh capability is implied when absent.
- [ ] Existing encryption, queues, service ownership, and file transfer are reused.
- [ ] No duplicate identity, contact, conversation, or media store is added.
- [ ] JVM tests, manifest checks, and relevant UI/regression checks pass before merge.
- [ ] Physical-device checks are recorded separately from CI.
- [ ] APK generation remains off unless explicitly requested.

## 15. Delivery plan

This is one complete Chats design programme, not a set of unrelated redesigns.

1. Audit the current mainline Chats, People, design-system, and routing screens.
2. Reconcile useful off-main Messaging branches against main; port only missing, compatible work.
3. Apply the approved visual system to the inbox and conversation screens.
4. Complete the People-to-chat path without creating another contacts store.
5. Finish group creation, member management, invitations, permissions, and group information.
6. Add group replies, polls, events, and shared media where the current data/transport layer can support them.
7. Complete direct-chat forwarding and voice-note UI using the existing transfer engine.
8. Add Calls UI only when its real transport and permissions are ready.
9. Run tests and review the complete branch against current main.
10. Merge only after required checks and review pass; do not claim physical-device validation unless it has actually been performed.
