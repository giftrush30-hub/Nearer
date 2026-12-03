# NeaRer Premium Visual Design System

Status: first implementation foundation, subject to product-owner review and device validation.

## Product design promise

NeaRer should look premium, feel familiar, remain extremely easy to understand, and work well on affordable Android phones. The interface must express the existing NeaRer identity rather than imitate another app. Deep navy is the foundation; royal blue supports selected brand surfaces; gold is the primary brand accent for calls to action and emphasis. Mint is reserved for semantic feedback such as connected, successful or ready states, not used as a competing brand accent. WhatsApp is a reference for readable conversation design and familiar interaction patterns only.

## Non-negotiable product constraints

- Offline-first remains a product and architecture requirement. Do not introduce a cloud dependency to support the visual redesign.
- Preserve existing messaging, identity, nearby connection, transfer, Library, Studio, Games, Community, Business, Movies and Wallet behavior.
- Do not load every department at startup. Load a department when the user opens it; keep Home shortcuts lightweight.
- Do not invent connectivity, delivery, read, payment, streaming, backup or availability states.
- Use plain language. Prefer short labels and direct instructions.
- Avoid unnecessary animations, large image downloads, decorative video, oversized assets and heavy background work.
- Preserve Android 8 / API 26 as the current minimum target unless a separately reviewed compatibility decision changes it.
- Report source changes, CI validation, merged status and physical-device testing separately.

## Brand identity and colour tokens

The official emblem and wordmark remain governed by `brand/BRAND_COLOURS.md`. Never redraw or replace the approved diagonal-sweep emblem.

### Brand colours
- Signature blue: `#005091`
- Signature gold: `#FFC928`
- Emblem white: `#FFFFFF`
- Wordmark: “Nea” white, “R” gold, “er” white.
- Tagline: “NeaRer You, NeaRer Everything”.

### Application surfaces
Retain the established dark visual language already used by the app:
- Midnight navy canvas: `#101A2B`
- Deep navy panel: `#1A2940`
- Raised blue panel: `#203858`
- Subtle outline: `#26364D`
- Existing action blue: `#2563EB`
- Gold highlight: `#FFD12D`
- Mint connection/success state: `#69E0C0`
- Primary text: `#F6F8FC`
- Secondary text: `#A8B6C9`

The official logo artwork keeps its own exact brand colours. Supporting app surfaces may use the established midnight/blue palette. Gold is an accent, not a body-text colour or a full-screen fill. Mint is reserved for live connection and positive status. Red/destructive colours are reserved for destructive actions. Do not introduce unrelated purple, terracotta or pastel palettes.

### Light theme
A light theme is a planned supported mode, not permission to invent a second brand. Define and contrast-test a coordinated neutral surface palette before implementation. Keep signature blue and gold as restrained brand accents; do not put gold small text on white. Dark mode remains first-class.

## Typography and writing

- Use the Android system sans-serif / Roboto family as the baseline.
- Use a small, consistent type scale: display, screen title, section title, body, supporting text, label and timestamp.
- Use regular weight for body and previews; medium weight for names and controls; bold only for hierarchy.
- Support system font scaling; do not clip enlarged text.
- Keep line lengths comfortable and allow labels to wrap where needed.
- Use sentence case for navigation, headings and buttons. Avoid unnecessary ALL CAPS.
- Prefer words people already know: “Chats”, “People”, “Share”, “Books”, “Edit video”, “Find nearby people”.
- Use one action per button. Avoid technical terms such as transport, mesh route, codec, endpoint and persistence in ordinary user-facing copy.
- Be honest and specific. “Queued” is not “Sent”; “Delivered” requires the intended peer's acknowledgement; a delivery acknowledgement is not a read receipt.
- Keep WhatsApp as a reference for readability and familiar chat conventions, never as a source for copying its exact screens, brand assets or distinctive visual identity.

## Layout, shapes and iconography

- Design for compact phones first, then adapt to medium and expanded windows.
- Use a one-pane layout on compact phones; use additional panes only when the available width makes them useful.
- Use consistent 4 dp spacing increments and a small set of corner radii.
- Keep touch targets at least 48 dp.
- Use recognizable, consistent outline icons with text labels for primary navigation.
- Use whitespace and grouping before adding extra cards, borders or shadows.
- Avoid nested cards, excessive pills, unnecessary gradients and glowing effects.
- Keep primary actions easy to reach with one hand.
- Respect Android system bars, gesture navigation and display cut-outs.

## Navigation and information architecture

### First-run destination
After onboarding, open Chats directly. Do not force users through a dashboard before they can message.

### Home
Home is a separate, lightweight discovery destination. It introduces departments and provides clear shortcuts; it is not a feed that loads all department data. Keep the top area calm: NeaRer wordmark, profile access and search. Organise shortcuts into understandable groups such as Connect, Create and Discover. Show recent activity only when real local activity exists.

### Chats
Chats remains the communication centre and the default first-run destination. Keep the inbox focused on conversations: avatar, name, message preview, timestamp and truthful unread state. Do not place department advertisements or large dashboard cards in the inbox.

### Primary navigation
Use a maximum of five clearly labelled top-level destinations on compact phones. The final set must be agreed against the existing routes before changing navigation. Candidate structure: Home, Chats, Share, People/Community, More. Do not remove or strand existing Games, Communities, Nearby, File Hub, Studio, Library, Movies, Business Center or Wallet routes. Secondary destinations belong in a clearly organised More area or within their parent department.

### More and department discovery
Group departments by purpose, not by implementation team:
- Connect: People, Communities.
- Create: Studio and Film School.
- Read and watch: Library and Movies.
- Play: Games.
- Tools: Fast Share, Business Center, File Hub and other utilities.
- Wallet: clearly marked “Coming soon” until real payment services and release requirements are complete.

Do not show a working-looking payment control while Wallet is unavailable. A Coming Soon entry is informational and must not imply funds can be deposited, withdrawn or transferred.

## Onboarding experience

Keep first-run setup short and skippable wherever data is optional.

1. Welcome: approved emblem, wordmark, tagline and one “Get started” action.
2. Your name: one required display-name field; phone number remains optional and clearly explained.
3. A little about you: six friendly questions, one at a time; answers are optional, saved on the device when setup is completed, and can be skipped. Interests allow more than one choice.
   - “Which words feel like you?” — Calm, Adventurous, Creative, Funny, Thoughtful, A little of everything.
   - “What would you love to do here?” — Chat with friends, Share files, Meet people, Join groups, Play games, A bit of everything.
   - “What do you enjoy?” — Music, Technology, Sports, Art, Learning, Movies. Pick more than one.
   - “What matters most to you?” — Privacy, Real friendship, Creativity, Community, Freedom, Keeping things simple.
   - “What do you like doing in your free time?” — Listening to music, Reading, Gaming, Creating things, Exploring, Relaxing.
   - “How should NeaRer feel when you use it?” — Warm and friendly, Simple and quiet, Fun and lively, Surprise me.
4. Your look: choose a simple avatar or photo; make skipping obvious.
5. Your NeaRer ID: show the locally generated ID, explain that it helps people recognise/find the user nearby, and provide copy/share actions. Clearly say it is not a password or recovery key.
6. Enter NeaRer: finish setup and land directly in Chats.

Keep friendly personality, interests and welcome-style questions in onboarding. They must be optional, easy to skip, and must never block account creation. Do not ask for contacts, camera, microphone or nearby permissions before the related feature needs them. Explain each permission in plain language immediately before the Android permission prompt. Never imply that an optional phone number is needed for the local identity.

## Friendly words, pictures and tone

- Write like a kind, helpful person. Use short sentences and everyday words that a child or first-time smartphone user can understand.
- Prefer “Find people” over “Discover contacts”, “Choose a photo” over “Upload an image”, “Try again” over “Retry operation”, and “Your files” over “File repository”.
- Explain what will happen before asking someone to tap a button or allow access. Never blame the user.
- Use a little warmth and a few fitting emojis in welcome, empty, help and success messages. Do not put emojis on every line or make serious privacy/security messages unclear.
- Use friendly illustrations, real feature screenshots or small local artwork where a picture helps explain a feature. Every main department should have a clear visual identity; images must be compressed to sensible display sizes, loaded only when needed and supplied with text labels/content descriptions.
- Do not use random stock images just to fill space, remote images that break offline use, or large images that slow the app. Use local vector/illustrated assets for common empty states and tutorials.
- Show “ONE APP, MANY POSSIBILITIES” in selected brand moments such as welcome, Home and the More/department introduction, not as repeated clutter.

## Screen-by-screen design requirements

### Home
- One restrained welcome line, not a large promotional hero.
- Clear department groups with concise descriptions.
- Quick links to Chats and Share.
- Recent activity only when available.
- No automatic department preload, remote image feed or heavy dashboard animation.

### Chats and conversation
- Familiar inbox hierarchy and readable previews.
- Clear new-chat and search actions.
- Conversation bubbles with comfortable spacing and timestamps.
- Attachment actions are understandable and tied to existing supported behavior.
- Keep offline history visible and tied to the correct peer identity.
- Clearly distinguish sending, queued, sent, delivered and read states.
- Do not claim voice/video calls or internet delivery unless the feature is implemented and verified.

### People and nearby
- Explain nearby discovery in plain words.
- Show the chosen NeaRer identity, not raw device/endpoint identifiers.
- Make connect, approve, retry and stop actions clear.
- First-time trust checks must remain explicit; returning trusted peers may reconnect only through the existing verified identity flow.
- Show permission and radio-off recovery instructions without endless spinners.

### Share and File Centre
- Make Photos, Videos, Apps, Music and Files easy to choose.
- Keep progress, speed and completion states legible.
- Preserve large-file streaming, integrity checks and resume behavior.
- Do not compress or impose arbitrary size caps on user files.
- Keep file browsing and transfer history separate from chat attachment selection where appropriate.

### Studio and Film School
- Use plain task names: Edit video, Edit photo, Add music, Voice tools, Film School.
- Beginner guidance must be available at the point of use.
- Film School lessons may include local illustrations and images, but assets must be appropriately sized and bundled only when needed.
- Keep the editor offline-first and no-AI as specified by the Studio product contract.
- Prioritise fast export, predictable progress and recoverable projects.
- Do not promise GPU or 3D export capabilities that have not passed device validation.

### Library
- Make Books, Bible, Dictionary, Audio and reading progress easy to find.
- Preserve offline reading, annotations, imported audio and format support.
- Avoid downloading or indexing content until the user chooses to import it.

### Movies
- Separate the saved local library from nearby streaming.
- Explain unavailable files and permissions clearly.
- Do not allocate playback resources while the user is only browsing.

### Community and Business Center
- Use familiar feed and group patterns without overwhelming the user.
- Make posts, groups, business tools and Fund Me distinct.
- Do not display fake engagement counts, online presence or delivery states.

### Games
- Let users see what a game is and how to start it.
- Preserve game-specific rules and colours; the app-wide brand palette must not alter traditional game-board colours.
- Keep multiplayer connection status honest and easy to understand.

### Wallet
- Until the service, regulatory, security, payment-provider and release gates are met, display a tasteful “Coming soon” explanation only.
- Never simulate a balance, transaction, deposit, withdrawal or successful payment.

### Profile, settings and help
- Group settings by clear topics: Account, Privacy, Appearance, Notifications, Storage and Help.
- Provide a profile view/edit flow and clear NeaRer ID access.
- Include text-size support, light/dark mode when implemented, privacy controls and local storage guidance.
- Help articles should use simple language and illustrations where they genuinely teach a task.

## Required states for every screen

Design and implement useful:
- First-use / empty state.
- Loading state that does not block unrelated navigation.
- Offline state.
- Permission denied state.
- Radio disabled / unavailable state where relevant.
- Error and retry state.
- Success / completed state.
- Partial or unavailable content state.
- Large text and narrow-screen state.

Never leave an endless spinner or a blank screen without an explanation and a next step.

## Performance and device rules

- Do not load all departments at startup.
- Avoid synchronous disk, database, image decode, file scan or media work on the UI thread.
- Use appropriately sized local images and thumbnails.
- Keep animations short, interruptible and nonessential.
- Avoid unnecessary network requests and remote assets for core navigation.
- Preserve the app's current minimum Android version and verify permission behavior across supported versions.
- Adapt to compact, medium and expanded window sizes; do not hard-code one phone resolution.
- Test low-memory and low-storage behavior, background/foreground transitions and font scaling.

## Accessibility and quality gates

- Maintain readable contrast for all text and icons; verify combinations rather than relying on appearance alone.
- Support system font scaling and screen readers.
- Provide meaningful content descriptions for icons and images.
- Use at least 48 dp touch targets.
- Ensure focus order and keyboard navigation remain usable.
- Test light and dark themes independently.
- Test on narrow Android phones and larger displays.
- Run relevant JVM tests and Android build checks for every implementation batch.
- Physical-device testing is required before claiming real-device performance, radio behavior or export quality.

## Implementation sequence

1. Audit existing screens, navigation, brand assets, routes, open pull requests and off-main branches. Record what is already implemented before changing it.
2. Lock the shared tokens, type scale, spacing, shapes, icon rules and copy rules.
3. Make onboarding warm and simple while keeping all six optional questions, local identity, profile photo, avatar, optional phone number and saved answers.
4. Design Home as a separate lightweight destination while retaining Chats as the first-run destination.
5. Refine the main navigation without breaking People, Share, Games/Communities, More or secondary workspaces.
6. Apply shared components to Chats, People and Share first.
7. Apply the same design language to Studio, Film School, Library, Movies, Community, Business Center, Games, Wallet and File Hub.
8. Complete profile, settings, permissions, empty/error/offline states and help.
9. Run CI and targeted tests; review the exact diff and open PRs. Merge only after checks pass and no feature regression is found.
10. Validate on physical Android devices before claiming the redesign is complete.

## Acceptance checklist

- [ ] Approved logo and wordmark are preserved exactly.
- [ ] Brand colours are consistent across app surfaces.
- [ ] Typography and wording are readable and familiar.
- [ ] Onboarding is short; optional details can be skipped.
- [ ] Friendly profile questions are present, optional and easy to skip.
- [ ] User lands in Chats after onboarding.
- [ ] Home is separate and lightweight.
- [ ] All existing departments remain reachable.
- [ ] No department is preloaded merely because Home is opened.
- [ ] Every screen has empty, loading, offline, permission, error and success states as applicable.
- [ ] Existing local identity, chat, transfer, Library, Studio, Games, Community, Movies and Wallet behavior is preserved.
- [ ] No unsupported feature or connectivity claim is shown.
- [ ] Touch targets, contrast, font scaling and screen-reader labels are checked.
- [ ] CI/build checks pass on the exact proposed commit.
- [ ] Physical-device validation is reported separately from CI.


## Research references

The product-specific decisions above are adapted to NeaRer's offline-first requirements. These primary sources informed the interaction, typography, accessibility and adaptive-layout guidance:

- Meta / WhatsApp Design, “Keeping WhatsApp fresh, simple and approachable” (9 May 2024): https://www.meta.com/design-at-meta/blog/whatsapp-user-interface-update/
- Android Developers, “Adapt layouts”: https://developer.android.com/design/ui/mobile/guides/layout-and-content/adapt-layout
- Android Developers, “Design an Adaptive Layout with Material Design”: https://developer.android.com/codelabs/adaptive-material-guidance
- Android Developers, “Material Design 3 in Compose”: https://developer.android.com/develop/ui/compose/designsystems/material3
- Android Developers, “Adaptive do's and don'ts”: https://developer.android.com/develop/adaptive-apps/guides/adaptive-dos-and-donts
- Android Accessibility Help, “Color contrast”: https://support.google.com/accessibility/android/answer/7158390

These references are guidance, not a mandate to copy another product's branded interface. NeaRer must keep its own approved logo, colour identity, plain-language copy and offline behavior.


## Cross-section accent consistency pass

- Primary actions and navigation emphasis use NeaRer gold on navy surfaces.
- Mint remains available for semantic success, connection and ready states so users can distinguish an action from a result.
- The Chats screen uses gold for primary actions, selected inbox filters and navigation emphasis; mint remains for live connection and transfer feedback.
- The People screen now uses gold for its main nearby-discovery action and interactive links.
- Share Hub uses gold for its nearby-sharing identity and primary app-sharing action; mint remains for status and confirmation text.
- The More hub, profile actions and selected bottom-navigation surface use the gold accent consistently.
- These changes are presentation-only: contact permissions, ID storage, peer discovery, app inventory, transfer flows and local-only behavior are unchanged.
