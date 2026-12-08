package com.nearer.app

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Builds a user-requested plain-text export; never adds an interpretation or diagnosis. */
internal object ScannerHealthReportFormatter {
    private const val MAX_RECORDS = 200

    fun format(records: List<ScannerHealthRecord>, generatedAtMillis: Long): String {
        val ordered = records.sortedByDescending { it.createdAtMillis }
        val included = ordered.take(MAX_RECORDS)
        val dateFormat = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault())
        return buildString {
            appendLine("NEARER — MY PRIVATE HEALTH NOTES")
            appendLine("Created: ${dateFormat.format(Date(generatedAtMillis))}")
            appendLine("Records included: ${included.size}")
            if (ordered.size > included.size) {
                appendLine("Note: The newest $MAX_RECORDS records are included. Older records remain in the app.")
            }
            appendLine()
            appendLine("IMPORTANT")
            appendLine("These are personal observations entered or saved by you. They are not a diagnosis, clinical report or medical advice.")
            appendLine("Phone-based estimates are not substitutes for validated medical equipment or a health professional.")
            appendLine()
            included.forEachIndexed { index, record ->
                appendLine("${index + 1}. ${record.examination}")
                appendLine("Date: ${dateFormat.format(Date(record.createdAtMillis))}")
                appendLine("Notes: ${record.notes}")
                if (record.observations.isNotBlank()) appendLine("Observation: ${record.observations}")
                appendLine("Status: ${record.status}")
                appendLine()
            }
            appendLine("Keep this file private. You chose the destination when exporting it.")
        }
    }
}
