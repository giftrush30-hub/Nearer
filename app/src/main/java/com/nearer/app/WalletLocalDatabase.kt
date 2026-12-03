package com.nearer.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Device-local Wallet workspace storage.
 *
 * This database stores user-authored payment/request drafts and a minimal history projection.
 * It must never contain bank/card credentials, PINs, OTPs, full account numbers,
 * access tokens, or claim that a locally saved item is a settled payment.
 *
 * This is a private app-sandbox database, not an approved production financial
 * ledger. Production payment records must be reconciled against the authorised
 * provider/backend ledger and protected by the final security/backup design.
 */
internal class WalletLocalDatabase(
    context: Context,
    private val fieldCipher: WalletFieldCipher = AndroidKeystoreWalletFieldCipher(context)
) : SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE payment_drafts (
                draft_id TEXT NOT NULL,
                owner_id TEXT NOT NULL,
                recipient_ref TEXT NOT NULL CHECK(length(recipient_ref) BETWEEN 1 AND 128),
                recipient_ref_cipher BLOB NOT NULL,
                amount_minor INTEGER NOT NULL CHECK(amount_minor > 0),
                fee_minor INTEGER NOT NULL CHECK(fee_minor >= 0),
                currency_code TEXT NOT NULL CHECK(length(currency_code) = 3),
                currency_scale INTEGER NOT NULL CHECK(currency_scale BETWEEN 0 AND 4),
                created_at INTEGER NOT NULL CHECK(created_at >= 0),
                expires_at INTEGER NOT NULL CHECK(expires_at > created_at),
                reviewed_at INTEGER,
                reviewed_recipient_ref TEXT,
                reviewed_recipient_ref_cipher BLOB,
                reviewed_amount_minor INTEGER,
                reviewed_fee_minor INTEGER,
                reviewed_currency_code TEXT,
                reviewed_currency_scale INTEGER,
                encryption_version INTEGER NOT NULL CHECK(encryption_version = 1),
                CHECK(
                    (reviewed_at IS NULL AND reviewed_recipient_ref IS NULL
                     AND reviewed_recipient_ref_cipher IS NULL AND reviewed_amount_minor IS NULL
                     AND reviewed_fee_minor IS NULL AND reviewed_currency_code IS NULL
                     AND reviewed_currency_scale IS NULL)
                    OR
                    (reviewed_at IS NOT NULL AND reviewed_recipient_ref IS NOT NULL
                     AND reviewed_recipient_ref_cipher IS NOT NULL AND reviewed_amount_minor IS NOT NULL
                     AND reviewed_fee_minor IS NOT NULL AND reviewed_currency_code IS NOT NULL
                     AND reviewed_currency_scale IS NOT NULL)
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
                value_class TEXT NOT NULL CHECK(value_class IN ('REAL_MONEY','PROMOTIONAL_CREDIT','LOYALTY_POINTS','GAME_REWARD','DEPARTMENT_CREDIT')) DEFAULT 'REAL_MONEY',
                provider_reference TEXT,
                title_cipher BLOB NOT NULL,
                provider_reference_cipher BLOB,
                encryption_version INTEGER NOT NULL CHECK(encryption_version = 1),
                PRIMARY KEY(owner_id, record_id)
            )"""
        )
        db.execSQL("CREATE INDEX wallet_history_owner_time_idx ON transaction_history(owner_id, updated_at DESC)")
        createPaymentRequestTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 1) {
            onCreate(db)
        } else {
            if (oldVersion < 2) migrateVersionOneToTwo(db)
            if (oldVersion < 3) migrateVersionTwoToThree(db)
            if (oldVersion < 4) createPaymentRequestTable(db)
        }
    }

    /**
     * Encrypt legacy v1 recipient references, history titles and opaque provider
     * references in-place. The migration runs in SQLiteOpenHelper's upgrade
     * transaction; any key or authentication failure aborts it without discarding
     * the original database.
     */
    private fun migrateVersionOneToTwo(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE payment_drafts ADD COLUMN recipient_ref_cipher BLOB")
        db.execSQL("ALTER TABLE payment_drafts ADD COLUMN reviewed_recipient_ref_cipher BLOB")
        db.execSQL("ALTER TABLE payment_drafts ADD COLUMN encryption_version INTEGER NOT NULL DEFAULT 0")
        val drafts = db.rawQuery(
            "SELECT draft_id, owner_id, recipient_ref, reviewed_recipient_ref FROM payment_drafts",
            null
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        arrayOf(
                            cursor.getString(0), cursor.getString(1), cursor.getString(2),
                            if (cursor.isNull(3)) null else cursor.getString(3)
                        )
                    )
                }
            }
        }
        drafts.forEach { row ->
            val draftId = row[0] as String
            val ownerId = row[1] as String
            val recipient = row[2] as String
            val reviewed = row[3] as String?
            val values = ContentValues().apply {
                put("recipient_ref", ENCRYPTED_PLACEHOLDER)
                put("recipient_ref_cipher", fieldCipher.encrypt(recipient, aad(ownerId, draftId, FIELD_RECIPIENT)))
                if (reviewed == null) {
                    putNull("reviewed_recipient_ref")
                    putNull("reviewed_recipient_ref_cipher")
                } else {
                    put("reviewed_recipient_ref", ENCRYPTED_PLACEHOLDER)
                    put("reviewed_recipient_ref_cipher", fieldCipher.encrypt(reviewed, aad(ownerId, draftId, FIELD_REVIEWED_RECIPIENT)))
                }
                put("encryption_version", FIELD_ENCRYPTION_VERSION)
            }
            db.update("payment_drafts", values, "owner_id=? AND draft_id=?", arrayOf(ownerId, draftId))
        }

        db.execSQL("ALTER TABLE transaction_history ADD COLUMN title_cipher BLOB")
        db.execSQL("ALTER TABLE transaction_history ADD COLUMN provider_reference_cipher BLOB")
        db.execSQL("ALTER TABLE transaction_history ADD COLUMN encryption_version INTEGER NOT NULL DEFAULT 0")
        val history = db.rawQuery(
            "SELECT record_id, owner_id, title, provider_reference FROM transaction_history",
            null
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        arrayOf(
                            cursor.getString(0), cursor.getString(1), cursor.getString(2),
                            if (cursor.isNull(3)) null else cursor.getString(3)
                        )
                    )
                }
            }
        }
        history.forEach { row ->
            val recordId = row[0] as String
            val ownerId = row[1] as String
            val title = row[2] as String
            val providerReference = row[3] as String?
            val values = ContentValues().apply {
                put("title", ENCRYPTED_PLACEHOLDER)
                put("title_cipher", fieldCipher.encrypt(title, aad(ownerId, recordId, FIELD_TITLE)))
                putNull("provider_reference")
                if (providerReference == null) putNull("provider_reference_cipher")
                else put("provider_reference_cipher", fieldCipher.encrypt(providerReference, aad(ownerId, recordId, FIELD_PROVIDER_REFERENCE)))
                put("encryption_version", FIELD_ENCRYPTION_VERSION)
            }
            db.update("transaction_history", values, "owner_id=? AND record_id=?", arrayOf(ownerId, recordId))
        }
    }

    /** Creates the owner-scoped, encrypted local request store for schema v4. */
    private fun createPaymentRequestTable(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE payment_requests (
                request_id TEXT NOT NULL,
                owner_id TEXT NOT NULL,
                requester_public_id TEXT NOT NULL,
                requester_public_id_cipher BLOB NOT NULL,
                target_public_id TEXT,
                target_public_id_cipher BLOB,
                amount_minor INTEGER CHECK(amount_minor IS NULL OR amount_minor > 0),
                currency_code TEXT NOT NULL CHECK(length(currency_code) = 3),
                currency_scale INTEGER NOT NULL CHECK(currency_scale BETWEEN 0 AND 4),
                note TEXT NOT NULL,
                note_cipher BLOB NOT NULL,
                created_at INTEGER NOT NULL CHECK(created_at >= 0),
                expires_at INTEGER NOT NULL CHECK(expires_at > created_at),
                request_state TEXT NOT NULL CHECK(request_state IN ('DRAFT','READY_TO_SHARE','EXPIRED','CANCELLED')),
                prepared_at INTEGER,
                encryption_version INTEGER NOT NULL CHECK(encryption_version = 1),
                CHECK((target_public_id IS NULL AND target_public_id_cipher IS NULL)
                   OR (target_public_id IS NOT NULL AND target_public_id_cipher IS NOT NULL)),
                CHECK((request_state = 'READY_TO_SHARE' AND prepared_at IS NOT NULL)
                   OR (request_state != 'READY_TO_SHARE' AND prepared_at IS NULL)),
                PRIMARY KEY(owner_id, request_id)
            )"""
        )
        db.execSQL("CREATE INDEX wallet_requests_owner_time_idx ON payment_requests(owner_id, created_at DESC)")
    }

    /** Existing v2 history rows are conservatively classified as real money. */
    private fun migrateVersionTwoToThree(db: SQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE transaction_history ADD COLUMN value_class TEXT NOT NULL DEFAULT 'REAL_MONEY' " +
                "CHECK(value_class IN ('REAL_MONEY','PROMOTIONAL_CREDIT','LOYALTY_POINTS','GAME_REWARD','DEPARTMENT_CREDIT'))"
        )
    }

    private fun aad(ownerId: String, recordId: String, field: String): ByteArray {
        // Length-prefix each component so identifiers containing separators cannot
        // collide. Include a fixed domain/version prefix to prevent cross-purpose reuse.
        val prefix = "nearer-wallet-field-v1".toByteArray(Charsets.UTF_8)
        val owner = ownerId.toByteArray(Charsets.UTF_8)
        val record = recordId.toByteArray(Charsets.UTF_8)
        val fieldName = field.toByteArray(Charsets.UTF_8)
        return java.nio.ByteBuffer.allocate(
            16 + prefix.size + owner.size + record.size + fieldName.size
        )
            .putInt(prefix.size).put(prefix)
            .putInt(owner.size).put(owner)
            .putInt(record.size).put(record)
            .putInt(fieldName.size).put(fieldName)
            .array()
    }

    private fun decryptDraftField(cursor: android.database.Cursor, column: String, ownerId: String, draftId: String, field: String): String? {
        check(cursor.getInt(cursor.getColumnIndexOrThrow("encryption_version")) == FIELD_ENCRYPTION_VERSION) {
            "Wallet draft encryption version is unsupported; data was not reset."
        }
        val index = cursor.getColumnIndexOrThrow(column)
        if (cursor.isNull(index)) return null
        return fieldCipher.decrypt(cursor.getBlob(index), aad(ownerId, draftId, field))
    }

    private fun decryptHistoryField(cursor: android.database.Cursor, column: String, ownerId: String, recordId: String, field: String): String? {
        check(cursor.getInt(cursor.getColumnIndexOrThrow("encryption_version")) == FIELD_ENCRYPTION_VERSION) {
            "Wallet history encryption version is unsupported; data was not reset."
        }
        val index = cursor.getColumnIndexOrThrow(column)
        if (cursor.isNull(index)) return null
        return fieldCipher.decrypt(cursor.getBlob(index), aad(ownerId, recordId, field))
    }


    /**
     * Saves a local request only. Even a reviewed request is NOT SENT until a
     * separate Messaging/Share action explicitly transmits it.
     */
    @Synchronized
    fun savePaymentRequest(request: WalletPaymentRequestDraft) {
        val values = ContentValues().apply {
            put("request_id", request.requestId)
            put("owner_id", request.ownerId)
            put("requester_public_id", ENCRYPTED_PLACEHOLDER)
            put("requester_public_id_cipher", fieldCipher.encrypt(
                request.terms.requesterPublicId,
                aad(request.ownerId, request.requestId, FIELD_REQUEST_REQUESTER)
            ))
            if (request.terms.targetPublicId == null) {
                putNull("target_public_id")
                putNull("target_public_id_cipher")
            } else {
                put("target_public_id", ENCRYPTED_PLACEHOLDER)
                put("target_public_id_cipher", fieldCipher.encrypt(
                    request.terms.targetPublicId,
                    aad(request.ownerId, request.requestId, FIELD_REQUEST_TARGET)
                ))
            }
            if (request.terms.amount == null) putNull("amount_minor")
            else put("amount_minor", request.terms.amount.minorUnits)
            put("currency_code", request.terms.currency.code)
            put("currency_scale", request.terms.currency.minorUnitScale)
            put("note", ENCRYPTED_PLACEHOLDER)
            put("note_cipher", fieldCipher.encrypt(
                request.terms.note, aad(request.ownerId, request.requestId, FIELD_REQUEST_NOTE)
            ))
            put("created_at", request.createdAtEpochMillis)
            put("expires_at", request.expiresAtEpochMillis)
            put("request_state", request.state.name)
            if (request.preparedAtEpochMillis == null) putNull("prepared_at")
            else put("prepared_at", request.preparedAtEpochMillis)
            put("encryption_version", FIELD_ENCRYPTION_VERSION)
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.query(
                "payment_requests", null, "owner_id=? AND request_id=?",
                arrayOf(request.ownerId, request.requestId), null, null, null, "1"
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    val existing = cursor.toPaymentRequest()
                    val sameTerms = existing.terms == request.terms &&
                        existing.createdAtEpochMillis == request.createdAtEpochMillis &&
                        existing.expiresAtEpochMillis == request.expiresAtEpochMillis &&
                        (existing.state != request.state ||
                            existing.preparedAtEpochMillis == request.preparedAtEpochMillis)
                    check(sameTerms) {
                        "Request IDs are immutable; create a new request when details change."
                    }
                    val allowed = existing.state == request.state ||
                        (existing.state == WalletPaymentRequestState.DRAFT &&
                            request.state in setOf(WalletPaymentRequestState.READY_TO_SHARE, WalletPaymentRequestState.CANCELLED)) ||
                        (existing.state == WalletPaymentRequestState.READY_TO_SHARE &&
                            request.state == WalletPaymentRequestState.CANCELLED)
                    check(allowed) { "This request cannot move back to an earlier step." }
                    if (existing.state != request.state) {
                        val changed = db.update(
                            "payment_requests", values, "owner_id=? AND request_id=?",
                            arrayOf(request.ownerId, request.requestId)
                        )
                        check(changed == 1) { "Request could not be updated." }
                    }
                    db.setTransactionSuccessful()
                    return
                }
            }
            val inserted = db.insertOrThrow("payment_requests", null, values)
            check(inserted != -1L) { "Request could not be saved." }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun getPaymentRequest(ownerId: String, requestId: String): WalletPaymentRequestDraft? {
        require(ownerId.isNotBlank() && requestId.isNotBlank())
        return readableDatabase.query(
            "payment_requests", null, "owner_id=? AND request_id=?",
            arrayOf(ownerId, requestId), null, null, null, "1"
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toPaymentRequest() else null }
    }

    @Synchronized
    fun listPaymentRequests(ownerId: String, limit: Int = 100): List<WalletPaymentRequestDraft> {
        require(ownerId.isNotBlank())
        require(limit in 1..500)
        return readableDatabase.query(
            "payment_requests", null, "owner_id=?", arrayOf(ownerId),
            null, null, "created_at DESC, request_id ASC", limit.toString()
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toPaymentRequest()) } }
    }

    @Synchronized
    fun deletePaymentRequest(ownerId: String, requestId: String): Boolean {
        require(ownerId.isNotBlank() && requestId.isNotBlank())
        return writableDatabase.delete(
            "payment_requests", "owner_id=? AND request_id=?", arrayOf(ownerId, requestId)
        ) == 1
    }

    private fun android.database.Cursor.toPaymentRequest(): WalletPaymentRequestDraft {
        val owner = getString(getColumnIndexOrThrow("owner_id"))
        val id = getString(getColumnIndexOrThrow("request_id"))
        check(getInt(getColumnIndexOrThrow("encryption_version")) == FIELD_ENCRYPTION_VERSION) {
            "Wallet request encryption version is unsupported; data was not reset."
        }
        fun decrypt(column: String, field: String): String? {
            val index = getColumnIndexOrThrow(column)
            return if (isNull(index)) null else fieldCipher.decrypt(getBlob(index), aad(owner, id, field))
        }
        val currency = WalletCurrency(
            getString(getColumnIndexOrThrow("currency_code")),
            getInt(getColumnIndexOrThrow("currency_scale"))
        )
        val amountIndex = getColumnIndexOrThrow("amount_minor")
        val preparedIndex = getColumnIndexOrThrow("prepared_at")
        return WalletPaymentRequestDraft(
            requestId = id,
            ownerId = owner,
            terms = WalletPaymentRequestTerms(
                requesterPublicId = requireNotNull(decrypt("requester_public_id_cipher", FIELD_REQUEST_REQUESTER)),
                targetPublicId = decrypt("target_public_id_cipher", FIELD_REQUEST_TARGET),
                amount = if (isNull(amountIndex)) null else WalletMoney.ofMinorUnits(getLong(amountIndex), currency),
                currency = currency,
                note = requireNotNull(decrypt("note_cipher", FIELD_REQUEST_NOTE))
            ),
            createdAtEpochMillis = getLong(getColumnIndexOrThrow("created_at")),
            expiresAtEpochMillis = getLong(getColumnIndexOrThrow("expires_at")),
            state = WalletPaymentRequestState.valueOf(getString(getColumnIndexOrThrow("request_state"))),
            preparedAtEpochMillis = if (isNull(preparedIndex)) null else getLong(preparedIndex)
        )
    }

    @Synchronized
    fun saveDraft(draft: WalletPaymentDraft) {
        val values = ContentValues().apply {
            put("draft_id", draft.draftId)
            put("owner_id", draft.ownerId)
            put("recipient_ref", ENCRYPTED_PLACEHOLDER)
            put("recipient_ref_cipher", fieldCipher.encrypt(
                draft.terms.recipientReference, aad(draft.ownerId, draft.draftId, FIELD_RECIPIENT)
            ))
            put("encryption_version", FIELD_ENCRYPTION_VERSION)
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
                putNull("reviewed_recipient_ref_cipher")
                putNull("reviewed_amount_minor")
                putNull("reviewed_fee_minor")
                putNull("reviewed_currency_code")
                putNull("reviewed_currency_scale")
            } else {
                put("reviewed_at", requireNotNull(draft.reviewedAtEpochMillis))
                put("reviewed_recipient_ref", ENCRYPTED_PLACEHOLDER)
                put("reviewed_recipient_ref_cipher", fieldCipher.encrypt(
                    reviewed.recipientReference, aad(draft.ownerId, draft.draftId, FIELD_REVIEWED_RECIPIENT)
                ))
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
                        decryptDraftField(cursor, "recipient_ref_cipher", draft.ownerId, draft.draftId, FIELD_RECIPIENT) == draft.terms.recipientReference &&
                        cursor.getLong(cursor.getColumnIndexOrThrow("amount_minor")) == draft.terms.amount.minorUnits &&
                        cursor.getLong(cursor.getColumnIndexOrThrow("fee_minor")) == draft.terms.fee.minorUnits &&
                        cursor.getString(cursor.getColumnIndexOrThrow("currency_code")) == draft.terms.amount.currency.code &&
                        cursor.getInt(cursor.getColumnIndexOrThrow("currency_scale")) == draft.terms.amount.currency.minorUnitScale &&
                        cursor.getLong(cursor.getColumnIndexOrThrow("created_at")) == draft.createdAtEpochMillis &&
                        cursor.getLong(cursor.getColumnIndexOrThrow("expires_at")) == draft.expiresAtEpochMillis &&
                        decryptDraftField(cursor, "reviewed_recipient_ref_cipher", draft.ownerId, draft.draftId, FIELD_REVIEWED_RECIPIENT) == draft.reviewedTerms?.recipientReference &&
                        cursor.nullableLongEquals("reviewed_at", draft.reviewedAtEpochMillis) &&
                        cursor.nullableLongEquals("reviewed_amount_minor", draft.reviewedTerms?.amount?.minorUnits) &&
                        cursor.nullableLongEquals("reviewed_fee_minor", draft.reviewedTerms?.fee?.minorUnits) &&
                        cursor.nullableStringEquals("reviewed_currency_code", draft.reviewedTerms?.amount?.currency?.code) &&
                        cursor.nullableLongEquals("reviewed_currency_scale", draft.reviewedTerms?.amount?.currency?.minorUnitScale?.toLong())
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
                "SELECT owner_id, title_cipher, amount_minor, fee_minor, currency_code, currency_scale, " +
                    "payment_state, authoritative, created_at, updated_at, provider_reference_cipher, encryption_version, value_class " +
                    "FROM transaction_history WHERE record_id=?",
                arrayOf(record.recordId)
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    existingFound = true
                    check(cursor.getString(0) == record.ownerId) {
                        "Wallet history record ID is already bound to another owner."
                    }
                    val identical =
                        decryptHistoryField(cursor, "title_cipher", record.ownerId, record.recordId, FIELD_TITLE) == record.title &&
                        cursor.getLong(2) == record.amount.minorUnits &&
                        cursor.getLong(3) == record.fee.minorUnits &&
                        cursor.getString(4) == record.amount.currency.code &&
                        cursor.getInt(5) == record.amount.currency.minorUnitScale &&
                        cursor.getString(6) == record.state.name &&
                        (cursor.getInt(7) == 1) == record.authoritative &&
                        cursor.getLong(8) == record.createdAtEpochMillis &&
                        cursor.getLong(9) == record.updatedAtEpochMillis &&
                        decryptHistoryField(cursor, "provider_reference_cipher", record.ownerId, record.recordId, FIELD_PROVIDER_REFERENCE) == record.providerReference &&
                        cursor.getString(12) == record.valueClass.name
                    check(identical) {
                        "Wallet history is append-only; use a new record ID for each event or state change."
                    }
                }
            }
            if (!existingFound) {
                val values = ContentValues().apply {
                    put("record_id", record.recordId)
                    put("owner_id", record.ownerId)
                    put("title", ENCRYPTED_PLACEHOLDER)
                    put("title_cipher", fieldCipher.encrypt(
                        record.title, aad(record.ownerId, record.recordId, FIELD_TITLE)
                    ))
                    put("encryption_version", FIELD_ENCRYPTION_VERSION)
                    put("amount_minor", record.amount.minorUnits)
                    put("fee_minor", record.fee.minorUnits)
                    put("currency_code", record.amount.currency.code)
                    put("currency_scale", record.amount.currency.minorUnitScale)
                    put("payment_state", record.state.name)
                    put("value_class", record.valueClass.name)
                    put("authoritative", if (record.authoritative) 1 else 0)
                    put("created_at", record.createdAtEpochMillis)
                    put("updated_at", record.updatedAtEpochMillis)
                    putNull("provider_reference")
                    if (record.providerReference == null) putNull("provider_reference_cipher")
                    else put("provider_reference_cipher", fieldCipher.encrypt(
                        record.providerReference, aad(record.ownerId, record.recordId, FIELD_PROVIDER_REFERENCE)
                    ))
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
                            title = requireNotNull(decryptHistoryField(
                                cursor, "title_cipher",
                                cursor.getString(cursor.getColumnIndexOrThrow("owner_id")),
                                cursor.getString(cursor.getColumnIndexOrThrow("record_id")),
                                FIELD_TITLE
                            )),
                            amount = WalletMoney.ofMinorUnits(
                                cursor.getLong(cursor.getColumnIndexOrThrow("amount_minor")), currency
                            ),
                            fee = WalletMoney.ofMinorUnits(
                                cursor.getLong(cursor.getColumnIndexOrThrow("fee_minor")), currency
                            ),
                            state = WalletPaymentState.valueOf(
                                cursor.getString(cursor.getColumnIndexOrThrow("payment_state"))
                            ),
                            valueClass = WalletValueClass.valueOf(
                                cursor.getString(cursor.getColumnIndexOrThrow("value_class"))
                            ),
                            authoritative = cursor.getInt(cursor.getColumnIndexOrThrow("authoritative")) == 1,
                            createdAtEpochMillis = cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                            updatedAtEpochMillis = cursor.getLong(cursor.getColumnIndexOrThrow("updated_at")),
                            providerReference = decryptHistoryField(
                                cursor, "provider_reference_cipher",
                                cursor.getString(cursor.getColumnIndexOrThrow("owner_id")),
                                cursor.getString(cursor.getColumnIndexOrThrow("record_id")),
                                FIELD_PROVIDER_REFERENCE
                            )
                        )
                    )
                }
            }
        }
    }

    private fun android.database.Cursor.toDraft(): WalletPaymentDraft {
        val ownerId = getString(getColumnIndexOrThrow("owner_id"))
        val draftId = getString(getColumnIndexOrThrow("draft_id"))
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
                recipientReference = requireNotNull(decryptDraftField(
                    this, "reviewed_recipient_ref_cipher", ownerId, draftId, FIELD_REVIEWED_RECIPIENT
                )),
                amount = WalletMoney.ofMinorUnits(
                    getLong(getColumnIndexOrThrow("reviewed_amount_minor")), reviewedCurrency
                ),
                fee = WalletMoney.ofMinorUnits(
                    getLong(getColumnIndexOrThrow("reviewed_fee_minor")), reviewedCurrency
                )
            )
        }
        return WalletPaymentDraft(
            draftId = draftId,
            ownerId = ownerId,
            terms = WalletDraftTerms(
                recipientReference = requireNotNull(decryptDraftField(
                    this, "recipient_ref_cipher", ownerId, draftId, FIELD_RECIPIENT
                )),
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
        private const val DATABASE_VERSION = 4
        private const val ENCRYPTED_PLACEHOLDER = "[encrypted]"
        private const val FIELD_ENCRYPTION_VERSION = 1
        private const val FIELD_RECIPIENT = "recipient"
        private const val FIELD_REVIEWED_RECIPIENT = "reviewed_recipient"
        private const val FIELD_TITLE = "title"
        private const val FIELD_PROVIDER_REFERENCE = "provider_reference"
        private const val FIELD_REQUEST_REQUESTER = "request_requester"
        private const val FIELD_REQUEST_TARGET = "request_target"
        private const val FIELD_REQUEST_NOTE = "request_note"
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
    val providerReference: String? = null,
    val valueClass: WalletValueClass = WalletValueClass.REAL_MONEY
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
