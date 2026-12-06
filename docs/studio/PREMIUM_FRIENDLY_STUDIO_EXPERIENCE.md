# NeaRer Studio — Premium, Friendly Experience Blueprint

Status: living product and implementation blueprint. Implementation notes below distinguish shipped code from remaining design and device-validation work; physical-device visual acceptance is not claimed.

## Product promise

**Make a good movie without needing to know how movie editing works.**

Studio should feel like a welcoming creative room: polished and capable, but never intimidating. Keep the first screen calm and focused. Reveal advanced controls only when the person asks for them.

Non-negotiable product constraints:
- Offline-first. Core editing, lessons, project files and export must work without an account, cloud service or internet connection.
- No AI features in the film studio.
- Preserve original source media. Editing is non-destructive until export.
- Fast, dependable saving and export; clear progress and recovery if interrupted.
- No artificial file-size limits and no silent compression of a user's source media.
- Keep older Android devices in mind. Offer a lighter preview/rendering path when needed rather than making the whole app feel slow.
- Every action must use everyday language and have an obvious way back or undo.

## 1. Studio home

### First screen hierarchy
1. **Welcome header:** “What would you like to create today?” Keep the NeaRer mark and a small local/offline indicator unobtrusive.
2. **Primary action:** one large “Make a movie” card. Supporting line: “Start with your videos and photos.”
3. **Continue creating:** show the most recently edited project with thumbnail, project name, last-saved time and a clear Continue button. Hide this section when there are no projects.
4. **My movies:** a simple route to all saved projects.
5. **Creative tools:** a compact grouped entry to sound, visual effects, characters and movie worlds. Do not put every tool on the home screen.
6. **Film School:** a friendly learning entry with “Learn as you make” wording and visible lesson progress.

### Home screen rules
- No crowded dashboard, charts, technical labels, tool grids or multiple competing primary buttons.
- Use one clear hero action, then resume work, then browse.
- A new user sees a short welcome hint; returning users see their latest project first.
- Use small, purposeful motion only: gentle card press, short preview thumbnail motion where safe, and clear save feedback. Respect Android reduced-motion/accessibility settings where available.
- Do not use a large permanent blue panel. Use the established NeaRer navy foundation, warm white text/surfaces and restrained gold highlights.

## 2. My Movies

Present saved work as a clean gallery, not a file manager.

Each project tile:
- Large, locally generated thumbnail (or a neutral placeholder if no thumbnail is available).
- Project title, last edited date and duration when known.
- One obvious action: Open.
- Secondary actions inside a simple menu: Rename, Make a copy, Export, Delete.
- Confirm destructive deletion and explain that exported videos are separate from editable projects.

Useful states:
- Empty: “Your movies will appear here” with a Make a movie action.
- Saving: “Saving your changes…” followed by “Saved on this phone”.
- Recovery: “We found an unfinished edit. Would you like to continue?”
- Missing media: explain which source item cannot be found and offer Relink or Remove from project.
- Low storage: warn before export and explain how much space is needed when calculable.

Projects, thumbnails, autosave data and recovery records stay on the device. Never imply cloud backup.

## 3. Movie Editor — the main work area

### Layout
- **Top bar:** Back, editable project name, save state, Undo, Redo, Export.
- **Preview:** large, stable viewing area with play/pause, current time and fit/fill controls.
- **Timeline:** clear time ruler and labelled lanes. Video, Text, Music and Voice should never be represented only by cryptic icons.
- **Context tools:** show tools for the selected clip or item only. Do not expose every possible control at once.
- **Bottom tool strip:** a small set of beginner actions, with labels and icons.

### Beginner mode
Show only the actions most people need:
- Trim — “Shorten this clip”
- Split — “Cut it into two parts”
- Music — “Add a song”
- Voice — “Record your voice”
- Text — “Add words”
- Looks — “Change the appearance”
- Transitions — “Choose how clips change”
- Export — “Save finished movie”

Use a single, consistent action pattern: choose item → choose action → see preview → Apply or Cancel. Undo must remain easy to find.

### Advanced mode
An explicit switch reveals professional controls without changing the beginner layout:
- Multiple video, overlay, text, music and voice lanes.
- Fine trim and frame stepping.
- Clip volume, fades, speed and pitch-preserving options where supported.
- Colour controls, curves and keyframes.
- Masks, blend modes and shape/warp controls.
- Detailed transition and effect parameters.
- Audio mixing, track mute/solo, fades and timing.
- Export resolution, frame rate, quality and audio settings.

Do not label the beginner experience “Basic” or “Limited”. It is the recommended way to work; Advanced is an optional deeper toolset.

## 4. Make the timeline understandable

- Give every lane a visible name and distinct but restrained visual treatment.
- Keep the playhead visible and easy to drag.
- Tapping a clip selects it; the selected clip receives a clear outline and contextual controls.
- Long-press opens a small action menu; avoid relying on hidden gestures for essential actions.
- Provide visible snapping/alignment feedback when clips meet.
- When the timeline is crowded, allow horizontal scrolling and pinch zoom without shrinking controls to unusable sizes.
- Provide a clear “Add” action for video, photo, text, music and voice. Explain where imported items come from.
- Prevent accidental movement while the user is trying to scrub. Keep selection and playback gestures distinct.

## 5. Creative workspaces

Keep these as destinations under Creative tools, not six equal-weight home-screen buttons.

### Visual Effects
Browse effects by plain-language groups such as Light, Colour, Background, Motion and Atmosphere. Show a small preview, effect name and one-sentence explanation. Start with a sensible preset; put fine controls behind “Adjust”.

### Character Studio
Choose a ready-made character, appearance and supported movement. Explain what can be changed before opening detailed controls. Make it possible to place a character into a scene without requiring users to build a 3D model from scratch.

### Movie World
Choose ready-made locations, rooms, streets, landscapes and scene objects. Keep scene building guided: choose a place → add a subject → choose a movement → preview.

### Sound Studio
Separate simple tasks (add music, record voice, clean voice, adjust volume) from advanced mixing. Show a clear level meter and avoid unexplained audio engineering terms.

### Film School
Keep lessons short, offline and practical. Teach one action at a time, then let the user try it in their current project. Lessons should explain terms in everyday language and never block editing.

## 6. Export that feels dependable and fast

- One prominent “Export” action, followed by a simple choice: Recommended or More settings.
- Recommended uses a device-appropriate preset and explains the expected result in plain language.
- More settings exposes resolution, frame rate, quality and audio options.
- Show estimated file size only when it can be calculated credibly; label estimates as estimates.
- Use staged export and validate the finished file before reporting success.
- Keep the app responsive and show meaningful progress. Do not fake percentage progress.
- Allow safe cancellation. If the app is interrupted, retain the project and offer recovery.
- After success, show “Your movie is ready” with Play, Share and Open folder actions.
- Never claim a render will be instant. Optimize for the fastest reliable export on the actual device.

## 7. Visual design system

- **Identity:** retain the approved NeaRer logo and navy-and-gold identity; do not redesign the logo.
- **Colour:** deep navy for structure, warm white/light neutral surfaces for readable work areas, gold for primary emphasis and selected states. Use accent colours sparingly for timeline lanes.
- **Typography:** clean Android sans-serif with familiar hierarchy. Use short labels and natural sentences.
- **Shape:** consistent rounded cards and controls, not excessive pill buttons.
- **Spacing:** generous enough to distinguish tasks, compact enough for a phone screen.
- **Icons:** familiar and consistent; always pair less-obvious icons with text.
- **Feedback:** subtle pressed/selected states, clear focus, visible save state and readable error messages.
- **Accessibility:** scalable text, sufficient contrast, touch targets sized for fingers, screen-reader labels and no meaning conveyed by colour alone.

## 8. First-time journey

1. User opens Studio and sees “Make a movie”.
2. Tapping it opens a simple media picker with Videos and Photos, plus a plain explanation that files stay on this phone.
3. User selects items and taps “Add”.
4. A starter timeline appears with a short hint: “Tap a clip to edit it”.
5. The first selected clip offers Trim, Split and Looks; no advanced controls are shown.
6. A gentle prompt offers Music or Text after the first edit.
7. The project saves automatically and visibly.
8. Export offers the Recommended setting first.
9. Film School remains available at any time without forcing a lesson.

## 9. Performance and reliability requirements

- Keep editing responsive on lower-memory Android devices; avoid loading every workspace and asset at once.
- Generate thumbnails asynchronously and cache them locally with bounded storage.
- Use proxy/low-resolution preview only when needed, while preserving original media for final export.
- Do not silently reduce export quality. Tell users when a lighter preview is being used.
- Save edits safely and frequently without blocking touch interaction.
- Use atomic project writes, recovery checkpoints and validation before replacing a good project file.
- Handle low storage, missing source media, unsupported formats, rotation, backgrounding and process death with clear recovery paths.
- Measure export duration, memory use, dropped preview frames, heat and battery on real supported devices before release.

## 10. Delivery sequence

1. Align Studio home and navigation with this hierarchy.
2. Build My Movies empty, populated, saving, recovery and missing-media states.
3. Refine the Movie Editor beginner layout and contextual controls.
4. Add the explicit Advanced mode without removing existing capabilities.
5. Bring Creative tools under one consistent visual and navigation system.
6. Improve Film School entry points and in-editor teaching.
7. Validate save/recovery/export and performance on representative Android hardware.

## Acceptance checklist

- [ ] A first-time user can identify how to start a movie within a few seconds.
- [ ] Home has one clear primary action and no tool clutter.
- [ ] A returning user can reopen the last project immediately.
- [ ] Every essential timeline lane has a plain-language label.
- [ ] Beginner mode never exposes the full professional control set by default.
- [ ] Advanced controls remain available without fragmenting the editor into confusing separate apps.
- [ ] Saving and recovery states are visible and honest.
- [ ] All core workflows work offline.
- [ ] No AI or cloud dependency is introduced.
- [ ] Export success is reported only after the output passes validation.
- [ ] Real-device performance and playback are measured before release.

## Implementation progress

The first Android UI implementation batch now applies the home hierarchy and My Movies guidance in `StudioWorkspaceScreen.kt` and `StudioVideoProjectsScreen.kt`. The home screen uses a single prominent Make a movie action, groups secondary creative tools, keeps Film School easy to find, and exposes continuation only for a movie currently selected in this workspace. The movie list now scrolls on phone screens, uses plain-language project actions, shows the last-updated time, and explains the empty state. These screens are still awaiting successful latest-head CI and device review.


## 11. Studio is a complete creative centre — not a movie-only destination

The Studio home must present separate creative destinations with equal clarity. Do not make Audio Studio feel like a sub-tool hidden inside Movie Studio.

### First-class destinations

- **Movie Studio:** the existing video-project library, timeline editor, effects, titles, transitions, sound lanes and movie export.
- **Audio Studio:** the existing dedicated audio mixer/recorder/editor. Keep recording, editing and multitrack mixing accessible from its own entry point.
- **Photo Studio:** open a selected picture in the existing photo editor. Do not confuse photo editing with poster/flyer design.
- **Graphics Studio:** provide an offline starter editor for posters, square social posts and banners, with editable text, ready-made colour palettes and PNG export. Do not imply that photo layers, stickers, freeform layers or advanced typography are already implemented.
- **Film School:** practical lessons remain accessible outside the movie editor.
- **Characters and 3D scenes:** retain the existing supported scene preview route without presenting unfinished movie-render integration as complete.

### Home screen hierarchy

1. Welcome and short explanation of Studio.
2. Separate Movie Studio card with the main movie creation action and continue-last-movie action when available.
3. Separate Audio Studio card with its own open action and voice-recording shortcut.
4. Separate Photo Studio card that opens the existing photo picker/editor flow.
5. Graphics Studio card that opens the offline starter editor and honestly describes its current capabilities.
6. Secondary destinations for Film School and supported 3D scenes.
7. Local Studio files list and offline reassurance.

The layout is a vertically scrollable set of readable cards designed for narrow Android screens. Keep the navy-and-gold identity, generous spacing, plain language and clear touch targets. Avoid crowding the first screen with a grid of tiny icons.

### Graphics Studio launch honesty

The first offline graphics editor is now implemented for text-led posters, square posts and banners. Keep the card actionable, but do not present future photo layers, stickers, freeform layouts or advanced typography as available.

### Acceptance additions

- [ ] Movie Studio and Audio Studio are visibly separate first-class destinations.
- [ ] The Audio Studio card opens the existing audio mixer; recording remains separately accessible.
- [ ] Photo Studio opens the existing photo-selection flow and retains the existing photo editor.
- [ ] Graphics Studio opens the offline starter editor and clearly identifies advanced tools that are not included yet.
- [ ] Film School and the existing 3D scene route remain reachable.
- [ ] The home remains vertically scrollable and usable on a small phone.
- [ ] Existing local asset persistence and editor routing are preserved.


## 12. Premium, welcoming Studio home visual treatment

The Studio home should feel like a polished creative product, while remaining calm and easy for a first-time user.

- Start with a warm, direct question: **“What would you like to make today?”**
- Show a small **Works offline** indicator; do not make it a loud banner.
- Use one prominent Movie Studio card, then equally clear Audio Studio and Photo Studio cards. Give each a compact icon tile, a plain-language purpose line and one obvious action.
- Use the established Midnight/navy foundation, warm text, restrained Gold emphasis and Mint for secondary accents. Do not introduce a new brand palette or redesign the NeaRer logo.
- Use consistent rounded corners, generous but phone-conscious spacing, readable line lengths and buttons with comfortable touch height.
- Keep each card's information order consistent: icon and workspace name, short purpose, friendly benefit statement, then action.
- Graphics Studio opens the working starter editor. Keep the current capabilities clear and do not imply that future photo-layer, sticker or advanced layout tools are ready.
- Keep secondary tools below the four main creative spaces so they do not compete for attention.
- Keep the screen vertically scrollable and avoid tiny multi-column grids on narrow phones.
- Use short, human labels: “Choose a photo”, “Record a sound”, “Open Audio Studio”, not technical jargon.
- Ensure every action is a real route into the existing feature; no decorative control should look interactive if it does nothing.

The current implementation uses a distinct gold-led Movie Studio card, separate Audio and Photo cards, a working starter Graphics Studio, an unobtrusive offline indicator, and secondary Film School/3D destinations. It remains pending CI and device review.


## 13. Graphics Studio — first offline release

The first native Graphics Studio release is a real local editor, not a Coming Soon placeholder.

### Included in the first release
- Poster, square social post and wide banner canvas sizes.
- Editable main heading, short supporting line, details and footer/contact line.
- Four ready-made colour palettes, including NeaRer royal navy and gold.
- Live preview and full-resolution PNG export from the same drawing renderer.
- Export runs away from the UI thread, writes to a temporary file, syncs it and atomically publishes the completed PNG.
- A document-picker action saves a copy to a folder chosen by the user; sharing also uses the app's existing FileProvider. No broad storage permission or internet connection is needed.
- Text lengths and export dimensions are bounded to avoid unbounded memory use.

### Deliberately not claimed yet
- Imported photo layers, sticker library, freeform shape/layer editing, logo tools, multi-page documents, or advanced typography controls.
- Gallery indexing is not guaranteed; exported PNGs are stored in NeaRer app storage and can be shared to another app.
- Physical-device visual review and long-session memory testing remain outstanding.

The home card must now open this working first release. Describe it accurately as a starter graphics editor rather than promising the full future design suite.
