# NeaRer Library — Area 7: Future Expansion Blueprint

Status: product/architecture blueprint; not a claim that catalogue, publishing, community, or commerce features are implemented.

This document expands Area 7 of the accepted seven-area Library checklist. It preserves the long-term vision while keeping the current Library useful offline and preventing future ecosystem work from destabilising the integrated reader.

## 1. Product boundary

NeaRer Library remains one beginner-friendly destination with Books, Bible / NeaRer Word, Dictionary / Saved Words, Documents, Audio, Downloads and personal study tools.

Future discovery and community services are optional extensions around that local core:
- A user can continue reading, searching installed dictionaries, opening saved books, writing private notes and listening to imported audio without signing in or connecting to a server.
- Catalogue browsing, content updates, publisher submissions and community features may use a network when the user chooses them.
- A catalogue entry is not a downloaded book. A preview is not a licence to redistribute the full work.
- No remote service may silently fetch a large book, Bible pack, dictionary or audio file while the user is reading.
- No reading history, private notes, saved words or personal study activity is uploaded by default.
- Paid access, sponsored reading, gifting and author payouts remain deferred until the separate NeaRer Wallet/payment architecture and policy review are complete.

## 2. Optional catalogue and discovery

### User experience

Keep discovery inside a simple Library area, not a social-media-style feed:
- Browse by language, subject, age/reading level, author, publisher, format and availability.
- Search by title, author, ISBN and subject.
- Show clear labels: Free to download, Public domain, Licensed, Preview only, Requires purchase, Not available offline, and Rights not verified.
- Show language and coverage precisely. For Bible editions, distinguish full Bible, Old Testament, New Testament and selected Scripture portions.
- Show file size, format, edition, publication date, source, licence/rights holder and last catalogue update before download.
- Let users save an item to a wishlist locally and explicitly choose Download.
- Provide a low-data mode: metadata-first browsing, small covers, no autoplay, user-controlled cover loading, and a confirmation before large downloads.
- Downloads must be resumable, checksum-verified, bounded, cancellable and safely replaceable without losing the last working version.

### Interoperability

Prefer an adapter-based catalogue client with OPDS 2.0 as the first interoperability target. OPDS 2.0 is a publication-distribution catalogue format built on the Readium Web Publication Manifest model; it supports navigation, publication collections, metadata, acquisition links and pagination. Do not hardwire NeaRer to one publisher or one catalogue vendor.

The catalogue adapter should:
1. Fetch only a feed or page the user requested.
2. Parse and validate metadata and links against supported schemes and content types.
3. Reject unsafe redirects, unsupported schemes, malformed manifests and unexpected content types.
4. Store a minimal local metadata index and a source/refresh timestamp.
5. Keep catalogue records distinct from locally installed publication records.
6. Treat remote links and metadata as untrusted input; never execute embedded scripts or trust a remote file name as a storage path.
7. Support pagination and incremental refresh without downloading publication payloads.
8. Continue to show installed content when the catalogue is offline or removed.

The OPDS implementation must be versioned behind an interface so a future catalogue API can be added without rewriting the reader or local shelf.

### Local catalogue model

Minimum metadata fields:
- stable catalogue item ID and source/catalogue ID;
- title, subtitle, contributors and contributor roles;
- language BCP 47 tag(s), subject/category and description;
- ISBN/other identifiers where assigned;
- publisher, edition, publication date and format/media type;
- cover link and optional thumbnail dimensions;
- access type (open download, preview, authenticated, paid/deferred);
- rights holder, licence identifier/URL, territory, permitted uses, expiry/review date and attribution/copyright notice;
- file size/checksum when a downloadable asset is advertised;
- source URL, retrieval timestamp and catalogue revision.

Keep catalogue metadata separate from personal data. Local wishlist, download state and user annotations should be stored independently so catalogue refresh cannot overwrite them.

## 3. Nigerian and international content programme

Nigeria should be a priority for discovery and rights-clearance, not a reason to assume that a title is free to redistribute.

Build a title-by-title acquisition register for:
- Nigerian English and Nigerian-language books;
- educational, literacy, history, culture, public-interest and locally authored material;
- Bible editions and Scripture portions in Nigerian languages;
- international public-domain and properly licensed works.

For every candidate title, record the exact edition, language, format, rights holder, source, permitted territories, offline redistribution permission, commercial/non-commercial restrictions, attribution requirements, expiry and evidence reviewer. A public catalogue listing, ISBN, library listing or online preview is not proof of redistribution rights.

Use the National Library of Nigeria's ISBN/ISSN and repository services as bibliographic/discovery leads. ISBN identifies an edition/format; it does not itself grant copyright permission. Use the Nigerian Copyright Commission's official resources for rights research and escalation, not as a substitute for written permission from the relevant rights holder.

Do not ingest an entire third-party catalogue or scrape books. Obtain permission and a documented distribution agreement for each collection or publisher feed. Preserve all notices and attribution files with the installed content pack.

## 4. Publishing and author/publisher tools

Publishing is a later P2 ecosystem capability, not part of the current PR #313 merge gate.

### Submission workflow

1. Publisher/author creates a profile and verifies a contact channel.
2. Submit title metadata, language, edition, cover, content file, ISBN if applicable, and a rights declaration.
3. Provide evidence of ownership or distribution authority for the exact digital edition and territories.
4. Automated checks validate file type, malware scan result, archive limits, EPUB/PDF structural validity, metadata completeness and duplicate identifiers.
5. Human review checks rights evidence, attribution, age/content classification and policy.
6. Only approved versions become discoverable.
7. Every revision receives a version ID, checksum, review record and rollback target.
8. Users can report a listing; reviewers can suspend access while investigating.
9. Takedown requests are logged, acknowledged and actioned under a documented policy; preserve audit evidence without exposing user reading histories.
10. Publisher can withdraw or replace a title, but previously downloaded user copies must be handled according to the applicable licence and law.

### Rights record

Do not use a single boolean such as `isLicensed=true`. Record:
- claimant and verified identity/contact;
- rights holder and basis of authority;
- exact title/edition/assets covered;
- territories and languages;
- rights granted (display, download, offline storage, lending, sale, preview, translation, audio);
- commercial status and permitted business model;
- attribution/copyright text;
- effective and expiry dates;
- evidence reference, reviewer, review date and decision;
- takedown/dispute status.

A rights record must be auditable and versioned. Missing, expired, disputed or ambiguous rights mean the item is not downloadable.

### Abuse and safety controls

Provide reporting for piracy, impersonation, harmful content, copyright infringement and misleading metadata. Use rate limits, upload quotas, malware scanning, file-size/expanded-size limits, duplicate detection, moderation queues, appeals and an auditable takedown process. Never allow a user-uploaded archive to be extracted without strict path and resource bounds.

## 5. Recommendations and personal discovery

Recommendations must remain a quiet optional helper, not a feed that competes with messaging or the user's reading.

Initial approach:
- On-device recommendations based on user-selected interests, language and optional locally stored reading categories.
- Explicit controls to disable recommendations, clear local recommendation signals and hide a title.
- Explain why an item is suggested (for example, same subject or language).
- No upload of reading history or notes by default.
- No sensitive-trait inference, behavioural advertising, hidden ranking or paid placement disguised as an organic recommendation.
- Sponsored items, if ever approved, must be clearly labelled and must not alter ordinary search ranking invisibly.
- Recommendations must work from already installed catalogue metadata while offline; online discovery remains user-initiated.

Do not build a recommendation model or data pipeline before the catalogue contains enough rights-cleared, correctly labelled content to make recommendations meaningful.

## 6. Future study and community extensions

Keep each extension inside its natural Library shelf and only add it when there is a real, tested data source and a clear novice-friendly use case.

### Bible maps and timelines
- Optional maps with source/copyright attribution, place names, historical period and links to related passages.
- Timelines with dated/approximate ranges clearly distinguished from established dates.
- Every map/timeline item cites the source and edition used; do not imply that interpretive reconstructions are certain.
- Cache only selected packs, provide offline use after installation and show missing-data states.

### Study companion
- Context summaries, cross references, word-study navigation and reading-plan help based only on installed, cited material.
- Clearly distinguish source text, editorial explanation and user notes.
- Never invent verse wording, original-language alignment, historical facts or references.
- Keep personal journals private and local by default.
- No AI requirement is introduced by this blueprint; any future automation would need a separate explicit product decision.

### Fellowship and shared study
- Optional study groups and shared reading plans may be considered after core privacy and identity architecture is ready.
- Sharing must be explicit per item; private notes and journals are never shared by default.
- Offline personal study remains available when group services are unavailable.
- Avoid turning Library into a general social network.

## 7. Technical architecture and security boundaries

Use ports/adapters so future online capabilities cannot become a dependency of local reading:

- `LocalPublicationRepository`: installed books and their source URI/managed-copy state.
- `LocalStudyRepository`: bookmarks, notes, highlights, saved words and plans.
- `CatalogueRepository`: optional remote metadata sources and local metadata cache.
- `RightsRepository`: verified licence/rights records and their revisions.
- `DownloadCoordinator`: explicit user-authorized downloads, resumable transfer, checksum verification, storage checks and atomic installation.
- `PublisherSubmissionService`: future online workflow only; not required by local Library.
- `RecommendationEngine`: optional local-only ranking over approved catalogue metadata.
- `ModerationService`: future publishing operations with immutable decision/audit records.

The local app must not trust a remote catalogue or publisher as an authority to overwrite user data. Catalogue updates may update metadata but must never delete personal annotations, saved words or local files.

Security requirements:
- HTTPS for remote catalogue and publisher endpoints; validate certificates and reject cleartext transport.
- Allowlist content schemes and MIME types; validate actual file signatures as well as advertised types.
- Safe URL handling, redirect limits, timeouts and bounded response sizes.
- ZIP/path traversal and decompression-bomb protection reused from the existing content-pack importer.
- SHA-256 integrity checks and atomic install/rollback.
- Least-privilege file access; preserve Android document URI grants and recover gracefully when revoked.
- No secret keys embedded in the Android app; no local preference used as proof of purchase.
- Minimise telemetry; do not send reading history, saved words or private notes by default.

## 8. Delivery sequence and exit gates

### 7A — preserve and stabilise the local foundation
- Finish PR #313 review and exact-head validation first.
- Reconcile the roadmap and format-support matrix with implemented code.
- Close remaining reader, annotation, dictionary and audiobook acceptance gaps.
- Confirm airplane-mode operation and data-preservation behaviour.

Exit gate: required CI passes on the exact commit; review is clean; physical-device acceptance is separately recorded by the project owner.

### 7B — catalogue data contract (no live catalogue yet)
- Define and test a versioned internal catalogue item model.
- Define rights metadata and the title-by-title acquisition register.
- Add fixtures for OPDS 2.0 parsing, pagination, malformed feeds, unsafe links and missing rights.
- Confirm local shelf remains fully usable when catalogue code is disabled.

Exit gate: parser tests pass; no catalogue entry can become downloadable without a valid rights decision and explicit user action.

### 7C — optional catalogue browsing and download
- Add one approved OPDS source as a pilot only after a written content agreement.
- Add low-data metadata browsing, explicit download confirmation, progress/cancel/resume and safe pack installation.
- Validate offline access after download and rollback after interrupted/corrupt updates.

Exit gate: user can browse optionally, download deliberately, then read offline; no silent network access.

### 7D — publisher pilot and rights moderation
- Start with a small number of verified publishers/authors and a manual review queue.
- Add rights evidence, versioning, reports, takedowns and appeals before broad uploads.
- Keep payment and revenue settlement out of this stage.

Exit gate: every live title has an auditable rights decision and a tested removal/withdrawal path.

### 7E — recommendations and study extensions
- Begin with transparent local recommendations.
- Add one study extension at a time with citations, offline packs and accessibility review.
- Pilot fellowship only after explicit sharing/privacy controls exist.

Exit gate: feature is optional, understandable, privacy-preserving and useful without a network where offline support is claimed.

### 7F — commerce (deferred)
Paid reading, gifting, sponsorship and author payouts require the later NeaRer Wallet/payment partner, store-policy and legal review. No fake wallet balance, in-app payment workaround or local-only purchase entitlement is permitted.

## 9. Required future test matrix

- Catalogue: OPDS 2.0 valid feeds, pagination, duplicate IDs, missing metadata, invalid JSON, unsupported media types, malicious URLs, redirects, oversized responses and stale/offline cache.
- Rights: absent evidence, expired licence, disputed claim, wrong territory, format mismatch, missing attribution, takedown and reapproval.
- Download: cancel, pause/resume, network loss, low storage, checksum mismatch, partial file, duplicate version, rollback and no deletion of previous valid content.
- Privacy: airplane mode, no account, telemetry disabled, local history never transmitted, notes never uploaded by default, clear recommendation data.
- Publishing: impersonation, malicious file, archive bomb, malware result, duplicate ISBN/asset, moderation hold, appeal and withdrawal.
- Accessibility/localisation: TalkBack, font scaling, RTL, long titles, language scripts, low-end Android memory and small-screen layout.
- Regression: installed books, Bible packs, dictionary data, annotations and audio continue working if every online catalogue/publisher endpoint is unreachable.

## 10. Reference standards and official sources

- OPDS 2.0 specification: https://specs.opds.io/opds-2.0.html
- Readium Kotlin Toolkit and its documented format/OPDS capabilities: https://github.com/readium/kotlin-toolkit
- W3C EPUB 3.3: https://www.w3.org/TR/epub-33/
- National Library of Nigeria ISBN/ISSN: https://www.nln.gov.ng/isbn-issn.php
- National Library of Nigeria services and e-Legal Deposit: https://nln.gov.ng/our-services.php
- Nigerian Copyright Commission: https://www.copyright.gov.ng/
- Nigerian Copyright eRegistration help: https://eregistration.copyright.gov.ng/ncc/help
- Nigerian Copyright eRegistration FAQ: https://eregistration.copyright.gov.ng/ncc/faq

These sources are technical and bibliographic starting points, not blanket permission to copy or redistribute any publication. Obtain title-specific rights evidence and qualified legal review where required.
