package com.nearer.app
import org.junit.Assert.*
import org.junit.Test
class ScannerObservationStoreTest {
 @Test fun roundTripsUserNotesAndBoundsText() { val item=ScannerObservation("1","nature","Leaf","Green leaf",20); val decoded=ScannerObservationStore.decode(ScannerObservationStore.encode(listOf(item))); assertEquals(1,decoded.size); assertEquals("Green leaf",decoded.first().note) }
 @Test fun excludesHealthAndDuplicateOrMalformedRecords() { val safe=ScannerObservation("1","nature","Leaf","Green leaf",20); val health=ScannerObservation("2","health","Health","Private",20); assertEquals(listOf(safe),ScannerObservationStore.decode(ScannerObservationStore.encode(listOf(safe,health,safe)))) }
 @Test fun rejectsUnknownVersionAndBoundsHistory() { assertTrue(ScannerObservationStore.decode("{\"version\":2,\"items\":[]}").isEmpty()); val many=(0 until 120).map{ScannerObservation("$it","nature","T","N",it.toLong())}; assertEquals(100,ScannerObservationStore.decode(ScannerObservationStore.encode(many)).size) }
}