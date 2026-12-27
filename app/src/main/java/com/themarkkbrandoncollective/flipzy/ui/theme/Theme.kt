package com.themarkkbrandoncollective.flipzy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val FlipzyBg = Color(0xFF0B0C0F)
val FlipzySurface = Color(0xFF15171D)
val FlipzySurfaceHigh = Color(0xFF1D2028)
val FlipzyOutline = Color(0xFF2A2E38)
val FlipzyAccent = Color(0xFFFF6A1A)
val FlipzyAccentSoft = Color(0x33FF6A1A)
val FlipzyText = Color(0xFFF3F1EC)
val FlipzyTextDim = Color(0xFF9AA0AA)
val FlipzyStage = Color(0xFF050608)

private val FlipzyColors = darkColorScheme(
    primary = FlipzyAccent,
    onPrimary = Color(0xFF1A0A00),
    primaryContainer = Color(0xFF3A1D0C),
    onPrimaryContainer = Color(0xFFFFD9C2),
    secondary = FlipzyAccent,
    onSecondary = Color(0xFF1A0A00),
    background = FlipzyBg,
    onBackground = FlipzyText,
    surface = FlipzySurface,
    onSurface = FlipzyText,
    surfaceVariant = FlipzySurfaceHigh,
    onSurfaceVariant = FlipzyTextDim,
    outline = FlipzyOutline,
    surfaceContainer = FlipzySurface,
    surfaceContainerHigh = FlipzySurfaceHigh,
    surfaceContainerHighest = FlipzySurfaceHigh,
)

@Composable
fun FlipzyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = FlipzyColors, content = content)
}
