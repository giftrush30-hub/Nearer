#!/usr/bin/env python3
"""Regression tests for complete Bible pack verse coverage."""

import hashlib
import json
import tempfile
import unittest
import zipfile
from pathlib import Path

from build_nearer_bible_pack_from_usfm import BOOKS, EXPECTED_CHAPTERS
from verify_nearer_bible_pack import verify


def make_pack(path: Path, with_gap: bool = False) -> None:
    books = []
    verses = []
    for index, (code, name, testament) in enumerate(BOOKS, 1):
        books.append({
            "bookId": code,
            "canonicalNumber": index,
            "name": name,
            "testament": testament,
            "chapterCount": EXPECTED_CHAPTERS[code],
        })
        for chapter in range(1, EXPECTED_CHAPTERS[code] + 1):
            verses.append({
                "translationId": "TEST",
                "bookId": code,
                "bookName": name,
                "chapter": chapter,
                "verse": 1,
                "text": "A sample verse.",
            })
            if with_gap and code == "GEN" and chapter == 1:
                verses.append({
                    "translationId": "TEST",
                    "bookId": code,
                    "bookName": name,
                    "chapter": chapter,
                    "verse": 3,
                    "text": "A later sample verse.",
                })

    scripture = ("\n".join(json.dumps(v, separators=(",", ":")) for v in verses) + "\n").encode()
    manifest = {
        "translationId": "TEST",
        "translationName": "Test Translation",
        "canonId": "protestant-66",
        "coverage": "COMPLETE_BIBLE",
        "bookCount": 66,
        "verseCount": len(verses),
        "sha256": hashlib.sha256(scripture).hexdigest(),
    }
    with zipfile.ZipFile(path, "w", compression=zipfile.ZIP_DEFLATED) as archive:
        archive.writestr("manifest.json", json.dumps(manifest))
        archive.writestr("books.ndjson", "\n".join(json.dumps(b) for b in books) + "\n")
        archive.writestr("scripture.ndjson", scripture)


class BiblePackVerseCompletenessTest(unittest.TestCase):
    def test_complete_chapter_numbering_is_accepted(self):
        with tempfile.TemporaryDirectory() as directory:
            pack = Path(directory) / "complete.zip"
            make_pack(pack)
            result = verify(pack)
            self.assertEqual(result["books"], 66)
            self.assertEqual(result["chapters"], sum(EXPECTED_CHAPTERS.values()))

    def test_missing_number_inside_chapter_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            pack = Path(directory) / "gap.zip"
            make_pack(pack, with_gap=True)
            with self.assertRaisesRegex(ValueError, "Missing verse number"):
                verify(pack)


if __name__ == "__main__":
    unittest.main()
