package com.periodcontrol.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.periodcontrol.app.domain.ThemeMode

/**
 * primary = rosa (menstruação) e tertiary = azul (período fértil) em todo o app.
 * O claro usa off-white em vez de branco puro, para não cansar a vista.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFFB83A64),
    onPrimary = Color(0xFFFFF7F9),
    primaryContainer = Color(0xFFF3D5DE),
    onPrimaryContainer = Color(0xFF5C0A2B),
    secondary = Color(0xFFA03558),
    onSecondary = Color(0xFFFFF7F9),
    secondaryContainer = Color(0xFFF0DCE2),
    onSecondaryContainer = Color(0xFF5C2338),
    tertiary = Color(0xFF4468B0),
    onTertiary = Color(0xFFF7F9FF),
    tertiaryContainer = Color(0xFFD8E1F3),
    onTertiaryContainer = Color(0xFF1B3260),
    background = Color(0xFFEFECEA),
    onBackground = Color(0xFF332B2E),
    surface = Color(0xFFEFECEA),
    onSurface = Color(0xFF332B2E),
    surfaceVariant = Color(0xFFE0DAD8),
    onSurfaceVariant = Color(0xFF635A5D),
    surfaceContainerLowest = Color(0xFFF8F6F4),
    surfaceContainerLow = Color(0xFFF8F6F4),
    surfaceContainer = Color(0xFFF8F6F4),
    surfaceContainerHigh = Color(0xFFF8F6F4),
    surfaceContainerHighest = Color(0xFFE6E1DF),
    outline = Color(0xFF8A7F82),
    outlineVariant = Color(0xFFD8D0CF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF8FB3),
    onPrimary = Color(0xFF55082A),
    primaryContainer = Color(0xFF6E1F40),
    onPrimaryContainer = Color(0xFFFFD9E4),
    secondary = Color(0xFFF0A9BF),
    onSecondary = Color(0xFF55082A),
    secondaryContainer = Color(0xFF4F2D3B),
    onSecondaryContainer = Color(0xFFFFD9E4),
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

private val RoundedShapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(20.dp),
    medium = RoundedCornerShape(28.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun PeriodControlTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, shapes = RoundedShapes, content = content)
}
