package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CinePulseDarkColorScheme = darkColorScheme(
    primary = CinemaCrimson,
    onPrimary = Color.White,
    primaryContainer = CinemaCrimsonContainer,
    onPrimaryContainer = CinemaOnCrimsonContainer,
    secondary = CinemaTextPrimary,
    onSecondary = CinemaBlack,
    secondaryContainer = CinemaSurfaceHigh,
    onSecondaryContainer = CinemaTextPrimary,
    tertiary = CinemaGold,
    onTertiary = CinemaBlack,
    tertiaryContainer = CinemaGoldContainer,
    onTertiaryContainer = CinemaGold,
    background = CinemaBlack,
    onBackground = CinemaTextPrimary,
    surface = CinemaSurface,
    onSurface = CinemaTextPrimary,
    surfaceVariant = CinemaSurfaceVariant,
    onSurfaceVariant = CinemaTextSecondary,
    surfaceContainerLowest = CinemaBlack,
    surfaceContainerLow = CinemaSurface,
    surfaceContainer = CinemaSurfaceVariant,
    surfaceContainerHigh = CinemaSurfaceHigh,
    outline = CinemaOutline,
    outlineVariant = CinemaOutline,
    error = CinemaError,
    onError = Color.White
)

private val CinePulseShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CinePulseTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CinePulseDarkColorScheme,
        typography = Typography,
        shapes = CinePulseShapes,
        content = content
    )
}
