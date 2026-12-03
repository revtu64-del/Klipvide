package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KlipVibeDarkColorScheme = darkColorScheme(
    primary = ElectricCoral,
    onPrimary = Color.White,
    primaryContainer = ElectricCoralContainer,
    onPrimaryContainer = Color(0xFFFFD9E0),
    secondary = CyberCyan,
    onSecondary = Color(0xFF002026),
    secondaryContainer = CyberCyanContainer,
    onSecondaryContainer = Color(0xFFB3F5FF),
    tertiary = NeonViolet,
    onTertiary = Color.White,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = SmokedCharcoal,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = TextSecondary,
    outline = SurfaceStroke,
    outlineVariant = Color(0xFF232333),
    error = Color(0xFFFF5370),
    onError = Color.White
)

val KlipVibeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun KlipVibeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = KlipVibeDarkColorScheme,
        typography = KlipVibeTypography,
        shapes = KlipVibeShapes,
        content = content
    )
}
