package com.nearer.app

internal data class StudioCinematicLook(
    val id: String,
    val label: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val particlePreset: StudioParticlePreset? = null
)

internal object StudioCinematicLookCatalog {
    val all: List<StudioCinematicLook> = listOf(
        StudioCinematicLook("clean", "Clean", 0f, 0.04f, 4f),
        StudioCinematicLook("cinema", "Cinema", -0.03f, 0.22f, -10f),
        StudioCinematicLook("blockbuster", "Action", -0.02f, 0.28f, 14f, StudioParticlePreset.SPARKS),
        StudioCinematicLook("night", "Night", -0.12f, 0.25f, -24f, StudioParticlePreset.LIGHTNING),
        StudioCinematicLook("warm", "Warm", 0.04f, 0.10f, 18f),
        StudioCinematicLook("vintage", "Vintage", 0.02f, -0.08f, -28f),
        StudioCinematicLook("fire", "Fire scene", -0.04f, 0.24f, 12f, StudioParticlePreset.FIRE),
        StudioCinematicLook("smoke", "Smoke scene", -0.06f, 0.18f, -8f, StudioParticlePreset.SMOKE),
        StudioCinematicLook("impact", "Impact", 0f, 0.32f, 20f, StudioParticlePreset.EXPLOSION)
    )

    fun find(id: String): StudioCinematicLook? = all.firstOrNull { it.id == id }
}
