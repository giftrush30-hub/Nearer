package com.nearer.app
import org.junit.Assert.assertEquals
import org.junit.Test
class ScannerDocumentCleanupTest {
 @Test fun convertsColourToGrayscaleAndPreservesAlpha() {
  val source=0x7fff0000
  val result=ScannerDocumentCleanup.adjustTextContrast(source,1f)
  val red=result shr 16 and 0xff
  val green=result shr 8 and 0xff
  val blue=result and 0xff
  assertEquals(0x7f,result ushr 24)
  assertEquals(red,green)
  assertEquals(green,blue)
 }
 @Test fun contrastPushesLightAndDarkPixelsAwayFromMidpoint() {
  val dark=ScannerDocumentCleanup.adjustTextContrast(0xff404040.toInt())
  val light=ScannerDocumentCleanup.adjustTextContrast(0xffc0c0c0.toInt())
  assertEquals(35,dark and 0xff)
  assertEquals(220,light and 0xff)
 }
}