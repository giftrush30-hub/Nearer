# NeaRer offline dictionary pack v1

This format is separate from NeaRer Word lexicon/alignment archives. It installs general-purpose dictionary definitions into the local Library dictionary. No network request is made by the app.

## ZIP layout

The archive must contain exactly two root files:

- `manifest.json`
- `entries.ndjson`

Nested paths, directory entries, duplicate names and additional files are rejected. The importer never extracts files to disk.

## Manifest

```json
{
  "schemaVersion": 1,
  "source": "Dictionary publisher or dataset name",
  "license": "Exact licence identifier and version",
  "attribution": "Required attribution and copyright notice",
  "entryCount": 1,
  "entriesSha256": "SHA-256 of the exact entries.ndjson bytes"
}
```

Source, licence and attribution must be non-empty. The importer limits manifest size to 64 KiB, each record to 256 KiB, total expanded archive data to 64 MiB and entries to 200,000.

## NDJSON entry

One JSON object per line, UTF-8 encoded:

```json
{"headword":"reliable","pronunciation":"/rɪˈlaɪ.ə.bəl/","partOfSpeech":"adjective","definition":"Able to be trusted.","examples":"A reliable source."}
```

Required fields: `headword` and `definition`. Optional fields: `pronunciation`, `partOfSpeech`, `examples`. The database enforces bounded fields and stores pack-level provenance against each installed entry. The checksum is verified over the original unmodified bytes, not a re-serialized or normalized representation.

## Release requirements

- Only distribute datasets whose licence explicitly permits the intended redistribution and offline installation.
- Keep source, licence, attribution and required notices with the pack.
- A checksum proves integrity, not publisher identity or legal permission.
- Do not scrape or bundle commercial dictionaries without written permission.
- Test the pack against the app importer and inspect sample entries before publishing.
