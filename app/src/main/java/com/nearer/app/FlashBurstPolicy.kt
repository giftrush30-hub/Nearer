package com.nearer.app

/** Pure timing/count rules for the trusted-sender Flash call burst. */
internal object FlashBurstPolicy {
    fun nextCount(
        previousCount: Int,
        previousSignalAtMillis: Long,
        nowMillis: Long,
        burstWindowMillis: Long,
        maxSignals: Int
    ): Int {
        if (burstWindowMillis <= 0L || maxSignals <= 0 || nowMillis < previousSignalAtMillis ||
            previousSignalAtMillis <= 0L || nowMillis - previousSignalAtMillis >= burstWindowMillis
        ) return 1
        return (previousCount + 1).coerceIn(1, maxSignals)
    }

    fun remainingQuietMillis(
        lastSignalAtMillis: Long,
        nowMillis: Long,
        burstWindowMillis: Long
    ): Long {
        if (lastSignalAtMillis <= 0L || burstWindowMillis <= 0L || nowMillis < lastSignalAtMillis) {
            return burstWindowMillis.coerceAtLeast(0L)
        }
        return (burstWindowMillis - (nowMillis - lastSignalAtMillis)).coerceAtLeast(0L)
    }

    fun canFinalize(
        signalCount: Int,
        lastSignalAtMillis: Long,
        nowMillis: Long,
        burstWindowMillis: Long
    ): Boolean = signalCount > 0 &&
        lastSignalAtMillis > 0L &&
        nowMillis >= lastSignalAtMillis &&
        nowMillis - lastSignalAtMillis >= burstWindowMillis &&
        burstWindowMillis > 0L
}
