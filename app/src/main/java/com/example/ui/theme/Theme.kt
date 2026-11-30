package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.example.data.settings.AccentPalette

private fun buildDarkColorScheme(palette: AccentPalette): ColorScheme {
    val (primary, onPrimary, container, onContainer) = when (palette) {
        AccentPalette.SLATE_INDIGO -> listOf(IndigoPrimaryDark, IndigoOnPrimaryDark, IndigoContainerDark, IndigoOnContainerDark)
        AccentPalette.OCEAN_BLUE -> listOf(OceanPrimaryDark, OceanOnPrimaryDark, OceanContainerDark, OceanOnContainerDark)
        AccentPalette.EMERALD -> listOf(EmeraldPrimaryDark, EmeraldOnPrimaryDark, EmeraldContainerDark, EmeraldOnContainerDark)
        AccentPalette.AMBER -> listOf(AmberPrimaryDark, AmberOnPrimaryDark, AmberContainerDark, AmberOnContainerDark)
    }
    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondary = CyanSecondaryDark,
        onSecondary = CyanOnSecondaryDark,
        secondaryContainer = CyanContainerDark,
        background = BackgroundDark,
        surface = SurfaceDark,
        surfaceVariant = SurfaceVariantDark,
        onBackground = OnSurfaceDark,
        onSurface = OnSurfaceDark,
        onSurfaceVariant = OnSurfaceVariantDark,
        outline = OutlineDark,
        error = ErrorCoral
    )
}

private fun buildLightColorScheme(palette: AccentPalette): ColorScheme {
    val (primary, onPrimary, container, onContainer) = when (palette) {
        AccentPalette.SLATE_INDIGO -> listOf(IndigoPrimaryLight, IndigoOnPrimaryLight, IndigoContainerLight, IndigoOnContainerLight)
        AccentPalette.OCEAN_BLUE -> listOf(OceanPrimaryLight, OceanOnPrimaryLight, OceanContainerLight, OceanOnContainerLight)
        AccentPalette.EMERALD -> listOf(EmeraldPrimaryLight, EmeraldOnPrimaryLight, EmeraldContainerLight, EmeraldOnContainerLight)
        AccentPalette.AMBER -> listOf(AmberPrimaryLight, AmberOnPrimaryLight, AmberContainerLight, AmberOnContainerLight)
    }
    return lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondary = CyanSecondaryLight,
        onSecondary = CyanOnSecondaryLight,
        secondaryContainer = CyanContainerLight,
        background = BackgroundLight,
        surface = SurfaceLight,
        surfaceVariant = SurfaceVariantLight,
        onBackground = OnSurfaceLight,
        onSurface = OnSurfaceLight,
        onSurfaceVariant = OnSurfaceVariantLight,
        outline = OutlineLight,
        error = ErrorCoral
    )
}

@Composable
fun LanguageLearnerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentPalette: AccentPalette = AccentPalette.SLATE_INDIGO,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) buildDarkColorScheme(accentPalette) else buildLightColorScheme(accentPalette)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
