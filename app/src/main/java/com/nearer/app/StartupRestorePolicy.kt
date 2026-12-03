package com.nearer.app

/**
 * Reconciles a persisted startup snapshot with entries that became live while
 * it was being decoded. Snapshot order is retained and live values win by key.
 */
internal object StartupRestorePolicy {
    fun <T, K : Any> mergeByKey(
        restored: List<T>,
        live: List<T>,
        key: (T) -> K
    ): List<T> {
        val merged = LinkedHashMap<K, T>()
        restored.forEach { merged[key(it)] = it }
        live.forEach { merged[key(it)] = it }
        return merged.values.toList()
    }
}
