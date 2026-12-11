package com.fitcrat.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Tema claro: fundo branco, verde como cor de ação.
val Primary = Color(0xFF16A34A)          // botões, ícones ativos, destaques
val PrimaryDeep = Color(0xFF0B3D1E)      // texto sobre fundos verdes claros
val PrimarySoft = Color(0xFFDDF7E6)      // fundos verdes suaves (chips, balões, avisos)
val Mint = Color(0xFFF2F8F4)             // cartões: verde bem claro sobre o branco
val Ink = Color(0xFF14231A)              // texto principal
val InkSoft = Color(0xFF5C6F63)          // texto secundário
val Hairline = Color(0xFFD6E5DB)         // bordas finas
val VipGold = Color(0xFFFFB400)

private val Scheme = lightColorScheme(
    primary = Primary,
    onPrimary = Color.White,
    primaryContainer = PrimarySoft,
    onPrimaryContainer = PrimaryDeep,
    secondary = Primary,
    onSecondary = Color.White,
    secondaryContainer = PrimarySoft,      // indicador do item ativo na barra de navegação
    onSecondaryContainer = PrimaryDeep,
    tertiary = VipGold,
    background = Color.White,
    onBackground = Ink,
    surface = Mint,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE6F1EA),
    onSurfaceVariant = InkSoft,
    surfaceContainer = Color.White,
    outline = Hairline,
    outlineVariant = Hairline,
    error = Color(0xFFD92D20),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

@Composable
fun FitCratTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, shapes = AppShapes, content = content)
}
