package com.nearer.app

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StudioMovieExportDiagnosticsInstrumentedTest {
    @Test fun capturesFreeMemoryAndAvailableThermalState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = StudioMovieExportDeviceDiagnostics.capture(context)
        assertTrue("Android should report a positive available-memory value.", snapshot.availableMemoryBytes > 0L)
        snapshot.thermalStatus?.let { status ->
            assertTrue("Android thermal status should be in the documented range.", status in 0..6)
        }
    }
}
