package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val NeonDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = NeonVoid,
    primaryContainer = NeonSurfaceHigh,
    onPrimaryContainer = NeonCyan,
    secondary = NeonMagenta,
    onSecondary = NeonTextPrimary,
    secondaryContainer = NeonSurfaceHigh,
    onSecondaryContainer = NeonMagenta,
    tertiary = NeonGold,
    onTertiary = NeonVoid,
    background = NeonVoid,
    onBackground = NeonTextPrimary,
    surface = NeonSurface,
    onSurface = NeonTextPrimary,
    surfaceVariant = NeonSurfaceHigh,
    onSurfaceVariant = NeonTextSecondary,
    outline = NeonBorder,
    error = NeonCoral,
    onError = NeonTextPrimary,
)

@Composable
fun NeonRicochetTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = NeonDarkColorScheme,
        typography = Typography,
        content = content,
    )
}

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    NeonRicochetTheme(content = content)
}
