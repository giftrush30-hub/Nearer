# Current Scanner integration status — 7 December 2026 (post-merge update)

**This is the authoritative post-merge status. Older sections below are historical records of the pre-merge process and must not be read as current branch/CI status.**

- Scanner integration PR: [#549](https://github.com/giftrush30-hub/Nearer/pull/549) — **merged** on 2026-12-07 11:26 UTC.
- Merge commit on `main`: `09daf473ae2e8d856a3b178a308aa2547338a416`.
- PR contribution: 60 commits, 57 files, 5,427 additions and 85 deletions.
- Post-merge `main` was verified to point to the merge commit at audit time.
- Exact PR-head validation completed successfully: Android JVM tests and manifest validation; Android instrumentation-source compilation; Android lint diagnostic job; Library SQLite/Robolectric JVM tests; and Word validation.
- APK build and upload steps were skipped. No APK was produced or downloaded.
- No emulator or physical-device test was performed or claimed.
- PR #514 remains superseded; do not merge it.
- Scanner navigation is wired into More. Current-main Chats scroll handling and newer Studio/onboarding/launcher work were preserved by building the integration from current main.
- CameraX, bundled ML Kit face guidance, optional camera hardware declaration, and CAMERA permission are integrated.
- The shared Scanner history store is consolidated; v1 summary/detail migration is retained, v2 metadata is written, and health/raw QR data is excluded.
- Offline-first/no-cloud/no-AI first-release constraints remain. Guided Health capture is not a diagnostic classifier; fingertip pulse remains experimental and not clinically validated. Do not claim phone-only BP, SpO2, glucose, malaria, HIV, ECG or internal-organ imaging.
- **Release status:** source integration and CI gates passed, but Scanner is not yet fully release-validated. Camera focus/torch/rotation, low-storage handling, PDF output quality, encrypted media lifecycle, battery/thermal behaviour and Android 7/8 compatibility still require targeted review and physical-device testing. The app currently has `minSdk = 26` (Android 8).

## Post-merge next work

1. Perform a focused post-merge source audit of camera permission timing/lifecycle, capture cancellation, private media deletion/cleanup, PDF failure recovery and history migration.
2. Reconcile the catalogue's availability labels with actual implemented features; clearly mark research/prototype/coming-soon capabilities.
3. Improve the Documents tool's missing automatic edge detection and perspective correction only after bounded-memory implementation and tests.
4. Keep medical screening claims conservative; require Nigerian population/device/skin-tone clinical validation before adding disease classifiers.
5. Do not build an APK or run emulator jobs unless the user explicitly changes those constraints. Physical-device validation remains a later, separately approved gate.

---

# Current Scanner integration status — 7 December 2026

**Supersedes older branch-divergence and conflict notes below.**

- Current integration branch: `integration/scanner-clean-mainline`
- Pull request: [#549 — Integrate offline NeaRer Scanner on latest main](https://github.com/giftrush30-hub/Nearer/pull/549)
- Base: current `main` at `7519a2027a97fb9e20516c7f2e446a1ee93e3011`
- Branch comparison at creation: 56 commits ahead, **0 behind**; all 56 changed files are Scanner modules, tests, docs, and the three required app integration files.
- Previous PR #514 is superseded by this clean-mainline integration and must not be merged.
- Scanner navigation is wired into More. Current-main Chats scroll handling remains preserved.
- CameraX and bundled ML Kit face-framing dependencies plus optional camera permission are integrated.
- The history store is consolidated into the existing mainline file. It reads both older v1 `summary` and `detail` formats, writes v2 structured metadata, excludes health records, and supports local deletion.
- The three overlapping Scanner screens use the fuller guided wording and explicit capability limits. Shared motion/observation/reference analyzers already present on main are retained rather than duplicated.
- Scanner blueprint and roadmap preserve the full brainstorm: all multi-purpose departments and the full phone-only Health examination catalogue. The guided face/body examination is additive, not a replacement.
- Offline-first/no-cloud/no-AI first-release constraints remain. Health screening is not diagnosis; experimental pulse is not clinically validated; unsupported phone-only BP, SpO2, glucose, malaria, HIV, ECG and internal-organ imaging claims remain excluded.
- Exact-head CI has now started: Android validation and Library SQLite JVM validation are in progress; Word validation completed successfully. The Word workflow's emulator smoke job was skipped. No combined commit status checks have been published yet, so this is not a pass.
- No emulator test, APK build, or physical-phone test has been performed.

## Remaining release gates

1. Obtain exact-head Android compile/JVM tests and manifest validation without running emulator jobs.
2. Review permission timing, camera lifecycle cleanup, encrypted health media handling, PDF failure recovery, and history migration.
3. Resolve any CI failures and review the complete diff.
4. Keep PR #549 draft until all required checks pass. Merge only after review and explicit readiness.

---

# Health Scanner integration on current main

Date: 2026-12-06

## Integration branch

- Branch: `integration/health-scanner-on-current-main`
- Pull request: https://github.com/giftrush30-hub/Nearer/pull/514
- Scanner integration fix: `818843a51d15f37ccee9e5b167f0304a6560d7dd` (removed invalid Compose weight imports from two camera screens).
- Latest main sync merge commit: `afefefb9c54ae7f60628bb8d86ba7fc2359fc7de`.
- Latest main included in this branch: `1520d7ccbe31788dd766ced4dbf251965c21164b`.
- Branch comparison against main: 45 commits ahead, 0 behind at the time of this report.
- PR #514 remains draft and is not merged.
- Previous PR #506 is closed as superseded; its branch remains for history.

## Scanner modules integrated

- Scanner catalogue and workspace, connected from the More hub.
- Offline QR/barcode reader.
- Colour sampling and sound analysis screens.
- Multi-page document capture and local PDF assembly.
- Guided Health screens, front-camera face guidance and rear-camera photo capture.
- Experimental fingertip pulse capture and cough/voice recording.
- Encrypted local Health text records and media vault with explicit save/delete, in-app photo preview and audio playback through short-lived decrypted cache files.
- Scanner JVM tests and Health Scanner roadmap/implementation documentation.
- Optional camera hardware declaration, CAMERA permission, CameraX 1.4.2 and bundled ML Kit face detection 16.1.7.

## Latest main / Studio sync

The branch now includes the newer main commit `1520d7cc` and its Studio work, including:
- Independent movie audio lanes and per-lane volume/position controls.
- Movie timeline playhead, frame stepping, trim/split and undo/redo integration.
- Audio/video export mixing and playback validation.
- Export speed, memory and thermal diagnostics.
- 3D preview/export scene parity policies and tests.
- Studio native runtime validation workflow and updated completion checklist.

These Studio files were copied from the exact current-main commit into the integration tree, then recorded in a merge commit with both main and Scanner integration as parents. This preserves Scanner work while keeping the branch current with main.

## Validation

On the immediately preceding Scanner-only commit `818843a`:
- NeaRer Word validation passed.
- Library SQLite/Robolectric JVM validation passed.
- Android JVM tests and Android manifest processing passed.
- Android instrumentation-source compilation was still running when the latest main sync was made; its result does not validate the newer merge commit.

A fresh full validation is required for the latest merge commit `afefefb`. The Android workflow is configured not to build an APK unless a manual APK request is explicitly supplied; no APK was requested or produced. Library JVM validation runs without an emulator.

## Known product gaps

- No diagnostic classifier for skin, wounds, eye, mouth, cough or voice.
- Fingertip pulse estimator remains experimental and clinically unvalidated.
- Saved photo and audio preview/playback now exist through temporary decrypted cache files; verify cleanup and behaviour on real devices before release.
- No phone-only blood pressure, oxygen saturation, glucose, malaria, HIV, ECG or internal-organ imaging claims.
- No physical-device, camera/flash/microphone, clinical, low-light, or Android 7/8 compatibility testing is claimed.
- The Scanner integration is not yet merged into `main`.


## Latest Scanner reliability batch

- Fixed the face-mouth guidance point type mismatch that prevented Kotlin compilation.
- Added private in-app preview for encrypted saved health photos. Preview decoding is downsampled to a maximum 1,600-pixel longest edge to reduce memory pressure on older phones.
- Temporary decrypted preview files are deleted when the preview closes or the screen is disposed; the encrypted original remains in the private vault until the user deletes it.
- Audio recordings have a hard 20-second capture limit and encrypted in-app playback with temporary cache cleanup.
- These changes require fresh CI on the latest commit. No emulator, APK build, or physical-device test is claimed.


## Corrected live audit — 2026-12-07

This section supersedes the older branch-count and main-sync statements above. The live comparison now shows this branch is **154 commits ahead and 19 commits behind** `main`; it is diverged and is not current with main.

Current `main` has since received newer Studio work (freeze-frame capture and its planner/tests, audio-lane export coverage, Movie/Audio/Photo Studio home changes), Chats/onboarding fixes, and launcher/splash refinements. These changes must be retained during reconciliation.

### Scanner overlap found on current main

- `ScannerMotionAnalyzer.kt`, `ScannerObservationStore.kt`, and `ScannerReferenceMeasure.kt` exist on both branches with identical blob contents.
- `ScannerMeasureScreen.kt`, `ScannerMotionScreen.kt`, and `ScannerObservationScreen.kt` exist on both branches but have different blob contents; compare behavior and keep the best compatible implementation rather than overwriting current main.
- Current main has `ScannerHistoryStore.kt`; the integration branch has `ScannerHistory.kt`. Both define `ScannerHistoryEntry` and `ScannerHistoryStore` in the same package. They cannot simply be copied together: consolidate the versioned metadata and v1 migration behavior into one implementation, update all callers/tests, and remove the duplicate declaration.
- The integration branch's full Scanner catalogue, camera/QR/document/colour/health/sound modules, workspace screen, and their tests are not yet present on current main. They still need a controlled integration.
- `MainActivity.kt`, `app/build.gradle.kts`, and `AndroidManifest.xml` require a three-way reconciliation so current main's recent app/Studio changes survive while Scanner routes, CameraX and bundled face-guidance dependencies are added correctly.

### Validation truth

- Integration head at the time of this audit: `23619ce5f309a980a02839b1d54277303d7660a0`.
- No Actions workflow run was returned for that exact head for either push or pull-request events.
- Current main head `7519a2027a97fb9e20516c7f2e446a1ee93e3011` has a successful Android validation run. This is not validation of the Scanner branch.
- PR #514 remains open, draft and unmerged. No unresolved review threads were returned.
- No emulator testing, APK build, or physical-phone validation is claimed.

### Required reconciliation sequence

1. Start from the latest `main` and preserve all current Studio, Chats, onboarding, launcher and splash changes.
2. Consolidate the duplicate Scanner history store into one schema-compatible implementation and update callers.
3. Port the remaining Scanner modules, workspace navigation, manifest/dependencies and tests without duplicating the three identical Scanner files.
4. Run exact-head Android JVM/manifest validation, Library SQLite/Robolectric validation and Word validation. Do not run emulator jobs.
5. Keep PR #514 draft until those exact-head checks pass and the resulting diff has been reviewed.
