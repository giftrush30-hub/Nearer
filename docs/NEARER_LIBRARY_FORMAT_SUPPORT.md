# NeaRer Library — honest format support matrix

This document distinguishes an item being listed in the Library from NeaRer having a native reader for it. A file category, icon or Android ACTION_VIEW hand-off is not a native NeaRer reader.

## Current in-app paths

| Format/content | Current in-app behaviour | Important limits |
|---|---|---|
| EPUB 2 / EPUB 3 | Readium-based local reader; TOC; per-book font-size and light/sepia/dark appearance; saved reading progression | DRM-restricted publications are rejected. Fixed-layout edge cases, RTL and full accessibility still need broader acceptance. |
| PDF | Native local page rendering; previous/next page; one saved page bookmark; last-page restore | No text search, text selection, highlights or generic notes yet. Each rendered page is bounded to a 4,000,000-pixel bitmap budget. |
| Plain text (.txt / text/plain) | Native local text preview, streamed and capped at 1,000,000 characters | Not a full document editor; no rich formatting, text search, annotations or saved scroll position yet. Truncation is disclosed. |
| Bible / NeaRer Word | Local Scripture database, offline verse search, translations, chapter/verse navigation, comparison and verse study tools | Edition availability depends on installed packs and exact licence/provenance. General dictionary coverage is separate and unfinished. |

## Listed but opened by another installed app

The Library may classify these items and pass them to Android using their MIME type. NeaRer does not currently claim a native reader/editor for them:

- Word documents: DOC / DOCX and similar.
- Spreadsheets: XLS / XLSX / CSV.
- Presentations: PPT / PPTX.
- Rich Text Format (RTF).
- Images, audio and video files.

Whether these open depends on an appropriate app being installed and the provider granting access. If no app can handle a format, the hand-off may fail; this is not evidence that NeaRer supports the format internally.

## Planned capabilities — not yet complete

- Native document support beyond EPUB/PDF/plain text, only where a suitable offline engine is integrated and tested.
- Generic cross-format bookmarks, highlights and private notes using stable format-specific locations.
- General-purpose offline dictionary, indexed dataset and saved-word experience.
- Integrated audiobook playback, track/chapter navigation, reliable resume, background Media3 service, notification controls and sleep timer.
- Unified search across installed and indexed Library content.
- RTL, TalkBack, font scaling, large-document and physical-device acceptance.

## Rules for updating this matrix

1. Do not promote a format to native support because it has a category, icon, intent or external-app hand-off.
2. A native format claim requires an actual local open/read/resume path, safe failure handling, relevant automated tests and physical-device acceptance.
3. Keep original user files at their selected URI unless the user explicitly asks NeaRer to make an app-managed copy.
4. Never claim DRM bypass or redistribution rights that have not been established.
5. Update this matrix when a capability is implemented and validated; keep planned and blocked items clearly labelled.
