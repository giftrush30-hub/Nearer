import json
import tempfile
import unittest
import zipfile
from pathlib import Path
from build_nearer_dictionary_wordnet import convert, package, parse_data_line

class WordNetDictionaryPackTest(unittest.TestCase):
    def test_parses_lemma_gloss_and_part_of_speech(self):
        line = "00001740 03 n 01 entity 0 000 | that which is perceived or known"
        self.assertEqual(
            [("entity", "noun", "that which is perceived or known")],
            parse_data_line(line, "noun"),
        )

    def test_converts_all_four_pos_files_and_packages_exact_checksum(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "dict"
            root.mkdir()
            (root / "LICENSE").write_text("WordNet Release 3.0\nPermission to use, copy, modify and distribute this software and database.", encoding="utf-8")
            samples = {
                "data.noun": "00001740 03 n 01 entity 0 000 | that which is perceived or known\n",
                "data.verb": "00002000 29 v 01 act 0 000 | perform an action\n",
                "data.adj": "00003000 00 a 01 good 0 000 | having desirable qualities\n",
                "data.adv": "00004000 02 r 01 well 0 000 | in a good manner\n",
            }
            for name, content in samples.items():
                (root / name).write_text(content, encoding="utf-8")
            entries = Path(tmp) / "entries.ndjson"
            pack = Path(tmp) / "dictionary.zip"
            count = convert(root, entries)
            package(entries, pack, count, root / "LICENSE")
            self.assertEqual(4, count)
            with zipfile.ZipFile(pack) as archive:
                self.assertEqual({"manifest.json", "entries.ndjson"}, set(archive.namelist()))
                manifest = json.loads(archive.read("manifest.json"))
                payload = archive.read("entries.ndjson")
                import hashlib
                self.assertEqual(hashlib.sha256(payload).hexdigest(), manifest["entriesSha256"])
                self.assertEqual(count, manifest["entryCount"])
                self.assertIn("Permission to use, copy, modify and distribute", manifest["attribution"])

    def test_requires_original_license_file(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for name in ("data.noun", "data.verb", "data.adj", "data.adv"):
                (root / name).write_text("", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "LICENSE"):
                convert(root, root / "out.jsonl")

if __name__ == "__main__":
    unittest.main()
