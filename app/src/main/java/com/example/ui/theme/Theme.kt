package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val LocalEInkTone = staticCompositionLocalOf { EInkPaperTone.WARM_PAPER }

private val MoonInkShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun MoonInkTheme(
    tone: EInkPaperTone = EInkPaperTone.WARM_PAPER,
    content: @Composable () -> Unit
) {
    val colorScheme = if (tone.isDark) {
        darkColorScheme(
            primary = tone.inkPrimary,
            onPrimary = tone.paperBase,
            primaryContainer = tone.surfaceElevated,
            onPrimaryContainer = tone.inkPrimary,
            secondary = tone.inkSecondary,
            onSecondary = tone.paperBase,
            secondaryContainer = tone.surfaceElevated,
            onSecondaryContainer = tone.inkPrimary,
            tertiary = tone.inkSecondary,
            onTertiary = tone.paperBase,
            background = tone.paperBase,
            onBackground = tone.inkPrimary,
            surface = tone.paperBase,
            onSurface = tone.inkPrimary,
            surfaceVariant = tone.surfaceElevated,
            onSurfaceVariant = tone.inkSecondary,
            outline = tone.hairline,
            outlineVariant = tone.hairline
        )
    } else {
        lightColorScheme(
            primary = tone.inkPrimary,
            onPrimary = tone.paperBase,
            primaryContainer = tone.surfaceElevated,
            onPrimaryContainer = tone.inkPrimary,
            secondary = tone.inkSecondary,
            onSecondary = tone.paperBase,
            secondaryContainer = tone.surfaceElevated,
            onSecondaryContainer = tone.inkPrimary,
            tertiary = tone.inkSecondary,
            onTertiary = tone.paperBase,
            background = tone.paperBase,
            onBackground = tone.inkPrimary,
            surface = tone.paperBase,
            onSurface = tone.inkPrimary,
            surfaceVariant = tone.surfaceElevated,
            onSurfaceVariant = tone.inkSecondary,
            outline = tone.hairline,
            outlineVariant = tone.hairline
        )
    }

    CompositionLocalProvider(LocalEInkTone provides tone) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MoonInkTypography,
            shapes = MoonInkShapes,
            content = content
        )
    }
}
