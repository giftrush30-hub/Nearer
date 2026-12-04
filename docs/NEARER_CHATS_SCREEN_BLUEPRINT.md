# NeaRer Chats — Screen Layout Blueprint

This companion turns the approved Chats brainstorm into clear screen layouts. These are text wireframes for the Android app, not screenshots or claims that every control is already implemented.

## 1. Chats inbox

```
┌──────────────────────────────────┐
│  [NeaRer mark]       [Search] [+] │  Navy header
│  Chats                            │
├──────────────────────────────────┤
│  [Favourites, only if present]    │
│  [All] [Unread] [Groups] [Saved]  │
│  [Muted] [Archived]               │
│  ┌──────────────────────────────┐ │
│  │ (A)  Ada                      │ │
│  │      Are we meeting today?    │ │
│  │                         9:42  │ │
│  ├──────────────────────────────┤ │
│  │ (F)  Family group       3 new │ │
│  │      Photo · 4:18             │ │
│  ├──────────────────────────────┤ │
│  │ (M)  Michael                  │ │
│  │      Waiting to send · Hello  │ │
│  │                         8:51  │ │
│  └──────────────────────────────┘ │
│                         [New chat]│
└──────────────────────────────────┘
```

Design notes:
- Navy header; warm cream list background in light theme.
- Search is visible and easy to reach.
- The new-chat action is a clear floating or bottom-corner action.
- Rows are full-width touch areas; overflow actions do not compete with opening a chat.
- Favourites are optional and collapse when empty.
- Show only true unread counts. Do not show “online” unless the peer is currently reachable and presence is known.
- Saved is a separate saved-message view; it is not a fake person or group.

## 2. Search

```
┌──────────────────────────────────┐
│  [Back] Search chats              │
│  [Name, ID, message or file…]     │
│  [All] [Messages] [Media] [Files] │
├──────────────────────────────────┤
│  Recent searches (optional)       │
│                                  │
│  Ada · “meeting”                  │
│  Family group · “Sunday”          │
│  Document · “notes.pdf”           │
└──────────────────────────────────┘
```

Search results show a short matching excerpt, sender, conversation, and date. Tapping a result opens the right conversation and jumps to the matching message. Local search remains available offline.

## 3. One-to-one conversation

```
┌──────────────────────────────────┐
│ [Back] (A) Ada       [Call] [⋮]  │  Navy header
│        Nearby / Not connected    │
├──────────────────────────────────┤
│              TODAY               │
│                                  │
│  ┌──────────────────────┐        │
│  │ Hi! Are you free?    │        │
│  │ 9:40                 │        │
│  └──────────────────────┘        │
│        ┌──────────────────────┐  │
│        │ Yes, I'm free.       │  │
│        │ 9:41 · Delivered ✓   │  │
│        └──────────────────────┘  │
│  ┌──────────────────────┐        │
│  │ Great. See you soon. │        │
│  │ 9:42                 │        │
│  └──────────────────────┘        │
├──────────────────────────────────┤
│ [＋] [Message…              ] [➤] │
└──────────────────────────────────┘
```

Design notes:
- Received bubble: white/neutral.
- Sent bubble: soft gold tint.
- Time and delivery state are small but readable.
- The message list uses the available screen height; it is not trapped inside a tiny fixed-height card.
- Header status is honest: Nearby, Reconnecting, Not connected.
- Call actions are shown only after the call feature is wired and supported.
- The composer grows for multi-line text and moves above the keyboard.
- Attachment and emoji actions stay close to the text field.

## 4. Message action sheet

Long-press a message. Show only actions that apply:

```
┌──────────────────────────────────┐
│ Reply                    React   │
│ Copy                     Forward │
│ Save                     Message info
│ Edit (your eligible message)     │
│ Delete for me                    │
│ Delete for everyone (if allowed) │
│ Report (where relevant)          │
└──────────────────────────────────┘
```

Use plain labels. Do not show Edit for another person's message. Do not show Delete for everyone when the sender or message state does not allow it.

## 5. New chat / choose a person

```
┌──────────────────────────────────┐
│ [Back] New chat                   │
│ [Search name or NeaRer ID…]       │
├──────────────────────────────────┤
│ [Find people nearby]              │
│ [Enter NeaRer ID]                 │
│                                  │
│ Recent people                     │
│ (A) Ada                           │
│ (M) Michael                       │
│ (F) Family group                  │
│                                  │
│ No one nearby? Save an ID and    │
│ chat when a route becomes ready. │
└──────────────────────────────────┘
```

This screen uses the existing People store and stable IDs. It must not ask for a phone number or contacts permission before allowing a NeaRer ID.

## 6. Group conversation

```
┌──────────────────────────────────┐
│ [Back] (G) School group   [⋮]    │
│        18 members                 │
├──────────────────────────────────┤
│       Pinned group information    │
│                                  │
│ (A) Ada: Meeting starts at 10.    │
│                                  │
│ (M) Michael: I will be there.    │
│                                  │
│       [Poll: Meeting place?]      │
│       Hall  ███████               │
│       Library ███                 │
│                                  │
│ (You): Thanks everyone.           │
├──────────────────────────────────┤
│ [＋] [Message…              ] [➤] │
└──────────────────────────────────┘
```

Group messages show the sender's name when needed. Replies, reactions, mentions, announcements, polls, and event cards use the same message timeline so the group does not become a maze of separate screens.

## 7. Group information

```
┌──────────────────────────────────┐
│ [Back] Group information          │
│           (Group mark)            │
│           School group            │
│           18 members              │
│ [Add members] [Share invite]      │
├──────────────────────────────────┤
│ About                             │
│ Pinned messages                   │
│ Shared media                      │
│ Members                           │
│ Permissions                       │
│ Invite link                       │
│ Notifications                     │
│ Disappearing messages             │
│ Report group                      │
│ Leave group                       │
└──────────────────────────────────┘
```

Only show management controls to people who have permission. Owner-only actions must be labelled clearly. Leave and close-group actions are separate.

## 8. Member list

```
┌──────────────────────────────────┐
│ [Back] Members                    │
│ [Search members…]                 │
│                                  │
│ ADMINS                            │
│ (A) Ada · Owner                   │
│ (M) Michael · Admin               │
│                                  │
│ MEMBERS                           │
│ (S) Sarah                         │
│ (D) David                         │
│ (J) Joy                           │
└──────────────────────────────────┘
```

Opening a member shows the profile and actions allowed by the viewer's role. Never expose a member's phone number just because they share a group.

## 9. Poll creation

```
┌──────────────────────────────────┐
│ [Cancel] New poll          [Post] │
│ Question                          │
│ [Where should we meet?]           │
│                                  │
│ Choices                           │
│ [School hall]                     │
│ [Church hall]                     │
│ [+ Add choice]                    │
│                                  │
│ [ ] Allow more than one choice    │
│ [ ] Hide who voted                │
│ [ ] Set a closing time            │
└──────────────────────────────────┘
```

Do not bury the poll settings. If anonymous voting is selected, explain what other members can see. If a poll is closed, keep its final result visible in the group history.

## 10. Group event

```
┌──────────────────────────────────┐
│ [Cancel] New event         [Save] │
│ Event name                        │
│ [Class meeting]                   │
│ Date and time                     │
│ [Choose date] [Choose time]       │
│ Place or link (optional)          │
│ [Add a place or meeting link]     │
│ Details (optional)                │
│ [What should members know?]       │
└──────────────────────────────────┘
```

The event card in the group shows the time, organiser, and RSVP counts. Reminders are optional and follow the user's notification settings.

## 11. Shared media

```
┌──────────────────────────────────┐
│ [Back] Shared media               │
│ [Photos] [Videos] [Files] [Audio] │
│ [Links] [Pinned]                  │
│                                  │
│ Recent items                      │
│ [file row / thumbnail]            │
│ [file row / thumbnail]            │
│ [file row / thumbnail]            │
└──────────────────────────────────┘
```

This is a list/grid of real received items, not a duplicate file library. Opening an item returns to its original message. Storage cleanup removes only the selected local copy and explains that it does not delete the sender's copy.

## 12. Calls

Calls screen should appear only when real calling support is available:

```
┌──────────────────────────────────┐
│ Calls                    [Search] │
│ [All] [Missed]                    │
│                                  │
│ (A) Ada                 9:15 AM   │
│     Incoming voice · 4 min        │
│                                  │
│ (M) Michael             Yesterday│
│     Missed video call             │
└──────────────────────────────────┘
```

Active call:

```
┌──────────────────────────────────┐
│                                  │
│             (A)                  │
│             Ada                  │
│          Connecting…             │
│                                  │
│ [Mute] [Speaker] [Video]         │
│              [End]               │
└──────────────────────────────────┘
```

Never display a working call control unless it is connected to a real supported call transport. Internet and local nearby calling must be labelled separately.

## 13. Important system states

- **Offline:** “Not connected. Your saved chats are still here.”
- **Waiting:** “Waiting to send” only after the message is saved locally.
- **Delivered:** only after an authenticated receipt.
- **Read:** only after a valid read receipt and when enabled.
- **No search results:** “No results found. Try another word.”
- **No contacts permission:** “You can still use NeaRer ID and Nearby.”
- **Group invite expired:** “This invite has expired. Ask a group admin for a new one.”
- **Join request pending:** “Request sent. Waiting for a group admin.”
- **Transfer paused:** “Transfer paused. You can try again when the connection is ready.”

## 14. Tap and navigation rules

- Tap a conversation row: open that conversation.
- Tap a message search result: open the conversation at that message.
- Tap a person's name or avatar: open their profile.
- Tap group title: open group information.
- Tap a pinned message: jump to its original position.
- Tap a shared item: open the item and provide a way back to the original message.
- Tap an unread count: open the conversation and mark it read only when the conversation is actually viewed.
- Tap a connection state: explain what it means in plain language.
- Back from a conversation: return to the same inbox position and preserve the current filter/search state.

## 15. Design review checklist

- The inbox is recognisable at a glance.
- The message list gets most of the screen.
- One-to-one chat is not squeezed into a small card.
- The composer is always easy to reach.
- Group tools are organised under Group information.
- People and identity are shared with the People destination.
- Calls are not shown as ready before the transport exists.
- Offline states are honest and calm.
- Every icon has a text label or accessible description.
- The selected navy, cream, and gold identity remains consistent.
