-- NeaRer Wallet ledger reference schema (SQLite/D1-compatible syntax).
-- DEVELOPMENT / DESIGN ARTIFACT ONLY.
-- Not a deployed or production-approved financial ledger.
-- The service must wrap each posting in a single DB transaction, validate
-- balanced totals by currency + value class, enforce authorisation and reconcile
-- against the licensed partner before committing any customer-visible success.

PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS wallet_accounts (
    account_id TEXT PRIMARY KEY NOT NULL,
    owner_id TEXT,
    account_role TEXT NOT NULL CHECK (account_role IN (
        'CUSTOMER_WALLET_LIABILITY','PROVIDER_CLEARING_ASSET','SELLER_PAYABLE',
        'PUBLISHER_PAYABLE','PLATFORM_REVENUE','CREATOR_EARNINGS_PAYABLE',
        'PROCESSING_FEE_EXPENSE','TAX_PAYABLE','REFUND_PAYABLE'
    )),
    currency_code TEXT NOT NULL CHECK (currency_code = 'NGN'),
    value_class TEXT NOT NULL CHECK (value_class IN (
        'REAL_MONEY','PROMOTIONAL_CREDIT','LOYALTY_POINTS','GAME_REWARD','DEPARTMENT_CREDIT'
    )),
    account_status TEXT NOT NULL DEFAULT 'OPEN'
        CHECK (account_status IN ('OPEN','FROZEN','CLOSED')),
    created_at_ms INTEGER NOT NULL CHECK (created_at_ms >= 0),
    CHECK (owner_id IS NULL OR length(owner_id) > 0)
);

CREATE TABLE IF NOT EXISTS wallet_idempotency (
    owner_id TEXT NOT NULL,
    operation_type TEXT NOT NULL CHECK (operation_type IN (
        'DEPOSIT','TRANSFER','PURCHASE','REFUND','SUBSCRIPTION_RENEWAL','CREATOR_PAYOUT'
    )),
    idempotency_key TEXT NOT NULL CHECK (length(idempotency_key) BETWEEN 16 AND 128),
    request_sha256 TEXT NOT NULL CHECK (length(request_sha256) = 64),
    operation_state TEXT NOT NULL CHECK (operation_state IN (
        'RECEIVED','PROCESSING','PENDING_RECONCILIATION','POSTED','FAILED','REVIEW_REQUIRED'
    )),
    result_journal_id TEXT,
    created_at_ms INTEGER NOT NULL CHECK (created_at_ms >= 0),
    updated_at_ms INTEGER NOT NULL CHECK (updated_at_ms >= created_at_ms),
    PRIMARY KEY (owner_id, operation_type, idempotency_key)
);

CREATE TABLE IF NOT EXISTS wallet_journals (
    journal_id TEXT PRIMARY KEY NOT NULL,
    operation_type TEXT NOT NULL CHECK (operation_type IN (
        'DEPOSIT','TRANSFER','PURCHASE','REFUND','REVERSAL','FEE','PAYOUT'
    )),
    operation_reference TEXT NOT NULL UNIQUE,
    journal_state TEXT NOT NULL CHECK (journal_state IN ('DRAFT','POSTED','REVERSED')),
    currency_code TEXT NOT NULL CHECK (currency_code = 'NGN'),
    value_class TEXT NOT NULL CHECK (value_class IN (
        'REAL_MONEY','PROMOTIONAL_CREDIT','LOYALTY_POINTS','GAME_REWARD','DEPARTMENT_CREDIT'
    )),
    created_at_ms INTEGER NOT NULL CHECK (created_at_ms >= 0),
    posted_at_ms INTEGER,
    CHECK (
        (journal_state = 'DRAFT' AND posted_at_ms IS NULL) OR
        (journal_state IN ('POSTED','REVERSED') AND posted_at_ms IS NOT NULL)
    )
);

CREATE TABLE IF NOT EXISTS wallet_entries (
    entry_id TEXT PRIMARY KEY NOT NULL,
    journal_id TEXT NOT NULL REFERENCES wallet_journals(journal_id),
    account_id TEXT NOT NULL REFERENCES wallet_accounts(account_id),
    direction TEXT NOT NULL CHECK (direction IN ('DEBIT','CREDIT')),
    amount_minor INTEGER NOT NULL CHECK (amount_minor > 0),
    currency_code TEXT NOT NULL CHECK (currency_code = 'NGN'),
    value_class TEXT NOT NULL CHECK (value_class IN (
        'REAL_MONEY','PROMOTIONAL_CREDIT','LOYALTY_POINTS','GAME_REWARD','DEPARTMENT_CREDIT'
    )),
    created_at_ms INTEGER NOT NULL CHECK (created_at_ms >= 0)
);

CREATE INDEX IF NOT EXISTS wallet_entries_journal_idx
    ON wallet_entries(journal_id);
CREATE INDEX IF NOT EXISTS wallet_entries_account_time_idx
    ON wallet_entries(account_id, created_at_ms DESC);

-- Provider callbacks are deduplicated. Store only a digest and minimum metadata
-- here; raw sensitive provider payloads need a separately approved retention policy.
CREATE TABLE IF NOT EXISTS wallet_provider_events (
    provider_name TEXT NOT NULL,
    provider_event_id TEXT NOT NULL,
    event_type TEXT NOT NULL,
    payload_sha256 TEXT NOT NULL CHECK (length(payload_sha256) = 64),
    signature_verified INTEGER NOT NULL CHECK (signature_verified IN (0,1)),
    processing_state TEXT NOT NULL CHECK (processing_state IN (
        'RECEIVED','VERIFIED','PROCESSED','DUPLICATE','REJECTED','REVIEW_REQUIRED'
    )),
    received_at_ms INTEGER NOT NULL CHECK (received_at_ms >= 0),
    processed_at_ms INTEGER,
    PRIMARY KEY (provider_name, provider_event_id)
);

CREATE TABLE IF NOT EXISTS wallet_purchases (
    purchase_id TEXT PRIMARY KEY NOT NULL,
    owner_id TEXT NOT NULL,
    product_id TEXT NOT NULL,
    department_id TEXT NOT NULL,
    price_minor INTEGER NOT NULL CHECK (price_minor > 0),
    currency_code TEXT NOT NULL CHECK (currency_code = 'NGN'),
    duration TEXT NOT NULL CHECK (duration IN ('ONE_TIME','MONTHLY')),
    purchase_state TEXT NOT NULL CHECK (purchase_state IN (
        'CREATED','PENDING','PAID','FAILED','REFUNDED','REVIEW_REQUIRED','CANCELLED'
    )),
    idempotency_key TEXT NOT NULL,
    journal_id TEXT UNIQUE REFERENCES wallet_journals(journal_id),
    created_at_ms INTEGER NOT NULL CHECK (created_at_ms >= 0),
    UNIQUE(owner_id, idempotency_key)
);

CREATE TABLE IF NOT EXISTS wallet_entitlements (
    entitlement_id TEXT PRIMARY KEY NOT NULL,
    owner_id TEXT NOT NULL,
    product_id TEXT NOT NULL,
    purchase_id TEXT NOT NULL REFERENCES wallet_purchases(purchase_id),
    granted_at_ms INTEGER NOT NULL CHECK (granted_at_ms >= 0),
    expires_at_ms INTEGER,
    entitlement_state TEXT NOT NULL CHECK (entitlement_state IN (
        'ACTIVE','EXPIRED','REVOKED','REFUND_REVIEW'
    )),
    CHECK (expires_at_ms IS NULL OR expires_at_ms > granted_at_ms),
    UNIQUE(owner_id, product_id, purchase_id)
);

-- Creator earnings are not customer deposits or customer-to-customer transfers.
CREATE TABLE IF NOT EXISTS wallet_creator_earning_lines (
    line_id TEXT PRIMARY KEY NOT NULL,
    source_reference TEXT NOT NULL UNIQUE,
    line_type TEXT NOT NULL CHECK (line_type IN (
        'PLATFORM_SALE_REVENUE','REFUND_OR_REVERSAL','PAYMENT_PROCESSING_FEE',
        'TAX_OR_STATUTORY_DEDUCTION','THIRD_PARTY_CONTENT_OR_SELLER_SHARE',
        'CUSTOMER_DEPOSIT_EXCLUDED','INTERNAL_TRANSFER_EXCLUDED'
    )),
    amount_minor INTEGER NOT NULL CHECK (amount_minor > 0),
    currency_code TEXT NOT NULL CHECK (currency_code = 'NGN'),
    department_id TEXT,
    period_id TEXT NOT NULL,
    created_at_ms INTEGER NOT NULL CHECK (created_at_ms >= 0)
);

CREATE TABLE IF NOT EXISTS wallet_creator_payouts (
    payout_id TEXT PRIMARY KEY NOT NULL,
    creator_owner_id TEXT NOT NULL,
    amount_minor INTEGER NOT NULL CHECK (amount_minor > 0),
    currency_code TEXT NOT NULL CHECK (currency_code = 'NGN'),
    payout_state TEXT NOT NULL CHECK (payout_state IN (
        'REQUESTED','APPROVAL_REQUIRED','SUBMITTED','PENDING','PAID','FAILED','REVIEW_REQUIRED','CANCELLED'
    )),
    external_reference TEXT UNIQUE,
    approved_at_ms INTEGER,
    completed_at_ms INTEGER,
    created_at_ms INTEGER NOT NULL CHECK (created_at_ms >= 0)
);

-- Append-only protection. Corrections must be compensating journals, never edits.
CREATE TRIGGER IF NOT EXISTS wallet_entries_no_update
BEFORE UPDATE ON wallet_entries
BEGIN
    SELECT RAISE(ABORT, 'Wallet ledger entries are immutable; post a correcting journal.');
END;

CREATE TRIGGER IF NOT EXISTS wallet_entries_no_delete
BEFORE DELETE ON wallet_entries
BEGIN
    SELECT RAISE(ABORT, 'Wallet ledger entries are immutable; post a correcting journal.');
END;

CREATE TRIGGER IF NOT EXISTS wallet_posted_journals_no_delete
BEFORE DELETE ON wallet_journals
WHEN OLD.journal_state IN ('POSTED','REVERSED')
BEGIN
    SELECT RAISE(ABORT, 'Posted Wallet journals cannot be deleted.');
END;

-- Application/service transaction must additionally:
-- 1. verify account currency/value_class matches every entry;
-- 2. ensure SUM(DEBIT) = SUM(CREDIT) per journal, currency and value_class;
-- 3. only transition DRAFT -> POSTED after validation;
-- 4. enforce account ownership, KYC/limits/fraud controls and sufficient funds;
-- 5. write idempotency result and journal in the same DB transaction;
-- 6. reconcile deposits and payouts with the licensed partner before success;
-- 7. never derive creator earnings from CUSTOMER_DEPOSIT_EXCLUDED or
--    INTERNAL_TRANSFER_EXCLUDED lines;
-- 8. use compensating journals for refunds/reversals and retain audit history.

CREATE TRIGGER IF NOT EXISTS wallet_entries_insert_only_into_draft
BEFORE INSERT ON wallet_entries
WHEN (SELECT journal_state FROM wallet_journals WHERE journal_id = NEW.journal_id) <> 'DRAFT'
BEGIN
    SELECT RAISE(ABORT, 'Entries can only be added while a journal is DRAFT.');
END;

CREATE TRIGGER IF NOT EXISTS wallet_posted_journals_no_update
BEFORE UPDATE ON wallet_journals
WHEN OLD.journal_state IN ('POSTED','REVERSED')
BEGIN
    SELECT RAISE(ABORT, 'Posted Wallet journals are immutable; use a compensating journal.');
END;

CREATE TRIGGER IF NOT EXISTS wallet_posted_journals_no_delete_draft_guard
BEFORE DELETE ON wallet_journals
WHEN OLD.journal_state <> 'DRAFT'
BEGIN
    SELECT RAISE(ABORT, 'Posted Wallet journals cannot be deleted.');
END;
