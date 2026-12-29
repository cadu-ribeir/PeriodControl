package com.periodcontrol.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.periodcontrol.app.domain.ThemeMode

/** primary = rosa (menstruação) e secondary = azul (período fértil) em todo o app. */
private val LightColors = lightColorScheme(
    primary = Color(0xFFC2255C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E4),
    onPrimaryContainer = Color(0xFF5C0A2B),
    secondary = Color(0xFF2B62C9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9E5FF),
    onSecondaryContainer = Color(0xFF0B2A66),
    tertiary = Color(0xFF2B62C9),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD9E5FF),
    onTertiaryContainer = Color(0xFF0B2A66),
    background = Color(0xFFFFF8FA),
    onBackground = Color(0xFF241A1E),
    surface = Color(0xFFFFF8FA),
    onSurface = Color(0xFF241A1E),
    surfaceVariant = Color(0xFFF6E6EB),
    onSurfaceVariant = Color(0xFF5B4A50),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFFFF1F5),
    surfaceContainerHighest = Color(0xFFFBE7ED),
    outline = Color(0xFF8C767D),
    outlineVariant = Color(0xFFE6D3D9),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF8FB3),
    onPrimary = Color(0xFF55082A),
    primaryContainer = Color(0xFF6E1F40),
    onPrimaryContainer = Color(0xFFFFD9E4),
    secondary = Color(0xFF9DC0FF),
    onSecondary = Color(0xFF0B2A66),
    secondaryContainer = Color(0xFF244580),
    onSecondaryContainer = Color(0xFFD9E5FF),
    tertiary = Color(0xFF9DC0FF),
    onTertiary = Color(0xFF0B2A66),
    tertiaryContainer = Color(0xFF244580),
    onTertiaryContainer = Color(0xFFD9E5FF),
    background = Color(0xFF14131C),
    onBackground = Color(0xFFECE4EA),
    surface = Color(0xFF14131C),
    onSurface = Color(0xFFECE4EA),
    surfaceVariant = Color(0xFF34313F),
    onSurfaceVariant = Color(0xFFCBC1CB),
    surfaceContainerLowest = Color(0xFF100F17),
    surfaceContainerLow = Color(0xFF1D1C27),
    surfaceContainer = Color(0xFF1F1E2A),
    surfaceContainerHigh = Color(0xFF292735),
    surfaceContainerHighest = Color(0xFF343240),
    outline = Color(0xFF968C98),
    outlineVariant = Color(0xFF45414F),
)

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun PeriodControlTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
