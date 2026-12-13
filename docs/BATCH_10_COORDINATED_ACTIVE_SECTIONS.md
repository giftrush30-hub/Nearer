# Batch 10 — Coordinated active-section integration

## Scope
This batch coordinates the four active NeaRer destinations: Home, Chats, Share and Games. Studio and all Coming Soon departments are out of scope.

## Home
- Keep the royal navy-and-gold theme and existing avatar.
- Use a real Online/Offline switch connected to the existing mode callback.
- Keep Chats, Share, Games and Nearby easy to find without restoring the removed Flash, invite or directory cards.
- Use short, everyday wording.
- Preserve the existing Nearby status priority: live connected/scanning state before setup guidance.

## Chats
- The message presentation polish is merged separately in PR #720: improved message area spacing, wider bubbles and clearer edited labels.
- Existing message transport, local history, online polling and navigation are unchanged by this batch.

## Share
- Phone media remains indexed through MediaStore and the File Centre uses the indexed collection for its grid/list presentation.
- Installed apps remain available in the Apps picker; app sharing retains split-APK handling and integrity checks.
- Nearby transfer transport and speed reporting are unchanged.
- Relay/mesh forwarding remains off pending consent and safety work.

## Games
- Classic Ludo remains the active game.
- Ludo rules, turn state and sound effects are unchanged in this batch.
- Automated rule/engine tests are part of the Android JVM test suite; real two-phone play still needs device testing.

## Validation boundaries
- Run NeaRer wording validation, Android source validation, and messaging JVM/manifest validation on the exact batch head.
- No APK build, emulator run, or Studio work is included.
- Automated checks do not replace physical-phone checks for radio discovery, real file selection/transfers, or two-player Ludo.
