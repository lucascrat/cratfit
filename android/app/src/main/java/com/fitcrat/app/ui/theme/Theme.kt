package com.fitcrat.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Mesma paleta do app web (app/tailwind.config.js).
val Primary = Color(0xFF1BDA67)
val PrimaryDark = Color(0xFF14A34D)
val BackgroundDark = Color(0xFF112117)
val SurfaceDark = Color(0xFF1C2E24)
val SurfaceHighlight = Color(0xFF254632)
val BorderGreen = Color(0xFF356448)
val VipGold = Color(0xFFFFD700)

private val Scheme = darkColorScheme(
    primary = Primary,
    onPrimary = BackgroundDark,
    primaryContainer = PrimaryDark,
    secondary = Primary,
    tertiary = VipGold,
    background = BackgroundDark,
    onBackground = Color.White,
    surface = SurfaceDark,
    onSurface = Color.White,
    surfaceVariant = SurfaceHighlight,
    onSurfaceVariant = Color(0xFFB7C9BE),
    outline = BorderGreen,
    error = Color(0xFFFF6B6B),
)

@Composable
fun FitCratTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
