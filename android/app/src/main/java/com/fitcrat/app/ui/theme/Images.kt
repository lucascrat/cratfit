package com.fitcrat.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/** Fotos de apoio (Unsplash, as mesmas do app web). Se não carregarem, o fundo verde em degradê aparece no lugar. */
object Photos {
    private fun u(id: String, w: Int = 900) = "https://images.unsplash.com/photo-$id?w=$w&q=75&auto=format&fit=crop"

    val Runner = u("1538805060514-97d9cc17730c")   // corrida, fundo claro
    val Coach = u("1571019614242-c5c5dee9f50b")    // treino com personal
    val Gym = u("1534438327276-14e5300c3a48")      // academia
    val Barbell = u("1517836357463-d25dfeac3438")  // barra e anilhas
    val Dumbbell = u("1583454110551-21f2fa2afe61") // halteres
    val Pullup = u("1526506118085-60ce8714f8c5")   // barra fixa
    val Food = u("1490645935967-10de6ba17061")     // refeição saudável
    val Shoes =u("1549060279-7e168fcee0c2")       // tênis e barra
}

private val FallbackBrush = Brush.linearGradient(listOf(Color(0xFF16A34A), Color(0xFF4ADE80)))

/** Imagem com cantos arredondados, escurecida embaixo para o texto por cima ficar legível. */
@Composable
fun HeroImage(
    url: String,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    corner: Dp = 28.dp,
    scrim: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(corner))
            .background(FallbackBrush),
    ) {
        AsyncImage(url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        if (scrim) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC06200F)), startY = 40f),
                ),
            )
        }
        content()
    }
}

/** Miniatura quadrada usada nos cartões de atalho. */
@Composable
fun Thumb(url: String, size: Dp = 64.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(RoundedCornerShape(16.dp)).background(FallbackBrush)) {
        AsyncImage(url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}