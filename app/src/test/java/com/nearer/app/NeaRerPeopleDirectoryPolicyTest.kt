package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerPeopleDirectoryPolicyTest {
    private val id = "23456789ABCD"

    @Test fun rejectsInvalidIdsAndNegativeTimestamps() {
        assertNull(NeaRerPeopleDirectoryPolicy.merge(null, "not-valid", "A", 1L, connected = true))
        assertNull(NeaRerPeopleDirectoryPolicy.merge(null, id, "A", -1L, connected = true))
    }

    @Test fun successfulConnectionCreatesSavedStablePerson() {
        val person = NeaRerPeopleDirectoryPolicy.merge(
            null, id, "Ada", 100L, nearby = true, connected = true, saveConnection = true
        )!!
        assertEquals(id, person.peerId)
        assertEquals("Ada", person.displayName)
        assertTrue(person.isSaved)
        assertTrue(person.isNearby)
        assertTrue(person.isConnected)
        assertEquals(100L, person.firstSeenAtMillis)
        assertEquals(100L, person.lastConnectedAtMillis)
    }

    @Test fun laterSightingsPreserveSavedIdentityAndConnectionHistory() {
        val connected = NeaRerPeopleDirectoryPolicy.merge(
            null, id, "Ada", 100L, connected = true, saveConnection = true
        )!!
        val seen = NeaRerPeopleDirectoryPolicy.merge(
            connected, id, "Ada Lovelace", 200L, nearby = true
        )!!
        assertTrue(seen.isSaved)
        assertTrue(seen.isNearby)
        assertTrue(seen.isConnected)
        assertEquals(100L, seen.firstSeenAtMillis)
        assertEquals(100L, seen.lastConnectedAtMillis)
        assertEquals(200L, seen.lastSeenAtMillis)
        assertEquals("Ada Lovelace", seen.displayName)
    }

    @Test fun unavailablePersonRemainsSavedButNotNearbyOrConnected() {
        val connected = NeaRerPeopleDirectoryPolicy.merge(
            null, id, "Ada", 100L, connected = true, saveConnection = true
        )!!
        val unavailable = NeaRerPeopleDirectoryPolicy.markUnavailable(connected)
        assertTrue(unavailable.isSaved)
        assertFalse(unavailable.isNearby)
        assertFalse(unavailable.isConnected)
        assertEquals(id, unavailable.peerId)
    }

    @Test fun unknownDiscoveryDoesNotBecomeSavedWithoutConnection() {
        val discovered = NeaRerPeopleDirectoryPolicy.merge(null, id, "Ada", 100L, nearby = true)
        assertFalse(discovered!!.isSaved)
    }

    @Test fun legacyIdsMigrateEvenWhenTheNewDirectoryIsEmpty() {
        val migrated = NeaRerPeopleDirectoryPolicy.mergeLegacyIds(emptyList(), setOf(id, "invalid"))
        assertEquals(1, migrated.size)
        assertEquals(id, migrated.single().peerId)
        assertTrue(migrated.single().isSaved)
        assertFalse(migrated.single().isNearby)
        assertFalse(migrated.single().isConnected)
    }

    @Test fun legacyMigrationNeverOverwritesAStoredProfile() {
        val existing = NeaRerPerson(id, "Ada Lovelace", "spark", true, true, false, 10L, 20L, 0L)
        val migrated = NeaRerPeopleDirectoryPolicy.mergeLegacyIds(listOf(existing), setOf(id))
        assertEquals(1, migrated.size)
        assertEquals("Ada Lovelace", migrated.single().displayName)
        assertEquals("spark", migrated.single().avatarId)
        assertTrue(migrated.single().isNearby)
    }
}
