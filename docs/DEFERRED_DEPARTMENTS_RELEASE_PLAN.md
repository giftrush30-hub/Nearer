# Deferred departments removed from the NeaRer release experience

This change keeps the future department names and short Coming Soon descriptions visible, while routing them to lightweight placeholder screens instead of loading their full workspaces.

## Departments now held back from the active release experience

- Studio
- Library (including EPUB reader and audio playback entry points)
- Business Center
- Academy
- Scanner
- Wallet
- Movies (future media department)

The full pre-change source snapshot is preserved on `archive/future-features-preserved-2026-12-14`.

## Release experience protected

- Home
- Chats and GiftRush-backed online account/session integration
- Share, including file discovery, transfer, and NeaRer self-sharing
- Games (Classic Ludo)
- Onboarding, profile/identity, navigation, nearby transport and shared infrastructure

## What this change does

- Routes deferred department entries to concise Coming Soon content.
- Changes More-directory copy so deferred departments are not described as available.
- Removes the Library EPUB reader activity and audio playback service from the app manifest so Android no longer registers those deferred entry points.
- Does not delete the archived source snapshot.

## Size reduction and validation

R8/resource shrinking must be enabled on the release build and verified on the produced APK. Kotlin source file count or source bytes are not the installed APK size. The exact reduction must be measured by building the release artifact and inspecting its DEX/native/resource contents.

The Media3, Readium, CameraX/ML Kit, Oboe and Filament dependencies are candidates for further pruning only after checking every remaining source reference and confirming that active Chats/Share/Home flows do not rely on them. This PR intentionally avoids blind dependency removal.
