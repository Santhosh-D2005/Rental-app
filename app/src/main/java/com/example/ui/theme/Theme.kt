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

private val LightColorScheme = lightColorScheme(
    primary = Terracotta,
    onPrimary = Color.White,
    primaryContainer = TerracottaTint,
    onPrimaryContainer = TerracottaDark,
    secondary = BotanicalSage,
    onSecondary = Color.White,
    secondaryContainer = SoftSage,
    onSecondaryContainer = BotanicalSage,
    tertiary = SpicedOchre,
    onTertiary = Color.White,
    tertiaryContainer = WarmSand,
    onTertiaryContainer = SpicedOchre,
    background = CreamCanvas,
    onBackground = EspressoInk,
    surface = CreamCanvas,
    onSurface = EspressoInk,
    surfaceVariant = LinenSurface,
    onSurfaceVariant = WarmUmber,
    surfaceContainerLowest = CanvasWhite,
    surfaceContainerLow = SoftAlabaster,
    surfaceContainer = SoftAlabaster,
    surfaceContainerHigh = SurfaceMuted,
    surfaceContainerHighest = HairlineLight,
    outline = OutlineStrong,
    outlineVariant = HairlineLight,
    error = BrickRed,
    onError = Color.White,
    errorContainer = BrickTint,
    onErrorContainer = BrickRed
)

private val DarkColorScheme = darkColorScheme(
    primary = TerracottaLight,
    onPrimary = DarkCanvas,
    primaryContainer = Color(0xFF422219),
    onPrimaryContainer = Color(0xFFFFD8CC),
    secondary = Color(0xFF8EB89A),
    onSecondary = Color(0xFF102116),
    secondaryContainer = Color(0xFF1F3326),
    onSecondaryContainer = SoftSage,
    tertiary = Color(0xFFD9AE78),
    onTertiary = Color(0xFF332008),
    tertiaryContainer = Color(0xFF473014),
    onTertiaryContainer = WarmSand,
    background = DarkCanvas,
    onBackground = DarkTextPrimary,
    surface = DarkCanvas,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkElevated,
    onSurfaceVariant = DarkTextMuted,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkElevated,
    surfaceContainerHighest = Color(0xFF312F2C),
    outline = Color(0xFF4E4A45),
    outlineVariant = DarkHairline,
    error = Color(0xFFED8679),
    onError = Color(0xFF3B0D08),
    errorContainer = Color(0xFF521B14),
    onErrorContainer = BrickTint
)

val BaseraShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun BaseraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = BaseraShapes,
        content = content
    )
}
