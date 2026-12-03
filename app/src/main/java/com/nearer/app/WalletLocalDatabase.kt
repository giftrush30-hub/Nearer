package com.nearer.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Device-local Wallet workspace storage.
 *
 * This database stores only user-authored drafts and a minimal history projection.
 * It must never contain bank/card credentials, PINs, OTPs, full account numbers,
 * access tokens, or claim that a locally saved item is a settled payment.
 *
 * This is a private app-sandbox database, not an approved production financial
 * ledger. Production payment records must be reconciled against the authorised
 * provider/backend ledger and protected by the final security/backup design.
 */
internal class WalletLocalDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE payment_drafts (
                draft_id TEXT NOT NULL,
                owner_id TEXT NOT NULL,
                recipient_ref TEXT NOT NULL CHECK(length(recipient_ref) BETWEEN 1 AND 128),
                amount_minor INTEGER NOT NULL CHECK(amount_minor > 0),
                fee_minor INTEGER NOT NULL CHECK(fee_minor >= 0),
                currency_code TEXT NOT NULL CHECK(length(currency_code) = 3),
                currency_scale INTEGER NOT NULL CHECK(currency_scale BETWEEN 0 AND 4),
                created_at INTEGER NOT NULL CHECK(created_at >= 0),
                expires_at INTEGER NOT NULL CHECK(expires_at > created_at),
                reviewed_at INTEGER,
                reviewed_recipient_ref TEXT,
                reviewed_amount_minor INTEGER,
                reviewed_fee_minor INTEGER,
                reviewed_currency_code TEXT,
                reviewed_currency_scale INTEGER,
                CHECK(
                    (reviewed_at IS NULL AND reviewed_recipient_ref IS NULL
                     AND reviewed_amount_minor IS NULL AND reviewed_fee_minor IS NULL
                     AND reviewed_currency_code IS NULL AND reviewed_currency_scale IS NULL)
                    OR
                    (reviewed_at IS NOT NULL AND reviewed_recipient_ref IS NOT NULL
                     AND reviewed_amount_minor IS NOT NULL AND reviewed_fee_minor IS NOT NULL
                     AND reviewed_currency_code IS NOT NULL AND reviewed_currency_scale IS NOT NULL)
                ),
                PRIMARY KEY(owner_id, draft_id)
            )"""
        )
        db.execSQL("CREATE INDEX wallet_drafts_owner_time_idx ON payment_drafts(owner_id, created_at DESC)")
        db.execSQL(
            """CREATE TABLE transaction_history (
                record_id TEXT NOT NULL,
                owner_id TEXT NOT NULL,
                title TEXT NOT NULL CHECK(length(title) BETWEEN 1 AND 80),
                amount_minor INTEGER NOT NULL CHECK(amount_minor > 0),
                fee_minor INTEGER NOT NULL CHECK(fee_minor >= 0),
                currency_code TEXT NOT NULL CHECK(length(currency_code) = 3),
                currency_scale INTEGER NOT NULL CHECK(currency_scale BETWEEN 0 AND 4),
                payment_state TEXT NOT NULL CHECK(payment_state IN (
                    'DRAFT','REQUIRES_USER_CONFIRMATION','READY_TO_SUBMIT','SUBMITTED',
                    'PENDING_PROVIDER','SUCCEEDED','FAILED','REVIEW_REQUIRED',
                    'EXPIRED','CANCELLED','REVERSED','REFUNDED'
                )),
                authoritative INTEGER NOT NULL CHECK(authoritative IN (0,1)),
                created_at INTEGER NOT NULL CHECK(created_at >= 0),
                updated_at INTEGER NOT NULL CHECK(updated_at >= created_at),
                provider_reference TEXT,
                PRIMARY KEY(owner_id, record_id)
            )"""
        )
        db.execSQL("CREATE INDEX wallet_history_owner_time_idx ON transaction_history(owner_id, updated_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 is the initial schema. Future migrations must be additive and tested.
        if (oldVersion < 1) onCreate(db)
    }

    @Synchronized
    fun saveDraft(draft: WalletPaymentDraft) {
        val values = ContentValues().apply {
            put("draft_id", draft.draftId)
            put("owner_id", draft.ownerId)
            put("recipient_ref", draft.terms.recipientReference)
            put("amount_minor", draft.terms.amount.minorUnits)
            put("fee_minor", draft.terms.fee.minorUnits)
            put("currency_code", draft.terms.amount.currency.code)
            put("currency_scale", draft.terms.amount.currency.minorUnitScale)
            put("created_at", draft.createdAtEpochMillis)
            put("expires_at", draft.expiresAtEpochMillis)
            val reviewed = draft.reviewedTerms
            if (reviewed == null) {
                putNull("reviewed_at")
                putNull("reviewed_recipient_ref")
                putNull("reviewed_amount_minor")
                putNull("reviewed_fee_minor")
                putNull("reviewed_currency_code")
                putNull("reviewed_currency_scale")
            } else {
                put("reviewed_at", requireNotNull(draft.reviewedAtEpochMillis))
                put("reviewed_recipient_ref", reviewed.recipientReference)
                put("reviewed_amount_minor", reviewed.amount.minorUnits)
                put("reviewed_fee_minor", reviewed.fee.minorUnits)
                put("reviewed_currency_code", reviewed.amount.currency.code)
                put("reviewed_currency_scale", reviewed.amount.currency.minorUnitScale)
            }
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.query(
                "payment_drafts", null, "owner_id=? AND draft_id=?",
                arrayOf(draft.ownerId, draft.draftId), null, null, null, "1"
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    val identical =
                        cursor.getString(cursor.getColumnIndexOrThrow("recipient_ref")) == draft.terms.recipientReference &&
                        cursor.getLong(cursor.getColumnIndexOrThrow("amount_minor")) == draft.terms.amount.minorUnits &&
                        cursor.getLong(cursor.getColumnIndexOrThrow("fee_minor")) == draft.terms.fee.minorUnits &&
                        cursor.getString(cursor.getColumnIndexOrThrow("currency_code")) == draft.terms.amount.currency.code &&
                        cursor.getInt(cursor.getColumnIndexOrThrow("currency_scale")) == draft.terms.amount.currency.minorUnitScale &&
                        cursor.getLong(cursor.getColumnIndexOrThrow("created_at")) == draft.createdAtEpochMillis &&
                        cursor.getLong(cursor.getColumnIndexOrThrow("expires_at")) == draft.expiresAtEpochMillis &&
                        nullableStringEquals(cursor, "reviewed_recipient_ref", draft.reviewedTerms?.recipientReference) &&
                        nullableLongEquals(cursor, "reviewed_at", draft.reviewedAtEpochMillis) &&
                        nullableLongEquals(cursor, "reviewed_amount_minor", draft.reviewedTerms?.amount?.minorUnits) &&
                        nullableLongEquals(cursor, "reviewed_fee_minor", draft.reviewedTerms?.fee?.minorUnits) &&
                        nullableStringEquals(cursor, "reviewed_currency_code", draft.reviewedTerms?.amount?.currency?.code) &&
                        nullableLongEquals(cursor, "reviewed_currency_scale", draft.reviewedTerms?.amount?.currency?.minorUnitScale?.toLong())
                    check(identical) {
                        "Wallet draft IDs are immutable; create a new draft ID when payment terms change."
                    }
                    db.setTransactionSuccessful()
                    return
                }
            }
            val result = db.insertOrThrow("payment_drafts", null, values)
            check(result != -1L) { "Wallet draft could not be saved." }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun android.database.Cursor.nullableStringEquals(column: String, expected: String?): Boolean {
        val index = getColumnIndexOrThrow(column)
        return if (expected == null) isNull(index) else !isNull(index) && getString(index) == expected
    }

    private fun android.database.Cursor.nullableLongEquals(column: String, expected: Long?): Boolean {
        val index = getColumnIndexOrThrow(column)
        return if (expected == null) isNull(index) else !isNull(index) && getLong(index) == expected
    }

    @Synchronized
    fun getDraft(ownerId: String, draftId: String): WalletPaymentDraft? {
        require(ownerId.isNotBlank() && draftId.isNotBlank())
        return readableDatabase.query(
            "payment_drafts", null, "owner_id=? AND draft_id=?", arrayOf(ownerId, draftId),
            null, null, null, "1"
        ).use { cursor ->
            if (!cursor.moveToFirst()) null else cursor.toDraft()
        }
    }

    @Synchronized
    fun listDrafts(ownerId: String): List<WalletPaymentDraft> {
        require(ownerId.isNotBlank())
        return readableDatabase.query(
            "payment_drafts", null, "owner_id=?", arrayOf(ownerId),
            null, null, "created_at DESC, draft_id ASC"
        ).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.toDraft()) }
        }
    }

    @Synchronized
    fun deleteDraft(ownerId: String, draftId: String): Boolean {
        require(ownerId.isNotBlank() && draftId.isNotBlank())
        return writableDatabase.delete(
            "payment_drafts", "owner_id=? AND draft_id=?", arrayOf(ownerId, draftId)
        ) == 1
    }

    /**
     * History rows are append-only display events. Reusing an ID with changed fields
     * is rejected rather than allowing a stale snapshot to overwrite a confirmed result.
     * A state change (including reversal/refund) must be recorded with a new record ID.
     */
    @Synchronized
    fun saveHistory(record: WalletHistoryRecord) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            var existingFound = false
            db.rawQuery(
                "SELECT owner_id, title, amount_minor, fee_minor, currency_code, currency_scale, " +
                    "payment_state, authoritative, created_at, updated_at, provider_reference " +
                    "FROM transaction_history WHERE record_id=?",
                arrayOf(record.recordId)
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    existingFound = true
                    check(cursor.getString(0) == record.ownerId) {
                        "Wallet history record ID is already bound to another owner."
                    }
                    val identical =
                        cursor.getString(1) == record.title &&
                        cursor.getLong(2) == record.amount.minorUnits &&
                        cursor.getLong(3) == record.fee.minorUnits &&
                        cursor.getString(4) == record.amount.currency.code &&
                        cursor.getInt(5) == record.amount.currency.minorUnitScale &&
                        cursor.getString(6) == record.state.name &&
                        (cursor.getInt(7) == 1) == record.authoritative &&
                        cursor.getLong(8) == record.createdAtEpochMillis &&
                        cursor.getLong(9) == record.updatedAtEpochMillis &&
                        cursor.getString(10) == record.providerReference
                    check(identical) {
                        "Wallet history is append-only; use a new record ID for each event or state change."
                    }
                }
            }
            if (!existingFound) {
                val values = ContentValues().apply {
                    put("record_id", record.recordId)
                    put("owner_id", record.ownerId)
                    put("title", record.title)
                    put("amount_minor", record.amount.minorUnits)
                    put("fee_minor", record.fee.minorUnits)
                    put("currency_code", record.amount.currency.code)
                    put("currency_scale", record.amount.currency.minorUnitScale)
                    put("payment_state", record.state.name)
                    put("authoritative", if (record.authoritative) 1 else 0)
                    put("created_at", record.createdAtEpochMillis)
                    put("updated_at", record.updatedAtEpochMillis)
                    if (record.providerReference == null) putNull("provider_reference")
                    else put("provider_reference", record.providerReference)
                }
                val result = db.insertWithOnConflict(
                    "transaction_history", null, values, SQLiteDatabase.CONFLICT_ABORT
                )
                check(result != -1L) { "Wallet history item could not be saved." }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun listHistory(ownerId: String, limit: Int = 100): List<WalletHistoryRecord> {
        require(ownerId.isNotBlank())
        require(limit in 1..500)
        return readableDatabase.query(
            "transaction_history", null, "owner_id=?", arrayOf(ownerId),
            null, null, "updated_at DESC, record_id ASC", limit.toString()
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val currency = WalletCurrency(
                        cursor.getString(cursor.getColumnIndexOrThrow("currency_code")),
                        cursor.getInt(cursor.getColumnIndexOrThrow("currency_scale"))
                    )
                    add(
                        WalletHistoryRecord(
                            recordId = cursor.getString(cursor.getColumnIndexOrThrow("record_id")),
                            ownerId = cursor.getString(cursor.getColumnIndexOrThrow("owner_id")),
                            title = cursor.getString(cursor.getColumnIndexOrThrow("title")),
                            amount = WalletMoney.ofMinorUnits(
                                cursor.getLong(cursor.getColumnIndexOrThrow("amount_minor")), currency
                            ),
                            fee = WalletMoney.ofMinorUnits(
                                cursor.getLong(cursor.getColumnIndexOrThrow("fee_minor")), currency
                            ),
                            state = WalletPaymentState.valueOf(
                                cursor.getString(cursor.getColumnIndexOrThrow("payment_state"))
                            ),
                            authoritative = cursor.getInt(cursor.getColumnIndexOrThrow("authoritative")) == 1,
                            createdAtEpochMillis = cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                            updatedAtEpochMillis = cursor.getLong(cursor.getColumnIndexOrThrow("updated_at")),
                            providerReference = cursor.getString(
                                cursor.getColumnIndexOrThrow("provider_reference")
                            )
                        )
                    )
                }
            }
        }
    }

    private fun android.database.Cursor.toDraft(): WalletPaymentDraft {
        val currency = WalletCurrency(
            getString(getColumnIndexOrThrow("currency_code")),
            getInt(getColumnIndexOrThrow("currency_scale"))
        )
        val reviewedAtIndex = getColumnIndexOrThrow("reviewed_at")
        val reviewedTerms = if (isNull(reviewedAtIndex)) null else {
            val reviewedCurrency = WalletCurrency(
                getString(getColumnIndexOrThrow("reviewed_currency_code")),
                getInt(getColumnIndexOrThrow("reviewed_currency_scale"))
            )
            WalletDraftTerms(
                recipientReference = getString(getColumnIndexOrThrow("reviewed_recipient_ref")),
                amount = WalletMoney.ofMinorUnits(
                    getLong(getColumnIndexOrThrow("reviewed_amount_minor")), reviewedCurrency
                ),
                fee = WalletMoney.ofMinorUnits(
                    getLong(getColumnIndexOrThrow("reviewed_fee_minor")), reviewedCurrency
                )
            )
        }
        return WalletPaymentDraft(
            draftId = getString(getColumnIndexOrThrow("draft_id")),
            ownerId = getString(getColumnIndexOrThrow("owner_id")),
            terms = WalletDraftTerms(
                recipientReference = getString(getColumnIndexOrThrow("recipient_ref")),
                amount = WalletMoney.ofMinorUnits(
                    getLong(getColumnIndexOrThrow("amount_minor")), currency
                ),
                fee = WalletMoney.ofMinorUnits(
                    getLong(getColumnIndexOrThrow("fee_minor")), currency
                )
            ),
            createdAtEpochMillis = getLong(getColumnIndexOrThrow("created_at")),
            expiresAtEpochMillis = getLong(getColumnIndexOrThrow("expires_at")),
            reviewedTerms = reviewedTerms,
            reviewedAtEpochMillis = if (isNull(reviewedAtIndex)) null else getLong(reviewedAtIndex)
        )
    }

    companion object {
        private const val DATABASE_NAME = "nearer_wallet_local.db"
        private const val DATABASE_VERSION = 1
    }
}

/**
 * History is a display/read model only. It does not create ledger entries or balances.
 * "authoritative" is a source assertion, not a cryptographic proof; callers must
 * construct terminal/provider states only from authenticated backend/provider events
 * after reconciliation. The Android client cannot establish this trust by itself.
 */
internal data class WalletHistoryRecord(
    val recordId: String,
    val ownerId: String,
    val title: String,
    val amount: WalletMoney,
    val fee: WalletMoney,
    val state: WalletPaymentState,
    val authoritative: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val providerReference: String? = null
) {
    init {
        require(recordId.isNotBlank() && ownerId.isNotBlank())
        require(title.isNotBlank() && title.length <= 80 && title.none { it.isISOControl() })
        require(amount.isPositive() && fee.minorUnits >= 0L)
        require(amount.currency == fee.currency)
        amount.plus(fee)
        require(createdAtEpochMillis >= 0L && updatedAtEpochMillis >= createdAtEpochMillis)
        require(
            providerReference == null ||
                providerReference.matches(Regex("[A-Za-z][A-Za-z0-9._:-]{0,127}"))
        ) { "Provider reference must be an opaque token, not account details or free text." }
        require(
            state !in setOf(
                WalletPaymentState.PENDING_PROVIDER,
                WalletPaymentState.SUCCEEDED,
                WalletPaymentState.FAILED,
                WalletPaymentState.REVERSED,
                WalletPaymentState.REFUNDED
            ) || authoritative
        ) { "Provider-dependent history states require authoritative confirmation." }
    }
}
