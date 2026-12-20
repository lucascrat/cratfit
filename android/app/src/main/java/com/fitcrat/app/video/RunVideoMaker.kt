package com.fitcrat.app.video

import com.fitcrat.app.i18n.tr
import android.content.Context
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
import kotlinx.coroutines.ensureActive
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Imagem do mapa enquadrando a rota e a posição de cada ponto da rota nessa imagem (em pixels). */
class MapShot(val bitmap: Bitmap, val points: List<PointF>) {
    /**
     * Versão que pode ser mostrada aos outros: os pontos das duas pontas da rota ficam parados no
     * primeiro e no último trecho visível. Null (sem mapa) se a rota for curta demais.
     */
    fun hidingEnds(route: List<com.fitcrat.app.run.RoutePoint>): MapShot? {
        if (points.size != route.size) return null
        val visible = com.fitcrat.app.run.RoutePrivacy.visibleRange(route) ?: return null
        return MapShot(bitmap, points.indices.map { points[it.coerceIn(visible)] })
    }
}

/**
 * Gera o vídeo da atividade (estilo Relive): o mapa com a rota sendo desenhada, os números correndo,
 * cada parcial destacada quando é concluída e um resumo no final. Vertical 720x1280, 30 fps, sem áudio.
 */
object RunVideoMaker {
    const val W = 720
    const val H = 1280
    const val FPS = 30

    /** Tempo gasto desenhando e codificando no último vídeo (diagnóstico). */
    @Volatile var drawNs = 0L
    @Volatile var encodeNs = 0L
    @Volatile var lastEncoder = ""

    suspend fun render(
        context: Context, input: VideoInput, fullShot: MapShot?,
        options: VideoOptions = VideoOptions(effect = VideoEffect.Classic),
        onProgress: (Float) -> Unit,
    ): File {
        val shot = fullShot?.hidingEnds(input.route)
        val dir = File(context.cacheDir, "videos").apply { mkdirs() }
        // limpa vídeos antigos (mais de 1 dia) do cache
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
        val stamp = System.currentTimeMillis()
        val file = File(dir, "fitcrat_$stamp.mp4")

        val plan = VideoPlan(input, FPS)
        val classic = options.effect == VideoEffect.Classic
        val w = if (classic) W else options.format.width
        val h = if (classic) H else options.format.height
        val renderer: VideoFrameRenderer =
            if (classic) FrameRenderer(plan, shot)
            else CinematicRenderer(plan, shot, options.effect, w, h, options.routeColor)
        val music = options.music
        val share = if (music != null) 0.9f else 1f
        val frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frame)
        val raw = if (music != null) File(dir, "raw_$stamp.mp4") else file
        // caminho rápido pela GPU; se o aparelho não suportar, converte na CPU
        val encoder: FrameSink = runCatching { GlMp4Encoder(raw, w, h, FPS) }.getOrElse { Mp4Encoder(raw, w, h, FPS) }
        lastEncoder = encoder.javaClass.simpleName
        drawNs = 0; encodeNs = 0
        try {
            for (f in 0 until plan.totalFrames) {
                coroutineContext.ensureActive()
                val t0 = System.nanoTime()
                renderer.draw(canvas, f)
                val t1 = System.nanoTime()
                encoder.addFrame(frame)
                drawNs += t1 - t0; encodeNs += System.nanoTime() - t1
                if (f % 5 == 0) onProgress(share * f / plan.totalFrames)
            }
            encoder.finish()
        } catch (e: Throwable) {
            encoder.release()
            raw.delete()
            throw e
        } finally {
            frame.recycle()
            (renderer as? CinematicRenderer)?.release()
        }
        if (music != null) {
            try {
                coroutineContext.ensureActive()
                val pcm = MusicSynth.render(music, plan.totalFrames.toDouble() / FPS + 0.3)
                onProgress(0.95f)
                MusicMux.addMusic(raw, pcm, MusicSynth.SR, file)
            } catch (e: Throwable) {
                file.delete()
                // sem música é melhor que sem vídeo: usa o vídeo mudo se a trilha falhar
                if (e is kotlinx.coroutines.CancellationException) { raw.delete(); throw e }
                android.util.Log.w("RunVideoMaker", "trilha falhou", e)
                raw.renameTo(file)
            } finally {
                raw.delete()
            }
        }
        onProgress(1f)
        return file
    }
}

private class FrameRenderer(private val plan: VideoPlan, shot: MapShot?) : VideoFrameRenderer {
    private val input = plan.input
    private val W = RunVideoMaker.W
    private val H = RunVideoMaker.H
    private val cycling = input.type == "cycling"

    private val green = Color.rgb(0x16, 0xA3, 0x4A)
    private val greenDeep = Color.rgb(0x0B, 0x3D, 0x1E)
    private val greenSoft = Color.rgb(0xDD, 0xF7, 0xE6)
    private val ink = Color.rgb(0x14, 0x23, 0x1A)
    private val inkSoft = Color.rgb(0x5C, 0x6F, 0x63)
    private val gold = Color.rgb(0xF2, 0xA9, 0x00)

    private val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val black = Typeface.create("sans-serif-black", Typeface.NORMAL)

    private val mapBitmap: Bitmap? = shot?.bitmap
    private val mapH: Int
    private val pts: List<PointF>

    // momento (quadro) em que cada parcial foi concluída no vídeo
    private val splitFrame = IntArray(input.splits.size) { -1 }
    private val fastest = input.splits.minOrNull()

    init {
        if (shot != null && shot.points.size == input.route.size && shot.bitmap.width > 0) {
            val s = W.toFloat() / shot.bitmap.width
            mapH = min((shot.bitmap.height * s).toInt(), 820)
            pts = shot.points.map { PointF(it.x * s, it.y * s) }
        } else {
            mapH = 700
            pts = fitRoute(RectF(70f, 110f, W - 70f, mapH - 90f))
        }
    }

    /** Sem mapa: projeta a rota num retângulo (equiretangular, corrigindo a latitude). */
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

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(c: Canvas, frame: Int) {
        val (phase, p) = plan.phaseAt(frame)
        val prog = plan.routeProgress(frame)
        val dist = plan.totalM * prog
        val done = plan.splitsDone(dist)
        for (i in 0 until done) if (splitFrame[i] < 0) splitFrame[i] = frame

        c.drawColor(Color.WHITE)
        drawMap(c, dist, frame)
        drawPanel(c, frame, dist, done)
        if (phase == VideoPlan.Phase.Intro) drawIntro(c, p)
        if (phase == VideoPlan.Phase.Outro) drawOutro(c, p)
    }

    // ------------------------------------------------------------ mapa e rota

    /** Parte fixa do mapa, desenhada uma vez e reaproveitada em todos os quadros. */
    private val mapBase: Bitmap by lazy {
        Bitmap.createBitmap(W, mapH, Bitmap.Config.ARGB_8888).also { b -> drawMapBase(Canvas(b)) }
    }

    private fun drawMap(c: Canvas, dist: Double, frame: Int) {
        c.save()
        c.clipRect(0, 0, W, mapH)
        c.drawBitmap(mapBase, 0f, 0f, null)
        if (pts.size >= 2) {
            val (idx, f) = plan.locate(dist)
            val head = lerp(pts[idx], pts[(idx + 1).coerceAtMost(pts.lastIndex)], f.toFloat())
            val done = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1..idx) lineTo(pts[i].x, pts[i].y)
                lineTo(head.x, head.y)
            }
            stroke(c, done, 20f, Color.WHITE)
            stroke(c, done, 12f, green)

            // largada
            dot(c, pts[0], 11f, Color.WHITE, green, 4f)

            // marcadores de parcial já passados
            plan.splitMarks().forEachIndexed { i, mark ->
                if (mark <= dist) {
                    val (mi, mf) = plan.locate(mark)
                    val mp = lerp(pts[mi], pts[(mi + 1).coerceAtMost(pts.lastIndex)], mf.toFloat())
                    val best = input.splits.getOrNull(i) == fastest
                    dot(c, mp, 17f, if (best) gold else Color.WHITE, if (best) Color.WHITE else greenDeep, 3f)
                    text.reset(); text.isAntiAlias = true; text.typeface = bold; text.textSize = 16f
                    text.color = if (best) Color.WHITE else greenDeep; text.textAlign = Paint.Align.CENTER
                    c.drawText("${i + 1}", mp.x, mp.y + 6f, text)
                }
            }

            // corredor com halo pulsando
            val pulse = (sin(frame / 5.0) * 0.5 + 0.5).toFloat()
            paint.reset(); paint.isAntiAlias = true; paint.color = Color.argb((90 * (1 - pulse)).toInt() + 40, 0x16, 0xA3, 0x4A)
            c.drawCircle(head.x, head.y, 26f + 14f * pulse, paint)
            dot(c, head, 15f, green, Color.WHITE, 5f)
        }
        c.restore()
    }

    private fun drawMapBase(c: Canvas) {
        val bmp = mapBitmap
        if (bmp != null) {
            val s = W.toFloat() / bmp.width
            c.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF(0f, 0f, W.toFloat(), bmp.height * s), paint.apply { reset(); isFilterBitmap = true })
        } else {
            paint.reset()
            paint.shader = LinearGradient(0f, 0f, 0f, mapH.toFloat(), Color.rgb(0xE8, 0xF5, 0xEC), Color.rgb(0xC9, 0xEB, 0xD4), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, W.toFloat(), mapH.toFloat(), paint)
            paint.shader = null
            paint.color = Color.argb(40, 0x16, 0xA3, 0x4A); paint.strokeWidth = 2f
            var g = 0f
            while (g < W) { c.drawLine(g, 0f, g, mapH.toFloat(), paint); g += 60f }
            g = 0f
            while (g < mapH) { c.drawLine(0f, g, W.toFloat(), g, paint); g += 60f }
        }
        if (pts.size >= 2) {
            // rota inteira bem clarinha, e o trecho já percorrido em verde forte com contorno branco
            val full = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y) }
            stroke(c, full, 10f, Color.argb(110, 255, 255, 255))
            stroke(c, full, 6f, Color.argb(90, 0x16, 0xA3, 0x4A))

        }
        // selo
        paint.reset(); paint.isAntiAlias = true; paint.color = Color.WHITE
        val badge = RectF(24f, 28f, 250f, 84f)
        c.drawRoundRect(badge, 28f, 28f, paint)
        text.reset(); text.isAntiAlias = true; text.textAlign = Paint.Align.LEFT; text.typeface = black; text.textSize = 30f; text.color = green
        c.drawText("FitCrat", 48f, 67f, text)
        text.typeface = bold; text.textSize = 20f; text.color = inkSoft
        c.drawText(typeLabel(), 168f, 65f, text)
    }

    // ------------------------------------------------------------ painel de números e parciais

    private fun drawPanel(c: Canvas, frame: Int, dist: Double, done: Int) {
        val top = mapH - 44f
        paint.reset(); paint.isAntiAlias = true; paint.color = Color.WHITE
        c.drawRoundRect(RectF(0f, top, W.toFloat(), H + 60f), 44f, 44f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.color = Color.argb(40, 0, 0, 0)
        c.drawRoundRect(RectF(0f, top, W.toFloat(), H + 60f), 44f, 44f, paint)

        var y = top + 70f
        text.reset(); text.isAntiAlias = true; text.textAlign = Paint.Align.LEFT; text.typeface = bold; text.textSize = 32f; text.color = ink
        c.drawText(ellipsize(input.title, 30), 40f, y, text)

        // números correndo
        val distShown = input.distanceM * (dist / plan.totalM.coerceAtLeast(1.0))
        val time = plan.timeAt(dist)
        y += 90f
        stat(c, 40f, y, "%.2f".format(com.fitcrat.app.i18n.I18n.locale, distShown / 1000), "km")
        stat(c, 280f, y, RunMath.formatDuration(time.toLong()), tr("tempo"))
        val third = if (cycling) {
            val kmh = if (time > 0) distShown / time * 3.6 else 0.0
            "%.1f".format(com.fitcrat.app.i18n.I18n.locale, kmh) to "km/h"
        } else {
            val pace = if (distShown > 20) (time / (distShown / 1000)).toInt() else null
            RunMath.formatPace(pace) to "/km"
        }
        stat(c, 520f, y, third.first, third.second)

        // destaque da parcial recém-concluída
        y += 40f
        val last = done - 1
        if (last >= 0) {
            val age = (frame - splitFrame[last]).toFloat() / RunVideoMaker.FPS
            if (age < 1.6f) {
                val a = min(1f, age / 0.2f) * min(1f, (1.6f - age) / 0.3f)
                splitCard(c, y, last, a, scale = 0.92f + 0.08f * min(1f, age / 0.2f))
            }
        }

        // lista das últimas parciais
        val listTop = y + 175f
        text.reset(); text.isAntiAlias = true; text.textAlign = Paint.Align.LEFT; text.typeface = bold; text.textSize = 24f; text.color = inkSoft
        c.drawText(tr("PARCIAIS • {0}", RunMath.formatSplitDistance(input.splitDistanceM)), 40f, listTop, text)
        val rows = min(done, 6)
        val first = done - rows
        for (r in 0 until rows) {
            val i = first + r
            splitRow(c, listTop + 26f + r * 54f, i, done)
        }
        if (done == 0) {
            text.typeface = Typeface.DEFAULT; text.textSize = 24f; text.color = inkSoft
            c.drawText(tr("A primeira parcial aparece aqui…"), 40f, listTop + 60f, text)
        }
    }

    private fun splitCard(c: Canvas, y: Float, i: Int, alpha: Float, scale: Float) {
        val sec = input.splits[i]
        val best = sec == fastest && input.splits.size > 1
        c.save()
        c.scale(scale, scale, W / 2f, y + 70f)
        paint.reset(); paint.isAntiAlias = true
        paint.color = if (best) gold else green; paint.alpha = (255 * alpha).toInt()
        c.drawRoundRect(RectF(40f, y, W - 40f, y + 140f), 32f, 32f, paint)
        text.reset(); text.isAntiAlias = true; text.textAlign = Paint.Align.LEFT; text.color = Color.WHITE; text.alpha = (255 * alpha).toInt()
        text.typeface = bold; text.textSize = 24f
        c.drawText(
            (if (best) tr("MELHOR PARCIAL • ") else tr("PARCIAL {0} • ", i + 1)) + RunMath.formatSplitDistance(input.splitDistanceM),
            70f, y + 44f, text,
        )
        text.typeface = black; text.textSize = 66f
        c.drawText(RunMath.formatSplitTime(sec), 70f, y + 116f, text)
        text.typeface = bold; text.textSize = 30f; text.textAlign = Paint.Align.RIGHT
        val rate = if (cycling) "%.1f km/h".format(com.fitcrat.app.i18n.I18n.locale, RunMath.splitSpeedKmh(sec, input.splitDistanceM))
        else "${RunMath.formatPace(RunMath.splitPace(sec, input.splitDistanceM))} /km"
        c.drawText(rate, W - 70f, y + 108f, text)
        c.restore()
    }

    private fun splitRow(c: Canvas, y: Float, i: Int, done: Int) {
        val sec = input.splits[i]
        val shown = input.splits.take(done)
        val fast = shown.min(); val slow = shown.max()
        val frac = if (slow == fast) 1f else 0.3f + 0.7f * (slow - sec).toFloat() / (slow - fast)
        val best = sec == fastest && input.splits.size > 1
        text.reset(); text.isAntiAlias = true; text.textAlign = Paint.Align.LEFT; text.typeface = bold; text.textSize = 24f; text.color = ink
        c.drawText("${i + 1}", 40f, y + 30f, text)
        paint.reset(); paint.isAntiAlias = true
        paint.color = greenSoft
        c.drawRoundRect(RectF(90f, y + 8f, 520f, y + 38f), 12f, 12f, paint)
        paint.color = if (best) gold else green
        c.drawRoundRect(RectF(90f, y + 8f, 90f + 430f * frac, y + 38f), 12f, 12f, paint)
        text.textAlign = Paint.Align.RIGHT
        c.drawText(RunMath.formatSplitTime(sec), W - 40f, y + 32f, text)
    }

    private fun stat(c: Canvas, x: Float, y: Float, value: String, label: String) {
        text.reset(); text.isAntiAlias = true; text.textAlign = Paint.Align.LEFT; text.typeface = black; text.textSize = 56f; text.color = ink
        c.drawText(value, x, y, text)
        text.typeface = bold; text.textSize = 22f; text.color = inkSoft
        c.drawText(label, x, y + 32f, text)
    }

    // ------------------------------------------------------------ abertura e resumo

    private fun drawIntro(c: Canvas, p: Double) {
        val a = (1 - max(0.0, (p - 0.6) / 0.4)).toFloat()
        paint.reset(); paint.isAntiAlias = true; paint.color = Color.argb((150 * a).toInt(), 0, 0, 0)
        c.drawRect(0f, 0f, W.toFloat(), mapH.toFloat(), paint)
        text.reset(); text.isAntiAlias = true; text.textAlign = Paint.Align.LEFT; text.color = Color.WHITE; text.alpha = (255 * a).toInt()
        text.textAlign = Paint.Align.CENTER; text.typeface = bold; text.textSize = 30f
        c.drawText(typeLabel().uppercase(), W / 2f, mapH / 2f - 40f, text)
        text.typeface = black; text.textSize = 54f
        c.drawText(ellipsize(input.title, 22), W / 2f, mapH / 2f + 30f, text)
    }

    private fun drawOutro(c: Canvas, p: Double) {
        val a = min(1.0, p / 0.18).toFloat()
        paint.reset(); paint.isAntiAlias = true
        paint.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), green, greenDeep, Shader.TileMode.CLAMP)
        paint.alpha = (255 * a).toInt()
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
        paint.shader = null
        if (a < 0.6f) return
        val ta = ((a - 0.6f) / 0.4f).coerceIn(0f, 1f)
        val alpha = (255 * ta).toInt()

        text.reset(); text.isAntiAlias = true; text.textAlign = Paint.Align.LEFT; text.color = Color.WHITE; text.alpha = alpha
        text.typeface = black; text.textSize = 40f
        c.drawText("FitCrat", 50f, 110f, text)
        text.typeface = bold; text.textSize = 28f; text.alpha = (200 * ta).toInt()
        c.drawText(ellipsize(input.title, 34), 50f, 160f, text)

        text.alpha = alpha; text.typeface = black; text.textSize = 140f
        c.drawText("%.2f".format(com.fitcrat.app.i18n.I18n.locale, input.distanceM / 1000), 44f, 320f, text)
        text.typeface = bold; text.textSize = 36f
        c.drawText(tr("quilômetros"), 54f, 370f, text)

        val pace = if (cycling) "%.1f km/h".format(com.fitcrat.app.i18n.I18n.locale, if (input.elapsedSec > 0) input.distanceM / input.elapsedSec * 3.6 else 0.0)
        else "${RunMath.formatPace(input.averagePaceSecPerKm)} /km"
        val grid = listOf(
            tr("Tempo") to RunMath.formatDuration(input.elapsedSec),
            (if (cycling) tr("Velocidade") else tr("Ritmo médio")) to pace,
            tr("Calorias") to "${input.calories} kcal",
            tr("Subida") to "%.0f m".format(input.elevationGainM),
        )
        grid.forEachIndexed { i, (label, value) ->
            val x = 50f + (i % 2) * 320f
            val y = 460f + (i / 2) * 120f
            text.typeface = Typeface.DEFAULT; text.textSize = 26f; text.alpha = (200 * ta).toInt()
            c.drawText(label, x, y, text)
            text.typeface = black; text.textSize = 48f; text.alpha = alpha
            c.drawText(value, x, y + 56f, text)
        }

        var y = 760f
        if (input.splits.isNotEmpty()) {
            val bestIdx = input.splits.indexOf(fastest)
            paint.reset(); paint.isAntiAlias = true; paint.color = Color.WHITE; paint.alpha = (40 * ta).toInt()
            c.drawRoundRect(RectF(40f, y - 50f, W - 40f, y + 40f), 26f, 26f, paint)
            text.typeface = bold; text.textSize = 30f; text.alpha = alpha; text.color = Color.WHITE
            c.drawText(
                tr("★ Melhor parcial: {0} • {1}", bestIdx + 1, RunMath.formatSplitTime(fastest!!)) +
                    if (cycling) "" else " (${RunMath.formatPace(RunMath.splitPace(fastest, input.splitDistanceM))}/km)",
                64f, y + 6f, text,
            )
            // barras de todas as parciais (até 12 cabem)
            y += 80f
            val rows = input.splits.take(12)
            val fast = input.splits.min(); val slow = input.splits.max()
            val rowH = min(34f, (H - 150f - y) / rows.size)
            rows.forEachIndexed { i, sec ->
                val frac = if (slow == fast) 1f else 0.3f + 0.7f * (slow - sec).toFloat() / (slow - fast)
                paint.color = if (sec == fast) gold else Color.WHITE
                paint.alpha = ((if (sec == fast) 255 else 150) * ta).toInt()
                val ry = y + i * rowH
                c.drawRoundRect(RectF(110f, ry, 110f + 440f * frac, ry + rowH - 8f), 8f, 8f, paint)
                text.typeface = bold; text.textSize = min(24f, rowH - 6f); text.alpha = alpha; text.textAlign = Paint.Align.LEFT
                c.drawText("${i + 1}", 56f, ry + rowH - 14f, text)
                text.textAlign = Paint.Align.RIGHT
                c.drawText(RunMath.formatSplitTime(sec), W - 50f, ry + rowH - 14f, text)
                text.textAlign = Paint.Align.LEFT
            }
            if (input.splits.size > rows.size) {
                text.typeface = Typeface.DEFAULT; text.textSize = 22f; text.alpha = (200 * ta).toInt()
                c.drawText(tr("+ {0} parciais", input.splits.size - rows.size), 56f, y + rows.size * rowH + 24f, text)
            }
        }
        text.typeface = bold; text.textSize = 24f; text.alpha = (200 * ta).toInt(); text.textAlign = Paint.Align.CENTER
        c.drawText(tr("Gravado com FitCrat"), W / 2f, H - 60f, text)
    }

    // ------------------------------------------------------------ utilidades

    private fun stroke(c: Canvas, path: Path, width: Float, color: Int) {
        paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.STROKE
        paint.strokeWidth = width; paint.color = color
        paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
        c.drawPath(path, paint)
    }

    private fun dot(c: Canvas, p: PointF, r: Float, fill: Int, ring: Int, ringW: Float) {
        paint.reset(); paint.isAntiAlias = true; paint.color = ring
        c.drawCircle(p.x, p.y, r + ringW, paint)
        paint.color = fill
        c.drawCircle(p.x, p.y, r, paint)
    }

    private fun lerp(a: PointF, b: PointF, f: Float) = PointF(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)

    private fun typeLabel() = when (input.type) { "walking" -> tr("Caminhada"); "cycling" -> tr("Ciclismo"); else -> tr("Corrida") }

    private fun ellipsize(s: String, max: Int) = if (s.length <= max) s else s.take(max - 1) + "…"
}
