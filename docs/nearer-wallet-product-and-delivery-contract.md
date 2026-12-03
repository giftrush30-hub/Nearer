# NeaRer Wallet — product, commerce and creator-earnings contract

Status: agreed product specification and implementation roadmap; no live-money capability is enabled.
Date: 2026-12-03
Implementation branch: `wallet/product-commerce-creator-earnings`
Distribution decision: direct APK first; Google Play is not part of the initial release plan.

## 1. Product promise

NeaRer Wallet is the shared NeaRer-only spending system. Paystack (or another approved deposit provider) is used to bring funds into the authorised NeaRer wallet arrangement. After funds are properly credited, ordinary NeaRer-to-NeaRer transfers and eligible purchases inside NeaRer are internal ledger operations; they do not create a new Paystack charge or API payment for every action.

This is a target architecture, not a claim that internal stored value, custody or transfers are already legally authorised or operational. A payment gateway account alone does not authorise NeaRer to issue stored value or operate a wallet. Obtain written provider approval and Nigerian legal/regulatory review of the exact model before live customer funds are accepted.

## 2. Agreed product decisions

- Direct APK distribution first. Google Play submission is deferred, not silently supported by this release.
- Zero-budget constraint: do not select a paid host, database, domain, plan, add-on or auto-upgrade. Do not add a payment method or incur a charge without the owner's explicit approval.
- Cloudflare Workers + D1 may be evaluated for free development/sandbox experiments only. A hobby/free tier is not accepted as the sole production financial ledger or a promise of uninterrupted live transfers.
- Keep the rest of NeaRer offline-first. Wallet network failure must not prevent Messaging, Share, Studio, Library or other offline features from opening and working.
- Paystack is a deposit gateway only in the intended user experience. Do not call Paystack for each internal transfer or each internal NeaRer feature purchase.
- User deposits are customer funds, not creator revenue. Unspent customer balances must never be counted as NeaRer income.
- No ordinary user bank cash-out is included in the agreed initial wallet product. This does not remove legally required refunds, reversals or remediation.
- Creator/business revenue is tracked separately from customer wallet balances and can be paid to the creator's verified Nigerian bank account only through an approved settlement/payout arrangement.
- Basic Wallet use and ordinary NeaRer-to-NeaRer transfers should be free as the initial pricing policy, subject to approved legal/provider terms and sustainable risk controls.
- One shared purchase and entitlement system serves all departments.
- Support free features, one-time purchases and monthly subscriptions. Prices are catalogue data, not hard-coded assumptions.
- No feature may be unlocked from a client-only success flag, screenshot, redirect or locally fabricated receipt.
- No live deposit, transfer, purchase, creator payout or spendable balance is enabled by this document or the local Android code.

## 3. Distribution and purchase route

Initial release is direct APK distribution. The app should clearly identify the official download source, publish signed APKs, provide SHA-256 checksums and release notes, and support safe update verification. Users may need to approve installation from the chosen source in Android settings. Google Play Billing is not part of the initial direct-APK route. If Google Play is reconsidered later, review the then-current Play payments, financial-features, data-safety and account-deletion rules before enabling or advertising any purchase route in that build.

For the initial direct APK model:
1. User deposits through the approved provider-hosted flow.
2. The authorised server verifies provider status/webhook and reconciliation before crediting the authorised ledger.
3. An internal transfer or eligible purchase is posted by NeaRer's own authorised ledger.
4. A server-issued transaction result/receipt is returned to the app.
5. Entitlements are issued only after the purchase debit is posted successfully.

If a payment partner or regulator requires a different customer-funds flow, the implementation must follow the approved model rather than this aspirational design.

## 4. Wallet user experience

Keep language simple. The main screen should offer:
- Available balance and last-updated time.
- Add money.
- Send to a NeaRer.
- Buy inside NeaRer.
- Activity/history.
- Help and safety.

### Deposit
1. Select Add Money and enter amount.
2. See fees and total before continuing.
3. Complete payment in the approved hosted/tokenised provider experience.
4. Wait for NeaRer server verification and reconciliation.
5. Show success only after the authoritative ledger confirms the credit.
6. If the provider response is uncertain, show Pending/Checking—not Failed or Success—and resolve by querying/reconciling before retry.

No screenshots as proof. No Paystack secret key in Android, GitHub, app resources, build logs or chat.

### NeaRer-to-NeaRer transfer
1. Enter recipient NeaRer ID.
2. Server resolves the ID and returns a safe recipient confirmation.
3. Enter amount and optional note.
4. Show recipient, amount, fee and total debit.
5. Require fresh authentication and explicit confirmation.
6. The trusted ledger checks available funds, recipient status, limits, risk and idempotency, then posts sender debit and recipient credit atomically.
7. Both users receive server-confirmed receipts and history entries.

The transfer does not need Paystack for each send. It does require an authorised, reliable ledger service. A timeout is an unknown result; the client checks the same operation ID rather than creating a new payment. Transfers cannot be completed offline. Offline mode can save an unsent draft only; it must not promise or spend funds.

### Purchases inside NeaRer
A single central NeaRer Payments/Purchase service serves every department. Departments create purchase orders; they never read or mutate wallet balances directly.

Supported purchase types:
- Free: no debit; feature remains available.
- One-time: a successful posted debit grants a durable entitlement.
- Monthly: a successful posted debit grants access until the server-issued expiry; renewal and cancellation rules are shown clearly before purchase.

Purchase flow:
1. User chooses a clearly labelled feature and sees price, duration and renewal terms.
2. User confirms the purchase.
3. Server validates catalogue price, owner, eligibility, available funds, idempotency and entitlement rules.
4. Ledger posts a balanced debit and the corresponding merchant/platform revenue allocation in the same controlled transaction or approved settlement process.
5. Server issues a purchase receipt and entitlement.
6. Department unlocks only from the verified entitlement.
7. Refund/reversal or subscription expiry updates entitlement according to the published terms and applicable law.

No forced subscription. Prefer one-time options where technically and commercially appropriate. Essential messaging, ordinary nearby file sharing and basic access must not be paywalled by surprise.

## 5. Department purchase coverage

| Department | Possible optional paid items | Guardrail |
| --- | --- | --- |
| Studio / Movie Editor | Premium effects, transitions, advanced editing tools, optional export packs | Basic editing remains useful for free; do not charge for a feature before it exists and passes QA |
| Graphics Studio | Templates, premium fonts/assets, advanced tools | Respect font/asset licences |
| Library | Paid books/content | Rights, territory and publisher settlement must be verified |
| Movies | Rentals or access to licensed titles | Rights window, territory, DRM/streaming and distributor split must be explicit |
| Games | Optional cosmetic/content unlocks | No betting, staking or cash-prize mechanics in this scope |
| Business Center | Advanced business tools and promoted placement | Separate merchant settlement, tax and advertising disclosure |
| Community | Optional paid events/services | Basic community participation remains available |
| Academy | Paid courses/materials | Instructor/publisher rights and revenue split |
| Messaging / Share | Only genuinely optional paid extras if later approved | Core messaging and nearby file transfer remain free |

The table is a roadmap, not a claim that these paid catalogues or integrations already exist.

## 6. Creator earnings and bank payout

Maintain separate accounting for:
1. Customer funds/liabilities (unspent wallet balances).
2. Gross sale value.
3. Refunds, reversals, chargebacks and applicable taxes.
4. Provider/payment fees.
5. Publisher, instructor, merchant or other rights-holder shares.
6. NeaRer platform revenue.
7. Creator earnings payable to the legal entity/creator.

Only NeaRer's contractually earned share is creator revenue. Do not treat every wallet deposit, the full sale price of third-party content, or pending customer funds as creator earnings.

Creator dashboard should show:
- Gross purchases by department and period.
- Refunds/reversals.
- Provider fees and taxes.
- Third-party seller/publisher shares.
- NeaRer's net revenue.
- Pending vs available creator earnings.
- Payout history and bank settlement references.

Bank payout is a separate external movement. It must use a bank or payment partner whose contract and licence scope expressly permit the arrangement, with verified business/beneficiary details, approval controls, reconciliation, tax records and audit trail. The normal Paystack deposit integration must not be assumed to provide arbitrary payouts from NeaRer's internal ledger. No payout is made from customer wallet liabilities. Do not add a bank-payout button until this route is approved and implemented.

## 7. Ledger and backend invariants

- Server is authoritative for identity, balances, limits, catalogue, purchases, entitlements and creator earnings.
- Use NGN integer kobo; never floating-point money.
- Double-entry journals balance per currency and value class.
- Posted entries are immutable; corrections use compensating journals.
- Use stable idempotency keys scoped to owner and operation; same retry returns the same outcome.
- Debit/credit transfer postings are atomic.
- Purchase debit, platform allocation and entitlement grant are linked by stable purchase/order references.
- Provider webhooks are signature-verified, replay-protected where supported and deduplicated.
- Provider status is independently queried/reconciled; redirects and client callbacks are not proof.
- Unknown timeouts remain pending/review-required until reconciled.
- Audit events are append-only; logs redact personal and financial secrets.
- Separate REAL_MONEY, PROMOTIONAL_CREDIT, LOYALTY_POINTS, GAME_REWARD and DEPARTMENT_CREDIT ledgers. No implicit conversion.
- Customer support, dispute, complaint, refund, reversal and incident response are designed before launch.

## 8. Reliability, offline behaviour and zero-budget constraint

The financial ledger is a critical dependency and cannot be hosted solely on a hobby-tier free service with no reliability commitment. Free development services can be used for isolated sandbox experiments only. Before live operation, verify:
- Production commercial-use terms.
- Availability/reliability commitments and service limits.
- Data residency/localisation and backup/restore requirements.
- Security controls, access audit, secret storage and incident response.
- Capacity limits and what happens at quota exhaustion.
- Cost is genuinely zero for the approved operating volume, with no card requirement, automatic paid upgrade or hidden overage.

If no suitable zero-cost production service exists, keep real-money functions disabled rather than pretending a free hobby service can guarantee continuous access. Preserve local Wallet screens, drafts, educational demos and all non-financial app features.

## 9. Legal, provider and launch gates

Before live funds:
- Obtain Nigerian legal/compliance advice on stored value, wallet issuance, transfers, marketplace collections, digital goods, creator settlement, consumer protection, data protection and tax.
- Confirm the exact licensed financial partner and the contracting entity responsible for each regulated activity.
- Obtain written Paystack approval for the precise deposit use case and confirm the merchant account capabilities.
- Confirm safeguarding, settlement ownership, reconciliation and insolvency treatment.
- Implement KYC/KYB, AML/CFT, sanctions screening, fraud/transaction monitoring, limits and suspicious activity escalation as required by the approved model.
- Implement refunds, disputes, complaints, account recovery, lost-device and customer support operations.
- Complete independent security review, penetration testing and disaster recovery exercises.
- Verify all production infrastructure is genuinely free at the approved scale or obtain explicit budget approval.

## 10. Delivery phases

### Phase 1 — local Android foundation (safe now)
- Keep existing local encrypted draft/history foundation.
- Add catalogue, purchase request and entitlement read-model contracts with tests.
- Add clear UI states: free, price, one-time, monthly, pending, owned, expired and unavailable.
- Do not fabricate balances, paid receipts or entitlements.

### Phase 2 — free sandbox backend evaluation
- Compare no-cost development services only.
- Build server-side API and database prototype with provider sandbox/test credentials only after the owner connects the account and confirms no card/payment/upgrade is required.
- Implement ledger, idempotency, webhook verification, reconciliation and contract tests.
- No live keys or live customer funds.

### Phase 3 — authorised pilot
- Only after written legal/provider approval and production-grade hosting, security, monitoring, support and recovery are in place.
- Small controlled limits and monitored users; documented rollback and customer-funds remediation.

### Phase 4 — broader ecosystem commerce
- Integrate departments one at a time using the central order contract.
- Add merchant/publisher/instructor revenue splits only after rights, tax and settlement agreements are complete.
- Expand creator dashboard and payout only after authorised settlement is operating.

## 11. Explicit non-goals for the initial release

- No ordinary customer cash withdrawal.
- No Paystack call for every internal transfer or internal premium purchase.
- No offline finality or offline spending.
- No client-side authoritative balance.
- No bank/card credentials, PINs, OTPs, BVN/NIN or provider secrets stored in the app.
- No automatic paid hosting, domain, database or subscription.
- No Google Play release in the initial distribution plan.
- No claim that the Wallet is live, licensed, production-ready or able to pay creator earnings until the gates above are completed.
