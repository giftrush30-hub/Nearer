package com.nearer.app

import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerTypographyTest {
    @Test
    fun everyMaterialTextStyleUsesTheAndroidSystemSansSerif() {
        val styles = listOf(
            NeaRerMaterialTypography.displayLarge,
            NeaRerMaterialTypography.displayMedium,
            NeaRerMaterialTypography.displaySmall,
            NeaRerMaterialTypography.headlineLarge,
            NeaRerMaterialTypography.headlineMedium,
            NeaRerMaterialTypography.headlineSmall,
            NeaRerMaterialTypography.titleLarge,
            NeaRerMaterialTypography.titleMedium,
            NeaRerMaterialTypography.titleSmall,
            NeaRerMaterialTypography.bodyLarge,
            NeaRerMaterialTypography.bodyMedium,
            NeaRerMaterialTypography.bodySmall,
            NeaRerMaterialTypography.labelLarge,
            NeaRerMaterialTypography.labelMedium,
            NeaRerMaterialTypography.labelSmall
        )
        assertTrue(styles.all { it.fontFamily == FontFamily.SansSerif })
    }
}
