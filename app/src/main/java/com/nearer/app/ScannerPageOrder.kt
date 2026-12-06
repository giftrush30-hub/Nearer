package com.nearer.app

/**
 * Small, deterministic page-order operations shared by the document editor.
 * The caller owns the mutable list and the selected-page index.
 */
internal object ScannerPageOrder {
    fun <T> moveEarlier(items: MutableList<T>, index: Int): Int {
        if (index !in items.indices || index == 0) return index
        val item = items.removeAt(index)
        items.add(index - 1, item)
        return index - 1
    }

    fun <T> moveLater(items: MutableList<T>, index: Int): Int {
        if (index !in items.indices || index == items.lastIndex) return index
        val item = items.removeAt(index)
        items.add(index + 1, item)
        return index + 1
    }
}
