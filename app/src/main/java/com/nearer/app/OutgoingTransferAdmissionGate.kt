package com.nearer.app

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Race-safe admission for outgoing transfers.
 *
 * Active transfer counts are supplied by the transport while the gate lock is
 * held, so two simultaneous callers cannot both consume the same final slot.
 * Each successful reservation is an idempotent lease: every exit path may
 * release it safely, but it can never release another transfer's slot.
 */
internal class OutgoingTransferAdmissionGate {
    private val lock = Any()
    private var reservations = 0

    internal class Reservation internal constructor(
        private val releaseAction: () -> Unit
    ) {
        private val released = AtomicBoolean(false)

        fun release() {
            if (released.compareAndSet(false, true)) releaseAction()
        }
    }

    fun reserve(limit: Int, activeTransferCount: () -> Int): Reservation? {
        require(limit > 0) { "Transfer limit must be positive" }
        synchronized(lock) {
            val active = activeTransferCount()
            require(active >= 0) { "Active transfer count cannot be negative" }
            if (active + reservations >= limit) return null
            reservations += 1
        }
        return Reservation {
            synchronized(lock) {
                reservations = (reservations - 1).coerceAtLeast(0)
            }
        }
    }

    internal fun reservationCountForTest(): Int = synchronized(lock) { reservations }
}
