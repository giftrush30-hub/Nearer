package com.nearer.app

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily

/**
 * NeaRer's shared type system.
 *
 * Use the Android system sans-serif (Roboto on supported Android devices) so text
 * remains crisp, familiar, accessible and lightweight without bundling decorative fonts.
 * Individual screens may adjust size and weight for hierarchy, but should inherit
 * this family rather than selecting unrelated typefaces.
 */
internal val NeaRerMaterialTypography: Typography = Typography().let { base ->
    val family = FontFamily.SansSerif
    base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = family),
        displayMedium = base.displayMedium.copy(fontFamily = family),
        displaySmall = base.displaySmall.copy(fontFamily = family),
        headlineLarge = base.headlineLarge.copy(fontFamily = family),
        headlineMedium = base.headlineMedium.copy(fontFamily = family),
        headlineSmall = base.headlineSmall.copy(fontFamily = family),
        titleLarge = base.titleLarge.copy(fontFamily = family),
        titleMedium = base.titleMedium.copy(fontFamily = family),
        titleSmall = base.titleSmall.copy(fontFamily = family),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family),
        labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family)
    )
}
