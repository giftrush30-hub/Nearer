package com.nearer.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InstallTelemetryStoreTest {
    private lateinit var context: Context

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        clearStore()
    }

    @After fun tearDown() = clearStore()

    @Test fun noEventIsCreatedWithoutExplicitConsent() {
        InstallTelemetryStore.recordFirstLaunch(context)
        assertFalse(InstallTelemetryStore.hasAnalyticsConsent(context))
        assertTrue(InstallTelemetryStore.pendingEvents(context).isEmpty())
    }

    @Test fun consentCreatesOneEventMatchingServerContract() {
        InstallTelemetryStore.setAnalyticsConsent(context, true)
        InstallTelemetryStore.recordFirstLaunch(context)

        val events = InstallTelemetryStore.pendingEvents(context)
        assertEquals(1, events.size)
        val event = events.single()
        assertEquals("first_launch", event.getString("eventType"))
        assertEquals("nearer-analytics-v1", event.getString("consentVersion"))
        assertTrue(event.getString("installId").isNotBlank())
        assertTrue(event.getString("eventId").isNotBlank())
        assertTrue(event.getInt("versionCode") > 0)
        assertTrue(event.getString("appVersion").isNotBlank())
    }

    @Test fun firstLaunchIsIdempotentAcrossRepeatedCalls() {
        InstallTelemetryStore.setAnalyticsConsent(context, true)
        InstallTelemetryStore.recordFirstLaunch(context)
        InstallTelemetryStore.recordFirstLaunch(context)
        assertEquals(1, InstallTelemetryStore.pendingEventCount(context))
    }

    @Test fun onlyAcknowledgedEventIsRemoved() {
        InstallTelemetryStore.setAnalyticsConsent(context, true)
        val eventId = InstallTelemetryStore.pendingEvents(context).single().getString("eventId")

        assertFalse(InstallTelemetryStore.acknowledgeEvent(context, "not-the-event"))
        assertEquals(1, InstallTelemetryStore.pendingEventCount(context))
        assertTrue(InstallTelemetryStore.acknowledgeEvent(context, eventId))
        assertEquals(0, InstallTelemetryStore.pendingEventCount(context))
    }

    @Test fun decliningOrWithdrawingConsentClearsQueuedData() {
        InstallTelemetryStore.setAnalyticsConsent(context, true)
        assertEquals(1, InstallTelemetryStore.pendingEventCount(context))

        InstallTelemetryStore.setAnalyticsConsent(context, false)

        assertFalse(InstallTelemetryStore.hasAnalyticsConsent(context))
        assertTrue(InstallTelemetryStore.pendingEvents(context).isEmpty())
        InstallTelemetryStore.recordFirstLaunch(context)
        assertTrue(InstallTelemetryStore.pendingEvents(context).isEmpty())
    }

    private fun clearStore() {
        context.getSharedPreferences("nearer_install_telemetry", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }
}
