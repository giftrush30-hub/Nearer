package com.nearer.app

internal data class ScannerHealthTimelineSummary(
    val totalRecords: Int,
    val latestRecord: ScannerHealthRecord?,
    val latestBreathingPerMinute: Int?,
    val previousBreathingPerMinute: Int?,
    val breathingChange: Int?
)

/** Describes saved user-entered observations only; it does not interpret health significance. */
internal object ScannerHealthTimeline {
    private val breathingPattern = Regex("^\\s*(\\d{1,3})\\s+breaths per minute\\s*$", RegexOption.IGNORE_CASE)

    fun summarize(records: List<ScannerHealthRecord>): ScannerHealthTimelineSummary {
        val ordered = records.sortedByDescending { it.createdAtMillis }
        val breathing = ordered.asSequence()
            .filter { it.examination.equals("Manual breathing count", ignoreCase = true) }
            .mapNotNull { record ->
                breathingPattern.matchEntire(record.notes)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?.takeIf { it in 1..120 }
            }
            .take(2)
            .toList()
        val latest = breathing.getOrNull(0)
        val previous = breathing.getOrNull(1)
        return ScannerHealthTimelineSummary(
            totalRecords = ordered.size,
            latestRecord = ordered.firstOrNull(),
            latestBreathingPerMinute = latest,
            previousBreathingPerMinute = previous,
            breathingChange = if (latest != null && previous != null) latest - previous else null
        )
    }
}
