package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MasLightColorScheme = lightColorScheme(
    primary = MasYellow,
    onPrimary = MasBlack,
    primaryContainer = MasYellowSoft,
    onPrimaryContainer = MasBlack,
    secondary = MasGreen,
    onSecondary = MasBlack,
    secondaryContainer = MasGreenSoft,
    onSecondaryContainer = MasBlack,
    tertiary = MasBlack,
    onTertiary = MasWhite,
    background = MasLightGrey,
    onBackground = MasBlack,
    surface = MasWhite,
    onSurface = MasBlack,
    surfaceVariant = MasLightGrey,
    onSurfaceVariant = MasTextMuted,
    outline = MasBorderGrey,
    error = MasError,
    onError = MasWhite,
    errorContainer = MasErrorSoft,
    onErrorContainer = MasError
)

private val MasDarkColorScheme = darkColorScheme(
    primary = MasYellow,
    onPrimary = MasBlack,
    primaryContainer = MasSurfaceDark,
    onPrimaryContainer = MasYellow,
    secondary = MasGreen,
    onSecondary = MasBlack,
    secondaryContainer = MasSurfaceDark,
    onSecondaryContainer = MasGreen,
    tertiary = MasWhite,
    onTertiary = MasBlack,
    background = MasBlack,
    onBackground = MasWhite,
    surface = MasCharcoal,
    onSurface = MasWhite,
    surfaceVariant = MasSurfaceDark,
    onSurfaceVariant = MasBorderGrey,
    outline = MasSurfaceDark,
    error = MasError,
    onError = MasWhite,
    errorContainer = MasSurfaceDark,
    onErrorContainer = MasError
)

val MasShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MasRidesTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MasDarkColorScheme else MasLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MasTypography,
        shapes = MasShapes,
        content = content
    )
}
