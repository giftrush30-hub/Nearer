package com.nearer.app

/**
 * Product catalogue for NeaRer's multi-purpose Scanner.
 *
 * Availability is intentionally conservative: a department existing in the
 * catalogue does not mean every proposed capability is implemented.
 */
internal enum class ScannerAvailability {
    AVAILABLE_OFFLINE,
    GUIDED_AVAILABLE_OFFLINE,
    OFFLINE_FIRST_PLANNED,
    COMING_SOON,
    NEEDS_VALIDATION
}

internal data class ScannerDepartment(
    val id: String,
    val title: String,
    val description: String,
    val availability: ScannerAvailability
)

internal object ScannerCatalog {
    val departments: List<ScannerDepartment> = listOf(
        ScannerDepartment("health", "Health", "Guided self-checks and simple breathing counts, with medical measurements clearly limited.", ScannerAvailability.GUIDED_AVAILABLE_OFFLINE),
        ScannerDepartment("documents", "Documents", "Capture pages, create a PDF and export it from your phone.", ScannerAvailability.AVAILABLE_OFFLINE),
        ScannerDepartment("objects", "Objects and products", "Read QR codes and supported barcodes with your camera.", ScannerAvailability.AVAILABLE_OFFLINE),
        ScannerDepartment("nature", "Nature", "Keep offline field notes about plants, insects and natural objects. Automatic identification is not included.", ScannerAvailability.AVAILABLE_OFFLINE),
        ScannerDepartment("vehicles", "Vehicles and machines", "Keep local condition notes and use the separate sound tool for rough audio readings. No fault diagnosis.", ScannerAvailability.AVAILABLE_OFFLINE),
        ScannerDepartment("space", "Space and measurement", "Calculate a rough size from pixel widths you measure yourself and a known-size reference. Automatic photo measurement is not ready.", ScannerAvailability.AVAILABLE_OFFLINE),
        ScannerDepartment("sound", "Sound", "Take a short local reading of sound level and rough pitch.", ScannerAvailability.AVAILABLE_OFFLINE),
        ScannerDepartment("learning", "Learning", "Keep study observations and reminders offline. OCR and equation recognition are not available yet.", ScannerAvailability.AVAILABLE_OFFLINE),
        ScannerDepartment("fashion", "Fashion and materials", "Find common colours in a photo and compare them.", ScannerAvailability.AVAILABLE_OFFLINE),
        ScannerDepartment("art", "Art and collectibles", "Sample common colours in photos and keep your own artwork and condition notes. No authenticity or valuation.", ScannerAvailability.AVAILABLE_OFFLINE),
        ScannerDepartment("interaction", "Human interaction", "Measure phone movement with its accelerometer. Gesture and posture interpretation remain unavailable.", ScannerAvailability.AVAILABLE_OFFLINE)
    )

    fun findDepartment(id: String): ScannerDepartment? =
        departments.firstOrNull { it.id == id }
}
