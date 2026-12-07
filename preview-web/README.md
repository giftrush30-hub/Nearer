# NeaRer native screen preview

This static browser companion is connected to the NeaRer repository through Vercel Git integration. The Android app remains the source of truth.

## What it does
- Searchable, section-based navigation for the app's screen inventory.
- Displays verified native screenshots when present and clearly marks missing captures.
- Temporarily previews a screenshot selected from the reviewer's device. This local preview is not uploaded or published.
- Vercel creates branch previews from pull-request commits and deploys the reviewed production version from `main`; each branch preview reads that branch's own screen inventory.

## Native screen capture policy
Jetpack Compose does not run in a normal browser. Never recreate a screen in HTML and label it an exact native capture. Only screenshots taken from the running Android app may be committed as native captures.

1. Open the relevant screen in the already-installed NeaRer app on a physical device.
2. Use Android's normal screenshot function. Use a clean demo state and remove personal chats, contacts, filenames, notifications and private data.
3. Add the image under `preview-web/captures/` using a descriptive filename (PNG, JPEG or WebP; maximum 15 MB).
4. Update that screen's `image` field to the relative path, and set `status` to `verified-native-capture`.
5. Submit the capture as a reviewed repository change. Validation checks the screen source, path, file and status. Once merged to `main`, Vercel deploys the updated browser preview.

No APK is required to take a screenshot from an app that is already installed. This workflow does not install or build the app.

## Safety and privacy
- Do not add personal screenshots, messages, health information, private files, credentials or device data.
- The browser's local screenshot picker uses a temporary in-memory object URL. It does not upload, save or publish the selected image.
- Manifest content is rendered as text; published image paths are restricted to `preview-web/captures/`.
- No backend, Supabase, Firebase or cloud storage is needed for this static preview.
- Do not change Android runtime code to support the preview.
- The browser cannot run Bluetooth, Wi-Fi Direct, Android media pickers, notifications or file transfers.

## Current coverage
The manifest lists onboarding, home, Share, File Centre, Receive, nearby connection, Messaging, People, conversation, Studio, movie editor, Library, Bible reader, Movies, Business Centre, Wallet, Games and Health Scanner. On feature branches, the preview reads that branch's inventory and source paths; it still displays a screen as an exact visual only after a genuine native screenshot has been captured and reviewed. A listed screen is not considered captured until its genuine device screenshot is committed and validated.
