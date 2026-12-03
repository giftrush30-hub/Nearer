# NeaRer Wallet — Architecture and Delivery Foundation

Status: architecture baseline; no live-money capability is enabled.
Date: 2026-12-03
Target branch: wallet/mainline-foundation
Base branch: main
Base: main

## 1. Product boundary

NeaRer Wallet is the shared NeaRer-only spending balance for the NeaRer ecosystem. The agreed product model supports funding from a bank/card, spending on eligible NeaRer services and, subject to explicit regulatory/provider approval, transfers between verified NeaRer Wallet users. It does not offer withdrawal to an external bank account, cash-out, savings, bill settlement or cash prizes. A local balance or screen is never proof that a money service is authorised or operational.

The first delivery is a secure, local-first wallet shell and domain foundation. Live deposits, custody, stored value, transfers, savings, bill settlement and prize payouts remain disabled until NeaRer has an approved operating model, required Nigerian regulatory permissions or licensed-partner coverage, signed provider agreements, production credentials, operational controls and legal review.

## 2. Non-negotiable constraints

- Preserve NeaRer's single-install, offline-capable Android architecture.
- Do not introduce Supabase, Firebase, Vercel, a cloud database or a cloud-required startup path into the offline MVP.
- Wallet must not delay Messaging startup. Wallet UI/domain components are initialized only when Wallet is opened.
- No APK build, APK artifact, APK download or physical-device test is part of this workstream.
- No live financial transaction may be simulated as completed. Demo/sample data must be visibly labelled.
- Offline operations cannot create, debit, credit, settle or promise spendable real-money value.
- Preserve existing departments and user data; do not refactor unrelated modules.
- Keep real money, promotional credits, loyalty points, game points and rewards as distinct asset types and ledgers. Points cannot be converted to cash or transferred as money by default.
- Never put provider secret keys, signing secrets, privileged credentials or authoritative balances in the Android app.
- Do not store card PAN/CVV or raw bank credentials in NeaRer. Use provider-hosted/tokenised collection where available.
- All implementation batches must be substantial, reviewed, tested and integrated only after exact-head checks pass.

## 3. Nigerian regulatory and operating model

The architecture is partner-led until Nigerian counsel and the Central Bank of Nigeria confirm the appropriate licence perimeter for NeaRer. A payment gateway or processor integration does not automatically authorise NeaRer to issue stored value, hold customer funds, operate a wallet, perform remittance, provide savings or run a payment service.

Before enabling any money feature, document:
1. The legal entity contracting with customers and providers.
2. The exact licensed entity responsible for each regulated activity.
3. Whether NeaRer acts only as a technology/distribution interface or performs a regulated function itself.
4. Customer-funds safeguarding/settlement arrangements, reconciliation ownership and insolvency treatment.
5. KYC/KYB, AML/CFT, sanctions screening, transaction monitoring, complaints, disputes, refunds and record-retention responsibilities.
6. Data-protection roles, lawful basis, retention, access, breach response and cross-border processing.
7. Provider approval, transaction limits, supported customer categories and permitted use cases.

Do not infer licensing from a provider's presence on a CBN list. Verify the exact legal entity, licence category, current status, permitted scope and contractual product availability. Obtain Nigerian legal/compliance review before production.

## 4. Delivery phases

### Phase A — local-first foundation (safe to build now)
- Wallet landing screen and explanatory states.
- Explicit separation of real-money wallet, rewards/points and departmental credits.
- Local transaction-history presentation model with clearly marked demo/sample records only.
- Currency-safe amount formatting and integer minor-unit representation (NGN kobo; never floating-point money).
- Offline state that is read-only and labels the last confirmed sync time when an authoritative source exists.
- Pending-action UX model that never displays a pending payment as settled.
- Privacy/security settings entry points and accessibility.
- Domain contracts, validation rules, state machine and exhaustive unit tests without real provider calls.

### Phase B — partner sandbox integration (only after approval)
- Server-side provider adapter and secret management in an approved backend controlled by the contracted operating entity.
- Hosted/tokenised funding initiation, provider webhook verification, idempotency and reconciliation.
- Sandbox-only end-to-end tests; production remains disabled.
- Provider-specific capabilities are feature-gated and never assumed interchangeable.

### Phase C — controlled production (separate release approval)
- KYC/KYB and risk controls, limits, monitoring, dispute/refund operations and customer support procedures.
- Double-entry posting, immutable audit trail, settlement reconciliation and incident response.
- Gradual rollout only after compliance, security, operational and provider sign-off.

## 5. Domain model

Use integer minor units and explicit currency on every amount. Never use Double or Float for money.

Core concepts:
- WalletProfile: NeaRer identity reference, lifecycle state and display preferences; no secret credentials.
- MoneyAccount: opaque account ID, owner reference, currency, account purpose and status.
- LedgerTransaction: immutable business event with stable internal ID, external reference, idempotency key, status and timestamps.
- LedgerEntry: immutable debit/credit posting to a ledger account; each journal balances per currency.
- PaymentIntent: request to fund/pay/transfer; not a posted ledger movement.
- ProviderOperation: provider, provider reference, operation type, status and sanitised metadata.
- Beneficiary: encrypted/minimised bank destination details or provider token; re-verify when material fields change.
- ReconciliationRecord: provider statement/event matched to internal operation and ledger journal.
- AuditEvent: append-only security and administrative event.
- RewardPointAccount: separate non-cash ledger; never share a money account or conversion path by default.

A client-supplied balance is never authoritative. A displayed available balance is a projection of posted ledger entries confirmed by the authorised financial operator. Pending funds, holds, reversals and available funds are represented separately.

## 6. Ledger invariants

1. Every posted journal has at least two entries and debits equal credits for each currency.
2. Posted entries are immutable; corrections use linked compensating/reversal journals.
3. Every financial command has a stable idempotency key scoped to customer and operation.
4. A provider timeout is an unknown/pending outcome, not proof of failure; query/reconcile before retrying a potentially non-idempotent payout.
5. Provider webhooks are authenticated using the provider's documented signature procedure, raw-body verification where required and replay controls where supported.
6. Webhook delivery is at-least-once: deduplicate by provider event/reference and make handlers idempotent.
7. Redirect/deep-link success screens are not proof of payment. Confirm server-to-server provider status and reconcile.
8. Amount, currency, beneficiary, fee, limits and user confirmation are bound to the same immutable operation before submission.
9. Reversals/refunds are distinct events; never silently rewrite a successful transaction.
10. Every status transition is validated against an explicit state machine and retained for audit.

## 7. Transaction lifecycle

Represent lifecycle states explicitly:
- DRAFT
- REQUIRES_USER_CONFIRMATION
- READY_TO_SUBMIT
- SUBMITTED
- PENDING_PROVIDER
- SUCCEEDED (only after authoritative confirmation and posting)
- FAILED (authoritative terminal failure)
- REVERSED / REFUNDED (separate compensating event)
- REVIEW_REQUIRED (ambiguous, disputed, risk or reconciliation mismatch)
- EXPIRED / CANCELLED (only when safe and provider state is known)

The Android client may cache a read model and queue a user-authored payment intent while offline, but must label it "Not sent — offline". It must not automatically submit a stale payment intent after reconnection without renewed user review of amount, beneficiary, fees and expiry. No offline spending, transfer or balance mutation.

## 8. Provider strategy and research findings

Create a provider-neutral domain boundary, not an abstraction that hides provider-specific constraints.

- Paystack documentation says Nigerian dedicated virtual accounts are available to registered businesses that have completed go-live. Transfers are a separately enabled business capability and have provider-specific recipient, balance and OTP states.
- Flutterwave documents NGN virtual accounts and payouts; access and payout enablement depend on merchant/account configuration and approval.
- The CBN public Payment Service Providers register is a discovery/verification source, not a substitute for legal due diligence or a provider contract.

Initial decision: do not select or hard-code one provider as the Wallet's permanent bank. Complete a weighted provider assessment covering licence/contracting model, wallet-funding suitability, internal stored-value support, settlement, webhooks, idempotency, reconciliation exports, dispute/refund support, fees, uptime, API stability, data residency, support escalation and sandbox quality. Do not enable bank payouts or withdrawals in this product model. Keep provider credentials server-side.

## 9. Security and privacy baseline

Use OWASP MASVS as the mobile verification baseline, especially storage, cryptography, authentication, network, platform, resilience and privacy controls.

- Use Android Keystore-backed keys for local cryptographic material; do not invent custom cryptography.
- Minimise local financial data; encrypt sensitive cached records and redact logs/analytics.
- Require fresh authentication for sensitive actions; biometrics are an unlock factor, not a replacement for server-side authorisation.
- Use transaction-specific confirmation showing recipient, amount, currency, fees and total.
- Apply device/session binding and risk-based step-up controls on the authorised backend.
- Protect against replay, duplicate submission, tampering, insecure deep links and notification leakage.
- Keep secrets out of source, build artifacts, Android resources and client configuration.
- Establish account recovery, lost-device, SIM-swap/social-engineering, beneficiary-change and dispute procedures before production.
- Threat-model account takeover, malicious accessibility overlays, clipboard attacks, local backup leakage, webhook forgery, race conditions, duplicate payouts and reconciliation gaps.

## 10. Offline behaviour

Offline-first applies to app availability and local presentation, not finality of external money movement:
- Wallet screen may open offline.
- Show only cached, timestamped, explicitly stale balances/history from the authorised source.
- Allow local browsing of previously confirmed records.
- Allow creation of an unsent payment draft, but no submission or spending.
- Never claim a deposit, transfer, bill payment, savings deposit or prize payout succeeded while offline.
- On reconnect, refresh authoritative state; require fresh confirmation before submitting an expired or changed intent.
- Messaging, Share, Studio, Library and other departments remain usable if financial infrastructure is unavailable.

## 11. Games, rewards and departmental commerce

- Game points/rewards remain non-cash and separate from real-money accounts.
- No betting, wagering, stake pooling or chance-based cash-prize mechanics are enabled by this foundation.
- Any future cash prize, contest entry fee, paid game or withdrawal requires separate legal, age/eligibility, fraud, tax and provider approval.
- Departmental purchases use an explicit order/payment-intent contract. A department cannot directly mutate wallet balance.
- Business seller proceeds, refunds, platform fees and chargebacks require separate ledger accounts and settlement rules.

## 12. Implementation work packages and acceptance gates

### WP1 — source and dependency audit
Inspect app architecture, navigation, persistence, identity/profile, security utilities and existing points/reward models. Confirm no conflicting balance model exists. Identify safe insertion points without touching Messaging startup. Deliver a source map, dependency map, threat model and change plan.

### WP2 — domain foundation
Add pure Kotlin money/currency types, validation, ledger journal invariants, payment state machine and provider-neutral interfaces. Unit-test boundary values, idempotency identity, balanced/unbalanced journals, duplicate events and illegal state transitions.

### WP3 — local persistence and read model
Add a versioned local schema/migration only after inspecting existing persistence conventions. Store minimal cached snapshots and unmistakably labelled sample data. Ensure additive, rollback-safe migration and never delete other department data. Test process recreation, corruption, stale state and migration compatibility.

### WP4 — Wallet UI and navigation
Compose a lightweight Wallet landing surface with balance visibility toggle, activity list, offline/stale state, pending state and clearly disabled/not-yet-enabled actions. Lazy-create Wallet resources only when opened. Preserve existing bottom navigation and department routing; no startup regression.

### WP5 — security and operational readiness
Create MASVS control mapping, threat model, audit event schema, logging redaction, transaction confirmation and recovery UX, plus provider/compliance due-diligence matrix. No live keys or production transactions.

### WP6 — sandbox adapter (blocked on operating-model approval)
Implement only against an approved provider sandbox and server-side boundary. Verify signatures, idempotency, timeouts, duplicate/reordered webhooks, settlement reconciliation and refunds. Never put secret keys in Android.

### Merge gates
- No unrelated file churn.
- Exact-head Android/JVM source validation and relevant unit tests must pass; do not request or download an APK artifact.
- Inspect diff and test reports before merge.
- Merge only validated Wallet-specific work; never merge unrelated Studio/Library/other chat branches.
- Report source changes, tests, exact commit, branch/PR status and what remains unverified.
- Physical-phone acceptance remains with the project owner.

## 13. Research references

- Central Bank of Nigeria, Payment Service Providers register: https://www.cbn.gov.ng/PaymentsSystem/PSPs.html
- Central Bank of Nigeria, Payments System Supervision: https://www.cbn.gov.ng/PaymentsSystem/index.html
- Paystack Dedicated Virtual Accounts: https://paystack.com/docs/payments/dedicated-virtual-accounts/
- Paystack Transfers: https://paystack.com/docs/transfers/
- Paystack Transfer API: https://paystack.com/docs/api/transfer/
- Flutterwave NGN Virtual Accounts: https://developer.flutterwave.com/docs/virtual-accounts/ngn
- Flutterwave Payouts: https://developer.flutterwave.com/docs/payout-outflow/introduction
- OWASP Mobile Application Security Verification Standard: https://mas.owasp.org/MASVS/

## 14. Current implementation status

The current Wallet PR contains the local-first domain, persistence and navigation foundation, plus an initial Wallet workspace UI. The UI can save, list and delete unsent NGN payment drafts under the existing NeaRer profile namespace. It does not submit or schedule a payment, create a balance, or claim settlement.

No real-money ledger posting, provider integration, live account, bank transfer, deposit, payout, savings product or regulatory approval is implemented. The local SQLite workspace now uses field-level Android Keystore AES-GCM encryption for selected text fields, but amounts, currencies, state and identifiers remain plaintext. It is not approved for sensitive financial data. Treat drafts as development-only metadata; do not enter account numbers, card data, BVN/NIN, PINs, OTPs, passwords or provider credentials.

Exact-head validation remains a merge gate. No APK build, emulator test or physical-device test is requested or claimed.


## 15. Initial repository source audit (2026-12-03)

The initial audit was performed against the repository's main branch, not inferred from roadmap text.

- The repository README describes a native Kotlin/Jetpack Compose Android application and its current integrated departments. It does not document a Wallet or financial transaction capability.
- The main application source at app/src/main/java/com/nearer/app/MainActivity.kt (blob SHA 24c521e86bfc4f24eddbe00980822ee63d3115f2) contains no Wallet implementation or points/rewards balance implementation in the fetched source.
- The recursive main-branch source tree contains game/Ludo engines and screens, but no wallet, ledger, money-account, rewards-wallet or points-ledger source file.
- The app remains a single Android module. app/build.gradle.kts currently declares minSdk 26 (Android 8.0), compileSdk 36 and versionName 0.5.5.
- The current main-branch PR/issue search returned no Wallet-specific implementation branch or Wallet pull request. This new architecture PR is therefore the first Wallet-specific tracked work found in this audit.
- Existing NeaRer development work is active in parallel (including Studio PR #418 and the LiteCore issue #421). Wallet work must stay isolated from those branches and must not rewrite or merge their changes.

### Safe next source changes

Before implementing UI or persistence, inspect the exact bottom-navigation and department routing contracts, current local database/preferences conventions, identity/profile model and Android Keystore helpers. Add Wallet as a lazy department entry only; do not change the Messaging-first initial tab or eager startup path. Keep any points/rewards system as a separate future domain until its ownership and semantics are audited.


## 16. Local persistence implementation update (2026-12-03)

The Wallet branch now includes:
- `WalletPaymentDraft`: immutable terms, explicit online review snapshot, expiry and decision policy. A saved offline draft is never treated as submitted; any recipient, amount or fee change invalidates its previous review.
- `WalletLocalDatabase`: version-1 app-private SQLite schema for owner-scoped drafts and a minimal transaction-history read model. Draft CRUD and owner-scoped history reads are exposed; history ordering and result limits are deterministic.
- `WalletHistoryRecord`: display projection only. Provider-dependent terminal/pending states are rejected unless marked authoritative. It does not create balances or ledger postings.
- JVM/Robolectric coverage for persistence across database reopen, owner isolation, expiry/review behaviour, history ordering/limits and authoritative-state validation.

Important security boundary:
- The current SQLite file is in Android's private app sandbox. Wallet v2 encrypts selected text fields with an Android Keystore key, but leaves query metadata (including amount and state) unencrypted. Only opaque local recipient references may be stored; never put full bank account numbers, card data, PINs, OTPs, credentials, provider tokens or secrets in this database.
- This local schema is a development workspace/read-model foundation, not a production financial ledger or secure beneficiary vault. Before real customer financial data is stored, implement and test an Android Keystore-backed authenticated-encryption design, database/backup exclusion and key-loss/recovery handling. Do not use the deprecated Jetpack Security Crypto EncryptedSharedPreferences/EncryptedFile APIs as a new long-term design.
- Android's SQLiteOpenHelper provides versioned schema management and migration hooks. The current schema is version 1; no destructive migration is present. Future schema changes must add migration tests before version increments.
- No provider calls, balance computation, money movement, server sync or background auto-submission is implemented.

Research reviewed for this update:
- Android SQLiteOpenHelper API: https://developer.android.com/reference/android/database/sqlite/SQLiteOpenHelper
- Android Security Crypto API deprecation notices: https://developer.android.com/reference/kotlin/androidx/security/crypto/package-summary
- OWASP mobile storage guidance: https://mas.owasp.org/MASTG-BEST-0050/

## 12. Current local profile integration

The Android Wallet workspace now derives its local owner namespace from the existing
`nearer_stable_id` stored by NeaRer's nearby transport identity model. The ID is
normalized using the existing compatibility rules (including six-character legacy
IDs) and namespaced as a Wallet-local owner key. This avoids introducing a second
profile identifier or requiring a phone number.

This owner key is a local partitioning aid only. A public NeaRer ID is not a
credential, account-authentication factor, proof of profile ownership, or authority
to submit a payment. Any future real-money operation must use the separately
approved account-authentication and server-side authorisation design.

The Wallet screen reads the count of locally saved, unsent drafts for that profile.
It does not turn those drafts into transactions or balances. The database remains
a development-only local store and is not approved for sensitive financial data.

## 13. Storage security gate before sensitive records

The current SQLite workspace is private to the application sandbox and uses
field-level Android Keystore AES-GCM encryption for selected text fields; amounts,
currencies, states and identifiers remain queryable in plaintext. Its present
fields are limited to local draft terms and a history projection, and must not be
expanded to include credentials, card/bank secrets, PINs, OTPs, provider tokens,
or other sensitive financial data.

Before any sensitive beneficiary or account data is persisted, complete physical
Android Keystore validation, key invalidation/recovery testing, hardware-backed
key capability assessment, database/backup leakage review and the remaining
threat-model acceptance gates. Do not derive keys from the public NeaRer
ID, device identifiers, or other predictable attributes. Keep the existing
`allowBackup=false` safeguard and add explicit backup/data-extraction rules if
the manifest evolves. The Jetpack Security Crypto APIs are deprecated and are not
the selected long-term foundation.


## 17. Wallet workspace UI update (2026-12-03)

The Wallet workspace now includes a safe local draft workflow:

- User can enter an opaque recipient reference and NGN amount, then save an unsent draft locally.
- Drafts are owner-scoped to the existing NeaRer stable-ID namespace; this is local partitioning only, not account authentication.
- Drafts expire after 24 hours and are listed with their amount, reference and expiry.
- A user can delete a local draft; deleting a draft does not initiate or reverse a payment.
- Database reads/writes run on the IO dispatcher, and the Wallet remains lazily opened from the department route.
- The UI explicitly states that no money has moved and that a draft has not been sent.

The current UI intentionally does not provide an online submit action, a fabricated balance, real transfer recipients, or fake transaction history. Funding, transfers, bill payment, savings, merchant settlement, game prizes and departmental checkout remain gated on the operating model, licensed partner/provider contracts, server-side authorisation, secure storage, reconciliation and compliance approval.

Security research reviewed for the storage gate:
- OWASP MASVS Storage requires protection of sensitive local data and prevention of leakage through backups, logs and platform surfaces: https://mas.owasp.org/MASVS/05-MASVS-STORAGE/
- OWASP MASWE-0001 identifies unencrypted sensitive data in app-private storage as a weakness and recommends minimising local data and using platform keystores for cryptographic keys: https://mas.owasp.org/MASWE/MASVS-STORAGE/MASWE-0001/
- OWASP MASVS Storage 2 covers accidental leakage, including backups and logs: https://mas.owasp.org/MASVS/controls/MASVS-STORAGE-2/

The Wallet database is not encrypted as a whole. Selected text fields use Android Keystore AES-GCM field encryption; this is not sufficient to approve sensitive beneficiary or customer financial data. App sandboxing and public profile IDs are not substitutes for the remaining security controls.


## 18. Provider and regulatory capability check (2026-12-03)

This is a product-capability review, not legal advice or a provider selection.

### Nigeria-first collection options

| Provider capability | Public documentation finding | Wallet implication |
| --- | --- | --- |
| Paystack Dedicated Virtual Accounts | Paystack documents this for registered businesses in Nigeria and Ghana that have completed its go-live process. Customer creation/validation and a provider-owned account assignment flow are required. | Potential NGN collection/top-up rail only after the NeaRer contracting entity is approved and live. It is not a client-side wallet balance or a licence to hold customer funds. |
| Flutterwave NGN Virtual Accounts | Flutterwave documents NGN virtual accounts for Nigerian merchants. Dynamic accounts are temporary and emit payment-status webhooks; static accounts require customer identity details such as BVN. | Potential NGN collection rail after merchant approval, KYC and backend webhook/reconciliation setup. Never collect or persist BVN in this Android local workspace. |
| Flutterwave payout subaccounts | Public documentation describes NGN customer subaccounts/wallets and requires the merchant account to be live for production API calls. | Requires specific written provider approval and legal review of who holds/controls funds. Do not assume that a processor feature authorises NeaRer to issue e-money or operate stored value. |

### Licensing distinction

The CBN's public Payment Service Providers page separates Mobile Money Operator licence category from Switching & Processing. It lists Paystack Payment Limited and Flutterwave Technology Solutions Limited in Switching & Processing, while listing Mobile Money Operators separately. This is a reason not to infer wallet issuance/custody authority from a processor's presence on the PSP register. Verify the exact contracting legal entity, current licence category, scope and permitted activity with Nigerian counsel and the CBN/provider before offering customer balances or transfers.

The CBN circular dated 15 June 2026 also requires payments transaction data generated within Nigeria to be stored and managed in Nigeria, with compliance effective 1 January 2027. Any future Wallet ledger, provider webhook/event archive, reconciliation store and support/audit trail must be designed for Nigeria data residency and applicable data-protection rules; assess provider hosting and subprocessors before go-live. The CBN's updated FAQ clarifies that this covers the full lifecycle—creation, storage, use, sharing, archiving and destruction—including production infrastructure, backups/recovery, database and access administration, monitoring, audit and incident management. Provider hosting alone is not enough; NeaRer must verify operational control and Nigerian regulatory oversight.

### Product decisions retained

1. Keep provider choice open; do not hard-code Paystack or Flutterwave as the permanent Wallet provider.
2. Start any approved Nigeria collection flow with NGN only. USD/GBP/EUR support in the domain layer is not evidence that a provider or FX capability is available.
3. Provider API keys, webhook signing secrets, BVN/NIN and bank details must never be embedded in or collected by the Android Wallet UI.
4. A successful redirect, virtual-account creation response or local draft is not proof of settled funds. Confirm through authenticated server-side provider events and reconciliation.
5. Do not start production integration until the operating model, contracting entity, KYC/AML responsibility, customer-funds safeguarding, dispute/refund operations and provider contract are approved.

Research sources:
- CBN Payment Service Providers register and licence categories: https://www.cbn.gov.ng/PaymentsSystem/PSPs.html
- CBN Payments System Supervision: https://www.cbn.gov.ng/PaymentsSystem/
- CBN 15 June 2026 data-localisation and market-structure circular: https://www.cbn.gov.ng/Out/2026/CCD/CIRCULAR%20ON%20INTRODUCTION%20OF%20MARKET%20STRUCTURE%20REQUIREMENTS%2C%20DATA%20LOCALISATION%2C%20ULTIMATE%20BENEFICIAL%20OWNERSHIP%20DISCLOSURE%2C%20AND%20SYSTEMIC%20OVERSIGHT%20MEASURES%20IN%20THE%20NIGERIA%20PAYMENTS%20SYSTEM.pdf
- CBN updated FAQ on payment transaction data localisation (4 November 2026): https://www.cbn.gov.ng/Out/2026/CCD/FAQ%20Data%20Localisation%20Updated%2004-11-2026.pdf
- Paystack Dedicated Virtual Accounts availability and go-live requirements: https://paystack.com/docs/payments/dedicated-virtual-accounts/
- Flutterwave NGN Virtual Accounts, dynamic/static account requirements and webhook flow: https://developer.flutterwave.com/docs/virtual-accounts/ngn
- Flutterwave Payout Subaccounts and production-live prerequisite: https://developer.flutterwave.com/docs/payout-subaccount
- OWASP MASVS storage controls: https://mas.owasp.org/MASVS/05-MASVS-STORAGE/


## 19. Threat model and local-data acceptance checklist

### Assets and trust boundaries

- **Money state:** only an authorised provider/backend ledger can establish a settled balance or transaction outcome.
- **Payment intent:** the Android client may hold a user-authored draft, but it cannot debit, credit, settle or automatically submit it.
- **Profile identity:** `nearer_stable_id` is a public/local namespace only. It is not a password, signing key, PIN, account credential or proof of ownership.
- **Provider authority:** API secrets, webhook signing keys, reconciliation credentials and privileged account operations belong on the authorised provider/backend side, never in the APK.

### Threats and required controls

| Threat | Required control / current status |
| --- | --- |
| Lost or stolen phone | Keep local data minimal; app-private storage, `allowBackup=false` and selected-field Keystore encryption are present. Whole-database protection and device validation remain open. |
| Database extraction or device compromise | Selected text fields are AES-GCM encrypted; metadata remains plaintext. Do not persist sensitive beneficiary/customer data until the broader leakage and key-lifecycle review is complete. |
| Public ID spoofing or reassignment | Public ID is only a local partition key; real account ownership and authorisation must be independently verified server-side. |
| Recipient substitution | Bind recipient, amount, fee and currency to one reviewed immutable intent; any change invalidates review. |
| Stale offline draft | Drafts expire; reconnecting requires fresh review and explicit submission. No background auto-submit. |
| Duplicate/replayed transfer | Persist one stable idempotency identity per user-intended operation and enforce it at the authorised backend/provider boundary. |
| Forged or reordered webhook | Verify provider signatures, replay controls and event ordering server-side; reconcile before displaying a terminal state. Not implemented in the Android client. |
| Stale success overwritten by retry | History is append-only; state changes use new event IDs, and exact duplicate writes are idempotent. |
| Secrets leaking through logs, clipboard, screenshots or notifications | Do not collect secrets in the current client UI. Add MASVS storage/leakage verification before any sensitive flow is introduced. |

### Recovery and data-loss behavior

- Current drafts are local, unsent work. Clearing app data or losing the device can permanently lose them; they are not financial records and must never be presented as recoverable funds.
- Do not recreate a missing Keystore key and silently accept unreadable old ciphertext as an empty wallet. A future encrypted store must fail closed, preserve the unreadable database for diagnosis, and provide an explicit safe reset only for non-authoritative local drafts.
- Real account recovery, device replacement, beneficiary recovery and disputes require an approved provider/operating entity process with independent identity checks. A NeaRer public ID or local SQLite row is not sufficient.

### Acceptance gates before sensitive data or real money

1. Physical Android Keystore validation, key invalidation/rotation/recovery tests and whole-database/backup leakage review.
2. Verify no secrets or financial PII appear in logs, crash reports, analytics, clipboard, screenshots, notifications or OS backups.
3. Threat-model review for account takeover, SIM swap, accessibility overlays, screen capture, deep links, replay and race conditions.
4. Server-side authorisation, provider webhook signature verification, idempotency enforcement and settlement reconciliation.
5. Nigerian legal/compliance review of the operating entity, licence perimeter, KYC/AML, safeguarding, complaints and dispute obligations.
6. Exact-head automated tests and a later owner-led physical-device security/acceptance review.

Current state: the Wallet remains a development-only, local draft workspace. Field-level encryption and v1-to-v2 migration are implemented with automated coverage awaiting exact-head CI; physical Keystore behavior, production recovery, provider, regulatory and live-money gates remain open.

## 20. Wallet v2 field-encryption implementation (2026-12-03)

- `WalletFieldCipher` uses AES-256-GCM with a fresh 96-bit IV and 128-bit authentication tag for each encrypted value.
- `AndroidKeystoreWalletFieldCipher` generates the AES key in Android Keystore; no key material is derived from the public NeaRer ID or stored in SQLite. A process-wide creation lock prevents concurrent database instances from racing to create/replace the shared key.
- Associated data uses length-prefixed owner ID, record ID and field name plus a fixed versioned domain prefix, preventing ambiguous separator collisions and cross-record/field ciphertext substitution.
- The encrypted envelope stores a format version, IV and authenticated ciphertext. Unsupported versions, missing keys and authentication failures fail closed.
- A marker in `noBackupFilesDir` detects a missing key when the marker survives. The app manifest's `allowBackup=false` setting remains required; verify platform/device backup behavior during owner-led physical testing.
- Schema v2 encrypts draft recipient references, reviewed recipient references, history titles and provider references. Fixed placeholder text remains in legacy text columns so existing schema checks remain satisfied; new reads use ciphertext columns only.
- The v1-to-v2 migration runs within `SQLiteOpenHelper`'s upgrade transaction and rewrites all existing sensitive text fields before the database version advances. A failure aborts the upgrade rather than discarding the original rows.
- JVM/Robolectric tests use a deterministic test-only AES-GCM cipher, not Android Keystore. Tests cover ciphertext-at-rest, authenticated tamper/context rejection, v1 migration, reviewed-recipient migration and provider-reference migration.
- This is **field-level encryption only**. Amounts, fees, currency, owner/record identifiers, state, timestamps and indexes remain plaintext. Do not use this as approval to store full bank/card details, BVN/NIN, credentials, PINs, OTPs or provider secrets.
- Exact-head Android/JVM and SQLite/Robolectric validation must pass before merge. Android Keystore hardware behavior and key invalidation/recovery remain explicitly unverified until owner-led physical-device testing.


## 21. Separate value classes and spending policy (2026-12-03)

Wallet value is not one undifferentiated numeric balance. The domain now defines separate classes for real money, promotional credit, loyalty points, game rewards and department credits, with an explicit action policy.

- Real money may pay for ordinary purchases, department features, promotion purchases and person-to-person transfers only when a future authorised service enables those capabilities. It is not a game-entry balance in this conservative policy.
- Promotional credits are non-cash, non-transferable and non-withdrawable; they cannot buy promotion or visibility.
- Loyalty points are non-cash, non-transferable and non-withdrawable; they cannot be converted to money or spent on promotion, views, followers or visibility.
- Game rewards are separate from money and points; they cannot be withdrawn, transferred, converted to cash, used for promotion or used as a game-entry stake.
- Department credits require a department context and cannot be transferred, withdrawn or converted to real money.
- The domain rejects mixing different value classes as if they were one balance.

These are restrictive domain defaults, not a live ledger or proof that value exists. Any future ledger must enforce them on the trusted service as well as in the client. Relaxation requires deliberate product, fraud, tax and Nigerian legal/compliance review.

Automated tests cover the policy matrix, cross-class mixing rejection, promotional-credit restrictions, department-context requirement and the distinction between real-money purchases and reward-point restrictions. The new value-policy commits require exact-head CI. No APK or emulator build is part of this batch.

## 22. Validation status correction

The earlier v1 schema note in section 16 is superseded: the current SQLite schema is version 3. The v1-to-v2 migration encrypts selected text fields transactionally; v2-to-v3 adds an explicit value-class column to history and conservatively classifies legacy rows as REAL_MONEY. Exact-head Android JVM, manifest and SQLite/Robolectric checks passed at commit 4272c386; later Wallet value-policy commits are newer and must pass their own exact-head checks before merge. Physical Keystore behavior, key invalidation/recovery, production provider integration, regulatory approval and live-money readiness remain open.


## 23. Ledger-level value-class isolation

The double-entry journal now carries a WalletValueClass on every posting (defaulting to REAL_MONEY for existing callers). Journal balancing groups by both currency and value class. A debit in real money can no longer be balanced by a credit in loyalty points, game rewards, promotional credit or department credit, even if the numeric amount and currency match.

This is stronger than a UI label or spending-policy check: it prevents cross-class netting at the core journal validation boundary. Separate value-class legs can coexist in one journal only when each class independently balances. Tests explicitly cover attempted real-money/loyalty-point netting and independent balancing. This remains domain validation; production ledger persistence, server-side authorization, reconciliation and provider settlement are not implemented by this change.


## 24. Persisted value-class history

Wallet transaction-history records now carry an explicit WalletValueClass through local persistence and read-back. The SQLite schema is version 3; the v2-to-v3 migration adds a constrained value_class column with REAL_MONEY as the conservative legacy default. New records persist their selected class, reads restore it, and append-only duplicate-ID checks include it so a record cannot be silently reclassified by reusing its ID.

This closes a gap between the domain journal and the local history projection: a points/reward record cannot be displayed later as if it were a cash transaction merely because the numeric amount and currency happen to match. Tests cover persistence/read-back of distinct real-money and loyalty-point records and rejection of same-ID value-class rewriting. The local history remains a display projection, not a trusted balance or production ledger.


## 18. Payment-request draft contract (2026-12-03)

The next local-first domain increment introduces a **payment request**, which is distinct from a payment draft:

- A request is authored by a member asking another member to pay them. It can carry a fixed amount or an open amount with an explicit currency, an optional target NeaRer ID and a short note.
- The lifecycle is local draft → reviewed for sharing → expired/cancelled. Preparing a share payload is not a send; Messaging or Share must still obtain an explicit user action and report its own transport outcome.
- The share payload is typed as `NEARER_PAYMENT_REQUEST`, excludes the local owner partition key and bank/card/account credentials, and explicitly tells the receiving surface that it is not a payment instruction. The payer must review the requester, amount/currency and note and take a separate explicit action.
- No request may debit a payer, credit a requester, reserve funds, prove identity, prove payment, or automatically trigger a transfer. A NeaRer public ID and this unsigned payload are not authentication or payment authorisation.
- This first increment is pure Kotlin domain logic and tests only. It does not persist requests, connect Messaging, create notifications, or enable any money movement. Those integrations need separate owner-scoped persistence, explicit send/receive receipt semantics, abuse controls, trusted account identity and approved payment rails.

Acceptance tests cover fixed/open amount requests, explicit preparation before payload creation, owner-key exclusion, expiry, cancellation, malformed identifiers, currency mismatch, note bounds and the non-payment-instruction contract.


## 19. Local payment-request persistence and first screen (2026-12-03)

The local SQLite schema is now version 4. It adds an owner-scoped `payment_requests` table and a v3-to-v4 create-table migration. Requester ID, optional target ID and note are encrypted with the existing field cipher and record-bound associated data. Amount, currency, timestamps and request state remain queryable metadata; the table contains no bank credentials or payment authority.

The local store supports read-back, owner-scoped listing/deletion, immutable request terms, idempotent identical retries, and only forward state changes (draft to reviewed-for-sharing or cancellation; reviewed to cancellation). A reviewed request remains local and unsent. It is not a transport receipt, payment instruction, debit, credit, or proof of debt.

The Wallet screen now accepts the actual normalized public profile ID separately from its local owner-partition key. A simple request form saves an optional target NeaRer ID, optional NGN amount and optional note. Requests are displayed as NOT SENT and can be deleted. Messaging/Share transport, recipient notification, recipient acceptance and payment execution are deliberately not wired yet.


## 20. Authenticated nearby message envelope (2026-12-03)

A versioned `NR_WALLET_REQUEST:` envelope now serializes the typed request payload for a future nearby-chat handoff. The decoder requires the sender ID supplied by the authenticated transport to match the requester ID inside the message. If a target ID is present, it must match the receiving device's local public ID. Unsupported versions, expired requests, malformed IDs, oversized messages and envelopes that claim to be payment instructions are rejected.

The envelope carries only the request ID, public requester/optional target IDs, optional minor-unit amount, currency, note and expiry. It never carries the local owner partition key or payment credentials. Its flags explicitly require recipient review and a separate payer action.

This is a tested message-format boundary only. The Wallet screen is not yet wired to call the chat transport, no incoming request card or notification is shown, and no payment is created or settled. The caller must pass the transport-authenticated peer identity; the codec must never be treated as a replacement for transport authentication.
