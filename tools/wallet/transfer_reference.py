"""Executable test-only internal Wallet transfer reference.

Uses the repository's guarded SQLite ledger schema. Synthetic data only:
this module is not an API, does not connect to Paystack and moves no real money.
"""
from __future__ import annotations

import hashlib
import json
import sqlite3
import time
import uuid
from pathlib import Path
from typing import Any


ROOT = Path(__file__).resolve().parents[2]
DEFAULT_SCHEMA = ROOT / "docs" / "wallet-ledger-reference-schema.sql"


class TransferRejected(ValueError):
    def __init__(self, code: str, message: str):
        super().__init__(message)
        self.code = code


class WalletTransferReference:
    def __init__(self, database: str | Path, schema_path: str | Path = DEFAULT_SCHEMA):
        self.database = str(database)
        self.schema_path = Path(schema_path)
        with self._connect() as db:
            db.executescript(self.schema_path.read_text(encoding="utf-8"))

    def _connect(self) -> sqlite3.Connection:
        db = sqlite3.connect(self.database, timeout=15, isolation_level=None)
        db.execute("PRAGMA foreign_keys = ON")
        db.execute("PRAGMA busy_timeout = 15000")
        return db

    @staticmethod
    def _fingerprint(sender_account_id: str, recipient_account_id: str,
                     amount_minor: int, currency: str) -> str:
        semantic_request = {
            "version": 1,
            "operationType": "TRANSFER",
            "senderAccountId": sender_account_id,
            "recipientAccountId": recipient_account_id,
            "amountMinor": amount_minor,
            "currency": currency,
        }
        canonical = json.dumps(
            semantic_request, sort_keys=True, separators=(",", ":"), ensure_ascii=False
        )
        return hashlib.sha256(canonical.encode("utf-8")).hexdigest()

    def _balance(self, db: sqlite3.Connection, account_id: str) -> int:
        row = db.execute(
            """SELECT COALESCE(SUM(
                   CASE WHEN e.direction='CREDIT' THEN e.amount_minor
                        ELSE -e.amount_minor END
               ), 0)
               FROM wallet_entries e
               JOIN wallet_journals j ON j.journal_id=e.journal_id
               WHERE e.account_id=? AND j.journal_state IN ('POSTED','REVERSED')""",
            (account_id,),
        ).fetchone()
        return int(row[0])

    def balance_minor(self, account_id: str) -> int:
        with self._connect() as db:
            return self._balance(db, account_id)

    def transfer(self, *, authenticated_owner_id: str, sender_account_id: str,
                 recipient_account_id: str, amount_minor: int,
                 idempotency_key: str, currency: str = "NGN") -> dict[str, Any]:
        if not authenticated_owner_id or not authenticated_owner_id.strip():
            raise TransferRejected("AUTHENTICATION_REQUIRED", "An authenticated owner is required.")
        if not isinstance(idempotency_key, str) or not 16 <= len(idempotency_key) <= 128:
            raise TransferRejected("INVALID_IDEMPOTENCY_KEY", "The request key must be 16 to 128 characters.")
        if not isinstance(amount_minor, int) or isinstance(amount_minor, bool) or amount_minor <= 0:
            raise TransferRejected("INVALID_AMOUNT", "Amount must be a positive integer number of kobo.")
        if currency != "NGN":
            raise TransferRejected("UNSUPPORTED_CURRENCY", "Only NGN is supported by this reference ledger.")

        fingerprint = self._fingerprint(
            sender_account_id, recipient_account_id, amount_minor, currency
        )
        db = self._connect()
        try:
            db.execute("BEGIN IMMEDIATE")
            prior = db.execute(
                """SELECT request_sha256, operation_state, result_journal_id
                   FROM wallet_idempotency
                   WHERE owner_id=? AND operation_type='TRANSFER' AND idempotency_key=?""",
                (authenticated_owner_id, idempotency_key),
            ).fetchone()
            if prior:
                if prior[0] != fingerprint:
                    raise TransferRejected(
                        "IDEMPOTENCY_KEY_REUSED",
                        "This request key was already used for different transfer details.",
                    )
                db.execute("COMMIT")
                return {
                    "state": prior[1],
                    "journal_id": prior[2],
                    "replayed": True,
                }

            accounts = {}
            for account_id in (sender_account_id, recipient_account_id):
                row = db.execute(
                    """SELECT owner_id, account_role, account_status, currency_code, value_class
                       FROM wallet_accounts WHERE account_id=?""",
                    (account_id,),
                ).fetchone()
                if row is None:
                    raise TransferRejected("ACCOUNT_NOT_FOUND", "A wallet account could not be found.")
                accounts[account_id] = row

            sender = accounts[sender_account_id]
            recipient = accounts[recipient_account_id]
            if sender_account_id == recipient_account_id:
                raise TransferRejected("SELF_TRANSFER", "Sender and recipient accounts must differ.")
            if sender[0] != authenticated_owner_id:
                raise TransferRejected("SENDER_OWNERSHIP_MISMATCH", "The sender account does not belong to the signed-in user.")
            if sender[0].strip().casefold() == recipient[0].strip().casefold():
                raise TransferRejected("SELF_TRANSFER", "You cannot transfer to another account you own.")
            if sender[1] != "CUSTOMER_WALLET_LIABILITY" or recipient[1] != "CUSTOMER_WALLET_LIABILITY":
                raise TransferRejected("INVALID_ACCOUNT_ROLE", "Both accounts must be customer Wallet accounts.")
            if sender[2] != "OPEN" or recipient[2] != "OPEN":
                raise TransferRejected("ACCOUNT_UNAVAILABLE", "Both Wallet accounts must be open.")
            if sender[3] != currency or recipient[3] != currency:
                raise TransferRejected("CURRENCY_MISMATCH", "Both Wallet accounts must use the same currency.")
            if sender[4] != "REAL_MONEY" or recipient[4] != "REAL_MONEY":
                raise TransferRejected("VALUE_CLASS_MISMATCH", "This transfer only supports real-money Wallet accounts.")

            available = self._balance(db, sender_account_id)
            if available < amount_minor:
                raise TransferRejected("INSUFFICIENT_FUNDS", "There is not enough available balance.")

            now = time.time_ns() // 1_000_000
            journal_id = str(uuid.uuid4())
            operation_reference = "transfer:" + authenticated_owner_id + ":" + idempotency_key
            db.execute(
                """INSERT INTO wallet_idempotency
                   (owner_id, operation_type, idempotency_key, request_sha256,
                    operation_state, result_journal_id, created_at_ms, updated_at_ms)
                   VALUES (?, 'TRANSFER', ?, ?, 'PROCESSING', NULL, ?, ?)""",
                (authenticated_owner_id, idempotency_key, fingerprint, now, now),
            )
            db.execute(
                """INSERT INTO wallet_journals
                   (journal_id, operation_type, operation_reference, journal_state,
                    currency_code, value_class, created_at_ms, posted_at_ms)
                   VALUES (?, 'TRANSFER', ?, 'DRAFT', ?, 'REAL_MONEY', ?, NULL)""",
                (journal_id, operation_reference, currency, now),
            )
            db.executemany(
                """INSERT INTO wallet_entries
                   (entry_id, journal_id, account_id, direction, amount_minor,
                    currency_code, value_class, created_at_ms)
                   VALUES (?, ?, ?, ?, ?, ?, 'REAL_MONEY', ?)""",
                [
                    (str(uuid.uuid4()), journal_id, sender_account_id, "DEBIT", amount_minor, currency, now),
                    (str(uuid.uuid4()), journal_id, recipient_account_id, "CREDIT", amount_minor, currency, now),
                ],
            )
            db.execute(
                "UPDATE wallet_journals SET journal_state='POSTED', posted_at_ms=? WHERE journal_id=?",
                (now, journal_id),
            )
            db.execute(
                """UPDATE wallet_idempotency
                   SET operation_state='POSTED', result_journal_id=?, updated_at_ms=?
                   WHERE owner_id=? AND operation_type='TRANSFER' AND idempotency_key=?""",
                (journal_id, now, authenticated_owner_id, idempotency_key),
            )
            db.execute("COMMIT")
            return {"state": "POSTED", "journal_id": journal_id, "replayed": False}
        except Exception:
            if db.in_transaction:
                db.execute("ROLLBACK")
            raise
        finally:
            db.close()
