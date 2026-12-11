package com.fitcrat.app.video

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fitcrat.app.run.RoutePoint
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/** Gera um vídeo real no aparelho com uma rota simulada e confere se o MP4 é válido. */
@RunWith(AndroidJUnit4::class)
class RunVideoMakerTest {

    @Test fun geraMp4ComParciaisDe200m() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        // volta de ~2 km num círculo, ~4 m/s, ritmo variando para as parciais ficarem diferentes
        val n = 500
        val r = 318.0 / 111_195.0
        val route = (0..n).map { i ->
            val a = 2 * Math.PI * i / n
            RoutePoint(-10.0 + r * sin(a), -40.0 + r * cos(a) / cos(Math.toRadians(-10.0)), 1_000_000L + i * 1000L, elapsedMs = i * 1000L)
        }
        val splits = listOf(52, 48, 50, 45, 55, 47, 44, 51, 49, 46)
        val input = VideoInput(
            type = "running", title = "Treino de tiro 10x200", distanceM = 2000.0, elapsedSec = 500,
            averagePaceSecPerKm = 250, calories = 160, elevationGainM = 12.0,
            splits = splits, splitDistanceM = 200, route = route,
        )
        val start = System.currentTimeMillis()
        val file = RunVideoMaker.render(ctx, input, shot = null) { }
        val took = System.currentTimeMillis() - start

        val mmr = MediaMetadataRetriever().apply { setDataSource(file.absolutePath) }
        val durMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong()
        val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)!!.toInt()
        // salva alguns quadros e o vídeo para conferência visual (adb pull)
        val out = File(ctx.getExternalFilesDir(null), "video-test").apply { mkdirs() }
        file.copyTo(File(out, "teste.mp4"), overwrite = true)
        listOf(1_000L, 6_000L, 10_000L, durMs - 500).forEachIndexed { i, ms ->
            mmr.getFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST)?.let { bmp ->
                File(out, "frame$i.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        File(out, "info.txt").writeText("duracao=$durMs ms largura=$w tempo_geracao=$took ms tamanho=${file.length()} bytes desenho=${RunVideoMaker.drawNs / 1_000_000} ms codificacao=${RunVideoMaker.encodeNs / 1_000_000} ms via=${RunVideoMaker.lastEncoder}\n")
        mmr.release()

        assertTrue("duração $durMs", durMs in 12_000..25_000)
        assertTrue("largura $w", w == RunVideoMaker.W)
        assertTrue("arquivo vazio", file.length() > 50_000)
    }
}
