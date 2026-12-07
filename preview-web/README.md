# NeaRer native screen preview

This directory is a separate, static browser companion. It is intentionally isolated from the Android app runtime.

## Source of truth
- Native screens live in `app/src/main`.
- `screens.json` records the native source file for each mirrored screen.
- Only screenshots captured from an approved Android build/device may be added as `image` values. Do not redraw a native screen and label it an exact capture.
- A new approved capture is added to this directory and its manifest entry is updated in the same reviewed change. The browser deployment then updates from the repository's production branch.

## Important limitation
Jetpack Compose is Android UI code and cannot execute in a normal browser. This preview mirrors native pixels using verified screenshots; it does not execute Kotlin, Bluetooth, Wi-Fi Direct, media access, or file transfer. Native app behavior remains exclusively in Android.

## Safety
- Do not add credentials, local device data, user files, or private screenshots.
- Do not modify Android source to support this preview.
- Do not merge feature branches as part of preview publishing.
- Keep the previous Vercel preview untouched until this mirror has been reviewed.
