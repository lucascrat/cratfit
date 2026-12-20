package com.fitcrat.app.ui.components

import com.fitcrat.app.i18n.tr
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fitcrat.app.run.RoutePoint
import com.fitcrat.app.ui.run.MapCapture
import com.fitcrat.app.ui.run.MapStyle
import com.fitcrat.app.ui.run.MapStyleButton
import com.fitcrat.app.ui.run.MapStyles
import com.fitcrat.app.ui.run.RouteView
import com.fitcrat.app.video.MapShot
import com.fitcrat.app.video.MusicLibrary
import com.fitcrat.app.video.MusicPreview
import com.fitcrat.app.video.MusicStyle
import com.fitcrat.app.video.MusicSynth
import com.fitcrat.app.video.MusicTrack
import com.fitcrat.app.video.VideoEffect
import com.fitcrat.app.video.VideoFormat
import com.fitcrat.app.video.VideoOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Escolhas guardadas entre um vídeo e outro. */
private object StudioPrefs {
    var effect = VideoEffect.Flyover
    var format = VideoFormat.Vertical
    var musicId: String? = MusicLibrary.tracks.first().id
}

/**
 * Estúdio de vídeo: efeito de câmera, formato, estilo do mapa e trilha (compostas pelo app, sem direitos autorais).
 */
@Composable
fun VideoStudioDialog(route: List<RoutePoint>, title: String, onClose: () -> Unit, onCreate: (VideoOptions, MapShot?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var effect by remember { mutableStateOf(StudioPrefs.effect) }
    var format by remember { mutableStateOf(StudioPrefs.format) }
    var music by remember { mutableStateOf(MusicLibrary.byId(StudioPrefs.musicId)) }
    var playing by remember { mutableStateOf<String?>(null) }
    var loadingTrack by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    val previews = remember { mutableStateMapOf<String, ShortArray>() }
    val capture = remember { MapCapture() }
    val shownFormat = if (effect == VideoEffect.Classic) VideoFormat.Vertical else format

    DisposableEffect(Unit) { onDispose { MusicPreview.stop() } }

    fun preview(t: MusicTrack) {
        if (playing == t.id) { MusicPreview.stop(); playing = null; return }
        scope.launch {
            loadingTrack = t.id
            val pcm = previews[t.id] ?: withContext(Dispatchers.Default) { MusicSynth.render(t, 12.0) }.also { previews[t.id] = it }
            loadingTrack = null
            runCatching { MusicPreview.play(pcm) }
            playing = t.id
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, tr("Fechar")) }
                    Text(tr("Criar vídeo"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp))
                    Spacer(Modifier.height(12.dp))

                    // mapa que vai para o vídeo (no estilo escolhido)
                    Box(
                        Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                            .aspectRatio(if (shownFormat == VideoFormat.Vertical) 0.8f else 16f / 9f)
                            .clip(RoundedCornerShape(22.dp)),
                    ) {
                        RouteView(route, follow = false, modifier = Modifier.fillMaxSize(), capture = capture, gestures = false, fitPaddingPx = 170)
                        MapStyleButton(Modifier.align(Alignment.TopStart).padding(10.dp))
                    }

                    Section(tr("Efeito de câmera"))
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VideoEffect.entries.forEach { e ->
                            EffectCard(e, e == effect) { effect = e }
                        }
                    }
                    Text(effect.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp, top = 8.dp))

                    Section(tr("Formato"))
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VideoFormat.entries.forEach { f ->
                            FilterChip(
                                selected = shownFormat == f, enabled = effect != VideoEffect.Classic,
                                onClick = { format = f }, label = { Text(f.label) },
                            )
                        }
                    }
                    if (effect == VideoEffect.Classic) Text(tr("O Clássico é sempre vertical."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp))

                    Section(tr("Música"))
                    Text(
                        tr("Trilhas compostas pelo FitCrat: livres de direitos autorais, pode postar onde quiser."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.padding(horizontal = 16.dp)) {
                        MusicTile(
                            name = tr("Sem música"), selected = music == null, colors = listOf(Color(0xFF5C6F63), Color(0xFF3A4A40)),
                            icon = Icons.Filled.MusicOff, loading = false,
                        ) { music = null; MusicPreview.stop(); playing = null }
                    }
                    MusicStyle.entries.forEach { style ->
                        Text("${style.emoji}  ${style.label}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MusicLibrary.tracks.filter { it.style == style }.forEach { t ->
                                MusicTile(
                                    name = t.name, sub = "${t.bpm} bpm", selected = music?.id == t.id,
                                    colors = listOf(Color(t.color1), Color(t.color2)),
                                    icon = if (playing == t.id) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    loading = loadingTrack == t.id,
                                ) { music = t; preview(t) }
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
                Button(
                    onClick = {
                        if (creating) return@Button
                        creating = true
                        MusicPreview.stop(); playing = null
                        StudioPrefs.effect = effect; StudioPrefs.format = format; StudioPrefs.musicId = music?.id
                        val style = MapStyles.current(context)
                        val color = when (style) {
                            MapStyle.Satellite, MapStyle.Hybrid, MapStyle.Dark -> android.graphics.Color.rgb(0xFA, 0xCC, 0x15)
                            else -> android.graphics.Color.rgb(0x16, 0xA3, 0x4A)
                        }
                        scope.launch {
                            val shot = capture.capture()
                            onCreate(VideoOptions(effect, shownFormat, music, color), shot)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 72.dp).height(54.dp), shape = RoundedCornerShape(18.dp),
                ) {
                    if (creating) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text(tr("Criar vídeo"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 20.dp, top = 22.dp, bottom = 10.dp))
}

@Composable
private fun EffectCard(e: VideoEffect, selected: Boolean, onClick: () -> Unit) {
    val icon = when (e) {
        VideoEffect.Flyover -> Icons.Filled.Flight
        VideoEffect.Rotate -> Icons.Filled.Autorenew
        VideoEffect.Zoom -> Icons.Filled.ZoomIn
        VideoEffect.Classic -> Icons.Filled.ViewAgenda
    }
    Surface(
        onClick = onClick, shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.width(104.dp).height(96.dp),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, null, Modifier.size(28.dp))
            Text(e.label, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MusicTile(name: String, sub: String? = null, selected: Boolean, colors: List<Color>, icon: ImageVector, loading: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = Color.Transparent, modifier = Modifier.size(width = 132.dp, height = 116.dp)) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors))) {
            Box(Modifier.align(Alignment.TopStart).padding(10.dp).size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                else Icon(icon, null, tint = Color.White)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                Text(name, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                if (sub != null) Text(sub, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
            }
            if (selected) Icon(Icons.Filled.CheckCircle, tr("Escolhida"), tint = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(22.dp))
        }
    }
}
