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
        db.saveHistory(older.copy(ownerId = "owner-b", title = "Separate owner record"))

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
    }
}
