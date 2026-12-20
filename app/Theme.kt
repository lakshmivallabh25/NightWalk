package com.nightwalk.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CustomColorScheme = darkColorScheme(
    primary = CrimsonRed,
    onPrimary = TextWhite,
    primaryContainer = CrimsonRedLight,
    onPrimaryContainer = TextWhite,
    secondary = CrimsonRed,
    onSecondary = TextWhite,
    background = DeepNavyDark,
    onBackground = TextWhite,
    surface = DeepNavyDark,
    onSurface = TextWhite,
    surfaceVariant = DeepNavySurface,
    onSurfaceVariant = TextMuted,
    error = CrimsonRed,
    onError = TextWhite,
    errorContainer = Color(0xFF3F1318),
    onErrorContainer = TextWhite
)

@Composable
fun NightWalkTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CustomColorScheme,
        typography = Typography,
        content = content
    )
}
