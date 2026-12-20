package com.fitcrat.app.ui.components

import com.fitcrat.app.i18n.tr
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage

/** Uma página do carrossel: foto (url) ou vídeo (url, video = true). url null = arte de reserva. */
data class MediaPage(val url: String?, val video: Boolean = false)

/** Páginas de um post: imagem do post (ou arte), fotos extras e o vídeo por último. */
fun mediaPages(postImage: String?, photos: List<String>, video: String?): List<MediaPage> = buildList {
    add(MediaPage(postImage?.takeIf { it.isNotBlank() }))
    photos.filter { it.isNotBlank() }.forEach { add(MediaPage(it)) }
    video?.takeIf { it.isNotBlank() }?.let { add(MediaPage(it, video = true)) }
}

/**
 * Carrossel de fotos e vídeo no estilo Instagram: desliza para o lado, pontinhos embaixo e
 * contador "2/4" em cima. O vídeo toca sozinho, sem som, quando a página dele está na tela;
 * um toque liga o som. `fallback` desenha a página sem imagem (arte com os números).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaCarousel(
    pages: List<MediaPage>,
    modifier: Modifier = Modifier,
    onDoubleTap: (() -> Unit)? = null,
    fallback: @Composable () -> Unit = {},
    overlay: @Composable BoxScope.(page: Int) -> Unit = {},
) {
    val pager = rememberPagerState { pages.size }
    Box(modifier) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { pages[it].url ?: "art-$it" }) { i ->
            val p = pages[i]
            Box(
                Modifier.fillMaxSize().pointerInput(onDoubleTap) {
                    detectTapGestures(onDoubleTap = { onDoubleTap?.invoke() })
                },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    p.url == null -> fallback()
                    p.video -> FeedVideo(p.url, active = pager.currentPage == i)
                    else -> AsyncImage(p.url, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
        }
        overlay(pager.currentPage)
        if (pages.size > 1) {
            Text(
                "${pager.currentPage + 1}/${pages.size}",
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                    .clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
            Row(
                Modifier.align(Alignment.BottomCenter).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                repeat(pages.size) { k ->
                    Box(
                        Modifier.size(if (k == pager.currentPage) 7.dp else 6.dp).clip(CircleShape)
                            .background(Color.White.copy(alpha = if (k == pager.currentPage) 1f else 0.55f)),
                    )
                }
            }
        }
    }
}

/** Vídeo do feed: toca em loop e sem som enquanto `active`; toque liga/desliga o som. */
@Composable
fun FeedVideo(url: String, active: Boolean, modifier: Modifier = Modifier) {
    var muted by remember(url) { mutableStateOf(true) }
    var player by remember(url) { mutableStateOf<MediaPlayer?>(null) }
    Box(
        modifier.fillMaxSize().background(Color(0xFF0F2A1C)).pointerInput(url) {
            detectTapGestures(onTap = {
                muted = !muted
                player?.let { mp -> runCatching { val v = if (muted) 0f else 1f; mp.setVolume(v, v) } }
            })
        },
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(Uri.parse(url))
                    setOnPreparedListener { mp ->
                        mp.isLooping = true
                        mp.setVolume(0f, 0f)
                        player = mp
                        if (active) start()
                    }
                }
            },
            update = { v -> if (active) { if (!v.isPlaying) v.start() } else if (v.isPlaying) v.pause() },
            onRelease = { player = null; it.stopPlayback() },
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.align(Alignment.BottomEnd).padding(12.dp).size(32.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                if (muted) tr("Ligar som") else tr("Desligar som"), tint = Color.White, modifier = Modifier.size(18.dp),
            )
        }
    }
}
