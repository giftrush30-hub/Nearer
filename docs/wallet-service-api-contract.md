# NeaRer Wallet service API contract

Status: proposed API contract for implementation; no API is deployed.
Audience: Android app, Wallet service and approved financial partner.
All monetary amounts are integer NGN kobo. The server is authoritative.

## Beginner explanation

The Android app asks the Wallet service to do something. The service checks the user, checks the rules, records the transaction once, and returns a receipt. The app displays that result. The app never decides that money exists or that a payment succeeded.

If the service cannot be reached, the app says "Not connected — nothing has been sent yet" or "Checking transfer status". It must not guess.

## Shared rules

- HTTPS only.
- Authenticated user session; NeaRer ID is an address/identifier, never a password.
- Require fresh transaction authentication for deposits, transfers, purchases and payout administration.
- Every money-changing request has an idempotency key. Retrying the same action uses the same key and returns the original result.
- The server scopes the key to authenticated owner + operation type, calculates a canonical request fingerprint itself, and rejects reuse with a different financial payload using `IDEMPOTENCY_KEY_REUSED` (HTTP 409). Same-key/same-payload concurrent retries return the one original operation; they never create a second journal.
- Claiming the idempotency key, posting the journal and persisting the canonical operation outcome must be concurrency-safe and atomic. For asynchronous work, commit a durable outbox item with the claim; workers must also be idempotent.
- Server obtains the owner ID from the authenticated session; never trust an owner ID supplied by the Android client.
- Server looks up price, product availability, limits, fees, recipient and account status itself.
- Reject client-supplied balance, fee, currency conversion, entitlement status or creator-earnings totals as authoritative inputs.
- Responses include a stable operation reference, state and server timestamp.
- Never log secrets, full bank/card data, PINs, OTPs, access tokens or raw sensitive identity data.
- Unknown timeout is not failure or success. Query the original operation reference.

## Common response states

- `PENDING`: accepted but not final; show "We're checking".
- `POSTED`: authoritative ledger has committed the operation.
- `FAILED`: operation definitively failed and no debit/credit was posted.
- `REVIEW_REQUIRED`: manual or partner reconciliation is needed; do not retry with a new key.
- `REVERSED` / `REFUNDED`: a compensating transaction was posted and the receipt links to the original.

## Proposed endpoints

### Wallet overview

`GET /v1/wallet/me`

Returns available balance, currency, last ledger update and capability flags. A balance is a server projection from the approved ledger, not a local calculation. If the ledger is unavailable, return a service-unavailable error; do not serve a stale balance as current spendable money.

### Deposit

`POST /v1/deposits`

Request fields: amountMinor, currency=NGN, idempotencyKey, returnRoute.
Server validates minimum/maximum limits and the approved deposit method, creates a pending deposit and returns a provider-hosted checkout reference/URL. Do not return a secret key.

`GET /v1/deposits/{depositId}`

Returns PENDING until signed provider notification, independent provider verification and reconciliation permit a single ledger credit. Repeated webhooks and retries must not credit twice.

### Recipient lookup and transfer

`GET /v1/recipients/{neaRerId}`

Returns only the minimal confirmation display needed for the sender to verify the recipient. It does not authenticate the recipient or reveal private account data.

`POST /v1/transfers/quotes`

Request: recipient ID and amountMinor. Server calculates any applicable fee and returns an expiring quote. A quote is not a transfer.

`POST /v1/transfers`

Request: quoteId, transactionAuthenticationProof, idempotencyKey, optional note. Server revalidates quote, sender/recipient status, funds, limits and fraud rules; then atomically debits sender and credits recipient in one balanced journal. No Paystack request is made for this internal operation. Only POSTED returns a successful receipt.

`GET /v1/transfers/{transferId}`

Returns the canonical status of the original transfer. The client uses this after a timeout instead of creating a new transfer.

### Department catalogue and purchases

`GET /v1/catalog?department=STUDIO`

Returns server-owned product IDs, names, prices, duration, renewal terms and availability. Do not trust prices bundled in the app for charging.

`POST /v1/purchases`

Request: productId, idempotencyKey, transactionAuthenticationProof. Server re-fetches the active price, validates wallet funds and subscription state, posts the debit and revenue allocations atomically, then issues the entitlement. For a one-time item, entitlement has no expiry unless product terms say otherwise. For monthly access, return exact start/end and renewal/cancellation terms. Do not renew without the consent/mandate required by applicable rules.

`GET /v1/entitlements`

Returns active, expired, refunded and revoked entitlements with server timestamps. Departments unlock features only from this server-issued result, with a safe offline cache policy that never extends an expired subscription.

`POST /v1/purchases/{purchaseId}/refund-requests`

Creates a refund request. Refund approval and any external refund movement follow published terms, partner requirements and applicable law. A refund uses a compensating journal; never edit the original posted entries.

### Creator earnings and payout

`GET /v1/creator/earnings?period=YYYY-MM`

Returns gross platform sales, refunds/reversals, processing fees, taxes, third-party shares, net eligible earnings and pending/available states. It explicitly excludes customer deposits and P2P transfers.

`GET /v1/creator/payouts`

Returns payout history and status. The creator's bank details are never returned in full.

`POST /v1/creator/payouts`

Disabled until an approved payout partner, legal entity, beneficiary verification, compliance process and production service are in place. Request includes amount, idempotency key and fresh administrator authentication. It cannot withdraw customer wallet liabilities.

## Stable error codes

| Code | Simple user message | Behaviour |
|---|---|---|
| `INSUFFICIENT_FUNDS` | You don't have enough money for this. | No journal posted |
| `RECIPIENT_NOT_FOUND` | Check the NeaRer ID and try again. | No journal posted |
| `RECIPIENT_UNAVAILABLE` | This account cannot receive a transfer right now. | No journal posted |
| `QUOTE_EXPIRED` | The transfer details expired. Review them again. | Request a new quote |
| `LIMIT_REACHED` | This amount is above your current limit. | Explain allowed amount without revealing fraud rules |
| `DUPLICATE_REQUEST` | We're checking your earlier request. | Return original operation; do not post again |
| `IDEMPOTENCY_KEY_REUSED` | This request changed. Review it and try again. | HTTP 409; different payload under an existing scoped key; never change or repeat the original operation |
| `SERVICE_UNAVAILABLE` | Wallet is temporarily unavailable. Your money has not been confirmed as sent. | Keep operation reference; retry/query safely |
| `PENDING_RECONCILIATION` | We're checking this payment. Don't pay again yet. | Keep pending and reconcile |
| `REVIEW_REQUIRED` | We need to check this transaction. | Support case; no blind retry |
| `AUTHENTICATION_REQUIRED` | Confirm it's really you to continue. | Re-authenticate |

## Security and operational controls

- Access/refresh tokens are short-lived/rotated according to the selected identity design; revoke sessions on lost-device reports.
- Transaction authentication proof is single-use, scoped to amount + recipient + operation and expires quickly.
- Rate-limit login, recipient lookup, quotes, transfers, deposits, purchase attempts and recovery.
- Use risk-based limits and KYC/KYB/AML controls required by the approved programme.
- Provider webhook signature verification and event deduplication happen server-side.
- Database transaction must include journal, idempotency outcome, purchase allocation and entitlement grant as appropriate.
- Idempotency keys must have a database-enforced unique scope `(owner_id, operation_type, idempotency_key)` and server-calculated canonical request fingerprint. A same-key/different-fingerprint request is a conflict, not a duplicate retry. See `docs/wallet-idempotency-implementation.md` for concurrency, crash-recovery and test requirements.
- Journal balance must be checked per currency and value class before posting.
- Posted journals and entries are immutable. Refunds/reversals create compensating journals.
- Reconciliation compares internal ledger, provider events, settlement statements and payout references.
- Monitor service health, quota, latency, failed/pending operations, reconciliation drift and backup restoration.
- Support staff access is role-based, audited and never permits editing balances directly.

## Offline and failure behaviour

- App may save a local unsent transfer draft.
- It may not queue an executable spend instruction that silently runs later without a fresh user confirmation.
- No offline transfer is final and no offline device can mint spendable money.
- If a request times out after submission, preserve its idempotency key and query the original operation.
- Wallet may show read-only cached history marked "Last updated" but never present it as a live spendable balance.
- Other NeaRer departments continue to work offline even when Wallet is unavailable.

## Deployment gate

This API contract must not be deployed against real funds until the legal/partner structure, local data requirements, hosting, secrets, backups, monitoring, KYC/AML, support, incident response and independent security review are approved. A free hobby-tier host is not an acceptable sole production dependency for customer funds.
