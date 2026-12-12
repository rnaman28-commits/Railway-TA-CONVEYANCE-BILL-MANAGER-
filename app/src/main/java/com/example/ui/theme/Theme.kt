package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightRailwayColorScheme = lightColorScheme(
    primary = RailwayNavy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E6FA),
    onPrimaryContainer = RailwayNavyDeep,
    secondary = SignalEmerald,
    onSecondary = Color.White,
    secondaryContainer = SignalEmeraldContainer,
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = BrassGold,
    onTertiary = RailwayNavyDeep,
    tertiaryContainer = BrassGoldCream,
    onTertiaryContainer = Color(0xFF452C00),
    error = SignalCrimson,
    onError = Color.White,
    errorContainer = SignalCrimsonContainer,
    onErrorContainer = Color(0xFF7F1D1D),
    background = SurfaceCanvas,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    outlineVariant = Color(0xFFE2E8F0)
)

private val DarkRailwayColorScheme = darkColorScheme(
    primary = BrassGoldLight,
    onPrimary = RailwayNavyDeep,
    primaryContainer = RailwayNavySoft,
    onPrimaryContainer = BrassGoldCream,
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = BrassGold,
    onTertiary = RailwayNavyDeep,
    tertiaryContainer = Color(0xFF423007),
    onTertiaryContainer = BrassGoldCream,
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1E3A63)
)

val RailwayShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun RailwayTaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkRailwayColorScheme else LightRailwayColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = RailwayTypography,
        shapes = RailwayShapes,
        content = content
    )
}
