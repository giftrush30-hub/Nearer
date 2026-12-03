"""Test-only SQLite reference for Wallet idempotency semantics.

This module does not move money and is not a production Wallet service.
It demonstrates atomic request claiming and duplicate-safe operation records.
"""
from __future__ import annotations

import hashlib
import json
import sqlite3
import uuid
from pathlib import Path
from typing import Any, Callable


class IdempotencyConflict(ValueError):
    """Raised when a scoped key is reused for a different request."""

    code = "IDEMPOTENCY_KEY_REUSED"
    http_status = 409


class WalletIdempotencyReference:
    def __init__(self, database: str | Path):
        self.database = str(database)
        with self._connect() as db:
            db.executescript(
                """
                CREATE TABLE IF NOT EXISTS idempotency_operations (
                    owner_id TEXT NOT NULL,
                    operation_type TEXT NOT NULL,
                    idempotency_key TEXT NOT NULL,
                    request_sha256 TEXT NOT NULL,
                    operation_id TEXT NOT NULL UNIQUE,
                    state TEXT NOT NULL,
                    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    PRIMARY KEY (owner_id, operation_type, idempotency_key)
                );
                CREATE TABLE IF NOT EXISTS simulated_journals (
                    journal_id TEXT PRIMARY KEY,
                    operation_id TEXT NOT NULL UNIQUE
                        REFERENCES idempotency_operations(operation_id)
                );
                """
            )

    def _connect(self) -> sqlite3.Connection:
        db = sqlite3.connect(self.database, timeout=10, isolation_level=None)
        db.execute("PRAGMA foreign_keys = ON")
        db.execute("PRAGMA busy_timeout = 10000")
        return db

    @staticmethod
    def fingerprint(operation_type: str, payload: dict[str, Any]) -> str:
        canonical = json.dumps(
            {"version": 1, "operationType": operation_type, "payload": payload},
            sort_keys=True,
            separators=(",", ":"),
            ensure_ascii=False,
            allow_nan=False,
        )
        return hashlib.sha256(canonical.encode("utf-8")).hexdigest()

    def submit(
        self,
        owner_id: str,
        operation_type: str,
        idempotency_key: str,
        payload: dict[str, Any],
        *,
        before_commit: Callable[[], None] | None = None,
    ) -> dict[str, Any]:
        if not owner_id.strip() or not operation_type.strip():
            raise ValueError("owner_id and operation_type are required")
        if not isinstance(idempotency_key, str) or not 16 <= len(idempotency_key) <= 128:
            raise ValueError("idempotency_key must contain 16 to 128 characters")
        if not isinstance(payload, dict):
            raise ValueError("payload must be an object")

        digest = self.fingerprint(operation_type, payload)
        db = self._connect()
        try:
            # Serializes claim decisions. The primary key remains the final guard.
            db.execute("BEGIN IMMEDIATE")
            existing = db.execute(
                """SELECT request_sha256, operation_id, state
                   FROM idempotency_operations
                   WHERE owner_id=? AND operation_type=? AND idempotency_key=?""",
                (owner_id, operation_type, idempotency_key),
            ).fetchone()

            if existing:
                if existing[0] != digest:
                    raise IdempotencyConflict(
                        "This key was already used for a different request."
                    )
                db.execute("COMMIT")
                return {
                    "operation_id": existing[1],
                    "state": existing[2],
                    "replayed": True,
                }

            operation_id = str(uuid.uuid4())
            journal_id = str(uuid.uuid4())
            db.execute(
                """INSERT INTO idempotency_operations
                   (owner_id, operation_type, idempotency_key, request_sha256,
                    operation_id, state)
                   VALUES (?, ?, ?, ?, ?, 'RECORDED_FOR_TEST_ONLY')""",
                (owner_id, operation_type, idempotency_key, digest, operation_id),
            )
            db.execute(
                "INSERT INTO simulated_journals (journal_id, operation_id) VALUES (?, ?)",
                (journal_id, operation_id),
            )
            if before_commit is not None:
                before_commit()
            db.execute("COMMIT")
            return {
                "operation_id": operation_id,
                "state": "RECORDED_FOR_TEST_ONLY",
                "replayed": False,
            }
        except Exception:
            if db.in_transaction:
                db.execute("ROLLBACK")
            raise
        finally:
            db.close()

    def counts(self) -> tuple[int, int]:
        with self._connect() as db:
            operations = db.execute(
                "SELECT COUNT(*) FROM idempotency_operations"
            ).fetchone()[0]
            journals = db.execute(
                "SELECT COUNT(*) FROM simulated_journals"
            ).fetchone()[0]
        return operations, journals
