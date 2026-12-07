# Health Scanner integration audit — post-merge correction (7 December 2026)

**Authoritative correction:** the historical pre-merge findings below are retained for traceability, but are no longer current.

- Clean-mainline integration PR #549 was merged on 2026-12-07 at 11:26 UTC.
- Merge commit: `09daf473ae2e8d856a3b178a308aa2547338a416`.
- Verified `main` pointed to this merge commit immediately after merge.
- The merged PR adds 57 files (5,427 additions, 85 deletions).
- Exact PR-head Android JVM/manifest validation, instrumentation-source compilation, Android lint diagnostic job, Library SQLite/Robolectric validation and Word validation all completed successfully.
- APK build/upload were skipped; no emulator or physical-device testing was done.
- PR #506 and PR #514 are historical/superseded paths, not candidates for merging.
- This confirms code integration and CI checks, not full product completion, medical validation or release readiness.
- Current product gaps remain: no validated disease classifiers; experimental fingertip pulse only; no automatic document edge detection/perspective correction; no physical-device validation; Android minSdk remains 26 (Android 8).
- Follow-up audit priorities: camera permission and lifecycle cleanup, capture cancellation and temp-file cleanup, encrypted health-media deletion and cache cleanup, PDF replacement/failure recovery, v1-to-v2 history migration, catalogue capability labels, and battery/thermal/device compatibility.
- Preserve offline-first, no-cloud, no-AI first-release requirements and all medical safety boundaries in the Scanner blueprint.

---

# Health Scanner integration audit — 2026-12-06

## Current repository state

- Health Scanner implementation remains on `feature/universal-scanner-foundation`.
- PR #506 remains draft, open, unmerged, and GitHub reports it as not mergeable.
- At audit time the branch is 126 commits ahead and 5 commits behind `main`.
- Feature head audited: `42fc643353c61aeaf1ba7c7cc2fa3e199a974b5a`.
- Main head audited: `846266ddebd5d90ce99cec1b5dca43ef4a0f82cc`.
- No GitHub Actions runs or commit status checks were returned for the feature head. No build/test success is asserted.

## What changed on main after the branch point

The five newer main commits include:
1. A Scanner PDF writer syntax-fix commit.
2. A follow-up commit removing that PDF writer because it had not been validated.
3. Native GLES appearance pixel fixtures for Studio.
4. Studio timeline undo/redo and final MP4 sample timeline validation.
5. A broad Share and transfer reliability integration.

The resulting main diff includes substantial changes to `MainActivity.kt`, `ShareHubScreen.kt`, `FileCentre.kt`, nearby transport and transfer persistence, plus Studio timeline/export code. These changes are not safely replaceable with the older copies on the Scanner branch.

## Scanner-specific integration facts

- The Scanner branch adds the CameraX and bundled ML Kit dependencies to `app/build.gradle.kts`.
- It adds the optional camera hardware feature and CAMERA permission to `AndroidManifest.xml`.
- Main already declares RECORD_AUDIO, but does not yet declare CAMERA or the CameraX/ML Kit dependencies.
- Main's `MainActivity.kt` does not contain the Scanner destination, back handling, or More-hub entry.
- The Scanner branch's `MainActivity.kt` is older than main and lacks the newer Share/Studio integrations. Do not copy it over main.
- The Scanner document-capture screen calls `ScannerPdfWriter`; that writer and its Robolectric tests exist on the feature branch, but must be validated before being reintroduced to main.

## Safe integration sequence

1. Rebase or transplant the Scanner-only files onto the current main head while retaining main's latest Share/Studio files.
2. Manually port only the Scanner navigation route, More-hub entry, and back handling into the current main `MainActivity.kt`.
3. Add the optional camera feature, CAMERA permission, CameraX, and bundled ML Kit dependencies without changing existing permissions or dependencies.
4. Validate the PDF writer and document capture path; if it fails, repair it before integration rather than restoring an unvalidated version.
5. Run Android compilation and JVM tests on the exact resulting head. Do not rely on emulator-only validation; physical phone testing remains a later check.
6. Review encrypted media handling, permission denial/retry, lifecycle cleanup, and Android-version compatibility before merging.
7. Keep PR #506 unmerged until the new branch is based on current main and required checks pass.

## Safety boundary

The camera/photo, cough/voice recording, and fingertip pulse screens are observation/experimental capture features, not diagnostic tools. The pulse estimate is not clinically validated. No phone-only BP, SpO2, glucose, malaria, HIV, ECG, or internal-organ imaging capability is claimed.
