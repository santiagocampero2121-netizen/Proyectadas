package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EcosColorScheme = darkColorScheme(
    primary = Rosewood,
    onPrimary = OnRosewood,
    primaryContainer = RosewoodDeep,
    onPrimaryContainer = Alabaster,
    secondary = Champagne,
    onSecondary = OnRosewood,
    secondaryContainer = DuskHigh,
    onSecondaryContainer = Champagne,
    tertiary = Mist,
    onTertiary = Obsidian,
    background = Obsidian,
    onBackground = Alabaster,
    surface = Midnight,
    onSurface = Alabaster,
    surfaceVariant = Dusk,
    onSurfaceVariant = Mist,
    surfaceContainerLowest = Obsidian,
    surfaceContainerLow = Midnight,
    surfaceContainer = Dusk,
    surfaceContainerHigh = DuskHigh,
    outline = Hairline,
    outlineVariant = Hairline,
    error = SoftError,
    onError = Obsidian,
    errorContainer = SoftErrorContainer,
    onErrorContainer = Alabaster
)

private val EcosShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EcosTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EcosColorScheme,
        typography = EcosTypography,
        shapes = EcosShapes,
        content = content
    )
}
