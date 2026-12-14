package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NegmDarkColorScheme = darkColorScheme(
    primary = NegmViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2E1065),
    onPrimaryContainer = NegmVioletGlow,
    secondary = NegmElectricBlue,
    onSecondary = Color(0xFF00141A),
    secondaryContainer = Color(0xFF082F49),
    onSecondaryContainer = NegmCyanGlow,
    tertiary = NegmEmerald,
    onTertiary = Color(0xFF022C22),
    background = NegmObsidian,
    onBackground = NegmTextPrimary,
    surface = NegmDeepSpace,
    onSurface = NegmTextPrimary,
    surfaceVariant = NegmSurface,
    onSurfaceVariant = NegmTextSecondary,
    surfaceContainerLowest = NegmObsidian,
    surfaceContainerLow = NegmDeepSpace,
    surfaceContainer = NegmSurface,
    surfaceContainerHigh = NegmSurfaceElevated,
    outline = NegmGlassBorder,
    outlineVariant = Color(0x1FFFFFFF),
    error = NegmRose,
    onError = Color.White,
)

private val NegmShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun NegmAiStudioTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = NegmDarkColorScheme,
        typography = NegmTypography,
        shapes = NegmShapes,
        content = content,
    )
}
