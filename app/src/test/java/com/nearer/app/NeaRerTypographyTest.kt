package com.nearer.app

import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerTypographyTest {
    @Test
    fun everyMaterialTextStyleUsesTheAndroidSystemSansSerif() {
        val styles = listOf(
            NeaRerMaterialTypography.displayLarge,
            NeaRerTypography.displayMedium,
            NeaRerTypography.displaySmall,
            NeaRerTypography.headlineLarge,
            NeaRerTypography.headlineMedium,
            NeaRerTypography.headlineSmall,
            NeaRerTypography.titleLarge,
            NeaRerTypography.titleMedium,
            NeaRerTypography.titleSmall,
            NeaRerTypography.bodyLarge,
            NeaRerTypography.bodyMedium,
            NeaRerTypography.bodySmall,
            NeaRerTypography.labelLarge,
            NeaRerTypography.labelMedium,
            NeaRerTypography.labelSmall
        )

        assertTrue(styles.all { it.fontFamily == FontFamily.SansSerif })
    }
}
