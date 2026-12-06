package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ScannerPageOrderTest {
    @Test fun movesSelectedPageEarlierWithoutChangingOtherPageOrder() {
        val pages = mutableListOf("cover", "letter", "receipt")
        val selected = ScannerPageOrder.moveEarlier(pages, 2)
        assertEquals(listOf("cover", "receipt", "letter"), pages)
        assertEquals(1, selected)
    }

    @Test fun movesSelectedPageLaterWithoutChangingOtherPageOrder() {
        val pages = mutableListOf("cover", "letter", "receipt")
        val selected = ScannerPageOrder.moveLater(pages, 0)
        assertEquals(listOf("letter", "cover", "receipt"), pages)
        assertEquals(1, selected)
    }

    @Test fun keepsFirstAndLastPageWithinBounds() {
        val pages = mutableListOf("cover", "letter")
        assertEquals(0, ScannerPageOrder.moveEarlier(pages, 0))
        assertEquals(1, ScannerPageOrder.moveLater(pages, 1))
        assertEquals(listOf("cover", "letter"), pages)
    }

    @Test fun ignoresInvalidPageIndexes() {
        val pages = mutableListOf("cover", "letter")
        assertEquals(-1, ScannerPageOrder.moveEarlier(pages, -1))
        assertEquals(2, ScannerPageOrder.moveLater(pages, 2))
        assertEquals(listOf("cover", "letter"), pages)
    }
}
