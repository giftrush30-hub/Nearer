# HyperTransfer recovery design

## Current implementation boundary

The LAN stream adapter in PR #291 is intentionally bounded and authenticated, but it is not crash-resumable yet.

- Android stages incoming bytes in a temporary file. Its current receiver closes by deleting the partial file.
- iOS stages incoming bytes in a temporary file. Its current coordinator cancels and removes receivers when the peer disconnects or the coordinator closes.
- Both implementations acknowledge durable checkpoints during a live session, but neither persists enough receiver state to restore the transfer after process death.
- The shared NRRS proposal/decision wire codec exists in the iOS compatibility foundation and has cross-platform golden-vector coverage. It is not yet connected to the stream adapter's sender/receiver lifecycle.

Do not describe the current adapter as supporting pause/resume after app termination.

## Recovery contract

Implement recovery as a separate, reviewed layer around the existing stream protocol. Keep the current live-transfer behavior unchanged until recovery tests pass on both platforms.

1. **Persist only durable checkpoints.** After each 4 MiB boundary, flush file data, then atomically write a small app-private checkpoint record. The record must include protocol version, transfer ID, item ID, safe relative destination path, expected size, expected whole-file SHA-256, source modification fingerprint when available, committed byte offset, and SHA-256 of the committed prefix.
2. **Checkpoint ordering matters.** Never persist an offset before the corresponding staged bytes are synced. If a crash occurs between syncing bytes and saving metadata, resume from the older checkpoint and safely truncate the staging file to that offset.
3. **Validate every resume proposal.** Require the same authenticated, user-approved peer; matching transfer/item identity, path, size and source fingerprint; an offset aligned to the agreed 4 MiB checkpoint granularity; and a valid prefix digest. Do not trust a peer-provided path or offset.
4. **Verify the receiver's local prefix.** Recompute the staged file's prefix SHA-256 up to the committed offset before accepting resume. Reject missing, short, oversized, mismatched, or unsafe staging files. Never append to bytes beyond the committed offset.
5. **Verify the sender's source.** Recheck size and source fingerprint, hash the source prefix through the accepted offset, and compare it with the receiver's proposal. If the source changed, restart from zero or ask the user to select the file again; never silently continue with a different file.
6. **Require a fresh approval after reconnection.** A reconnect is not consent. Show the transfer identity, filename, size and peer again when trust/session context has changed, and do not send file bytes until the receiver accepts and the resume decision is authenticated.
7. **Finalize exactly as today.** Stream bounded chunks, checkpoint only after sync, verify the full SHA-256, and atomically move the completed file into its destination. Remove checkpoint metadata only after finalization is durable.
8. **Expire and clean up safely.** Apply bounded retention and storage quotas to abandoned partial transfers. Clean up expired records and their staging files together; do not delete an active transfer's checkpoint during a transient disconnect.

## Required tests before enabling recovery

- Crash simulation before sync, after sync but before checkpoint metadata, and after checkpoint metadata.
- Restart with a valid checkpoint and continue from the accepted offset.
- Truncate extra uncommitted bytes after a simulated crash.
- Reject corrupt prefix digest, mismatched transfer/item ID, changed source, changed size, invalid path, non-boundary offset, missing staging file, and undersized staging file.
- Reject unauthenticated peer and prove that no payload bytes are sent before fresh user approval.
- Complete resumed transfer and verify whole-file digest and atomic finalization.
- Run the same cross-platform golden vectors and equivalent scenarios in Kotlin/JVM and Swift tests.
- Exercise Android↔Android, iPhone↔iPhone and Android↔iPhone on physical devices before enabling recovery in the production transfer UI.

## Integration guardrails

- Keep the LAN adapter isolated from the production Nearby Connections path until device tests pass.
- Do not edit the parallel iPhone messaging/handshake owner files as part of transfer recovery.
- Do not change the existing Android production transfer path as part of this isolated work.
- Keep Android and iOS wire formats byte-for-byte compatible; add shared golden vectors for every new record.
- Do not claim throughput, background reliability, or process-death recovery until measured and tested.
