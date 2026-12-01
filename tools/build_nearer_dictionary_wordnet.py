#!/usr/bin/env python3
"""Convert Princeton WordNet 3.0 database files into a NeaRer dictionary pack.

The source archive and its LICENSE must be obtained from Princeton's official
WordNet distribution. The complete WordNet licence notice is copied into the
pack attribution field, as required for redistribution.
"""
from __future__ import annotations
import argparse
import hashlib
import json
import tarfile
import zipfile
from pathlib import Path

COPYRIGHT = "WordNet 3.0 Copyright 2006 by Princeton University. All rights reserved."
DISCLAIMER = (
    "THIS SOFTWARE AND DATABASE IS PROVIDED \"AS IS\" AND PRINCETON UNIVERSITY MAKES NO "
    "REPRESENTATIONS OR WARRANTIES, EXPRESS OR IMPLIED. BY WAY OF EXAMPLE, BUT NOT LIMITATION, "
    "PRINCETON UNIVERSITY MAKES NO REPRESENTATIONS OR WARRANTIES OF MERCHANTABILITY OR FITNESS "
    "FOR ANY PARTICULAR PURPOSE OR THAT THE USE OF THE LICENSED SOFTWARE, DATABASE OR DOCUMENTATION "
    "WILL NOT INFRINGE ANY THIRD PARTY PATENTS, COPYRIGHTS, TRADEMARKS OR OTHER RIGHTS. "
    "The name of Princeton University or Princeton may not be used in advertising or publicity "
    "pertaining to distribution of the software and/or database. Title to copyright in the software, "
    "database and documentation remains with Princeton University."
)
ATTRIBUTION = COPYRIGHT + " " + DISCLAIMER + " Source: https://wordnet.princeton.edu/license-and-commercial-use"
FILES = {"noun": "data.noun", "verb": "data.verb", "adj": "data.adj", "adv": "data.adv"}
POS = {"noun": "noun", "verb": "verb", "adj": "adjective", "adv": "adverb"}

def parse_data_line(line: str, pos: str):
    data, separator, gloss = line.partition("|")
    if not separator:
        return []
    fields = data.split()
    if len(fields) < 5:
        return []
    try:
        word_count = int(fields[3], 16)
    except ValueError:
        return []
    index = 4
    if len(fields) < index + word_count * 2:
        return []
    words = []
    for _ in range(word_count):
        lemma = fields[index].replace("_", " ").strip()
        index += 2  # lemma + lexical id
        if lemma and len(lemma) <= 100:
            words.append(lemma)
    definition = " ".join(gloss.strip().split())
    if not definition:
        return []
    return [(word, POS[pos], definition) for word in words]

def convert(source_dir: Path, output: Path) -> int:
    if not (source_dir / "LICENSE").is_file():
        raise ValueError("The original WordNet LICENSE file is required.")
    grouped: dict[str, dict[str, list[str]]] = {}
    for pos, filename in FILES.items():
        path = source_dir / filename
        if not path.is_file():
            raise ValueError(f"Missing WordNet source file: {filename}")
        with path.open("r", encoding="utf-8", errors="strict") as stream:
            for line in stream:
                if not line or line[0].isspace():
                    continue
                for word, part, gloss in parse_data_line(line, pos):
                    key = word.casefold()
                    senses = grouped.setdefault(key, {"headword": word, "parts": [], "definitions": []})
                    if part not in senses["parts"]:
                        senses["parts"].append(part)
                    if gloss not in senses["definitions"]:
                        senses["definitions"].append(gloss)
    output.parent.mkdir(parents=True, exist_ok=True)
    count = 0
    with output.open("w", encoding="utf-8", newline="\n") as stream:
        for key in sorted(grouped):
            item = grouped[key]
            definition = "\n".join(f"{i}. {sense}" for i, sense in enumerate(item["definitions"], 1))
            if len(definition) > 20_000:
                definition = definition[:19_997].rstrip() + "..."
            record = {
                "headword": item["headword"],
                "pronunciation": "",
                "partOfSpeech": ", ".join(item["parts"]),
                "definition": definition,
                "examples": ""
            }
            stream.write(json.dumps(record, ensure_ascii=False, separators=(",", ":")) + "\n")
            count += 1
    if count == 0:
        raise ValueError("No dictionary entries were parsed from the supplied WordNet files.")
    return count

def package(entries: Path, output: Path, count: int, license_file: Path):
    payload = entries.read_bytes()
    license_notice = license_file.read_text(encoding="utf-8").strip()
    if "WordNet Release 3.0" not in license_notice or "Permission to use, copy, modify and distribute" not in license_notice:
        raise ValueError("The original complete WordNet 3.0 LICENSE notice is required.")
    attribution = license_notice + "\\nSource: https://wordnet.princeton.edu/license-and-commercial-use"
    manifest = {
        "schemaVersion": 1,
        "source": "Princeton WordNet 3.0",
        "license": "WordNet License",
        "attribution": attribution,
        "entryCount": count,
        "entriesSha256": hashlib.sha256(payload).hexdigest()
    }
    output.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as archive:
        archive.writestr("manifest.json", json.dumps(manifest, ensure_ascii=False, indent=2))
        archive.writestr("entries.ndjson", payload)

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--source-dir", type=Path, required=True, help="Extracted WordNet 3.0 dict directory")
    parser.add_argument("--output", type=Path, required=True, help="Output NeaRer ZIP dictionary pack")
    parser.add_argument("--entries-output", type=Path, required=True)
    args = parser.parse_args()
    count = convert(args.source_dir, args.entries_output)
    package(args.entries_output, args.output, count, args.source_dir / "LICENSE")
    print(f"Created {args.output}: {count} unique headwords")

if __name__ == "__main__":
    main()
