package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class OutgoingTransferAdmissionGateTest {
    @Test
    fun reservationsFillOnlyTheAvailableWindow() {
        val gate = OutgoingTransferAdmissionGate()
        val first = gate.reserve(2) { 0 }
        val second = gate.reserve(2) { 0 }

        assertNotNull(first)
        assertNotNull(second)
        assertNull(gate.reserve(2) { 0 })

        first!!.release()
        assertNotNull(gate.reserve(2) { 0 })
        second!!.release()
    }

    @Test
    fun activeTransfersAndReservationsShareOneLimit() {
        val gate = OutgoingTransferAdmissionGate()
        val reservation = gate.reserve(2) { 1 }

        assertNotNull(reservation)
        assertNull(gate.reserve(2) { 1 })

        reservation!!.release()
        assertNotNull(gate.reserve(2) { 1 })
    }

    @Test
    fun releasingOneReservationTwiceDoesNotFreeAnotherSlot() {
        val gate = OutgoingTransferAdmissionGate()
        val first = gate.reserve(2) { 0 }!!
        val second = gate.reserve(2) { 0 }!!

        first.release()
        first.release()

        assertEquals(1, gate.reservationCountForTest())
        val replacement = gate.reserve(2) { 0 }
        assertNotNull(replacement)
        assertNull(gate.reserve(2) { 0 })
        second.release()
        assertEquals(1, gate.reservationCountForTest())
        replacement!!.release()
        assertEquals(0, gate.reservationCountForTest())
    }

    @Test
    fun concurrentCallersCannotOverbookTheWindow() {
        val gate = OutgoingTransferAdmissionGate()
        val ready = CountDownLatch(16)
        val start = CountDownLatch(1)
        val reservations = Collections.synchronizedList(mutableListOf<OutgoingTransferAdmissionGate.Reservation>())
        val workers = (0 until 16).map {
            thread(start = true) {
                ready.countDown()
                start.await()
                gate.reserve(2) { 0 }?.let(reservations::add)
            }
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS))
        start.countDown()
        workers.forEach { it.join(5_000) }

        assertEquals(2, reservations.size)
        assertEquals(2, gate.reservationCountForTest())
        reservations.forEach { it.release() }
        assertEquals(0, gate.reservationCountForTest())
    }

    @Test
    fun invalidLimitsAndActiveCountsAreRejected() {
        val gate = OutgoingTransferAdmissionGate()
        assertFalse(runCatching { gate.reserve(0) { 0 } }.isSuccess)
        assertFalse(runCatching { gate.reserve(1) { -1 } }.isSuccess)
    }
}
