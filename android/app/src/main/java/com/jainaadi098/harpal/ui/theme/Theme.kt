package com.jainaadi098.harpal.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val HarPalDarkColorScheme = darkColorScheme(
    primary = WarmGold,
    onPrimary = DeepSlateBg,
    secondary = SoftTeal,
    onSecondary = DeepSlateBg,
    tertiary = ElectricCyan,
    background = DeepSlateBg,
    onBackground = PrimaryText,
    surface = CardSurface,
    onSurface = PrimaryText,
    surfaceVariant = CardSurfaceElevated,
    onSurfaceVariant = SecondaryText,
    outline = SubtleBorder,
    error = CallRed,
    onError = PrimaryText,
)

@Composable
fun HarPalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HarPalDarkColorScheme,
        typography = HarPalTypography,
        content = content,
    )
}
