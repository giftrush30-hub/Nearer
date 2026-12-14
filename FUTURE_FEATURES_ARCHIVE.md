# NeaRer Future Features Archive

**Preservation point:** 2026-12-14  
**Source:** `main` at the time this archive branch was created.  
**Archive branch:** `archive/future-features-preserved-2026-12-14`

This branch is a complete source snapshot of NeaRer before release-footprint reduction. It preserves the original implementations, assets, tests, build configuration, and integration points so future departments can be recovered without reconstructing them from scratch.

## Preservation policy

- Do not delete or rewrite this branch as part of APK size optimization.
- Do not merge this archive branch back into the release branch wholesale.
- Restore future work selectively by comparing the relevant files against the current `main` branch and re-running validation.
- This branch is source preservation, not a distributable APK or a separate application.

## Future departments and substantial work preserved in this snapshot

The repository tree at this point includes implementations and supporting code for:

- **Studio:** movie/video editing, photo editing, audio processing, timeline/rendering, offline export, visual effects, and related engines.
- **Library / Bible / Dictionary:** local reading, EPUB/PDF reader integration, audio playback, dictionary and Bible databases, lexicons, language packs, and study tools.
- **Scanner:** camera-based capture and on-device face-detection support.
- **Business Center / Academy:** workspace screens, drafts, business data and supporting flows.
- **Wallet:** wallet workspace, local data model/database, payment drafts, accounting and commerce support.
- **Other future or deferred departments:** their source remains in this snapshot as part of the complete repository state.

Some code is shared across active and future departments. A file's name alone does not determine whether it is safe to remove from the release build. Before any removal, dependency and call-site checks are required.

## Active release scope to protect

The release reduction work must preserve the active NeaRer experience: Home, Chats (including GiftRush-backed online account/login/registration/session features), Share (including NeaRer self-sharing and file discovery/transfer), and Games (Classic Ludo), plus onboarding, identity, navigation, app update/share entry points, and required shared infrastructure.

## Recovery

Use this branch as the baseline when a future department is resumed. Cherry-pick or selectively restore only the required files and dependencies, reconcile with current APIs, then run Android validation and relevant tests before merging.
