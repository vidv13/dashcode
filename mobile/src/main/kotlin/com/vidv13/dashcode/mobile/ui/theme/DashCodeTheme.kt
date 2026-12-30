package com.vidv13.dashcode.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF2B4BA6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7FC),
    onPrimaryContainer = Color(0xFF2B4BA6),
    inversePrimary = Color(0xFFA9C5F5),
    secondary = Color(0xFF4A5E94),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE7FC),
    onSecondaryContainer = Color(0xFF2B4BA6),
    tertiary = Color(0xFF5560CC),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE2E3FF),
    onTertiaryContainer = Color(0xFF2F388F),
    background = Color(0xFFF2F6FE),
    onBackground = Color(0xFF151B2E),
    surface = Color(0xFFF2F6FE),
    onSurface = Color(0xFF151B2E),
    surfaceVariant = Color(0xFFDFE5F3),
    onSurfaceVariant = Color(0xFF4A5470),
    surfaceTint = Color(0xFF2B4BA6),
    inverseSurface = Color(0xFF2A3147),
    inverseOnSurface = Color(0xFFEFF2FC),
    outline = Color(0xFF747E9B),
    outlineVariant = Color(0xFFC3CBDF),
    surfaceBright = Color(0xFFF2F6FE),
    surfaceDim = Color(0xFFD3DAEA),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEAF0FC),
    surfaceContainerHigh = Color(0xFFEAF0FC),
    surfaceContainerHighest = Color(0xFFDFE7F8)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9C5F5),
    onPrimary = Color(0xFF12234F),
    primaryContainer = Color(0xFF2A3759),
    onPrimaryContainer = Color(0xFFB9D0FA),
    inversePrimary = Color(0xFF2B4BA6),
    secondary = Color(0xFFB4C3E8),
    onSecondary = Color(0xFF1B2850),
    secondaryContainer = Color(0xFF2A3759),
    onSecondaryContainer = Color(0xFFB9D0FA),
    tertiary = Color(0xFFBFC3FF),
    onTertiary = Color(0xFF23296B),
    tertiaryContainer = Color(0xFF383F85),
    onTertiaryContainer = Color(0xFFE2E3FF),
    background = Color(0xFF0E1322),
    onBackground = Color(0xFFE8EDFB),
    surface = Color(0xFF0E1322),
    onSurface = Color(0xFFE8EDFB),
    surfaceVariant = Color(0xFF2A3350),
    onSurfaceVariant = Color(0xFFAAB5D0),
    surfaceTint = Color(0xFFA9C5F5),
    inverseSurface = Color(0xFFE8EDFB),
    inverseOnSurface = Color(0xFF1A2136),
    outline = Color(0xFF7F8BAA),
    outlineVariant = Color(0xFF3A4462),
    surfaceBright = Color(0xFF323B57),
    surfaceDim = Color(0xFF0E1322),
    surfaceContainerLowest = Color(0xFF090D19),
    surfaceContainerLow = Color(0xFF1A2136),
    surfaceContainer = Color(0xFF1E263D),
    surfaceContainerHigh = Color(0xFF232C46),
    surfaceContainerHighest = Color(0xFF2D3753)
)

@Composable
fun DashCodeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
