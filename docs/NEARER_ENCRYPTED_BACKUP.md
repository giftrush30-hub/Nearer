# NeaRer encrypted backup

## Security model

NeaRer backup archives use a recovery password known only to the user. The archive is encrypted on-device with AES-256-GCM. A fresh 16-byte random salt and 12-byte random nonce are generated for every archive; the key is derived with PBKDF2-HMAC-SHA256 (310,000 iterations). The header is authenticated as AES-GCM additional data.

The format is portable across phones and does not rely on the non-exportable Android Keystore key used by LocalDataCipher. The server cannot decrypt an archive and must never receive the recovery password.

## Implemented scope

- `EncryptedBackupArchive` provides the bounded, versioned cryptographic envelope.
- `NeaRerChatBackup` exports the app's existing local chat-history snapshot and restores it after full decryption and validation.
- Restore stages the imported messages before touching preferences, rejects malformed/duplicate message IDs, enforces the existing 500-message limit, and preserves current local messages. Current local message content wins when an ID exists in both snapshots.
- Only the `nearer_local/messages` value is exported. Access/refresh tokens, device keys, permissions, contact data, and unrelated preferences are excluded.

This is currently a **chat-history backup foundation**, not a complete NeaRer device backup. It does not yet include group/community history, media attachments, people directory, app settings, or any other department data.

## Still required before users can use it

1. Add a clear Backup & Restore screen with password confirmation and an honest warning that a lost recovery password cannot be recovered.
2. Add Android Storage Access Framework document creation/open flows. Do not request broad storage permission for this.
3. Show progress and clear success/failure states; never log archive bytes or recovery passwords.
4. Keep current data unchanged on wrong password, malformed archive, unsupported version, or failed write.
5. Test export/import across two physical Android devices and verify media/attachment limitations are explained.
6. Treat online account sync as a separate feature; a local archive does not imply cloud synchronisation.

## Recovery warning

If the user loses the recovery password, NeaRer cannot recover the archive. The app must explain this before creating the first backup and encourage storing the password separately from the backup file.
