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

private val ClavioLightColors = lightColorScheme(
    primary = CoralPrimary,
    onPrimary = Color.White,
    primaryContainer = CoralSoftContainer,
    onPrimaryContainer = Color(0xFF7C1D0B),
    secondary = IndigoAccent,
    onSecondary = Color.White,
    secondaryContainer = IndigoSoftContainer,
    onSecondaryContainer = Color(0xFF1E1B4B),
    tertiary = MidnightNavy,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE2E8F0),
    onTertiaryContainer = MidnightNavy,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val ClavioDarkColors = darkColorScheme(
    primary = CoralBright,
    onPrimary = Color(0xFF280802),
    primaryContainer = CoralDarkContainer,
    onPrimaryContainer = Color(0xFFFFD6CC),
    secondary = IndigoBright,
    onSecondary = Color(0xFF0E103B),
    secondaryContainer = IndigoDarkContainer,
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = WarmAmber,
    onTertiary = MidnightNavy,
    tertiaryContainer = Color(0xFF3A2A0A),
    onTertiaryContainer = WarmAmberSoft,
    background = MidnightCanvas,
    onBackground = DarkOnSurface,
    surface = MidnightCard,
    onSurface = DarkOnSurface,
    surfaceVariant = DeepSlate,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1E293B),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C1515),
    onErrorContainer = Color(0xFFFEE2E2)
)

val ClavioShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ClavioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ClavioDarkColors else ClavioLightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ClavioTypography,
        shapes = ClavioShapes,
        content = content
    )
}
