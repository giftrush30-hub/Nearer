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
        ScannerDepartment("nature", "Nature", "Explore and keep records of plants, insects and natural objects.", ScannerAvailability.COMING_SOON),
        ScannerDepartment("vehicles", "Vehicles and machines", "Keep visual records and inspect basic machine sounds.", ScannerAvailability.COMING_SOON),
        ScannerDepartment("space", "Space and measurement", "Measure and record rooms, spaces and objects.", ScannerAvailability.NEEDS_VALIDATION),
        ScannerDepartment("sound", "Sound", "Take a short local reading of sound level and rough pitch.", ScannerAvailability.AVAILABLE_OFFLINE),
        ScannerDepartment("learning", "Learning", "Capture learning materials and work with supported offline tools.", ScannerAvailability.OFFLINE_FIRST_PLANNED),
        ScannerDepartment("fashion", "Fashion and materials", "Find common colours in a photo and compare them.", ScannerAvailability.AVAILABLE_OFFLINE),
        ScannerDepartment("art", "Art and collectibles", "Find common colours in artwork photos and compare them.", ScannerAvailability.AVAILABLE_OFFLINE),
        ScannerDepartment("interaction", "Human interaction", "Explore supported movement, posture and gestures.", ScannerAvailability.NEEDS_VALIDATION)
    )

    fun findDepartment(id: String): ScannerDepartment? =
        departments.firstOrNull { it.id == id }
}
