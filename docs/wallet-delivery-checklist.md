# NeaRer Wallet delivery checklist

Updated: 3 December 2026
Current workstream: `wallet/product-commerce-creator-earnings`
Pull request: https://github.com/giftrush30-hub/Nearer/pull/457

## Already on main

- Currency-safe integer-kobo money model and balanced-journal validation foundation.
- Local Wallet workspace with encrypted local drafts and saved payment requests.
- Conservative value-class policy separating real money, promotional credit, loyalty points, game rewards and department credits.
- Transfer intent validation and shared department purchase-intent contract.
- Authenticated, bounded nearby payment-request message envelope from PR #447. It validates authenticated sender identity, target recipient, expiry and explicit payer review. It is a request message, not a payment command.

## Added in the current Wallet workstream (not yet merged)

- One-time and monthly premium-offer catalogue model.
- Stable purchase request identity and server-issued entitlement projection.
- Accounting projections for deposits, internal transfers and purchase proceeds.
- Creator earnings calculation that excludes customer deposits and P2P transfers.
- Tests for accounting allocation, purchase identity, entitlement expiry, duplicate references and transfer fee posting.
- Reference SQLite schema for accounts, idempotency, journals, entries, provider events, purchases, entitlements, creator earnings and payout requests.
- Provider/regulatory research note.
- Beginner-friendly product/delivery specification.
- Service API contract and simple failure/offline states.

## Not implemented or not enabled

- No authoritative hosted ledger service.
- No user authentication/session service for financial commands.
- No provider-hosted Paystack deposit adapter or signed webhook endpoint.
- No live deposit, internal P2P transfer, purchase debit, subscription renewal or creator bank payout.
- No KYC/KYB, AML/CFT, sanctions screening, fraud operations, dispute operations or licensed partner agreement.
- No production data hosting, backups, monitoring, incident response or disaster recovery.
- No live catalogue prices or final commission/creator-revenue policy.
- No bank settlement arrangement for creator earnings.
- No department is allowed to unlock a real paid feature from a local-only flag.

## Acceptance checklist before merge of PR #457

- [ ] Exact-head Android JVM and manifest validation passes.
- [ ] Wallet premium purchase tests pass.
- [ ] Wallet commerce accounting tests pass.
- [ ] Existing Wallet, Library and Studio tests remain green.
- [ ] SQL reference schema is syntax-checked and migration-reviewed.
- [ ] Review confirms no live provider key, endpoint or fake financial capability was introduced.
- [ ] PR review has no unresolved comments.
- [ ] Merge only after the above is complete.

## Acceptance checklist before live-money pilot

- [ ] Written Nigerian legal advice on the exact stored-value / closed-loop model.
- [ ] Written approval and contract from the appropriately licensed financial partner.
- [ ] Paystack written confirmation for the proposed deposit use case, or a selected approved provider.
- [ ] Clear custody/safeguarding and reconciliation ownership.
- [ ] KYC/KYB, AML/CFT, sanctions and transaction monitoring as required.
- [ ] Production hosting meets local data requirements, commercial terms and reliability needs.
- [ ] Independent security assessment and penetration test.
- [ ] Backups, restore test, incident response, customer support and dispute/refund procedures.
- [ ] Load, idempotency, concurrency, webhook replay, timeout and reconciliation tests.
- [ ] Creator revenue and payout accounting independently reviewed.
- [ ] Explicit zero-budget verification. If safe production hosting cannot be genuinely free, do not enable real funds without the owner's prior approval of a budget.

## User-facing promise

Keep the normal flow simple:
- **Add money** — deposit only through an approved provider.
- **Send to a NeaRer** — internal transfer after the authorised ledger confirms.
- **Buy inside NeaRer** — one central purchase flow.
- **My earnings** — creator revenue only, never customer deposits.
- **Help** — clear pending, failed, refunded and support states.

When Wallet is unavailable, other NeaRer departments continue to work. The app must never claim a transfer or purchase succeeded before the authoritative service confirms it.
