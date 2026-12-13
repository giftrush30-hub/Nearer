# NeaRer encrypted backup foundation

## Security decision

NeaRer backup archives use a recovery password known only to the user. The archive is encrypted on the device with AES-256-GCM. A 16-byte random salt and 12-byte random nonce are generated for every archive; the encryption key is derived with PBKDF2-HMAC-SHA256 (310,000 iterations). The header is authenticated as AES-GCM additional data.

The format is portable across phones and does not rely on the non-exportable Android Keystore key used by LocalDataCipher. The NeaRer server cannot decrypt an archive and must never receive the recovery password.

## Current scope

`EncryptedBackupArchive` is the tested cryptographic envelope only. It accepts a bounded opaque payload and returns a portable encrypted byte array. It does not yet read or write app data, create a file through Android's Storage Access Framework, upload to a server, or expose a backup/restore screen.

This separation is intentional: restore must validate the complete decrypted payload and stage it before replacing any existing local data. A wrong password, damaged archive, unsupported version, insufficient storage, or interrupted import must leave the current account and chat history untouched.

## Import/export requirements for the next integration step

1. Snapshot the intended portable data on-device (profile identity, conversations/messages, people directory and explicitly selected app settings).
2. Exclude Android Keystore ciphertext, active access/refresh tokens, permissions, transient connection state, and device-specific file paths.
3. Include a schema version and stable IDs in the plaintext payload before encryption.
4. Export through Android's Storage Access Framework; never log archive bytes or recovery passwords.
5. On import, decrypt and validate the entire archive, enforce schema and size limits, stage the data, then atomically commit. Never merge untrusted archive fields directly into live state.
6. Preserve existing local data until the user confirms a successful restore. Never silently overwrite newer local messages.
7. Offer an optional encrypted transfer directly between devices later; server sync is a separate feature and must not be implied by this local archive.

## User recovery warning

If the user loses the recovery password, NeaRer cannot recover the archive. The app must clearly explain this before creating the first backup and encourage storing the password separately from the backup file.
