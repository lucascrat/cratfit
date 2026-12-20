package com.fitcrat.app.ui.components

import com.fitcrat.app.i18n.tr
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

enum class MascotMood { Waving, Thinking, Happy }

private val BodyTop = Color(0xFF34D399)
private val BodyBottom = Color(0xFF15803D)
private val Limb = Color(0xFF166534)
private val Visor = Color(0xFF0F2A1C)
private val Gold = Color(0xFFFBBF24)
private val CameraBody = Color(0xFF1F2937)

/**
 * Crati, o mascote de IA do FitCrat: um robozinho verde que flutua, pisca, acena e segura a câmera.
 * Pensando: olha de um lado para o outro (enquanto a IA analisa a foto).
 */
@Composable
fun AiMascot(modifier: Modifier = Modifier, size: Dp = 120.dp, mood: MascotMood = MascotMood.Waving) {
    val t = rememberInfiniteTransition(label = "crati")
    val bob by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val wave by t.animateFloat(-18f, 26f, infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "wave")
    val blink by t.animateFloat(
        1f, 1f,
        infiniteRepeatable(keyframes { durationMillis = 3600; 1f at 0; 1f at 3300; 0.1f at 3400; 1f at 3500 }),
        label = "blink",
    )
    val glow by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "glow")
    val look by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "look")
    val flash by t.animateFloat(
        0f, 0f,
        infiniteRepeatable(keyframes { durationMillis = 4200; 0f at 0; 0f at 2000; 1f at 2080; 0f at 2400 }),
        label = "flash",
    )

    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 100f
        val lift = -6f * u * bob

        // sombra no chão, menor quando ele sobe
        val sw = (40f - 8f * bob) * u
        drawOval(Color.Black.copy(alpha = 0.12f), Offset(50f * u - sw / 2, 92f * u), Size(sw, 5f * u))

        withTransform({ translate(0f, lift) }) {
            // braço da câmera (esquerda)
            drawLine(Limb, Offset(32f * u, 64f * u), Offset(22f * u, 72f * u), 7f * u, StrokeCap.Round)
            // corpo
            drawRoundRect(
                Brush.verticalGradient(listOf(BodyTop, BodyBottom), 52f * u, 88f * u),
                Offset(30f * u, 54f * u), Size(40f * u, 32f * u), CornerRadius(14f * u),
            )
            // barriga com raio
            drawCircle(Color.White.copy(alpha = 0.9f), 7f * u, Offset(50f * u, 70f * u))
            drawLine(BodyBottom, Offset(51.5f * u, 65.5f * u), Offset(48f * u, 71f * u), 2.2f * u, StrokeCap.Round)
            drawLine(BodyBottom, Offset(48f * u, 71f * u), Offset(52f * u, 71f * u), 2.2f * u, StrokeCap.Round)
            drawLine(BodyBottom, Offset(52f * u, 71f * u), Offset(48.5f * u, 76f * u), 2.2f * u, StrokeCap.Round)

            // braço que acena (direita)
            val angle = when (mood) {
                MascotMood.Waving -> wave
                MascotMood.Happy -> wave * 0.5f - 10f
                MascotMood.Thinking -> 95f
            }
            rotate(angle, Offset(68f * u, 62f * u)) {
                val end = Offset(68f * u + cos(Math.toRadians(-55.0)).toFloat() * 18f * u, 62f * u + sin(Math.toRadians(-55.0)).toFloat() * 18f * u)
                drawLine(Limb, Offset(68f * u, 62f * u), end, 7f * u, StrokeCap.Round)
                drawCircle(BodyTop, 5f * u, end)
            }

            // antena com luz pulsando
            drawLine(Limb, Offset(50f * u, 14f * u), Offset(50f * u, 5f * u), 2.5f * u, StrokeCap.Round)
            drawCircle(Gold.copy(alpha = 0.25f + 0.25f * glow), (5f + 2.5f * glow) * u, Offset(50f * u, 4f * u))
            drawCircle(Gold, 3.4f * u, Offset(50f * u, 4f * u))

            // cabeça
            drawRoundRect(
                Brush.verticalGradient(listOf(BodyTop, Color(0xFF16A34A)), 12f * u, 58f * u),
                Offset(16f * u, 12f * u), Size(68f * u, 46f * u), CornerRadius(22f * u),
            )
            // visor
            drawRoundRect(Visor, Offset(23f * u, 21f * u), Size(54f * u, 29f * u), CornerRadius(14f * u))
            drawRoundRect(Color.White.copy(alpha = 0.08f), Offset(26f * u, 23f * u), Size(30f * u, 6f * u), CornerRadius(3f * u))

            // olhos (piscam; ao pensar olham de lado)
            val dx = if (mood == MascotMood.Thinking) look * 4f * u else 0f
            val eyeH = 10f * u * blink
            for (x in listOf(39f, 61f)) {
                if (mood == MascotMood.Happy) {
                    drawArc(Color.White, 200f, 140f, false, Offset((x - 5f) * u, 30f * u), Size(10f * u, 8f * u), style = Stroke(2.6f * u, cap = StrokeCap.Round))
                } else {
                    drawRoundRect(Color.White, Offset(x * u - 4f * u + dx, 33f * u - eyeH / 2), Size(8f * u, eyeH.coerceAtLeast(1.2f * u)), CornerRadius(4f * u))
                }
            }
            // sorriso
            drawArc(Color.White, 20f, 140f, false, Offset(44f * u, 37f * u), Size(12f * u, 8f * u), style = Stroke(2.4f * u, cap = StrokeCap.Round))
            // bochechas
            drawCircle(Color(0xFFFB7185).copy(alpha = 0.55f), 3.2f * u, Offset(29f * u, 45f * u))
            drawCircle(Color(0xFFFB7185).copy(alpha = 0.55f), 3.2f * u, Offset(71f * u, 45f * u))

            // câmera na mão
            drawCamera(Offset(8f * u, 66f * u), u, flash)
        }
    }
}

private fun DrawScope.drawCamera(topLeft: Offset, u: Float, flash: Float) {
    drawRoundRect(CameraBody, topLeft + Offset(4f * u, -3f * u), Size(7f * u, 4f * u), CornerRadius(1.5f * u))
    drawRoundRect(CameraBody, topLeft, Size(24f * u, 17f * u), CornerRadius(4f * u))
    val c = topLeft + Offset(12f * u, 8.5f * u)
    drawCircle(Color.White, 6f * u, c)
    drawCircle(Color(0xFF0EA5E9), 4f * u, c)
    drawCircle(Color.White.copy(alpha = 0.7f), 1.3f * u, c + Offset(-1.4f * u, -1.4f * u))
    drawCircle(Gold, 1.6f * u, topLeft + Offset(20f * u, 3.5f * u))
    if (flash > 0f) {
        drawCircle(Color.White.copy(alpha = 0.85f * flash), 14f * u * flash + 2f * u, topLeft + Offset(20f * u, 3.5f * u))
    }
}

/** Botão de câmera flutuante com ondas pulsando e selo "IA". */
@Composable
fun SnapCameraButton(modifier: Modifier = Modifier, size: Dp = 68.dp) {
    val t = rememberInfiniteTransition(label = "snap")
    val ring by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "ring")
    val bob by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    Box(
        modifier
            .size(size * 1.5f)
            .graphicsLayer { translationY = -6.dp.toPx() * bob }
            .drawBehind {
                val r0 = size.toPx() / 2
                for (k in 0..1) {
                    val p = (ring + k * 0.5f) % 1f
                    drawCircle(Color(0xFF22C55E).copy(alpha = 0.35f * (1 - p)), r0 + r0 * 0.45f * p)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(size).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF22C55E), Color(0xFF15803D)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PhotoCamera, tr("Foto do prato"), tint = Color.White, modifier = Modifier.size(size * 0.46f))
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp).clip(CircleShape).background(Gold),
            contentAlignment = Alignment.Center,
        ) {
            Text(tr("IA"), color = Color(0xFF3B2A00), fontWeight = FontWeight.Black, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
        }
    }
}

/** Cartão de destaque da Home: o mascote acenando com a câmera e o convite para fotografar o prato. */
@Composable
fun SnapMealCard(onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        onClick = onClick,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.background(Brush.linearGradient(listOf(Color(0xFF0F2A1C), Color(0xFF14532D), Color(0xFF16A34A))))) {
            // brilhos de fundo
            Canvas(Modifier.matchParentSize()) {
                drawCircle(Color.White.copy(alpha = 0.06f), size.height * 0.9f, Offset(size.width * 0.95f, 0f))
                drawCircle(Color.White.copy(alpha = 0.05f), size.height * 0.5f, Offset(size.width * 0.2f, size.height * 1.1f))
            }
            Row(Modifier.padding(start = 6.dp, end = 16.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                AiMascot(size = 120.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.clip(CircleShape).background(Gold)) {
                        Text(tr("NOVO • IA"), color = Color(0xFF3B2A00), fontWeight = FontWeight.Black, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                    Text(tr("Fotografe seu prato"), color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp, lineHeight = 24.sp)
                    Text(tr("O Crati reconhece os alimentos e calcula calorias e macros em segundos."), color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, lineHeight = 17.sp)
                    Row(
                        Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.PhotoCamera, null, tint = Color(0xFF16A34A), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Tirar foto agora"), color = Color(0xFF14532D), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

/** Faixa menor para o topo da Nutrição. */
@Composable
fun SnapMealBanner(onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        onClick = onClick,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        color = Color(0xFFDDF7E6),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            AiMascot(size = 84.dp, mood = MascotMood.Waving)
            Column(Modifier.weight(1f)) {
                Text(tr("Registre com uma foto"), fontWeight = FontWeight.Black, fontSize = 17.sp, color = Color(0xFF14231A))
                Text(tr("Aponte a câmera para o prato e pronto."), fontSize = 13.sp, color = Color(0xFF5C6F63))
            }
            Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF16A34A)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PhotoCamera, null, tint = Color.White)
            }
        }
    }
}