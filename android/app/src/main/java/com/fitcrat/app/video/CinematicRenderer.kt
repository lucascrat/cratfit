package com.fitcrat.app.video

import com.fitcrat.app.i18n.trKey

import com.fitcrat.app.i18n.tr
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.fitcrat.app.run.RunMath
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Efeito de câmera do vídeo. */
enum class VideoEffect(private val labelPt: String, private val descriptionPt: String) {
    Flyover(trKey("Voo 3D"), trKey("Mapa inclinado e a câmera girando em volta da rota")),
    Rotate(trKey("Rotação"), trKey("O mapa dá uma volta enquanto a rota é desenhada")),
    Zoom(trKey("Zoom"), trKey("A câmera acompanha você de perto")),
    Classic(trKey("Clássico"), trKey("Mapa em cima e as parciais embaixo"));

    val label get() = tr(labelPt)
    val description get() = tr(descriptionPt)
}

enum class VideoFormat(private val labelPt: String, val width: Int, val height: Int) {
    Vertical(trKey("Vertical 9:16"), 720, 1280),
    Horizontal(trKey("Horizontal 16:9"), 1280, 720);

    val label get() = tr(labelPt)
}

data class VideoOptions(
    val effect: VideoEffect = VideoEffect.Flyover,
    val format: VideoFormat = VideoFormat.Vertical,
    val music: MusicTrack? = null,
    /** Cor da rota (no satélite e no escuro fica melhor uma cor clara). */
    val routeColor: Int = Color.rgb(0x22, 0xC5, 0x5E),
)

interface VideoFrameRenderer {
    fun draw(c: Canvas, frame: Int)
}

/**
 * Vídeo em tela cheia com câmera de cinema: o mapa é desenhado como um plano no espaço
 * (inclinação 3D, rotação e zoom), a rota vai sendo traçada e os números ficam numa barra no topo.
 */
class CinematicRenderer(
    private val plan: VideoPlan,
    shot: MapShot?,
    private val effect: VideoEffect,
    private val W: Int,
    private val H: Int,
    private val routeColor: Int,
) : VideoFrameRenderer {
    private val input = plan.input
    private val cycling = input.type == "cycling"
    private val u = min(W, H) / 720f
    private val gold = Color.rgb(0xF2, 0xA9, 0x00)
    private val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val black = Typeface.create("sans-serif-black", Typeface.NORMAL)

    private val map: Bitmap
    private val pts: List<PointF>
    private val ownsMap: Boolean

    init {
        if (shot != null && shot.points.size == input.route.size && shot.bitmap.width > 0) {
            // corta a faixa de baixo (logo do Google), para ele não aparecer espelhado nas bordas
            val b = shot.bitmap
            val cut = (b.height * 0.07f).toInt()
            map = if (b.height - cut > 100) Bitmap.createBitmap(b, 0, 0, b.width, b.height - cut) else b
            pts = shot.points; ownsMap = map !== b
        } else {
            val size = 1024
            map = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(map)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.shader = LinearGradient(0f, 0f, 0f, size.toFloat(), Color.rgb(0xE6, 0xF4, 0xEA), Color.rgb(0xC4, 0xE6, 0xCF), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
            p.shader = null; p.color = Color.argb(45, 0x16, 0xA3, 0x4A); p.strokeWidth = 2f
            var g = 0f
            while (g < size) { c.drawLine(g, 0f, g, size.toFloat(), p); c.drawLine(0f, g, size.toFloat(), g, p); g += 64f }
            pts = fitRoute(RectF(size * 0.2f, size * 0.2f, size * 0.8f, size * 0.8f)); ownsMap = true
        }
    }

    private fun fitRoute(box: RectF): List<PointF> {
        val r = input.route
        if (r.isEmpty()) return emptyList()
        val k = cos(Math.toRadians(r.map { it.lat }.average()))
        val xs = r.map { it.lng * k }; val ys = r.map { it.lat }
        val w = (xs.max() - xs.min()).coerceAtLeast(1e-9); val h = (ys.max() - ys.min()).coerceAtLeast(1e-9)
        val scale = min(box.width() / w, box.height() / h)
        val ox = box.left + (box.width() - w * scale) / 2; val oy = box.top + (box.height() - h * scale) / 2
        return r.indices.map { i -> PointF((ox + (xs[i] - xs.min()) * scale).toFloat(), (oy + (ys.max() - ys[i]) * scale).toFloat()) }
    }

    // enquadramento da rota inteira
    private val minX = pts.minOfOrNull { it.x } ?: 0f
    private val maxX = pts.maxOfOrNull { it.x } ?: map.width.toFloat()
    private val minY = pts.minOfOrNull { it.y } ?: 0f
    private val maxY = pts.maxOfOrNull { it.y } ?: map.height.toFloat()
    private val centerX = (minX + maxX) / 2
    private val centerY = (minY + maxY) / 2
    private val z0: Float = run {
        val rw = (maxX - minX).coerceAtLeast(40f); val rh = (maxY - minY).coerceAtLeast(40f)
        val fit = min(W * 0.72f / rw, H * 0.55f / rh)
        // nunca menor que a escala que cobre a tela com o mapa
        max(fit, max(W.toFloat() / map.width, H.toFloat() / map.height) * 0.8f)
    }

    private var camX = centerX
    private var camY = centerY
    private val m = Matrix()
    private val cm = Matrix()
    private val camera = Camera().apply { setLocation(0f, 0f, -20f) }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shader = BitmapShader(map, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
    private val splitFrame = IntArray(input.splits.size) { -1 }
    private val fastest = input.splits.minOrNull()
    private val tmp = FloatArray(2)

    private fun smooth(e0: Double, e1: Double, x: Double): Double {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0.0, 1.0)
        return t * t * (3 - 2 * t)
    }

    override fun draw(c: Canvas, frame: Int) {
        val (phase, p) = plan.phaseAt(frame)
        val prog = plan.routeProgress(frame)
        val dist = plan.totalM * prog
        val done = plan.splitsDone(dist)
        for (i in 0 until done) if (splitFrame[i] < 0) splitFrame[i] = frame

        val head = headAt(dist)

        // ---- câmera
        val t = frame.toDouble() / plan.fps
        val animStart = plan.introSec; val animEnd = plan.introSec + plan.animSec
        val inAnim = smooth(0.0, 1.0, (t - animStart + 0.6) / 1.4) * (1 - smooth(0.0, 1.0, (t - animEnd + 0.4) / 1.2))
        val outro = if (phase == VideoPlan.Phase.Outro) smooth(0.0, 0.5, p) else 0.0
        val introP = if (phase == VideoPlan.Phase.Intro) p else 1.0
        val (zoomMul, follow, tiltMax) = when (effect) {
            VideoEffect.Flyover -> Triple(1.55, 0.6, 38.0)
            VideoEffect.Rotate -> Triple(1.35, 0.5, 18.0)
            VideoEffect.Zoom -> Triple(2.3, 0.9, 22.0)
            VideoEffect.Classic -> Triple(1.0, 0.0, 0.0)
        }
        val tx = centerX + (head.x - centerX) * (follow * inAnim).toFloat()
        val ty = centerY + (head.y - centerY) * (follow * inAnim).toFloat()
        camX += (tx - camX) * 0.14f; camY += (ty - camY) * 0.14f
        val zoom = (z0 * (0.92 + 0.08 * smooth(0.0, 1.0, introP)) * (1 + (zoomMul - 1) * inAnim) * (1 - 0.1 * outro)).toFloat()
        val tilt = (tiltMax * smooth(0.0, 1.0, introP * 1.2) * (1 - outro)).toFloat()
        val animP = ((t - animStart) / plan.animSec).coerceIn(0.0, 1.0)
        val rot = when (effect) {
            VideoEffect.Flyover -> (-22 + 44 * animP) * (1 - outro)
            VideoEffect.Rotate -> 360 * VideoPlan.ease(animP) * (1 - outro) + (if (outro > 0) 360 * outro else 0.0)
            else -> 0.0
        }.toFloat()

        m.reset()
        m.postTranslate(-camX, -camY)
        m.postScale(zoom, zoom)
        m.postRotate(rot)
        camera.save(); camera.rotateX(tilt); camera.getMatrix(cm); camera.restore()
        m.postConcat(cm)
        m.postTranslate(W / 2f, H * (if (tilt > 1) 0.56f else 0.5f))

        // ---- céu/névoa ao fundo (aparece na parte de cima quando inclina)
        paint.reset()
        paint.shader = LinearGradient(0f, 0f, 0f, H * 0.5f, Color.rgb(0x9C, 0xC8, 0xE8), Color.rgb(0xDD, 0xEC, 0xF5), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)

        // ---- mapa e rota no plano
        c.save()
        c.concat(m)
        val sinT = sin(Math.toRadians(tilt.toDouble())).toFloat()
        val r = if (sinT > 0.01f) min(0.8f * 1440f / (zoom * sinT), 6000f / zoom) else 6000f / zoom
        paint.reset(); paint.isFilterBitmap = true; paint.shader = shader
        c.drawRect(camX - r, camY - r, camX + r, camY + r, paint)
        if (pts.size >= 2) drawRoute(c, dist, head, zoom)
        c.restore()

        // névoa no horizonte
        if (tilt > 1) {
            val a = (tilt / 38f).coerceIn(0f, 1f)
            paint.reset()
            paint.shader = LinearGradient(0f, 0f, 0f, H * 0.32f, Color.argb((235 * a).toInt(), 0xDD, 0xEC, 0xF5), Color.argb(0, 0xDD, 0xEC, 0xF5), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, W.toFloat(), H * 0.32f, paint)
        }

        // ---- marcadores de pé (sempre de frente para a câmera)
        if (pts.size >= 2) {
            plan.splitMarks().forEachIndexed { i, mark ->
                if (mark <= dist) {
                    val sp = toScreen(headAt(mark))
                    val best = input.splits.getOrNull(i) == fastest && input.splits.size > 1
                    marker(c, sp, 15f * u, if (best) gold else Color.WHITE, if (best) Color.WHITE else Color.rgb(0x0B, 0x3D, 0x1E), "${i + 1}")
                }
            }
            if (phase != VideoPlan.Phase.Outro) runner(c, toScreen(head), frame)
        }

        drawTopBar(c, dist, prog)
        drawSplitToast(c, frame, done)
        brand(c)
        if (phase == VideoPlan.Phase.Intro) drawIntro(c, p)
        if (phase == VideoPlan.Phase.Outro) drawOutro(c, p)
    }

    private fun headAt(d: Double): PointF {
        if (pts.size < 2) return PointF(centerX, centerY)
        val (i, f) = plan.locate(d)
        val a = pts[i]; val b = pts[(i + 1).coerceAtMost(pts.lastIndex)]
        return PointF(a.x + (b.x - a.x) * f.toFloat(), a.y + (b.y - a.y) * f.toFloat())
    }

    private fun toScreen(p: PointF): PointF {
        tmp[0] = p.x; tmp[1] = p.y; m.mapPoints(tmp)
        return PointF(tmp[0], tmp[1])
    }

    private fun drawRoute(c: Canvas, dist: Double, head: PointF, zoom: Float) {
        val k = u / zoom
        val full = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y) }
        stroke(c, full, 9f * k, Color.argb(120, 255, 255, 255))
        val (idx, _) = plan.locate(dist)
        val done = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1..idx) lineTo(pts[i].x, pts[i].y)
            lineTo(head.x, head.y)
        }
        stroke(c, done, 30f * k, Color.argb(70, Color.red(routeColor), Color.green(routeColor), Color.blue(routeColor)))
        stroke(c, done, 17f * k, Color.WHITE)
        stroke(c, done, 11f * k, routeColor)
        // largada
        paint.reset(); paint.isAntiAlias = true; paint.color = Color.WHITE
        c.drawCircle(pts[0].x, pts[0].y, 12f * k, paint)
        paint.color = routeColor
        c.drawCircle(pts[0].x, pts[0].y, 7f * k, paint)
    }

    private fun runner(c: Canvas, p: PointF, frame: Int) {
        val pulse = (sin(frame / 5.0) * 0.5 + 0.5).toFloat()
        paint.reset(); paint.isAntiAlias = true
        paint.color = Color.argb((110 * (1 - pulse)).toInt() + 40, Color.red(routeColor), Color.green(routeColor), Color.blue(routeColor))
        c.drawCircle(p.x, p.y, (24f + 16f * pulse) * u, paint)
        // pino: haste + cabeça redonda acima do ponto
        val top = p.y - 46f * u
        paint.color = Color.argb(70, 0, 0, 0)
        c.drawOval(RectF(p.x - 12f * u, p.y - 5f * u, p.x + 12f * u, p.y + 5f * u), paint)
        paint.color = Color.WHITE; paint.strokeWidth = 5f * u; paint.style = Paint.Style.STROKE
        c.drawLine(p.x, p.y, p.x, top, paint)
        paint.style = Paint.Style.FILL
        paint.setShadowLayer(8f * u, 0f, 3f * u, Color.argb(90, 0, 0, 0))
        c.drawCircle(p.x, top, 22f * u, paint)
        paint.clearShadowLayer()
        paint.color = routeColor
        c.drawCircle(p.x, top, 16f * u, paint)
        paint.color = Color.WHITE
        c.drawCircle(p.x, top, 6f * u, paint)
    }

    private fun marker(c: Canvas, p: PointF, r: Float, fill: Int, ring: Int, label: String) {
        paint.reset(); paint.isAntiAlias = true; paint.color = ring
        c.drawCircle(p.x, p.y, r + 3f * u, paint)
        paint.color = fill
        c.drawCircle(p.x, p.y, r, paint)
        text.reset(); text.isAntiAlias = true; text.typeface = bold; text.textSize = r * 1.05f; text.textAlign = Paint.Align.CENTER
        text.color = if (fill == Color.WHITE) ring else Color.WHITE
        c.drawText(label, p.x, p.y + r * 0.38f, text)
    }

    // ------------------------------------------------------------ sobreposições

    private fun drawTopBar(c: Canvas, dist: Double, prog: Double) {
        val pad = 22f * u
        val h = 112f * u
        val rect = RectF(pad, pad + (if (H > W) 20f * u else 0f), W - pad, pad + h + (if (H > W) 20f * u else 0f))
        paint.reset(); paint.isAntiAlias = true; paint.color = Color.argb(150, 10, 18, 14)
        c.drawRoundRect(rect, 26f * u, 26f * u, paint)
        val distShown = input.distanceM * (dist / plan.totalM.coerceAtLeast(1.0))
        val time = plan.timeAt(dist)
        val third = if (cycling) {
            "%.1f".format(com.fitcrat.app.i18n.I18n.locale, if (time > 0) distShown / time * 3.6 else 0.0) to "km/h"
        } else {
            RunMath.formatPace(if (distShown > 20) (time / (distShown / 1000)).toInt() else null) to "/km"
        }
        val items = listOf(
            "%.2f".format(com.fitcrat.app.i18n.I18n.locale, distShown / 1000) to "km",
            RunMath.formatDuration(time.toLong()) to tr("tempo"),
            third,
            "%.0f".format(com.fitcrat.app.i18n.I18n.locale, input.elevationGainM * prog) to tr("m subida"),
        )
        val cw = rect.width() / items.size
        items.forEachIndexed { i, (v, l) ->
            val x = rect.left + cw * i + cw / 2
            text.reset(); text.isAntiAlias = true; text.textAlign = Paint.Align.CENTER; text.color = Color.WHITE
            text.typeface = black; text.textSize = 34f * u
            c.drawText(v, x, rect.top + 54f * u, text)
            text.typeface = bold; text.textSize = 17f * u; text.color = Color.argb(190, 255, 255, 255)
            c.drawText(l, x, rect.top + 82f * u, text)
        }
        // progresso
        val py = rect.bottom - 14f * u
        paint.color = Color.argb(60, 255, 255, 255)
        c.drawRoundRect(RectF(rect.left + 24f * u, py - 3f * u, rect.right - 24f * u, py + 3f * u), 3f * u, 3f * u, paint)
        paint.color = routeColor
        c.drawRoundRect(RectF(rect.left + 24f * u, py - 3f * u, rect.left + 24f * u + (rect.width() - 48f * u) * prog.toFloat(), py + 3f * u), 3f * u, 3f * u, paint)
    }

    private fun drawSplitToast(c: Canvas, frame: Int, done: Int) {
        val last = done - 1
        if (last < 0) return
        val age = (frame - splitFrame[last]).toFloat() / plan.fps
        if (age >= 1.8f) return
        val a = min(1f, age / 0.2f) * min(1f, (1.8f - age) / 0.3f)
        val sec = input.splits[last]
        val best = sec == fastest && input.splits.size > 1
        val label = (if (best) tr("★ MELHOR PARCIAL") else tr("PARCIAL {0}", last + 1)) + " • " + RunMath.formatSplitDistance(input.splitDistanceM)
        val value = RunMath.formatSplitTime(sec) + "   " + if (cycling) "%.1f km/h".format(com.fitcrat.app.i18n.I18n.locale, RunMath.splitSpeedKmh(sec, input.splitDistanceM))
        else "${RunMath.formatPace(RunMath.splitPace(sec, input.splitDistanceM))} /km"
        val w = min(W - 80f * u, 560f * u); val h = 110f * u
        val y = H - h - 90f * u + (1 - min(1f, age / 0.25f)) * 40f * u
        val rect = RectF((W - w) / 2, y, (W + w) / 2, y + h)
        paint.reset(); paint.isAntiAlias = true; paint.color = if (best) gold else routeColor; paint.alpha = (240 * a).toInt()
        paint.setShadowLayer(12f * u, 0f, 4f * u, Color.argb((90 * a).toInt(), 0, 0, 0))
        c.drawRoundRect(rect, 30f * u, 30f * u, paint)
        paint.clearShadowLayer()
        text.reset(); text.isAntiAlias = true; text.textAlign = Paint.Align.CENTER; text.color = Color.WHITE; text.alpha = (255 * a).toInt()
        text.typeface = bold; text.textSize = 20f * u
        c.drawText(label, W / 2f, y + 38f * u, text)
        text.typeface = black; text.textSize = 40f * u
        c.drawText(value, W / 2f, y + 86f * u, text)
    }

    private fun brand(c: Canvas) {
        text.reset(); text.isAntiAlias = true; text.typeface = black; text.textSize = 30f * u; text.color = Color.WHITE; text.textAlign = Paint.Align.RIGHT
        text.setShadowLayer(6f * u, 0f, 2f * u, Color.argb(140, 0, 0, 0))
        c.drawText("FitCrat", W - 28f * u, H - 30f * u, text)
        text.clearShadowLayer()
    }

    private fun drawIntro(c: Canvas, p: Double) {
        val a = (1 - smooth(0.6, 1.0, p)).toFloat()
        paint.reset()
        paint.shader = LinearGradient(0f, H * 0.35f, 0f, H.toFloat(), Color.argb(0, 0, 0, 0), Color.argb((200 * a).toInt(), 0, 0, 0), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
        val slide = (1 - smooth(0.0, 0.35, p)).toFloat() * 60f * u
        val x = 40f * u + slide
        text.reset(); text.isAntiAlias = true; text.textAlign = Paint.Align.LEFT; text.color = Color.WHITE; text.alpha = (255 * a).toInt()
        text.typeface = black; text.textSize = (if (H > W) 60f else 54f) * u
        val titleY = H - 190f * u
        c.drawText(ellipsize(input.title.uppercase(com.fitcrat.app.i18n.I18n.locale), if (H > W) 18 else 30), x, titleY, text)
        val tag = listOfNotNull(typeLabel().uppercase(), input.dateLabel?.uppercase()).joinToString(" • ")
        text.typeface = bold; text.textSize = 24f * u
        val tw = text.measureText(tag)
        paint.reset(); paint.isAntiAlias = true; paint.color = routeColor; paint.alpha = (255 * a).toInt()
        c.drawRoundRect(RectF(x, titleY + 22f * u, x + tw + 32f * u, titleY + 66f * u), 10f * u, 10f * u, paint)
        c.drawText(tag, x + 16f * u, titleY + 53f * u, text)
    }

    private fun drawOutro(c: Canvas, p: Double) {
        val a = smooth(0.15, 0.45, p).toFloat()
        if (a <= 0f) return
        paint.reset(); paint.color = Color.argb((170 * a).toInt(), 6, 20, 12)
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
        val alpha = (255 * a).toInt()
        val cx = W / 2f
        val portrait = H > W
        var y = if (portrait) H * 0.30f else H * 0.27f
        text.reset(); text.isAntiAlias = true; text.textAlign = Paint.Align.CENTER; text.color = Color.WHITE; text.alpha = alpha
        text.typeface = bold; text.textSize = 26f * u
        c.drawText(ellipsize(input.title, 34), cx, y, text)
        y += 120f * u
        text.typeface = black; text.textSize = 128f * u
        c.drawText("%.2f".format(com.fitcrat.app.i18n.I18n.locale, input.distanceM / 1000), cx, y, text)
        y += 46f * u
        text.typeface = bold; text.textSize = 30f * u; text.alpha = (210 * a).toInt()
        c.drawText(tr("quilômetros"), cx, y, text)

        val pace = if (cycling) "%.1f km/h".format(com.fitcrat.app.i18n.I18n.locale, if (input.elapsedSec > 0) input.distanceM / input.elapsedSec * 3.6 else 0.0)
        else "${RunMath.formatPace(input.averagePaceSecPerKm)} /km"
        val grid = listOf(
            tr("Tempo") to RunMath.formatDuration(input.elapsedSec),
            (if (cycling) tr("Velocidade") else tr("Ritmo")) to pace,
            tr("Calorias") to "${input.calories} kcal",
            tr("Subida") to "%.0f m".format(input.elevationGainM),
        )
        y += 80f * u
        val cols = if (portrait) 2 else 4
        val cw = min(W - 80f * u, (if (portrait) 560f else 1000f) * u) / cols
        val left = cx - cw * cols / 2
        grid.forEachIndexed { i, (label, value) ->
            val gx = left + cw * (i % cols) + cw / 2
            val gy = y + (i / cols) * 120f * u
            text.typeface = Typeface.DEFAULT; text.textSize = 24f * u; text.alpha = (200 * a).toInt()
            c.drawText(label, gx, gy, text)
            text.typeface = black; text.textSize = 44f * u; text.alpha = alpha
            c.drawText(value, gx, gy + 52f * u, text)
        }
        y += (if (portrait) 2 else 1) * 120f * u + 30f * u
        if (fastest != null && input.splits.size > 1) {
            val bi = input.splits.indexOf(fastest)
            text.typeface = bold; text.textSize = 28f * u; text.alpha = alpha
            text.color = gold
            c.drawText(tr("★ Melhor parcial: {0} • {1}", bi + 1, RunMath.formatSplitTime(fastest)), cx, y, text)
            text.color = Color.WHITE
        }
        text.typeface = bold; text.textSize = 22f * u; text.alpha = (190 * a).toInt()
        c.drawText(tr("Gravado com FitCrat"), cx, H - 80f * u, text)
    }

    // ------------------------------------------------------------ utilidades

    private fun stroke(c: Canvas, path: Path, width: Float, color: Int) {
        paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.STROKE
        paint.strokeWidth = width; paint.color = color
        paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
        c.drawPath(path, paint)
    }

    private fun typeLabel() = when (input.type) { "walking" -> tr("Caminhada"); "cycling" -> tr("Ciclismo"); else -> tr("Corrida") }
    private fun ellipsize(s: String, max: Int) = if (s.length <= max) s else s.take(max - 1) + "…"

    fun release() { if (ownsMap) map.recycle() }
}
