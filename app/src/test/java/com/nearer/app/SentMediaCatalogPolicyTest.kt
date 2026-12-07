package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class SentMediaCatalogPolicyTest {
    @Test fun roundTripsPersistableOriginalUri() {
        val entry = SentMediaCatalogPolicy.create(
            "media-1", "content://provider/document/1", "photo.jpg", "image/jpeg",
            1024L, 100L, "PEER_A"
        )!!
        val decoded = SentMediaCatalogPolicy.decode(SentMediaCatalogPolicy.encode(listOf(entry)))
        assertEquals(entry, decoded.single())
    }

    @Test fun rejectsUnsafeOrUnopenableSchemes() {
        assertNull(SentMediaCatalogPolicy.create("x", "https://example.com/a", "a.jpg", "image/jpeg", 1L, 1L, null))
        assertNull(SentMediaCatalogPolicy.create("x", "content://provider/a", "../secret", null, 1L, 1L, null))
    }

    @Test fun boundsAndDeduplicatesCatalog() {
        val one = SentMediaCatalogPolicy.create("same", "content://p/a", "a", null, 1L, 1L, null)!!
        val two = one.copy(displayName = "b")
        assertEquals("b", SentMediaCatalogPolicy.add(listOf(one), listOf(two)).single().displayName)
        assertEquals(SentMediaCatalogPolicy.MAX_ENTRIES,
            SentMediaCatalogPolicy.add(emptyList(), (1..250).map {
                one.copy(id = "id-$it", uri = "content://p/$it")
            }).size)
    }
}
