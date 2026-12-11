package com.fitcrat.app.ui.run

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.fitcrat.app.run.RoutePoint
import kotlin.math.cos
import kotlin.math.max

/**
 * Desenha o trajeto ajustado ao quadro, sem mapa de fundo (não precisa de chave de API).
 * Depois dá para trocar por um mapa de verdade (Google Maps/OSM) mantendo a mesma entrada.
 */
@Composable
fun RouteCanvas(route: List<RoutePoint>, modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.primary
    val bg = MaterialTheme.colorScheme.surface
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg),
    ) {
        if (route.size < 2) return@Canvas
        val pad = 24.dp.toPx()
        val minLat = route.minOf { it.lat }
        val maxLat = route.maxOf { it.lat }
        val minLng = route.minOf { it.lng }
        val maxLng = route.maxOf { it.lng }
        // Corrige a distorção: 1° de longitude encolhe com a latitude.
        val lngScale = cos(Math.toRadians((minLat + maxLat) / 2))
        val w = max((maxLng - minLng) * lngScale, 1e-7)
        val h = max(maxLat - minLat, 1e-7)
        val scale = minOf((size.width - 2 * pad) / w, (size.height - 2 * pad) / h).toFloat()
        val offX = (size.width - (w * scale).toFloat()) / 2f
        val offY = (size.height - (h * scale).toFloat()) / 2f

        fun map(p: RoutePoint) = Offset(
            x = offX + ((p.lng - minLng) * lngScale * scale).toFloat(),
            y = size.height - offY - ((p.lat - minLat) * scale).toFloat(),
        )

        val path = Path().apply {
            val first = map(route.first())
            moveTo(first.x, first.y)
            for (i in 1 until route.size) { val o = map(route[i]); lineTo(o.x, o.y) }
        }
        drawPath(path, line, style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Color.White, radius = 6.dp.toPx(), center = map(route.first()))
        drawCircle(line, radius = 8.dp.toPx(), center = map(route.last()))
        drawCircle(Color.White, radius = 3.dp.toPx(), center = map(route.last()))
    }
}
