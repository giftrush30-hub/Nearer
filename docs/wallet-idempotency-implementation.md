# NeaRer Wallet idempotency and safe-retry implementation contract

Status: implementation specification; no money-moving service is deployed.
Audience: Wallet backend engineers, database engineers and QA.

## The simple rule

One user action must create at most one financial result. If a phone loses connection and sends the same request again, the service must return the first result—not debit or credit again.

The idempotency key is not proof that a user is authorised. Authentication, transaction confirmation, account checks and fraud controls still run.

## Key scope and request fingerprint

For every money-changing operation, the server derives the owner from the authenticated session and scopes the key by:

`(authenticated_owner_id, operation_type, idempotency_key)`

- Accept only opaque keys between 16 and 128 characters. Reject blank, malformed or oversized values.
- Compute SHA-256 on the server from a canonical, versioned representation of the semantic request.
- Include every field that changes the financial meaning: operation type, amount in integer kobo, currency, recipient/account reference, quote or product reference, and any selected fee/term that is contractually fixed.
- Exclude transport-only fields such as retry count, request timestamp, device network state and JSON property order.
- Never accept a client-supplied request hash as authoritative.
- Persist the hash and the operation record under a unique constraint before any external side effect or ledger posting.

## Required replay behaviour

| Existing key | Incoming fingerprint | Required result |
|---|---|---|
| No record | Valid request | Atomically claim key and begin operation |
| Existing record | Same fingerprint | Return the stored canonical operation state/result; never post again |
| Existing record | Different fingerprint | Reject with `IDEMPOTENCY_KEY_REUSED`; do not alter the original |
| Existing record | Same fingerprint, still processing | Return the same operation reference and `PENDING` / `PROCESSING` state |
| Existing record | Previously failed definitively | Return the original failure; a genuinely new user attempt requires a new key after the user reviews it |
| Existing record | Review/reconciliation required | Return the original reference and review state; never create a second operation |

A key collision with a different request is not a harmless duplicate. It is a client bug or potential abuse and must not be silently treated as a retry.

## Atomic processing sequence

1. Authenticate the caller and derive the owner ID from the session.
2. Validate request shape, key length and transaction-authentication proof.
3. Canonicalise the semantic request and calculate the fingerprint on the server.
4. Start a database transaction.
5. Insert the idempotency record using the unique scoped key. If it already exists, read it under the database's concurrency-safe rules:
   - same fingerprint: return its stored operation;
   - different fingerprint: return `IDEMPOTENCY_KEY_REUSED`.
6. For a newly claimed key, re-check account state, quote/product price, recipient, available funds, limits and authorisation inside the transaction.
7. Create the operation and journal draft. Write balanced entries and the final idempotency outcome in the same transaction. For purchases, include purchase allocation and entitlement issuance in that same commit.
8. Validate debits equal credits per currency and value class, validate account ownership and sufficient funds, then post the journal.
9. Commit once. Only after commit may the service return `POSTED`.
10. If the process crashes or the network times out, the client keeps the same key and queries/retries the original operation. The server resumes or returns the stored state; it never creates another journal.

For provider-hosted deposits, the local request claim and pending deposit reference are committed before redirecting the user. A provider webhook is separately deduplicated by provider + event ID, signature-verified and reconciled. The webhook must reference the same deposit; it must not create a second deposit operation.

## Concurrency and crash rules

- The unique database constraint is the final arbiter when two identical requests arrive simultaneously. Application-level "check then insert" without a unique constraint is unsafe.
- Use a serializable transaction or the database's documented equivalent locking/conditional-insert strategy.
- Never hold a database transaction open while waiting for a network call to Paystack or another provider.
- Persist an outbox/work item in the same transaction when asynchronous processing is needed; workers must claim it safely and remain idempotent.
- A crash before commit leaves no posted journal. A crash after commit but before the HTTP response is recovered by replaying the same key.
- Do not delete idempotency records while an operation can still be retried, disputed or reconciled. Retention and archival must be approved and preserve uniqueness for the full risk window.
- Never reuse an idempotency key across owners or operation types.

## API response contract

Every accepted request returns an immutable `operationId`, `operationType`, `state`, `createdAt` and a status URL. A posted operation additionally returns its journal/receipt reference. Replays return the same operation ID and original creation time.

For a different payload under an existing key, return HTTP 409 with code `IDEMPOTENCY_KEY_REUSED`. Do not disclose the original request's sensitive fields.

## Minimum automated test matrix

1. Same owner + same operation + same key + same fingerprint, sequential retry: one operation and one journal.
2. Same request sent concurrently many times: one operation and one journal.
3. Same key but changed amount: 409; original operation unchanged.
4. Same key but changed recipient: 409; original operation unchanged.
5. Same key but changed product/price selection: 409; original operation unchanged.
6. Same key used by a different owner: separate scope; no cross-owner result disclosure.
7. Same key used for a different operation type: separate scope; no cross-operation collision.
8. Timeout after commit before response: retry returns the committed receipt; no second debit.
9. Crash before commit: retry can safely claim/process; no partial journal.
10. Worker retries an outbox item: no duplicate provider instruction or ledger posting.
11. Repeated provider webhook event ID: no second credit.
12. Different provider event IDs for the same deposit: deposit state transition and credit remain single-use.
13. Reuse key after definitive failure: same key returns original failure; new explicit user attempt uses a new key.
14. Existing PENDING or REVIEW_REQUIRED operation: replay returns same reference and state.

## Required audit fields

Store only what is needed: owner ID, operation type, key, request fingerprint, operation ID, state, created/updated timestamps, result reference and safe error code. Never store secrets, PINs, OTPs, raw card/bank credentials or transaction-authentication proofs in the idempotency row.

## Release gate

This specification is not proof of implementation. Before any real funds are accepted, the backend must implement these semantics with database-level uniqueness and concurrency tests, a durable ledger transaction, provider reconciliation, monitoring, backup/restore drills and independent security review. Do not enable a real deposit, transfer, purchase or payout route merely because the Android model or this document passes tests.
