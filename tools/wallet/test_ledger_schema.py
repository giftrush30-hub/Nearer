"""Executable SQLite tests for the NeaRer Wallet reference ledger schema.

Run from the repository root with:
    python -m unittest tools.wallet.test_ledger_schema
"""

import sqlite3
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
SCHEMA = ROOT / "docs" / "wallet-ledger-reference-schema.sql"


class WalletLedgerSchemaTest(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(":memory:")
        self.db.execute("PRAGMA foreign_keys = ON")
        self.db.executescript(SCHEMA.read_text(encoding="utf-8"))

    def tearDown(self):
        self.db.close()

    def add_account(self, account_id, role="CUSTOMER_WALLET_LIABILITY",
                    status="OPEN", currency="NGN", value_class="REAL_MONEY",
                    owner_id="owner-1"):
        self.db.execute(
            """INSERT INTO wallet_accounts
               (account_id, owner_id, account_role, currency_code, value_class,
                account_status, created_at_ms)
               VALUES (?, ?, ?, ?, ?, ?, 1)""",
            (account_id, owner_id, role, currency, value_class, status),
        )

    def add_journal(self, journal_id, state="DRAFT", currency="NGN",
                    value_class="REAL_MONEY"):
        self.db.execute(
            """INSERT INTO wallet_journals
               (journal_id, operation_type, operation_reference, journal_state,
                currency_code, value_class, created_at_ms, posted_at_ms)
               VALUES (?, 'TRANSFER', ?, ?, ?, ?, 1, NULL)""",
            (journal_id, "operation-" + journal_id, state, currency, value_class),
        )

    def add_entry(self, entry_id, journal_id, account_id, direction, amount,
                  currency="NGN", value_class="REAL_MONEY"):
        self.db.execute(
            """INSERT INTO wallet_entries
               (entry_id, journal_id, account_id, direction, amount_minor,
                currency_code, value_class, created_at_ms)
               VALUES (?, ?, ?, ?, ?, ?, ?, 1)""",
            (entry_id, journal_id, account_id, direction, amount, currency, value_class),
        )

    def test_balanced_journal_posts_and_becomes_immutable(self):
        self.add_account("sender")
        self.add_account("recipient", owner_id="owner-2")
        self.add_journal("balanced")
        self.add_entry("debit", "balanced", "sender", "DEBIT", 12500)
        self.add_entry("credit", "balanced", "recipient", "CREDIT", 12500)

        self.db.execute(
            "UPDATE wallet_journals SET journal_state='POSTED', posted_at_ms=2 WHERE journal_id='balanced'"
        )
        state = self.db.execute(
            "SELECT journal_state FROM wallet_journals WHERE journal_id='balanced'"
        ).fetchone()[0]
        self.assertEqual("POSTED", state)

        with self.assertRaises(sqlite3.IntegrityError):
            self.db.execute("UPDATE wallet_entries SET amount_minor=1 WHERE entry_id='debit'")
        with self.assertRaises(sqlite3.IntegrityError):
            self.db.execute("DELETE FROM wallet_entries WHERE entry_id='debit'")
        with self.assertRaises(sqlite3.IntegrityError):
            self.add_entry("late", "balanced", "sender", "DEBIT", 1)

    def test_unbalanced_journal_cannot_post(self):
        self.add_account("sender")
        self.add_account("recipient", owner_id="owner-2")
        self.add_journal("unbalanced")
        self.add_entry("debit", "unbalanced", "sender", "DEBIT", 12500)
        self.add_entry("credit", "unbalanced", "recipient", "CREDIT", 12499)

        with self.assertRaises(sqlite3.IntegrityError):
            self.db.execute(
                "UPDATE wallet_journals SET journal_state='POSTED', posted_at_ms=2 WHERE journal_id='unbalanced'"
            )

    def test_journal_needs_at_least_two_entries_before_posting(self):
        self.add_account("sender")
        self.add_journal("one-entry")
        self.add_entry("debit", "one-entry", "sender", "DEBIT", 12500)

        with self.assertRaises(sqlite3.IntegrityError):
            self.db.execute(
                "UPDATE wallet_journals SET journal_state='POSTED', posted_at_ms=2 WHERE journal_id='one-entry'"
            )

    def test_frozen_account_cannot_receive_a_new_entry(self):
        self.add_account("frozen", status="FROZEN")
        self.add_journal("frozen-journal")
        with self.assertRaises(sqlite3.IntegrityError):
            self.add_entry("blocked", "frozen-journal", "frozen", "DEBIT", 100)

    def test_currency_and_value_class_must_match_account_and_journal(self):
        self.add_account("usd", currency="USD")
        self.add_account("points", value_class="LOYALTY_POINTS")
        self.add_journal("ngn-journal")

        with self.assertRaises(sqlite3.IntegrityError):
            self.add_entry("wrong-currency", "ngn-journal", "usd", "DEBIT", 100,
                           currency="USD")
        with self.assertRaises(sqlite3.IntegrityError):
            self.add_entry("wrong-class", "ngn-journal", "points", "DEBIT", 100,
                           value_class="LOYALTY_POINTS")

    def test_draft_entries_can_be_corrected_before_posting(self):
        self.add_account("sender")
        self.add_journal("draft-edit")
        self.add_entry("draft-entry", "draft-edit", "sender", "DEBIT", 100)
        self.db.execute("UPDATE wallet_entries SET amount_minor=200 WHERE entry_id='draft-entry'")
        self.db.execute("DELETE FROM wallet_entries WHERE entry_id='draft-entry'")
        count = self.db.execute(
            "SELECT COUNT(*) FROM wallet_entries WHERE journal_id='draft-edit'"
        ).fetchone()[0]
        self.assertEqual(0, count)


if __name__ == "__main__":
    unittest.main()
