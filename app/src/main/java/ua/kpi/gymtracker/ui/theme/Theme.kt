package ua.kpi.gymtracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFFC2410C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE1D3),
    onPrimaryContainer = Color(0xFF5A1C02),
    secondary = Color(0xFF3F4A56),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE1D3),
    onSecondaryContainer = Color(0xFF5A1C02),
    background = Color(0xFFF6F6F4),
    onBackground = Color(0xFF1D2126),
    surface = Color(0xFFF6F6F4),
    onSurface = Color(0xFF1D2126),
    surfaceVariant = Color(0xFFE9E9E5),
    onSurfaceVariant = Color(0xFF59616B),
    surfaceContainer = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFEDEDEA),
    outline = Color(0xFF8A9099),
    outlineVariant = Color(0xFFDADBD7)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF9466),
    onPrimary = Color(0xFF4A1500),
    primaryContainer = Color(0xFF7A2A08),
    onPrimaryContainer = Color(0xFFFFE1D3),
    secondary = Color(0xFFC3CAD3),
    onSecondary = Color(0xFF252B32),
    secondaryContainer = Color(0xFF7A2A08),
    onSecondaryContainer = Color(0xFFFFE1D3),
    background = Color(0xFF14171A),
    onBackground = Color(0xFFE8EAEC),
    surface = Color(0xFF14171A),
    onSurface = Color(0xFFE8EAEC),
    surfaceVariant = Color(0xFF2A2F35),
    onSurfaceVariant = Color(0xFFADB4BC),
    surfaceContainer = Color(0xFF1F2327),
    surfaceContainerLow = Color(0xFF1F2327),
    surfaceContainerHigh = Color(0xFF262B30),
    surfaceContainerHighest = Color(0xFF2E343A),
    outline = Color(0xFF7D858E),
    outlineVariant = Color(0xFF383E45)
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold)
)

@Composable
fun GymTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        shapes = Shapes(medium = RoundedCornerShape(14.dp)),
        content = content
    )
}
