# NeaRer Wallet — Ecosystem spending and peer-transfer contract

Status: implementation contract / local domain groundwork only
Date: 2026-12-03
Branch: wallet/ecosystem-and-peer-transfer-foundation

## Product decision

NeaRer Wallet is for value used inside NeaRer. It is not a bank account and does not offer cash withdrawal to an external bank account. Users may eventually transfer eligible real-money value from their NeaRer Wallet to another verified NeaRer Wallet. This is an internal person-to-person transfer, not a bank payout.

This does not mean deposited money can automatically be made non-refundable or that internal transfers are outside financial regulation. Refunds, reversals, complaints, safeguarding, KYC/AML, sanctions screening, limits, monitoring and licensing/partner responsibilities must follow the approved Nigerian operating model. Do not enable deposits or transfers until the licensed operating partner and Nigerian counsel approve the exact flow in writing.

## Simple user experience

### Wallet home
- Available balance from the authorised service; show last-updated time when cached.
- Add money.
- Send to a NeaRer.
- Activity.
- Help and safety.

Use plain language. Do not show ordinary users technical terms such as ledger, webhook, settlement or idempotency.

### Add money
1. User chooses bank transfer or card.
2. NeaRer creates a funding intent through its authorised server.
3. Paystack-hosted or Paystack-approved payment experience collects payment.
4. NeaRer server verifies the signed provider event and reconciles the payment.
5. Only then does the authorised ledger credit the account.
6. App displays success only after it receives the authoritative posted result.

No secret key in Android. No screenshot-based credit. A live Paystack dashboard account does not by itself prove Dedicated Virtual Accounts or this closed-loop wallet use case is enabled and approved.

### Send to another NeaRer
1. User enters or scans the recipient NeaRer ID.
2. Server resolves the ID to a verified Wallet recipient and returns a safe display name or masked identity for confirmation.
3. User enters amount and optional short note.
4. Confirmation screen clearly shows recipient, amount, fee and total debit.
5. User confirms with fresh account authentication.
6. Authorised service atomically checks available funds, account status, limits, risk and recipient eligibility; then debits sender and credits recipient in one balanced, idempotent transaction.
7. Both users receive a receipt and activity entry. Duplicate taps or replayed requests must not duplicate a transfer.

A NeaRer ID is a discovery/lookup value only. It is not a password, proof of ownership, transfer authorisation or substitute for KYC/account authentication. Never reveal recipient account details.

### Restrictions and safeguards
- No external bank withdrawal or external bank-account payout in this product model.
- No transfer to unverified, blocked, closed or restricted accounts.
- No self-transfer to the same wallet.
- No cross-currency transfer in the first NGN release.
- Show fees before confirmation; never silently change amount or recipient.
- Transfers cannot be queued for automatic execution while offline.
- Pending or unknown outcomes must be checked with the server; never invite a blind retry.
- Refunds, reversals and legally required remediation remain supported.
- Do not promise that all deposits are non-refundable if law or provider rules require otherwise.

## Shared integration contract for NeaRer departments

Departments must never directly read or mutate a wallet balance. They create an order/payment request using a common contract; the authorised Wallet service validates the order and posts payment. Each department remains usable when Wallet/payment services are unavailable.

| Department | Wallet connection | Required order/receipt context |
| --- | --- | --- |
| Messaging | Optional paid digital items/services only; ordinary messages stay free unless deliberately priced | item, department, amount, currency, order ID |
| Share | Optional paid transfer/storage/service tier; ordinary nearby file sharing stays free | service, size/tier, amount, order ID |
| Studio | Paid export packs, premium tools or assets only if introduced | feature/asset, export/order ID |
| Library | Paid licensed books/content only after rights and price approval | content ID, publisher/rights owner, order ID |
| Movies | Paid licensed rental/access only after rights and settlement approval | movie/content ID, licence window, order ID |
| Business Center | Approved business purchases require a separate merchant/settlement model | merchant ID, order ID, commission/tax breakdown |
| Community | Optional paid events/services only; no forced payment for ordinary access | event/service ID, organiser, order ID |
| Games | Non-cash game points remain separate; no betting, staking or cash prizes in this contract | game/order ID, explicit non-cash asset type |
| Academy | Paid courses/materials only when rights and price are approved | course/material ID, instructor/publisher, order ID |
| Directory and free areas | No Wallet dependency for browsing or discovery | none |

This table defines future integration seams, not a claim that these departments currently sell paid services or are connected to a live Wallet.

## Technical rules
- Amounts are integer minor units (NGN kobo); never use floating-point money.
- Server owns balances and account identity. Public IDs are not credentials.
- Use immutable double-entry journals, idempotency keys, atomic sender-debit/recipient-credit and compensating reversal journals.
- Authenticate provider webhooks, deduplicate events and reconcile settlement.
- Bind recipient, amount, fee, currency and confirmation to one immutable transfer intent.
- Keep provider secrets, account credentials and authoritative ledger off-device.
- Do not store BVN/NIN, PINs, OTPs, card data or full bank details in the local Wallet database.
- Offline mode is read-only for authoritative balance/history; unsent drafts are visibly marked Not sent.
- Nigerian payment transaction data localisation and privacy obligations must cover hosting, backups, support and audit design.

## Current code in this branch
- Existing Wallet UI and local draft database are development-only and do not create spendable balances.
- Added pure Kotlin WalletInternalTransferIntent validation for NGN-only terms, positive amount, matching fee currency, bounded note/recipient ID and rejection of self-transfer.
- Added local presentation states that deliberately contain no SUCCEEDED state.
- Added JVM tests for total debit, invalid values, self-transfer, currency mismatch and absence of client-side settlement states.
- No Paystack API call, backend, provider webhook, production ledger, KYC flow or live transfer has been implemented. No live financial feature is enabled.
