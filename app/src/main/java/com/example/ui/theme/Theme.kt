package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ClavioBrandColorScheme = darkColorScheme(
    primary = CoralPrimary,
    onPrimary = SparkWhite,
    primaryContainer = CoralSoftContainer,
    onPrimaryContainer = CoralOnContainer,
    secondary = SparkWhite,
    onSecondary = MidnightNavy,
    secondaryContainer = DeepSlate,
    onSecondaryContainer = SparkWhite,
    tertiary = CoralBright,
    onTertiary = SparkWhite,
    tertiaryContainer = Color(0xFF223656),
    onTertiaryContainer = SparkWhite,
    background = MidnightNavy,
    onBackground = OnNavyPrimary,
    surface = DeepNavySurface,
    onSurface = OnNavyPrimary,
    surfaceVariant = DeepSlate,
    onSurfaceVariant = OnNavySecondary,
    surfaceContainerLowest = MidnightNavy,
    surfaceContainerLow = Color(0xFF0F2036),
    surfaceContainer = DeepNavySurface,
    surfaceContainerHigh = Color(0xFF182C4A),
    surfaceContainerHighest = DeepSlate,
    outline = NavyOutline,
    outlineVariant = NavyOutlineSubtle,
    error = CrimsonError,
    onError = Color(0xFF3B090C),
    errorContainer = CrimsonSoft,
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
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ClavioBrandColorScheme,
        typography = ClavioTypography,
        shapes = ClavioShapes,
        content = content
    )
}
