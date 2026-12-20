package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val HeroRunColorScheme = darkColorScheme(
    primary = SaffronFire,
    onPrimary = TextPrimary,
    primaryContainer = DeepCosmosLight,
    onPrimaryContainer = SaffronGlow,
    secondary = CyberCyan,
    onSecondary = DarkInk,
    secondaryContainer = SurfaceGlassElevated,
    onSecondaryContainer = CyberCyan,
    tertiary = GoldCoin,
    onTertiary = DarkInk,
    background = DeepCosmos,
    onBackground = TextPrimary,
    surface = DeepCosmos,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceGlass,
    onSurfaceVariant = TextSecondary,
    outline = BorderGlow,
    error = CoralAlert,
    onError = TextPrimary
)

private val HeroRunShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun HeroRunTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HeroRunColorScheme,
        typography = Typography,
        shapes = HeroRunShapes,
        content = content
    )
}
