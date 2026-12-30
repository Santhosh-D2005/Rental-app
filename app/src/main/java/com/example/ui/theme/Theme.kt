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
    surfaceContainerLowest = SoftIvory,
    surfaceContainerLow = Color(0xFFF6EFE6),
    surfaceContainer = LinenSurface,
    surfaceContainerHigh = LinenDeep,
    surfaceContainerHighest = ParchmentOutline,
    outline = ParchmentStrong,
    outlineVariant = ParchmentOutline,
    error = BrickRed,
    onError = Color.White,
    errorContainer = BrickTint,
    onErrorContainer = BrickRed
)

private val DarkColorScheme = darkColorScheme(
    primary = TerracottaLight,
    onPrimary = DarkEspresso,
    primaryContainer = Color(0xFF5C281C),
    onPrimaryContainer = Color(0xFFFFDBD2),
    secondary = Color(0xFF9AC2A5),
    onSecondary = Color(0xFF152A1B),
    secondaryContainer = Color(0xFF284130),
    onSecondaryContainer = SoftSage,
    tertiary = Color(0xFFE6B67A),
    onTertiary = Color(0xFF3D2404),
    tertiaryContainer = Color(0xFF573812),
    onTertiaryContainer = WarmSand,
    background = DarkEspresso,
    onBackground = DarkTextPrimary,
    surface = DarkEspresso,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkLinen,
    onSurfaceVariant = DarkTextMuted,
    surfaceContainerLowest = DarkEspresso,
    surfaceContainerLow = Color(0xFF201815),
    surfaceContainer = DarkCard,
    surfaceContainerHigh = DarkLinen,
    surfaceContainerHighest = Color(0xFF3B302A),
    outline = Color(0xFF6B594E),
    outlineVariant = DarkOutline,
    error = Color(0xFFF28B7E),
    onError = Color(0xFF420E08),
    errorContainer = Color(0xFF631E16),
    onErrorContainer = BrickTint
)

val BaseraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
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
