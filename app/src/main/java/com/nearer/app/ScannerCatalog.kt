package com.nearer.app

/**
 * Product catalogue for NeaRer's multi-purpose Scanner.
 *
 * Availability is intentionally conservative: a department existing in the
 * catalogue does not mean every proposed capability is implemented.
 */
internal enum class ScannerAvailability {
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
        ScannerDepartment("health", "Health", "Guided phone-only health checks and personal measurements.", ScannerAvailability.NEEDS_VALIDATION),
        ScannerDepartment("documents", "Documents", "Capture, clean up and organise pages and documents.", ScannerAvailability.OFFLINE_FIRST_PLANNED),
        ScannerDepartment("objects", "Objects and products", "Read codes and capture useful details about objects.", ScannerAvailability.OFFLINE_FIRST_PLANNED),
        ScannerDepartment("nature", "Nature", "Explore and keep records of plants, insects and natural objects.", ScannerAvailability.COMING_SOON),
        ScannerDepartment("vehicles", "Vehicles and machines", "Keep visual records and inspect basic machine sounds.", ScannerAvailability.COMING_SOON),
        ScannerDepartment("space", "Space and measurement", "Measure and record rooms, spaces and objects.", ScannerAvailability.NEEDS_VALIDATION),
        ScannerDepartment("sound", "Sound", "Record and explore sound, pitch and volume.", ScannerAvailability.OFFLINE_FIRST_PLANNED),
        ScannerDepartment("learning", "Learning", "Capture learning materials and work with supported offline tools.", ScannerAvailability.OFFLINE_FIRST_PLANNED),
        ScannerDepartment("fashion", "Fashion and materials", "Compare colours, patterns and visible textures.", ScannerAvailability.OFFLINE_FIRST_PLANNED),
        ScannerDepartment("art", "Art and collectibles", "Capture, organise and compare personal collections.", ScannerAvailability.OFFLINE_FIRST_PLANNED),
        ScannerDepartment("interaction", "Human interaction", "Explore supported movement, posture and gestures.", ScannerAvailability.NEEDS_VALIDATION)
    )

    fun findDepartment(id: String): ScannerDepartment? =
        departments.firstOrNull { it.id == id }
}
