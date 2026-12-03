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
        return WalletLocalDatabase(context)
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

        val reopened = WalletLocalDatabase(context)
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
                "history-3", "owner-a", "Transfer\\naccount 123",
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

}
