package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScannerCatalogTest {
    @Test fun departmentIdsAreUniqueAndStable() {
        val ids = ScannerCatalog.departments.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.containsAll(listOf("health", "documents", "objects", "nature", "vehicles", "space", "sound", "learning", "fashion", "art", "interaction")))
    }

    @Test fun everyDepartmentHasSimpleUserFacingCopy() {
        ScannerCatalog.departments.forEach { department ->
            assertTrue(department.title.isNotBlank())
            assertTrue(department.description.isNotBlank())
            assertFalse(department.title.contains("API", ignoreCase = true))
            assertFalse(department.description.contains("machine-learning", ignoreCase = true))
        }
    }

    @Test fun healthIsNotTheOnlyScannerDepartment() {
        assertEquals(11, ScannerCatalog.departments.size)
        assertNotNull(ScannerCatalog.findDepartment("health"))
        assertNotNull(ScannerCatalog.findDepartment("documents"))
        assertNotNull(ScannerCatalog.findDepartment("sound"))
    }

    @Test fun healthShowsGuidedChecksWithoutClaimingMedicalValidation() {
        assertEquals(ScannerAvailability.GUIDED_AVAILABLE_OFFLINE, ScannerCatalog.findDepartment("health")?.availability)
    }

    @Test fun implementedToolsAreMarkedAvailableOffline() {
        listOf("documents", "objects", "nature", "vehicles", "space", "sound", "learning", "fashion", "art", "interaction").forEach { id ->
            assertEquals(ScannerAvailability.AVAILABLE_OFFLINE, ScannerCatalog.findDepartment(id)?.availability)
        }
    }

    @Test fun departmentAvailabilityMatchesImplementedOfflineTools() {
        assertEquals(ScannerAvailability.AVAILABLE_OFFLINE, ScannerCatalog.findDepartment("nature")?.availability)
        assertEquals(ScannerAvailability.AVAILABLE_OFFLINE, ScannerCatalog.findDepartment("vehicles")?.availability)
        assertEquals(ScannerAvailability.AVAILABLE_OFFLINE, ScannerCatalog.findDepartment("learning")?.availability)
    }

    @Test fun unknownDepartmentIdsDoNotResolve() {
        assertNull(ScannerCatalog.findDepartment("not-a-real-scanner"))
    }

    @Test fun newMeasurementAndMovementToolsAreAvailableWithLimitedScope() {
        assertTrue(ScannerCatalog.findDepartment("space")?.description?.contains("known-size reference") == true)
        assertTrue(ScannerCatalog.findDepartment("interaction")?.description?.contains("accelerometer") == true)
    }
}
