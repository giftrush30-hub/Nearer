# NeaRer Library — competitive research and experience direction

**Date:** 7 December 2026  
**Scope:** Library home, Bible, general dictionary, books/documents and audio  
**Product constraints:** Android-first, offline-first, local privacy, beginner-friendly, low-data Nigerian use, no mandatory cloud backend.

## Product position

NeaRer Library should feel like one premium reading and learning destination, not a file manager with unrelated tools stacked vertically. Bible and Dictionary are the two primary destinations. Books, documents, saved words and listening form the supporting shelves.

The competitive goal is not to copy any one product. Borrow proven interaction patterns, then make them coherent, lightweight and genuinely offline in NeaRer.

## Research references and patterns

### Bible

- **YouVersion Bible App:** strong everyday Bible engagement pattern: translation/language choice, offline Bible downloads, audio Bible, comparison, reading history, highlights, saved verses, notes and plans. NeaRer should make these tools discoverable without reproducing a social-feed-first home. Official references: https://www.youversion.com/bible-app and https://help.youversion.com/l/en/category/300bbxr7c4-bible-android
- **Olive Tree Bible:** useful reference for a study-oriented reader and working with downloaded resources. NeaRer should retain a clean reading surface and make comparison/study tools accessible beside the passage, while ensuring locally installed resources stay usable offline.
- **Logos Bible:** useful reference for deeper passage and original-language study. Its Bible Word Study and Passage/Exegetical guides show how to group definitions, translation evidence and usage examples. NeaRer must only show Hebrew/Greek/Aramaic links when trusted source-token alignment exists; never infer an original-language word from an English gloss. Official help: https://support.logos.com/hc/en-us/articles/360017893592-Using-Guides and https://support.logos.com/hc/en-us/articles/360016688811-Studying-Words-Using-the-Bible-Word-Study-Guide
- **Blue Letter Bible:** reference for making concordance and original-language lookup accessible to ordinary readers, with advanced depth kept inside the study area.

### Dictionary and vocabulary

- **WordWeb:** strong offline-first reference: fuzzy/spelling lookup, related words, synonyms, examples, bookmarks, recent words and broad English coverage. NeaRer should aim for fast local lookup and useful related-word navigation, not a network-dependent search page. Official reference: https://www.wordwebsoftware.com/WordWebiPhone.html
- **Merriam-Webster:** useful everyday dictionary pattern: definitions, synonyms, examples, favorites, search history, word of the day and word games. Do not copy proprietary entries, recordings or trademarks without a licence. Reference: https://www.merriam-webster.com/
- **Cambridge Dictionary:** particularly useful for English learners: simple definitions, clear example sentences, British and American pronunciation, IPA and learner-level vocabulary. NeaRer should distinguish sourced audio from device-generated speech and label dialect. References: https://dictionary.cambridge.org/dictionary/english/ and https://dictionary.cambridge.org/pronunciation/
- **Oxford Learner's Dictionaries:** useful learner-oriented pattern for collocations, grammar, usage and level-aware definitions. Content remains subject to rights clearance.

### Books and documents

- **Kindle / Google Play Books / Kobo:** study the quiet reading canvas, typography controls, contents navigation, progress, highlights and stable resume behaviour.
- **Readwise Reader / Readest:** useful references for bringing user-owned reading material into a coherent library and keeping reading tools close to the text. NeaRer should not add AI or mandatory sync to the offline reader.
- Existing Readium EPUB 2/3 support should remain the reading foundation; PDF and fixed-layout content must not be presented as reflowable text.

## Current home-screen implementation pass

This branch replaces the long introductory hero and small shelf cards with:
1. A compact Library identity header and visible Add action.
2. Two prominent, equally discoverable primary destinations: Bible and Dictionary.
3. A horizontal Continue Reading strip.
4. Compact shelf filters for Books, PDFs, Documents, Audio, Pictures, Videos and Everything.
5. A single collection search and a cleaner saved-favourites toggle.
6. Larger file-cover treatments and simpler item metadata.
7. A concise privacy/offline reassurance rather than another large explanatory panel.

This is a home-screen UX pass only. It does not claim the Bible/dictionary packs are preinstalled, does not change the content import architecture, and does not certify the UI on a physical phone.

## Next implementation sequence

### P0 — Make the first screen excellent
- Validate the new home layout at narrow Android widths, large font scale and landscape.
- Check that Bible and Dictionary are visible immediately without scrolling on common phone sizes.
- Ensure empty, loading, error and populated collection states all look intentional.
- Test every shelf filter, search, add, open, favourite, relink and remove action.
- Keep reading progress and file permission recovery behaviour unchanged.

### P1 — Bible as a complete destination
- A calm Bible landing area with prominent Continue Reading, book/chapter navigation, translation selector and installed-edition status.
- Reading typography controls, search, comparison, bookmarks, highlights, private notes and reading plans.
- Study area with trusted Hebrew/Greek/Aramaic lexical records, source attribution and explicit unavailable states.
- Audio playback only for installed or user-imported audio.
- Label every edition by language, translation, canon and actual coverage.

### P1 — Dictionary as a complete destination
- Search-first home, instant local results, spelling suggestions and alphabetical browsing.
- Entry layout: headword, IPA/pronunciation, part of speech, numbered senses, plain definitions, examples, synonyms/antonyms, collocations and cross-references when the installed source supplies them.
- British/American labels where supported; learner levels and simple definitions when sourced.
- Saved words, private notes, recent lookups and word-of-the-day sourced from the installed pack.
- No fake audio, missing definitions or fabricated examples when data is absent.

### P2 — Books, documents and listening
- Cover-led shelves, progress and reading appearance controls.
- EPUB contents, bookmarks/highlights/notes with stable location anchors.
- PDF page navigation, zoom and page-anchored annotations.
- Clear format support labels and honest unsupported-file handling.
- Audiobook resume, chapter/track navigation, playback speed and reliable Android media controls.

### Nigeria-first content plan
The Bible Society of Nigeria states that YouVersion offers Bible editions in 18 Nigerian languages, including Yoruba, Igbo, Hausa, Efik, Kalabari, Igala, Urhobo, Tiv, Idoma and others. This is a discovery lead, not permission to redistribute those editions inside NeaRer. For every edition, verify the exact translation, source, copyright notice, licence and offline redistribution permission before packaging. Source: https://www.biblesociety-nigeria.org/download-install-and-read-the-bible-in-your-local-language/

Prioritise rights-cleared Nigerian language Bible and dictionary packs, but do not bundle a translation merely because it is visible in another app.

## Non-negotiable quality gates

- Installed reading and dictionary lookup must work in airplane mode.
- No mandatory Firebase, Supabase, cloud login or remote search for local reading.
- No silent content downloads and no surprise large APK assets.
- Never erase the user's books, notes, highlights, saved words or reading history.
- Preserve source/licence/attribution on every content pack.
- Validate checksums, archive expansion limits and transactional rollback for pack installs.
- Use TalkBack-friendly controls, scalable text, readable contrast and RTL support.
- Distinguish implemented, content-installed and device-verified states.
- Do not claim physical-phone validation until it is actually performed.

## Validation still required

Run exact-head Android compile, unit/Robolectric and relevant instrumentation checks. Perform visual acceptance on a physical Android phone separately. No APK build is requested in this pass.


## Follow-up research and implementation notes — 8 December 2026

The follow-up review used the current official product/support pages rather than relying only on app-store summaries:

- WordWeb's Android product page documents offline operation, fuzzy spelling and sounds-like lookup, synonyms, usage examples, pronunciation, full-text search, bookmarks and recent/random words: https://www.wordwebsoftware.com/android/WordWeb.html
- YouVersion's Android support explains that downloaded Bible versions are available offline, but not every version can be downloaded and standard-app audio generally cannot be downloaded for offline use: https://help.youversion.com/l/en/article/nt30evl62u-offline-bible
- YouVersion documents that a reading plan already started while online remains available offline, while discovering/starting a new plan requires a connection: https://help.youversion.com/l/en/article/ihb45ly7lt-access-plans-offline-android
- Olive Tree's current product listing describes downloaded offline resources and side-by-side translation comparison: https://play.google.com/store/apps/details?id=biblereader.olivetree

### Changes made in this follow-up batch

- Dictionary search now keeps prefix matches first and uses a bounded contains-search when no prefix match exists. This is a useful offline fallback, not a claim of full fuzzy spelling correction.
- Typing in the search box no longer adds the first suggestion to lookup history. A word is recorded when the user actually opens it.
- Recent lookups are now actionable rows: selecting one reopens the exact word page rather than leaving history as plain text.
- Added regression coverage for prefix priority, contains fallback, and intentional lookup-history updates.

### Remaining quality gaps (not hidden)

- True typo correction and sounds-like lookup need a rights-cleared phonetic/spelling dataset or a separately validated algorithm; substring matching is not a substitute.
- The general dictionary pack builder produces a CI artifact. It is not automatically installed on a user's phone or bundled in the APK. The app still requires an explicit pack import.
- Standard YouVersion Android audio has offline limitations; NeaRer should only label audio as offline-ready when a user-imported or separately licensed audio file is actually stored locally.
- Continue to verify source licences, pack provenance, import rollback, low-memory behaviour and physical-phone usability before release.
