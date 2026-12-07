# NeaRer Library — master product scope and completion contract

**Purpose:** Preserve the complete Library vision agreed during NeaRer planning, so new conversations and parallel work do not silently narrow the department to only a Bible screen or an EPUB reader.

**Product identity:** One beginner-friendly Library department. It is the user's private reading, Scripture study, reference, document and listening home. It is offline-first, locally useful without an account, and does not require a cloud backend for reading or study.

## 1. The complete Library shelves

The Library home should remain simple and recognizable. The primary shelves are Continue Reading, My Books, Bible / NeaRer Word, Dictionary, Documents, Audio, Downloads and Saved Words. Keep advanced tools inside the shelf where they belong; do not turn the home screen into a crowded control panel.

### Books and general reading

- Import and organize user-selected EPUB 2/3, PDF, text and supported document formats.
- Preserve source document URIs and permissions; do not copy large originals unless the user explicitly chooses an app-managed copy.
- Provide a comfortable paper-like reading experience, animated directional page navigation where supported, readable scrolling mode, progress restoration and local bookmarks.
- EPUB controls: table of contents, font size, reading theme (light, sepia, dark), and accessible navigation.
- Support metadata/cover display where available, favourites, search/filter, reading history and Continue Reading.
- Keep fixed-layout EPUB and PDF behaviour honest: they cannot always reflow like ordinary text.
- Never bypass DRM or claim unsupported protected formats are readable.

### Bible and NeaRer Word

- Full offline Scripture reading after the user installs an edition pack.
- Multiple translations and language editions, chapter/verse navigation, full-text search, side-by-side comparison, and clear full-Bible / New Testament / Scripture-portion coverage labels.
- Nigerian languages are a major discovery and rights-clearance priority, alongside international languages. Catalogue leads are not approved downloads until the exact edition and offline redistribution rights are confirmed.
- Display each edition's source, licence, attribution and required copyright notice at the point of use.
- Personal study tools: verse bookmarks, highlights, private notes/journal, reading plans, completed-day tracking and restored reading position.
- Original-language study for Biblical Hebrew, Biblical Aramaic and Koine Greek. Search script, transliteration, lemma, Strong number and gloss where source data supports it.
- A selected translated word may open an original-language entry only when trusted, imported source-token alignment maps it. If alignment is absent or ambiguous, say it is unavailable; never fabricate a Greek/Hebrew equivalent.
- Locally imported Bible audio must remain user-controlled and rights-cleared.
- Further study ideas from brainstorming include maps, timelines, historical/contextual learning aids, fellowship and a Bible companion experience. These are later extensions, not reasons to delay the reliable offline reader and study foundation.

### Dictionary and saved words

- General-purpose offline English dictionary first, followed by additional language dictionaries as rights-cleared datasets become available.
- Local indexed lookup, alphabetical browsing, prefix search, normalized case/diacritics, headword, pronunciation/IPA when sourced, part of speech, senses, examples and cross-references.
- Word selection from ordinary supported reading content should lead to dictionary lookup and saving a word; Bible word study remains linked to verified original-language alignment.
- Saved words, favourites and search history stay local and are searchable.
- Pronunciation is available only when an installed offline voice supports the language. Show missing voice/data clearly; do not promise universal offline speech.
- Every imported dataset must preserve source and licence provenance. Wiktionary-derived data requires compliance with its applicable CC BY-SA/GFDL terms and attribution.

### Documents and knowledge files

- Keep the existing local collection, PDF reader and text reader working.
- Support office/document formats only where an actual reader implementation exists; file recognition or categorization alone must not be described as full document rendering.
- Provide stable local file organization, favourites, filtering, search, last-opened position and clear handling when the user revokes a file permission or moves/deletes the source.
- Never silently discard user files or personal study data.

### Audio and listening

- User-owned audiobooks, imported Bible audio and recordings with remembered playback position.
- Reliable pause/resume, seeking, track/chapter navigation, playback speed where supported, and a sleep timer.
- User-controlled background playback with proper Android media-session/foreground-service behaviour, notification controls and lifecycle cleanup.
- Optional text-to-speech for supported books/languages only when the device has the required voice data; state clearly when it is online-only or missing.
- Synchronised text/audio position is a later capability requiring reliable chapter/track mapping; do not fake synchronisation.

### Discovery, publishing and community

- Optional catalogue discovery and content-pack updates. Reading installed content must never silently fetch remote resources.
- Curated books and Bible editions, including Nigerian-language material, subject to title-by-title rights clearance.
- Author/publisher profiles, submission, proof of distribution rights, licence metadata, moderation, user reports and takedown process are required before open publishing.
- Recommendations should be useful and transparent, not a confusing feed or a requirement to use the Library.
- Sponsorship, gifting, paid reading and author payouts were part of the broader brainstorm. They are deliberately deferred until the approved NeaRer Wallet/payment phase, with applicable payment/store compliance. No fake local balance, payment collection, or local preference used as proof of purchase.

## 2. Non-negotiable product rules

1. **Offline-first:** Reading, search, saved words, annotations and playback of installed/imported content must work in airplane mode once the relevant content is on the device.
2. **No mandatory cloud:** Local reading and study do not depend on Firebase, Supabase or a cloud account.
3. **No silent downloads:** Online discovery and updates are opt-in. Do not fetch large content while the user is reading.
4. **Respect ownership:** Keep source files in place by default. Never automatically delete a user's books, notes, highlights, recordings or exports.
5. **Safe imports:** Validate format/version, checksums, path names, archive size and expanded size; reject traversal and archive bombs; install transactionally; roll back failures; preserve the last known-good pack.
6. **Rights before distribution:** Public-domain, licensed and unverified catalogue leads must be visibly distinguished. Viewing a translation elsewhere is not permission to redistribute it.
7. **Privacy:** Notes, bookmarks, reading history and saved words remain on-device by default. No reading history is sent to publishers/providers by default.
8. **Accessibility:** Large text, font scaling, TalkBack focus/order, readable contrast, RTL, keyboard navigation where available, and no page-turn-only interaction.
9. **Honest format support:** Identify unsupported/corrupt files clearly; distinguish reflowable EPUB from fixed-layout content; never claim DRM bypass.
10. **One Library:** Integrate features into the existing Library destination. Do not create duplicate Library modules or parallel standalone shelves outside the main workspace.

## 3. Current implementation baseline (verified on PR #313 head before the latest follow-up changes)

- Existing main-branch local file collection, PDF reader and text reader.
- Recovered offline Scripture SQLite store and full-text search.
- Versioned Bible pack validation/import, translation selection, chapter navigation and comparison.
- Verse bookmarks, highlights, private notes and reading plans.
- Greek/Hebrew lexicon import and source-token alignment safeguards; Aramaic is represented in the language model but a complete independently sourced Aramaic lexicon pack is not yet verified.
- User-imported local Bible audio.
- EPUB 2/3 opening through Readium 3.1.2, paginated animated directional navigation, and saved/restored reading progression.
- Bible pack generation, verification and provenance tooling, plus focused JVM/instrumentation tests.

The PR #313 head recorded before the latest follow-up was f5048814e4f0bb699c6f85b3c2682ada646c6139; exact-head workflows passed on that commit. Subsequent commits must be revalidated. The current code should not be called fully complete or physically validated until the exit gates below are met.

## 4. Work still required, in priority order

### P0 — finish the integrated base

- Complete PR #313's current-head review and annotation audit; resolve real defects and rerun exact-head CI.
- EPUB TOC navigation and persistent font-size/theme settings.
- Reader state restoration, source permission loss/deletion handling, malformed/large EPUB tests, RTL and accessibility coverage.
- Reconcile the Library shelf UX into one simple home: Continue Reading, Books, Bible, Dictionary, Documents, Audio, Downloads and Saved Words.
- Review the existing document reader and make supported formats explicit.

### P1 — close the everyday reading and study gaps

- Unified generic book bookmarks, highlights and notes across formats where the format supports stable locations; preserve Bible verse-level data as its own semantic model.
- General-purpose offline dictionary pack format, indexed database, importer, attribution and saved-word/history experience.
- Text selection to dictionary lookup and annotation in ordinary EPUB/text content; PDF selection only where the renderer can support it reliably.
- Audiobook track/chapter controls, resume, background playback, media notification and sleep timer.
- Local opt-in reading goals, reminders and quiet hours.

### P2 — content ecosystem and richer study

- Rights-cleared Nigerian-language and international book/Bible catalogue, accurately labelled by language, canon and coverage.
- Optional catalogue refresh and versioned pack updates with safe rollback.
- Recommendations, learning aids, Bible maps/timelines and companion/fellowship features, each evaluated for offline support, privacy and a simple UX.
- Publishing submission, rights verification, moderation, report/takedown and versioned distribution.

### Deferred to later architecture

- Paid reading, sponsored reading, gifting and author payouts: only after Wallet/payment partner architecture and policy review.
- Cloud sync: optional future feature only; local functionality remains complete without it.
- DRM-protected content: only if a lawful, supported DRM integration is explicitly selected; no bypass.

## 4B. Shared reading, dictionary and audio foundations added in this PR

- A single format-neutral local annotation database stores generic BOOKMARK, HIGHLIGHT and NOTE records keyed by document identity plus a stable format-specific location. It enforces document/location uniqueness for bookmarks, validates bounded note/quote sizes and keeps Bible verse annotations in their existing semantic database. PDF and plain-text reader screens now expose local bookmark and private-note controls; PDF anchors use page indexes and the current plain-text control is anchored at the beginning of the document.
- A local dictionary database supports normalized case/diacritic-insensitive prefix lookup, literal wildcard-safe query handling, source/licence/attribution per entry, private saved words and recent lookup history. Definitions are not fabricated when no dataset is installed.
- A separate versioned general-dictionary ZIP format is documented in `docs/NEARER_LIBRARY_DICTIONARY_PACK_V1.md`; its importer verifies the exact original NDJSON bytes, strict UTF-8, manifest counts, duplicate headwords and bounded archive expansion before transactional installation.
- A CI build pipeline converts official Princeton WordNet 3.0 source files into a local-installable English dictionary pack. It reads and embeds the exact original LICENSE notice from the downloaded source, rather than substituting a shortened summary. The pack is produced as a workflow artifact rather than bundled into the APK; the publisher recommends legal review for commercial use, and release approval remains a separate gate.
- Version-1 dictionary packs are ZIP files containing `manifest.json` and `entries.ndjson`; the manifest declares schemaVersion, source, license, attribution, entryCount and SHA-256 of entries.ndjson. The importer rejects unknown/unsafe entries, oversized manifests/records, excessive expanded data and excessive entry counts, checks the digest/count and commits the database installation transactionally.
- The Library home links into one integrated Dictionary/Saved Words screen and routes locally selected audio files into a Media3 player screen. Dictionary and annotation SQLite handles are closed with their screen lifecycles; reader notes can be edited or removed.
- A Media3 MediaSessionService now owns the ExoPlayer instance, exposes Android system media controls/notification, and supports a service-owned sleep timer. Audio URI and playback position are persisted locally, checkpointed during active playback and restored when the service is recreated. The sleep timer deadline is persisted and rescheduled if the service is recreated before it expires.
- The audio service uses Android's mediaPlayback foreground-service type and the matching permission. Exact-head CI and physical-device background/notification/timer behaviour remain required before claiming the audio feature validated.
- When the sleep timer expires it pauses playback and saves the current URI/position rather than clearing the media item, so the listener can resume from the same point. Duplicate ZIP entry names and total expanded dictionary data (including blank lines) are rejected; provenance metadata is size-bounded and the dictionary database is closed after import.
- Annotation UI remains partial: EPUB selection/annotation controls, text selection offsets, text highlights, annotation editing and cross-format location adapters are still required. PDF/text now support basic page/document bookmarks and private notes only.
- Dictionary pack ingestion, local search and a WordNet 3.0 pack-generation pipeline are implemented. The generated pack is a CI artifact and is not bundled in the APK; it still needs successful workflow execution, import testing against the real dataset and legal/release review. The screen explicitly says when no pack is installed.

## 4A. Reliability hardening added during the current PR #313 review

The following repairs are now part of the active branch and must remain in the final acceptance checklist:

- EPUB process/configuration recreation: remove the stale restored navigator fragment, reopen the publication from its original URI, and restore the last persisted reading progression. Do not simply finish the Activity on recreation.
- EPUB publication lifecycle: close the opened Readium Publication whenever its host Activity is torn down, including configuration changes and normal finish.
- Library document permission recovery: retain collection metadata when Android no longer reports a persisted read grant; visibly mark the entry as needing access renewal and allow the user to select the replacement document URI while preserving its favourite and added-time metadata.
- PDF rendering: cap rendered page bitmaps at a 1600-pixel width and 4,000,000-pixel budget, close every opened PdfRenderer.Page in a finally block, and recycle a partially rendered bitmap if rendering throws.
- Plain-text reading: stream a bounded 1,000,000-character preview rather than reading an entire potentially huge file into memory, and clearly disclose when the preview is truncated without changing the original.
- The local collection now persists last-opened timestamps and surfaces a small Continue Reading shelf for supported reading/document types; media items are deliberately excluded from that shelf.
- PDF render sizing has focused JVM tests for landscape pages, extreme portrait pages, bounded upscaling and invalid inputs.
- Bible pack import now has Android instrumentation coverage for successful commit, checksum rejection before transaction start, unsafe archive path rejection and rollback after a simulated target write failure.
- A database-backed replacement test installs a valid translation, attempts a duplicate-verse replacement, and verifies SQLite rollback preserves the previously installed translation and verse data.
- Bible and lexicon NDJSON import now reads records in bounded chunks and rejects any individual record above 256 KiB before building an unbounded line string; JVM tests cover CRLF, final unterminated records, exact limits and oversized records.

These are code changes, not yet proof of successful exact-head CI or physical-device behaviour. Re-run the relevant JVM/instrumentation/build checks against the final PR head and record phone acceptance separately.

## 5. Automated and physical acceptance gates

### Automated tests

- Importer: malformed manifest/JSON, unknown schema, duplicate IDs, unsafe paths, zip bombs, expanded-size limits, checksum mismatch, empty/truncated files, wrong counts, rollback and preservation of prior pack.
- Database: migrations from every supported version, FTS search, unique constraints, large imports, concurrent access and preservation of personal data across content refresh.
- Reader: EPUB 2 and EPUB 3 fixtures, missing resources, malformed archives, nested TOC, fixed-layout vs reflowable behaviour, font/theme persistence, RTL, process restart and revoked URI permissions.
- Annotations: stable identity and location, create/edit/delete, duplicate prevention and no cross-book collisions.
- Audio: local file import, unsupported/corrupt media, resume, lifecycle, background service and timer cleanup.
- Rights: every distributable content pack has source, licence, attribution and copyright notice policy.
- Build: exact PR-head JVM tests, tooling tests, manifest validation, relevant Android instrumentation, diagnostic lint report and debug APK assembly.

### Physical-device acceptance (owner-run; CI is not a substitute)

- Airplane mode after content installation.
- Import/read/search/compare Scripture; notes/bookmarks/highlights/plans persist after force-stop/reopen.
- EPUB/PDF open, page/scroll navigation, TOC, font/theme, progress restoration, RTL and accessibility.
- Dictionary search, saved words, pronunciation voice availability.
- Audio play/pause/seek/resume, screen-off/background, notification controls and sleep timer.
- Low storage, large files, interrupted/failed imports, revoked file permission and app restart.
- Check crashes, ANRs, battery use, responsiveness and unexpected network activity.
- Record device model, Android version, app version, free storage, commit SHA and reproducible failures.

**Completion rule:** Library is complete only when P0 and P1 are implemented and tested, P2/deferred work is clearly scoped in-product without misleading placeholders, all rights and safety gates are respected, exact-head CI is green, and the owner-run physical acceptance checklist is recorded. A green build or generated APK alone is not completion.


## 4. Premium reading and learning experience — December 2026

The Library must feel like a welcoming reading room rather than a list of technical file controls.

### Motion and book handling
- Library's Bible and Dictionary shelves use clear book-cover treatments and open with a gentle horizontal entrance.
- EPUB keeps Readium's animated directional page navigation and accessible table-of-contents controls.
- PDF pages use a shaded curved-fold transition, direct page-number navigation and horizontal swipe, while retaining Previous/Next controls for accessibility and discoverability.
- Bible chapter pages retain the existing curved page-turn effect. Horizontal swipe changes chapters in the expected reading direction, including RTL language handling; Previous/Next buttons remain available.
- Motion is purposeful and short. It must not block reading, cause repeated animation loops, or be the only way to navigate.

### Dictionary as a learning space
- An opened word should feel like opening a page: headword, sourced pronunciation, part of speech, meaning, examples, source and licence are presented in a clear reading hierarchy.
- Learners can save a word and attach a private note (maximum 2,000 characters) to remember how they understand it or how they want to use it.
- Saved words and notes remain local. Missing definitions or pronunciation data must be stated honestly; never invent a meaning, example or audio pronunciation.
- An installed rights-cleared offline dictionary dataset is required before the app can show a full range of definitions. A generated CI pack is not automatically bundled into the installed app.

### Bible as a study space
- Make translation comparison, verse bookmarks/highlights, private reflections, reading plans, audio and verified Hebrew/Greek word study discoverable in plain language.
- Tapping a word opens an original-language study page only when installed source-token alignment supports that exact passage word.
- Show provenance and copyright/licence notices. Missing or ambiguous lexical mappings must remain clearly unavailable rather than guessed.
- Nigerian-language Bible editions remain a priority for discovery and rights clearance. A catalogue lead is not a downloadable or redistributable edition until permission is confirmed.

### Visual and device acceptance
- Use the NeaRer navy-and-gold identity consistently; reserve gold for meaningful emphasis and keep reading pages calm and high-contrast.
- Review small-screen layouts, larger system text, TalkBack order, reduced-motion behaviour, RTL navigation, page rendering and memory cleanup.
- CI success is not visual acceptance. A physical Android phone review remains required before calling the premium reading experience complete.
