package com.fitcrat.app.video

import com.fitcrat.app.i18n.tr
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.fitcrat.app.run.RunMath
import java.io.ByteArrayOutputStream
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/** Imagem 1080x1350 (formato de post) com o mapa, a rota e os números da atividade. */
object PostImage {
    const val W = 1080
    const val H = 1350
    private const val MAP_H = 1010

    private val green = Color.rgb(0x16, 0xA3, 0x4A)
    private val ink = Color.rgb(0x14, 0x23, 0x1A)
    private val inkSoft = Color.rgb(0x5C, 0x6F, 0x63)

    fun render(input: VideoInput, fullShot: MapShot?): Bitmap {
        val shot = fullShot?.hidingEnds(input.route)
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // ---- mapa (foto do Google Maps recortada) ou fundo verde com grade
        c.save()
        c.clipRect(0, 0, W, MAP_H)
        val pts: List<PointF>
        if (shot != null && shot.bitmap.width > 0) {
            val src = shot.bitmap
            // "center crop" para preencher 1080 x MAP_H
            val s = max(W.toFloat() / src.width, MAP_H.toFloat() / src.height)
            val dx = (W - src.width * s) / 2f
            val dy = (MAP_H - src.height * s) / 2f
            paint.isFilterBitmap = true
            c.drawBitmap(src, Rect(0, 0, src.width, src.height), RectF(dx, dy, dx + src.width * s, dy + src.height * s), paint)
            pts = shot.points.map { PointF(dx + it.x * s, dy + it.y * s) }
        } else {
            paint.shader = LinearGradient(0f, 0f, 0f, MAP_H.toFloat(), Color.rgb(0xE8, 0xF5, 0xEC), Color.rgb(0xC9, 0xEB, 0xD4), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, W.toFloat(), MAP_H.toFloat(), paint)
            paint.shader = null
            paint.color = Color.argb(40, 0x16, 0xA3, 0x4A); paint.strokeWidth = 2f
            var g = 0f
            while (g < W) { c.drawLine(g, 0f, g, MAP_H.toFloat(), paint); g += 72f }
            g = 0f
            while (g < MAP_H) { c.drawLine(0f, g, W.toFloat(), g, paint); g += 72f }
            pts = fit(input, RectF(120f, 120f, W - 120f, MAP_H - 120f))
        }
        if (pts.size >= 2) {
            val path = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y) }
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
            stroke.color = Color.WHITE; stroke.strokeWidth = 22f; c.drawPath(path, stroke)
            stroke.color = green; stroke.strokeWidth = 13f; c.drawPath(path, stroke)
            dot(c, pts.first(), green)
            dot(c, pts.last(), Color.rgb(0xEF, 0x44, 0x44))
        }
        // degradê para o painel
        paint.shader = LinearGradient(0f, MAP_H - 160f, 0f, MAP_H.toFloat(), Color.TRANSPARENT, Color.argb(70, 0, 0, 0), Shader.TileMode.CLAMP)
        c.drawRect(0f, MAP_H - 160f, W.toFloat(), MAP_H.toFloat(), paint)
        paint.shader = null
        c.restore()

        // selo
        paint.color = Color.WHITE
        c.drawRoundRect(RectF(36f, 36f, 330f, 112f), 38f, 38f, paint)
        val text = Paint(Paint.ANTI_ALIAS_FLAG)
        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); text.textSize = 40f; text.color = green
        c.drawText("FitCrat", 66f, 89f, text)
        text.textSize = 26f; text.color = inkSoft
        c.drawText(typeLabel(input.type), 210f, 86f, text)

        // ---- painel de números
        paint.color = Color.WHITE
        c.drawRoundRect(RectF(0f, MAP_H - 40f, W.toFloat(), H + 40f), 48f, 48f, paint)
        text.color = ink; text.textSize = 44f
        c.drawText(input.title.take(34), 60f, MAP_H + 50f, text)

        val cycling = input.type == "cycling"
        val stats = listOf(
            "%.2f".format(com.fitcrat.app.i18n.I18n.locale, input.distanceM / 1000.0) to "km",
            RunMath.formatDuration(input.elapsedSec) to tr("tempo"),
            (if (cycling) RunMath.formatSpeedKmh(if (input.elapsedSec > 0) input.distanceM / input.elapsedSec * 3.6 else 0.0) else RunMath.formatPace(input.averagePaceSecPerKm)) to (if (cycling) "km/h" else "/km"),
        )
        val colW = (W - 120f) / 3
        stats.forEachIndexed { i, (v, l) ->
            val x = 60f + colW * i
            text.textSize = 76f; text.color = ink; text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            c.drawText(v, x, MAP_H + 160f, text)
            text.textSize = 30f; text.color = inkSoft; text.typeface = Typeface.DEFAULT
            c.drawText(l, x, MAP_H + 205f, text)
        }
        text.textSize = 30f; text.color = green; text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val extra = buildList {
            if (input.calories > 0) add("${input.calories} kcal")
            if (input.elevationGainM >= 1) add(tr("{0} m de subida", input.elevationGainM.toInt()))
            if (input.splits.isNotEmpty()) add(tr("{0} parciais de {1}", input.splits.size, RunMath.formatSplitDistance(input.splitDistanceM)))
        }.joinToString("  •  ")
        c.drawText(extra, 60f, MAP_H + 275f, text)
        return bmp
    }

    fun jpeg(bmp: Bitmap, quality: Int = 85): ByteArray =
        ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()

    private fun dot(c: Canvas, p: PointF, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.WHITE; c.drawCircle(p.x, p.y, 20f, paint)
        paint.color = color; c.drawCircle(p.x, p.y, 13f, paint)
    }

    private fun typeLabel(type: String) = when (type) {
        "walking" -> tr("Caminhada")
        "cycling" -> tr("Ciclismo")
        else -> tr("Corrida")
    }

    /** Sem foto do mapa: projeta a rota (lat/lng) dentro do retângulo, mantendo a proporção. */
    internal fun fit(input: VideoInput, box: RectF): List<PointF> {
        val r = input.route
        if (r.size < 2) return emptyList()
        val lat0 = r.sumOf { it.lat } / r.size
        val k = cos(Math.toRadians(lat0))
        val xs = r.map { it.lng * k }
        val ys = r.map { -it.lat }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val w = max(maxX - minX, 1e-9); val h = max(maxY - minY, 1e-9)
        val s = min(box.width() / w, box.height() / h)
        val ox = box.left + (box.width() - w * s) / 2
        val oy = box.top + (box.height() - h * s) / 2
        return xs.indices.map { i -> PointF((ox + (xs[i] - minX) * s).toFloat(), (oy + (ys[i] - minY) * s).toFloat()) }
    }
}
