package com.nearer.app

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class WalletLocalDatabaseTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun database(): WalletLocalDatabase {
        context.deleteDatabase("nearer_wallet_local.db")
        return WalletLocalDatabase(context, TestWalletFieldCipher())
    }

    private fun draft(id: String = "draft-1", owner: String = "owner-a"): WalletPaymentDraft =
        WalletPaymentDraft(
            draftId = id,
            ownerId = owner,
            terms = WalletDraftTerms(
                "local-recipient-ref",
                WalletMoney.ofMinorUnits(25_000L, WalletCurrency.NGN),
                WalletMoney.ofMinorUnits(100L, WalletCurrency.NGN)
            ),
            createdAtEpochMillis = 1_000L,
            expiresAtEpochMillis = 10_000L
        )

    @Test
    fun draftPersistsWithReviewSnapshotAndSurvivesDatabaseReopen() {
        val db = database()
        val reviewed = draft().reviewCurrentTerms(2_000L, isOnline = true)
        db.saveDraft(reviewed)
        db.close()

        val reopened = WalletLocalDatabase(context, TestWalletFieldCipher())
        val restored = reopened.getDraft("owner-a", "draft-1")
        assertEquals(reviewed, restored)
        assertEquals(
            WalletDraftDecision.READY_FOR_EXPLICIT_SUBMISSION,
            requireNotNull(restored).evaluate(
                restored.terms, nowEpochMillis = 2_001L, isOnline = true
            )
        )
        reopened.close()
    }

    @Test
    fun draftIdIsImmutableAndIdenticalRetryIsIdempotent() {
        val db = database()
        val original = draft()
        db.saveDraft(original)
        db.saveDraft(original)
        assertEquals(listOf(original), db.listDrafts("owner-a"))

        val changedTerms = original.copy(
            terms = WalletDraftTerms(
                "different-recipient-ref",
                WalletMoney.ofMinorUnits(30_000L, WalletCurrency.NGN),
                WalletMoney.ofMinorUnits(100L, WalletCurrency.NGN)
            )
        )
        org.junit.Assert.assertThrows(IllegalStateException::class.java) {
            db.saveDraft(changedTerms)
        }
        assertEquals(original, db.getDraft("owner-a", "draft-1"))
        db.close()
    }

    @Test
    fun draftsAreOwnerScopedAndDeletionCannotCrossOwners() {
        val db = database()
        db.saveDraft(draft(owner = "owner-a"))
        db.saveDraft(draft(owner = "owner-b"))

        assertEquals(1, db.listDrafts("owner-a").size)
        assertNull(db.getDraft("owner-b", "missing"))
        assertFalse(db.deleteDraft("owner-c", "draft-1"))
        assertEquals(1, db.listDrafts("owner-a").size)
        assertTrue(db.deleteDraft("owner-a", "draft-1"))
        assertTrue(db.listDrafts("owner-a").isEmpty())
        db.close()
    }

    @Test
    fun historyIsOwnerScopedOrderedAndDoesNotCreateBalance() {
        val db = database()
        val older = WalletHistoryRecord(
            "history-1", "owner-a", "Airtime",
            WalletMoney.ofMinorUnits(1_000L, WalletCurrency.NGN),
            WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN),
            WalletPaymentState.SUBMITTED, false, 1_000L, 1_100L
        )
        val confirmed = older.copy(
            recordId = "history-2",
            title = "Provider confirmed transfer",
            state = WalletPaymentState.SUCCEEDED,
            authoritative = true,
            createdAtEpochMillis = 2_000L,
            updatedAtEpochMillis = 2_500L,
            providerReference = "provider-ref-123"
        )
        db.saveHistory(older)
        db.saveHistory(confirmed)
        db.saveHistory(older.copy(recordId = "history-3", ownerId = "owner-b", title = "Separate owner record"))

        val history = db.listHistory("owner-a")
        assertEquals(listOf("history-2", "history-1"), history.map { it.recordId })
        assertEquals(WalletPaymentState.SUCCEEDED, history.first().state)
        assertTrue(history.first().authoritative)
        assertEquals(1_000L, history.last().amount.minorUnits)
        assertEquals("Separate owner record", db.listHistory("owner-b").single().title)
        assertEquals(1, db.listHistory("owner-a", limit = 1).size)
        db.close()
    }

    @Test
    fun providerDependentHistoryCannotBeStoredAsUnconfirmed() {
        val db = database()
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            WalletHistoryRecord(
                "history-1", "owner-a", "Transfer",
                WalletMoney.ofMinorUnits(1_000L, WalletCurrency.NGN),
                WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN),
                WalletPaymentState.SUCCEEDED, false, 1_000L, 1_100L
            )
        }
        db.close()
    }

    @Test
    fun currencyMismatchAndInvalidHistoryAreRejected() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            WalletHistoryRecord(
                "history-1", "owner-a", "Transfer",
                WalletMoney.ofMinorUnits(1_000L, WalletCurrency.NGN),
                WalletMoney.ofMinorUnits(100L, WalletCurrency.USD),
                WalletPaymentState.DRAFT, false, 1_000L, 1_000L
            )
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            WalletHistoryRecord(
                "history-2", "owner-a", "Transfer",
                WalletMoney.ofMinorUnits(1_000L, WalletCurrency.NGN),
                WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN),
                WalletPaymentState.SUBMITTED, false, 1_000L, 1_000L,
                providerReference = "0123456789"
            )
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            WalletHistoryRecord(
                "history-3", "owner-a", "Transfer\naccount 123",
                WalletMoney.ofMinorUnits(1_000L, WalletCurrency.NGN),
                WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN),
                WalletPaymentState.SUBMITTED, false, 1_000L, 1_000L
            )
        }
    }
    @Test
    fun historyRowsAreAppendOnlyAndStaleSnapshotsCannotDowngradeSuccess() {
        val db = database()
        val confirmed = WalletHistoryRecord(
            "payment-1", "owner-a", "Provider confirmed transfer",
            WalletMoney.ofMinorUnits(1_000L, WalletCurrency.NGN),
            WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN),
            WalletPaymentState.SUCCEEDED, true, 1_000L, 2_000L, "provider-ref-1"
        )
        db.saveHistory(confirmed)
        org.junit.Assert.assertThrows(IllegalStateException::class.java) {
            db.saveHistory(confirmed.copy(
                state = WalletPaymentState.SUBMITTED,
                authoritative = false,
                updatedAtEpochMillis = 2_100L,
                providerReference = null
            ))
        }
        assertEquals(confirmed, db.listHistory("owner-a").single())
        db.close()
    }

    @Test
    fun historyRecordIdCannotBeReassignedToAnotherOwner() {
        val db = database()
        val original = WalletHistoryRecord(
            "payment-1", "owner-a", "Airtime",
            WalletMoney.ofMinorUnits(1_000L, WalletCurrency.NGN),
            WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN),
            WalletPaymentState.SUBMITTED, false, 1_000L, 1_100L
        )
        db.saveHistory(original)
        org.junit.Assert.assertThrows(IllegalStateException::class.java) {
            db.saveHistory(original.copy(ownerId = "owner-b"))
        }
        assertEquals(original, db.listHistory("owner-a").single())
        assertTrue(db.listHistory("owner-b").isEmpty())
        db.close()
    }

    @Test
    fun reversalAndRefundAreSeparateAppendOnlyHistoryEvents() {
        val db = database()
        val succeeded = WalletHistoryRecord(
            "payment-1", "owner-a", "Provider confirmed transfer",
            WalletMoney.ofMinorUnits(1_000L, WalletCurrency.NGN),
            WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN),
            WalletPaymentState.SUCCEEDED, true, 1_000L, 2_000L, "provider-ref-1"
        )
        val reversed = succeeded.copy(
            recordId = "reversal-event-1", title = "Transfer reversed",
            state = WalletPaymentState.REVERSED, createdAtEpochMillis = 3_000L,
            updatedAtEpochMillis = 3_000L, providerReference = "provider-reversal-1"
        )
        val refunded = succeeded.copy(
            recordId = "refund-event-1", title = "Transfer refunded",
            state = WalletPaymentState.REFUNDED, createdAtEpochMillis = 4_000L,
            updatedAtEpochMillis = 4_000L, providerReference = "provider-refund-1"
        )
        db.saveHistory(succeeded)
        db.saveHistory(reversed)
        db.saveHistory(refunded)
        val history = db.listHistory("owner-a")
        assertEquals(3, history.size)
        assertEquals(WalletPaymentState.SUCCEEDED, history.single { it.recordId == "payment-1" }.state)
        assertEquals(WalletPaymentState.REVERSED, history.single { it.recordId == "reversal-event-1" }.state)
        assertEquals(WalletPaymentState.REFUNDED, history.single { it.recordId == "refund-event-1" }.state)
        db.close()
    }

    @Test
    fun identicalHistoryRetryIsIdempotent() {
        val db = database()
        val record = WalletHistoryRecord(
            "payment-1", "owner-a", "Airtime",
            WalletMoney.ofMinorUnits(1_000L, WalletCurrency.NGN),
            WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN),
            WalletPaymentState.SUBMITTED, false, 1_000L, 1_100L
        )
        db.saveHistory(record)
        db.saveHistory(record)
        assertEquals(listOf(record), db.listHistory("owner-a"))
        db.close()
    }


    @Test
    fun sensitiveDraftAndHistoryFieldsAreEncryptedAtRestAndRoundTrip() {
        val db = database()
        val localDraft = draft()
        db.saveDraft(localDraft)
        val history = WalletHistoryRecord(
            "history-encrypted", "owner-a", "Private transfer label",
            WalletMoney.ofMinorUnits(2_000L, WalletCurrency.NGN),
            WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN),
            WalletPaymentState.SUBMITTED, false, 1_000L, 1_100L, "provider-ref-private"
        )
        db.saveHistory(history)

        db.readableDatabase.rawQuery(
            "SELECT recipient_ref, recipient_ref_cipher FROM payment_drafts WHERE draft_id=?",
            arrayOf(localDraft.draftId)
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("[encrypted]", cursor.getString(0))
            assertFalse(String(cursor.getBlob(1), Charsets.UTF_8).contains("local-recipient-ref"))
        }
        db.readableDatabase.rawQuery(
            "SELECT title, title_cipher, provider_reference, provider_reference_cipher " +
                "FROM transaction_history WHERE record_id=?",
            arrayOf(history.recordId)
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("[encrypted]", cursor.getString(0))
            assertFalse(String(cursor.getBlob(1), Charsets.UTF_8).contains("Private transfer label"))
            assertNull(cursor.getString(2))
            assertFalse(String(cursor.getBlob(3), Charsets.UTF_8).contains("provider-ref-private"))
        }

        assertEquals(localDraft, db.getDraft("owner-a", localDraft.draftId))
        assertEquals(history, db.listHistory("owner-a").single())
        db.close()
    }

    @Test
    fun walletFieldCipherAuthenticatesCiphertextAndRecordContext() {
        val cipher = TestWalletFieldCipher()
        val aad = "owner-a|draft-1|recipient".toByteArray()
        val encrypted = cipher.encrypt("bank-beneficiary-reference", aad)
        assertEquals("bank-beneficiary-reference", cipher.decrypt(encrypted, aad))
        assertFalse(String(encrypted, Charsets.UTF_8).contains("bank-beneficiary-reference"))

        val changed = encrypted.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        org.junit.Assert.assertThrows(javax.crypto.AEADBadTagException::class.java) {
            cipher.decrypt(changed, aad)
        }
        org.junit.Assert.assertThrows(javax.crypto.AEADBadTagException::class.java) {
            cipher.decrypt(encrypted, "owner-b|draft-1|recipient".toByteArray())
        }
    }

    @Test
    fun versionOnePlaintextDraftsAndHistoryAreEncryptedDuringMigration() {
        context.deleteDatabase("nearer_wallet_local.db")
        val path = context.getDatabasePath("nearer_wallet_local.db")
        path.parentFile?.mkdirs()
        val legacy = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(path, null)
        legacy.execSQL(
            """CREATE TABLE payment_drafts (
                draft_id TEXT NOT NULL, owner_id TEXT NOT NULL,
                recipient_ref TEXT NOT NULL CHECK(length(recipient_ref) BETWEEN 1 AND 128),
                amount_minor INTEGER NOT NULL CHECK(amount_minor > 0),
                fee_minor INTEGER NOT NULL CHECK(fee_minor >= 0),
                currency_code TEXT NOT NULL CHECK(length(currency_code) = 3),
                currency_scale INTEGER NOT NULL CHECK(currency_scale BETWEEN 0 AND 4),
                created_at INTEGER NOT NULL CHECK(created_at >= 0),
                expires_at INTEGER NOT NULL CHECK(expires_at > created_at),
                reviewed_at INTEGER, reviewed_recipient_ref TEXT, reviewed_amount_minor INTEGER,
                reviewed_fee_minor INTEGER, reviewed_currency_code TEXT, reviewed_currency_scale INTEGER,
                CHECK(
                    (reviewed_at IS NULL AND reviewed_recipient_ref IS NULL AND reviewed_amount_minor IS NULL
                     AND reviewed_fee_minor IS NULL AND reviewed_currency_code IS NULL AND reviewed_currency_scale IS NULL)
                    OR
                    (reviewed_at IS NOT NULL AND reviewed_recipient_ref IS NOT NULL AND reviewed_amount_minor IS NOT NULL
                     AND reviewed_fee_minor IS NOT NULL AND reviewed_currency_code IS NOT NULL AND reviewed_currency_scale IS NOT NULL)
                ), PRIMARY KEY(owner_id, draft_id)
            )"""
        )
        legacy.execSQL(
            """CREATE TABLE transaction_history (
                record_id TEXT NOT NULL, owner_id TEXT NOT NULL,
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
                provider_reference TEXT, PRIMARY KEY(owner_id, record_id)
            )"""
        )
        legacy.execSQL(
            "INSERT INTO payment_drafts (draft_id,owner_id,recipient_ref,amount_minor,fee_minor,currency_code,currency_scale,created_at,expires_at,reviewed_at,reviewed_recipient_ref,reviewed_amount_minor,reviewed_fee_minor,reviewed_currency_code,reviewed_currency_scale) " +
                "VALUES ('legacy-draft','owner-a','legacy-recipient',25000,100,'NGN',2,1000,10000,1500,'reviewed-recipient',24000,200,'NGN',2)"
        )
        legacy.execSQL(
            "INSERT INTO transaction_history (record_id,owner_id,title,amount_minor,fee_minor,currency_code,currency_scale,payment_state,authoritative,created_at,updated_at,provider_reference) " +
                "VALUES ('legacy-history','owner-a','Legacy transfer',25000,100,'NGN',2,'SUBMITTED',0,1000,1100,'legacy-provider-ref')"
        )
        legacy.version = 1
        legacy.close()

        val migrated = WalletLocalDatabase(context, TestWalletFieldCipher())
        val restoredDraft = requireNotNull(migrated.getDraft("owner-a", "legacy-draft"))
        assertEquals("legacy-recipient", restoredDraft.terms.recipientReference)
        assertEquals("reviewed-recipient", restoredDraft.reviewedTerms?.recipientReference)
        val restoredHistory = migrated.listHistory("owner-a").single()
        assertEquals("Legacy transfer", restoredHistory.title)
        assertEquals("legacy-provider-ref", restoredHistory.providerReference)
        assertEquals(WalletValueClass.REAL_MONEY, restoredHistory.valueClass)
        migrated.readableDatabase.rawQuery(
            "SELECT recipient_ref, recipient_ref_cipher, reviewed_recipient_ref, reviewed_recipient_ref_cipher " +
                "FROM payment_drafts WHERE draft_id='legacy-draft'",
            null
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("[encrypted]", cursor.getString(0))
            assertFalse(String(cursor.getBlob(1), Charsets.UTF_8).contains("legacy-recipient"))
            assertEquals("[encrypted]", cursor.getString(2))
            assertFalse(String(cursor.getBlob(3), Charsets.UTF_8).contains("reviewed-recipient"))
        }
        migrated.readableDatabase.rawQuery(
            "SELECT title, title_cipher, provider_reference, provider_reference_cipher " +
                "FROM transaction_history WHERE record_id='legacy-history'",
            null
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("[encrypted]", cursor.getString(0))
            assertFalse(String(cursor.getBlob(1), Charsets.UTF_8).contains("Legacy transfer"))
            assertNull(cursor.getString(2))
            assertFalse(String(cursor.getBlob(3), Charsets.UTF_8).contains("legacy-provider-ref"))
        }
        val migratedRequest = paymentRequest(id = "request-migrated", owner = "legacy-owner")
        migrated.savePaymentRequest(migratedRequest)
        assertEquals(migratedRequest, migrated.getPaymentRequest("legacy-owner", "request-migrated"))
        migrated.close()
    }


    @Test
    fun historyPersistsAndSeparatesWalletValueClasses() {
        val db = database()
        val money = WalletHistoryRecord(
            recordId = "money-record",
            ownerId = "owner-a",
            title = "Customer payment",
            amount = WalletMoney.ofMinorUnits(2_500L, WalletCurrency.NGN),
            fee = WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN),
            state = WalletPaymentState.SUBMITTED,
            authoritative = false,
            createdAtEpochMillis = 1_000L,
            updatedAtEpochMillis = 1_000L,
            valueClass = WalletValueClass.REAL_MONEY
        )
        val points = money.copy(
            recordId = "points-record",
            title = "Loyalty points earned",
            valueClass = WalletValueClass.LOYALTY_POINTS
        )
        db.saveHistory(money)
        db.saveHistory(points)

        val restored = db.listHistory("owner-a").associateBy { it.recordId }
        assertEquals(WalletValueClass.REAL_MONEY, restored.getValue("money-record").valueClass)
        assertEquals(WalletValueClass.LOYALTY_POINTS, restored.getValue("points-record").valueClass)

        org.junit.Assert.assertThrows(IllegalStateException::class.java) {
            db.saveHistory(points.copy(valueClass = WalletValueClass.GAME_REWARD))
        }
        db.close()
    }


    private fun paymentRequest(
        id: String = "request-0001",
        owner: String = "owner-a"
    ) = WalletPaymentRequestDraft(
        requestId = id,
        ownerId = owner,
        terms = WalletPaymentRequestTerms(
            requesterPublicId = "234567ABCDEF",
            targetPublicId = "789ABC234DEF",
            amount = WalletMoney.ofMinorUnits(12_500L, WalletCurrency.NGN),
            note = "Shared lunch"
        ),
        createdAtEpochMillis = 1_000L,
        expiresAtEpochMillis = 10_000L
    )

    @Test
    fun paymentRequestsPersistEncryptedAndSurviveReopen() {
        val db = database()
        val request = paymentRequest()
        db.savePaymentRequest(request)
        db.close()

        val reopened = WalletLocalDatabase(context, TestWalletFieldCipher())
        assertEquals(request, reopened.getPaymentRequest("owner-a", request.requestId))
        assertEquals(listOf(request), reopened.listPaymentRequests("owner-a"))
        reopened.readableDatabase.rawQuery(
            "SELECT requester_public_id, requester_public_id_cipher, target_public_id, target_public_id_cipher, note, note_cipher FROM payment_requests WHERE request_id=?",
            arrayOf(request.requestId)
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("[encrypted]", cursor.getString(0))
            assertEquals("[encrypted]", cursor.getString(2))
            assertEquals("[encrypted]", cursor.getString(4))
            assertFalse(String(cursor.getBlob(1), Charsets.UTF_8).contains("234567ABCDEF"))
            assertFalse(String(cursor.getBlob(3), Charsets.UTF_8).contains("789ABC234DEF"))
            assertFalse(String(cursor.getBlob(5), Charsets.UTF_8).contains("Shared lunch"))
        }
        reopened.close()
    }

    @Test
    fun paymentRequestsAreOwnerScopedAndDeleteCannotCrossOwners() {
        val db = database()
        db.savePaymentRequest(paymentRequest(owner = "owner-a"))
        db.savePaymentRequest(paymentRequest(owner = "owner-b"))
        assertEquals(1, db.listPaymentRequests("owner-a").size)
        assertNull(db.getPaymentRequest("owner-c", "request-0001"))
        assertFalse(db.deletePaymentRequest("owner-c", "request-0001"))
        assertTrue(db.deletePaymentRequest("owner-a", "request-0001"))
        assertTrue(db.listPaymentRequests("owner-a").isEmpty())
        assertEquals(1, db.listPaymentRequests("owner-b").size)
        db.close()
    }

    @Test
    fun paymentRequestRetryIsIdempotentButTermsAndReviewTimeAreImmutable() {
        val db = database()
        val request = paymentRequest()
        db.savePaymentRequest(request)
        db.savePaymentRequest(request)
        assertEquals(listOf(request), db.listPaymentRequests("owner-a"))
        org.junit.Assert.assertThrows(IllegalStateException::class.java) {
            db.savePaymentRequest(request.copy(
                terms = request.terms.copy(note = "Changed after saving")
            ))
        }
        val prepared = request.prepareForSharing(2_000L)
        db.savePaymentRequest(prepared)
        assertEquals(prepared, db.getPaymentRequest("owner-a", request.requestId))
        org.junit.Assert.assertThrows(IllegalStateException::class.java) {
            db.savePaymentRequest(prepared.copy(preparedAtEpochMillis = 2_500L))
        }
        db.close()
    }

    @Test
    fun paymentRequestCancellationIsStoredAsItsOwnStateAndCannotBeReopened() {
        val db = database()
        val prepared = paymentRequest().prepareForSharing(2_000L)
        db.savePaymentRequest(prepared)
        val cancelled = prepared.cancel()
        db.savePaymentRequest(cancelled)
        assertEquals(cancelled, db.getPaymentRequest("owner-a", prepared.requestId))
        org.junit.Assert.assertThrows(IllegalStateException::class.java) {
            db.savePaymentRequest(prepared)
        }
        db.close()
    }

    @Test
    fun openAmountRequestKeepsCurrencyAndNoTarget() {
        val db = database()
        val open = paymentRequest().copy(
            terms = WalletPaymentRequestTerms(
                requesterPublicId = "234567ABCDEF",
                amount = null,
                currency = WalletCurrency.NGN,
                note = ""
            )
        )
        db.savePaymentRequest(open)
        assertEquals(open, db.getPaymentRequest("owner-a", open.requestId))
        db.close()
    }

}
