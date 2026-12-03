package com.nearer.app

/**
 * Merges a persisted recent-peer snapshot with peers observed while restoration
 * was running. Live values win for duplicate IDs without changing stable order.
 */
internal object RecentlySeenRestorePolicy {
    fun <K, V> merge(restored: Map<K, V>, live: Map<K, V>): Map<K, V> {
        val merged = LinkedHashMap<K, V>(restored.size + live.size)
        merged.putAll(restored)
        merged.putAll(live)
        return merged
    }
}
