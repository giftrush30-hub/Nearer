# NeaRer release footprint audit

Audit date: 2026-12-14  
Baseline: `main` before this branch's release-only shrinker change  
Preservation branch: `archive/future-features-preserved-2026-12-14`

## Baseline observations

- The Android app is a single Gradle module (`:app`).
- The app currently targets Android API 35 and has minSdk 26 (Android 8.0).
- The app's NDK ABI filter includes `arm64-v8a`, `armeabi-v7a`, and `x86_64`.
- The recursive repository tree contained 1,075 tracked files at audit time.
- The app main-source tree contained about 4.38 MB of source/resource file bytes. This is source size, not installed APK size.
- There are no large bundled database/media payloads among the largest tracked files in the app main source tree; much of the source volume is Kotlin/Java code.
- The universal APK may carry native libraries for multiple ABIs. The exact contribution must be measured from a built APK or AAB before choosing distribution changes.

## Future-department dependency candidates

The current app module declares dependencies associated with deferred departments or their engines:

- Readium shared/streamer/navigator (Library EPUB reader)
- CameraX and ML Kit face detection (Scanner)
- Media3 ExoPlayer/session/UI/Transformer/effect (Studio and media playback/export)
- Oboe (Studio audio)
- Filament utilities (Studio 3D preview)

These are candidates for a later modularization/removal pass, **not approved for blind deletion**. MainActivity and other active screens may still reference some classes, and shared playback/media behavior may depend on them. Search and compile validation are required before removing any dependency.

## Safe optimization introduced on this branch

Release builds now enable R8 code shrinking/optimization and Android resource shrinking using the standard optimized Android rules. Debug builds remain unchanged.

This allows unreachable code and unused resources to be removed from the release artifact without deleting their source from the repository or the preservation branch.

## Required validation before merge

1. Run Android source validation and JVM tests.
2. Build the release APK/AAB and record its exact byte size.
3. Inspect APK Analyzer / `apkanalyzer` output for DEX, native libraries by ABI, resources, and assets.
4. Compare baseline and optimized artifacts built from the same commit/toolchain.
5. Exercise Home, Chats (offline and GiftRush-backed online account flows), Share (file discovery and NeaRer self-share), and Classic Ludo.
6. Inspect R8 mapping and missing-class warnings. Add narrowly scoped keep rules only when required by tested reflection/JNI/serialization paths.
7. Do not remove source files from the release branch until a separately verified dependency/call-site map proves they are exclusive to deferred departments.

## Release scope protected

Home, Chats, Share, Games (Classic Ludo), onboarding, identity, app navigation, online/offline mode, GiftRush-backed login/registration/session handling, NeaRer APK sharing, and shared transfer infrastructure must remain intact.

## Important

No Coming Soon department source has been deleted by this audit. All pre-existing source remains in the archive branch. The size reduction from R8/resource shrinking is not yet measured; do not promise a target APK size until a release artifact is built and analyzed.
