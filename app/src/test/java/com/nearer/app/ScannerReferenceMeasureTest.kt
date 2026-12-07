package com.nearer.app
import org.junit.Assert.*
import org.junit.Test
class ScannerReferenceMeasureTest {
 @Test fun estimatesTargetUsingKnownReference() { val r=ScannerReferenceMeasure.estimate(10.0,200.0,350.0,"cm")!!; assertEquals(17.5,r.estimatedLength,0.0001); assertEquals("cm",r.unit) }
 @Test fun rejectsInvalidOrUnsupportedMeasurements() { assertNull(ScannerReferenceMeasure.estimate(0.0,20.0,30.0,"cm")); assertNull(ScannerReferenceMeasure.estimate(10.0,0.0,30.0,"cm")); assertNull(ScannerReferenceMeasure.estimate(10.0,20.0,30.0,"ft")); assertNull(ScannerReferenceMeasure.estimate(Double.NaN,20.0,30.0,"cm")) }
}