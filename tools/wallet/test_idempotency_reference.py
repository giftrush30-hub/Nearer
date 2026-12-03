"""Executable tests for duplicate-safe Wallet request claiming.

Run: python tools/wallet/test_idempotency_reference.py
All records are synthetic; no funds or provider calls are involved.
"""
import tempfile
import threading
import unittest
from pathlib import Path

from idempotency_reference import IdempotencyConflict, WalletIdempotencyReference


class WalletIdempotencyReferenceTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.service = WalletIdempotencyReference(Path(self.temp.name) / "wallet-test.db")
        self.key = "request-key-0001"
        self.payload = {"amountMinor": 2500, "currency": "NGN", "recipient": "NEARER-22"}

    def tearDown(self):
        self.temp.cleanup()

    def submit(self, **overrides):
        args = {
            "owner_id": "owner-a",
            "operation_type": "TRANSFER",
            "idempotency_key": self.key,
            "payload": self.payload,
        }
        args.update(overrides)
        return self.service.submit(**args)

    def test_sequential_retry_returns_same_operation_and_one_journal(self):
        first = self.submit()
        second = self.submit()
        self.assertFalse(first["replayed"])
        self.assertTrue(second["replayed"])
        self.assertEqual(first["operation_id"], second["operation_id"])
        self.assertEqual((1, 1), self.service.counts())

    def test_same_key_with_changed_amount_is_conflict(self):
        self.submit()
        with self.assertRaises(IdempotencyConflict) as error:
            self.submit(payload={**self.payload, "amountMinor": 9900})
        self.assertEqual("IDEMPOTENCY_KEY_REUSED", error.exception.code)
        self.assertEqual(409, error.exception.http_status)
        self.assertEqual((1, 1), self.service.counts())

    def test_owner_scope_isolated(self):
        first = self.submit()
        other = self.submit(owner_id="owner-b")
        self.assertNotEqual(first["operation_id"], other["operation_id"])
        self.assertEqual((2, 2), self.service.counts())

    def test_operation_type_scope_isolated(self):
        first = self.submit()
        other = self.submit(operation_type="PURCHASE")
        self.assertNotEqual(first["operation_id"], other["operation_id"])
        self.assertEqual((2, 2), self.service.counts())

    def test_json_property_order_does_not_change_fingerprint(self):
        first = self.submit(payload={"amountMinor": 2500, "currency": "NGN"})
        second = self.submit(payload={"currency": "NGN", "amountMinor": 2500})
        self.assertEqual(first["operation_id"], second["operation_id"])
        self.assertTrue(second["replayed"])
        self.assertEqual((1, 1), self.service.counts())

    def test_crash_before_commit_rolls_back_claim_and_journal(self):
        def crash():
            raise RuntimeError("simulated process failure before commit")

        with self.assertRaises(RuntimeError):
            self.submit(before_commit=crash)
        self.assertEqual((0, 0), self.service.counts())
        retry = self.submit()
        self.assertFalse(retry["replayed"])
        self.assertEqual((1, 1), self.service.counts())

    def test_concurrent_identical_requests_create_one_operation(self):
        barrier = threading.Barrier(8)
        results = []
        failures = []

        def worker():
            try:
                barrier.wait()
                results.append(self.submit())
            except Exception as exc:  # surfaced in the test thread
                failures.append(exc)

        threads = [threading.Thread(target=worker) for _ in range(8)]
        for thread in threads:
            thread.start()
        for thread in threads:
            thread.join(timeout=15)

        self.assertFalse(failures, failures)
        self.assertEqual(8, len(results))
        self.assertEqual(1, len({item["operation_id"] for item in results}))
        self.assertEqual(1, sum(not item["replayed"] for item in results))
        self.assertEqual((1, 1), self.service.counts())

    def test_invalid_key_length_is_rejected(self):
        with self.assertRaises(ValueError):
            self.submit(idempotency_key="too-short")


if __name__ == "__main__":
    unittest.main()
