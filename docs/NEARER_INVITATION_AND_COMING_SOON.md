# NeaRer invitation and Coming Soon experience

## Scope
- Keep the existing native APK hand-off in Share: Wi-Fi hotspot download and Android's Bluetooth / Quick Share chooser remain the APK-transfer paths.
- Add a reusable, premium invitation card with Android Sharesheet and copy-link actions.
- Show the invitation card on the Share home, the empty Chats inbox, and More. Do not interrupt active conversations or file transfers.
- Use the public NeaRer GitHub Releases page as the stable official destination: https://github.com/giftrush30-hub/Nearer/releases.
- The releases page currently has no published releases. The UI explicitly says the public APK will appear there after a release is published; it must not imply a downloadable release already exists.
- Present Business Center and Academy as Coming Soon previews while retaining their existing workspace source files for later activation.

## Release and installation boundary
- Direct APK hand-off uses the existing installed-package export flow and retains its single-file APK / split-package limitations.
- Android remains responsible for installation confirmation.
- The link is a public release destination, not an APK binary URL. A signed, approved APK must be published as a GitHub Release before the page can deliver an installable build.

## Validation
- JVM tests cover the invitation URL and invitation copy.
- Exact-head Android/JVM CI, manifest validation, diagnostic lint and code review are required before merge.
- No APK build, emulator run, or physical-phone test is claimed by this change.
