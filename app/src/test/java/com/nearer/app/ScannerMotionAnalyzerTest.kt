package com.nearer.app
import org.junit.Assert.*
import org.junit.Test
class ScannerMotionAnalyzerTest {
 @Test fun detectsQuietPhoneMotion() { val r=ScannerMotionAnalyzer.analyze(List(100){0.1f},10)!!; assertEquals("Very little movement",r.movementLevel); assertTrue(r.movementVariation < 0.001f) }
 @Test fun separatesGentleAndStrongMovement() { assertEquals("Gentle movement",ScannerMotionAnalyzer.analyze(List(100){if(it%2==0)1.0f else 0f},10)?.movementLevel); assertEquals("Strong movement",ScannerMotionAnalyzer.analyze(List(100){if(it%2==0)8f else 0f},10)?.movementLevel) }
 @Test fun rejectsTooFewSamplesAndInvalidDuration() { assertNull(ScannerMotionAnalyzer.analyze(List(5){1f},10)); assertNull(ScannerMotionAnalyzer.analyze(List(50){1f},2)); assertNull(ScannerMotionAnalyzer.analyze(List(50){Float.NaN},10)) }
}