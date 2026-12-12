package com.fitcrat.app.ui.activity

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.fitcrat.app.data.AchievementDto
import com.fitcrat.app.data.ActivityDetailDto
import com.fitcrat.app.nutrition.SocialMath
import com.fitcrat.app.run.ActivityMath
import com.fitcrat.app.run.Effort
import com.fitcrat.app.run.RunMath
import com.fitcrat.app.run.SeriesPoint
import com.fitcrat.app.run.SplitRow
import com.fitcrat.app.ui.components.AiMascot
import com.fitcrat.app.ui.components.MascotMood
import com.fitcrat.app.ui.run.RouteView
import com.fitcrat.app.ui.social.Avatar
import com.fitcrat.app.ui.social.CommentsSheet
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

private val PtBr = Locale("pt", "BR")
private val Gold = Color(0xFFF2B705)
private val Silver = Color(0xFFB8C0C7)
private val Bronze = Color(0xFFCD7F4A)
private val Like = Color(0xFFE11D48)
private val ElevColor = Color(0xFF8B6F47)

private fun whenText(iso: String?): String = runCatching {
    val d = OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
    d.format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy 'às' HH:mm", PtBr))
}.getOrDefault("")

@Composable
fun ActivityDetailScreen(id: String, onBack: () -> Unit, onOpenUser: (String) -> Unit) {
    val vm: ActivityDetailViewModel = viewModel(key = "activity-$id", factory = ActivityDetailViewModel.factory(id))
    val ui by vm.ui.collectAsStateWithLifecycle()
    val comments by vm.comments.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var fullMap by remember { mutableStateOf(false) }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }

    Box(Modifier.fillMaxSize()) {
        val a = ui.act
        when {
            ui.loading && a == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            a == null -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ui.error ?: "Atividade não encontrada", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = vm::load) { Text("Tentar de novo") }
                TextButton(onClick = onBack) { Text("Voltar") }
            }
            else -> LazyColumn(
                Modifier.fillMaxSize().statusBarsPadding(),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item { TopBar(onBack) }
                item { Header(a, onOpenUser) }
                if (a.route.size >= 2) item { MapCard(a, onExpand = { fullMap = true }) }
                item { StatsGrid(a) }
                item { SocialBar(a, vm::toggleLike, vm::openComments) }
                if (a.achievements.isNotEmpty()) item { AchievementsCard(a.achievements) }
                if (a.is_mine || !a.ai_analysis.isNullOrBlank()) item {
                    CratiCard(a.ai_analysis, a.is_mine, ui.analyzing, ui.analysisError, onAnalyze = { vm.analyze() }, onRefresh = { vm.analyze(refresh = true) })
                }
                if (!a.map_image_url.isNullOrBlank() || !a.video_url.isNullOrBlank()) item { MediaCard(a) }
                if (ui.splits.isNotEmpty()) item { SplitsCard(ui.splits, a.type == "cycling") }
                if (ui.pace.size >= 2 || ui.elevation.size >= 2) item { ChartsCard(ui.pace, ui.elevation, a.type == "cycling") }
                a.notes?.takeIf { it.isNotBlank() }?.let { n -> item { NotesCard(n) } }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }

    if (fullMap) ui.act?.let { a ->
        Dialog(onDismissRequest = { fullMap = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize()) {
                RouteView(a.route, follow = false, modifier = Modifier.fillMaxSize(), gestures = true)
                Surface(
                    onClick = { fullMap = false }, shape = CircleShape, color = Color.White, shadowElevation = 4.dp,
                    modifier = Modifier.statusBarsPadding().padding(16.dp).size(44.dp),
                ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Close, "Fechar mapa") } }
            }
        }
    }

    comments?.let { CommentsSheet(it, vm::sendComment, vm::closeComments, onOpenUser = { uid -> vm.closeComments(); onOpenUser(uid) }) }
}

@Composable
private fun TopBar(onBack: () -> Unit) {
    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
        Text("Atividade", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Header(a: ActivityDetailDto, onOpenUser: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { a.user_id?.let(onOpenUser) }) {
            Avatar(a.user_avatar_url, a.user_name, 44.dp, ring = true)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(a.user_name ?: "Atleta", fontWeight = FontWeight.Bold)
                Text("${SocialMath.typeLabel(a.type)} • ${whenText(a.created_at)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!a.is_public) Icon(Icons.Filled.Lock, "Só você vê", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(a.title ?: SocialMath.typeLabel(a.type), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        a.description?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun MapCard(a: ActivityDetailDto, onExpand: () -> Unit) {
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(260.dp).clip(RoundedCornerShape(22.dp))) {
        RouteView(a.route, follow = false, modifier = Modifier.fillMaxSize(), gestures = false)
        // por cima do mapa: deixa a lista rolar e abre o mapa grande ao tocar
        Box(Modifier.fillMaxSize().clickable(onClick = onExpand))
        Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.92f), shadowElevation = 2.dp, modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(38.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Fullscreen, "Ampliar mapa") }
        }
    }
}

@Composable
private fun SectionCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) { Column(Modifier.fillMaxWidth().padding(18.dp)) { content() } }
}

@Composable
private fun Title(text: String) = Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

@Composable
private fun StatsGrid(a: ActivityDetailDto) {
    val cycling = a.type == "cycling"
    // mesmo ritmo salvo que o feed e o histórico mostram; recalcula só se faltar
    val avgPace = a.pace?.takeIf { it.isNotBlank() && it != "--:--" }
        ?: RunMath.formatPace(RunMath.averagePace(a.duration_seconds.toLong(), a.distanceM))
    val kmh = if (a.duration_seconds > 0) a.distanceM / a.duration_seconds * 3.6 else 0.0
    val cells = buildList {
        add("Distância" to "%.2f km".format(PtBr, a.distanceM / 1000))
        add("Tempo" to RunMath.formatDuration(a.duration_seconds.toLong()))
        add(if (cycling) "Velocidade" to "${RunMath.formatSpeedKmh(kmh)} km/h" else "Ritmo" to "$avgPace /km")
        add("Elevação" to "%.0f m".format(a.elevationM))
        a.calories?.takeIf { it > 0 }?.let { add("Calorias" to "$it kcal") }
        a.effort_level?.let { add("Esforço" to "$it/10") }
    }
    SectionCard {
        cells.chunked(3).forEachIndexed { i, row ->
            if (i > 0) Spacer(Modifier.height(14.dp))
            Row {
                row.forEach { (label, value) ->
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SocialBar(a: ActivityDetailDto, onLike: () -> Unit, onComments: () -> Unit) {
    Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onLike) {
            Icon(if (a.liked_by_me) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, if (a.liked_by_me) "Descurtir" else "Curtir",
                tint = if (a.liked_by_me) Like else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(28.dp))
        }
        Text(if (a.likes_count == 1) "1 curtida" else "${a.likes_count} curtidas", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(12.dp))
        IconButton(onClick = onComments) { Icon(Icons.Filled.ChatBubbleOutline, "Comentários", Modifier.size(26.dp)) }
        Text(
            if (a.comments_count == 1) "1 comentário" else "${a.comments_count} comentários",
            fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onComments),
        )
    }
}

@Composable
private fun AchievementsCard(list: List<AchievementDto>) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.EmojiEvents, null, tint = Gold)
            Spacer(Modifier.width(8.dp))
            Title(if (list.size == 1) "1 conquista" else "${list.size} conquistas")
        }
        list.forEach { ach ->
            val effort = Effort.byKey(ach.effort) ?: return@forEach
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(when (ach.rank) { 1 -> Gold; 2 -> Silver; else -> Bronze }),
                    contentAlignment = Alignment.Center,
                ) { Text(ActivityMath.rankLabel(ach.rank), color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp) }
                Spacer(Modifier.width(12.dp))
                Text(
                    if (ach.rank == 1) "Recorde pessoal em ${effort.label}" else "${ach.rank}º melhor tempo em ${effort.label}",
                    Modifier.weight(1f), fontWeight = FontWeight.SemiBold,
                )
                Text(RunMath.formatDuration(ach.sec.toLong()), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun CratiCard(text: String?, mine: Boolean, loading: Boolean, error: String?, onAnalyze: () -> Unit, onRefresh: () -> Unit) {
    Card(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Box(Modifier.background(Brush.linearGradient(listOf(Color(0xFF0F2A1C), Color(0xFF166534)))).fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AiMascot(size = 52.dp, mood = if (loading) MascotMood.Thinking else if (text != null) MascotMood.Happy else MascotMood.Waving)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Análise do Crati", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text("Seu treinador com IA", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                    }
                    if (mine && text != null && !loading) {
                        IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, "Gerar de novo", tint = Color.White) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                when {
                    loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("O Crati está analisando seu treino…", color = Color.White)
                    }
                    text != null -> Text(text, color = Color.White, style = MaterialTheme.typography.bodyMedium, lineHeight = 21.sp)
                    else -> {
                        Text("Peça ao Crati uma análise desta atividade: o que foi bom, o que observar e uma dica para o próximo treino.",
                            color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onAnalyze) { Text("Analisar com o Crati") }
                    }
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = Color(0xFFFECACA), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun MediaCard(a: ActivityDetailDto) {
    SectionCard {
        Title("Fotos e vídeo")
        Spacer(Modifier.height(12.dp))
        a.map_image_url?.takeIf { it.isNotBlank() }?.let { url ->
            AsyncImage(url, "Imagem da atividade", contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(RoundedCornerShape(16.dp)).background(Color(0xFFE8F5EC)))
        }
        a.video_url?.takeIf { it.isNotBlank() }?.let { url ->
            if (!a.map_image_url.isNullOrBlank()) Spacer(Modifier.height(12.dp))
            InlineVideo(url)
        }
    }
}

/** Vídeo da atividade: capa com botão; ao tocar, toca ali mesmo com controles. */
@Composable
private fun InlineVideo(url: String) {
    var playing by remember(url) { mutableStateOf(false) }
    Box(
        Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(RoundedCornerShape(16.dp)).background(Color(0xFF0F2A1C)),
        contentAlignment = Alignment.Center,
    ) {
        if (!playing) {
            Column(Modifier.fillMaxSize().clickable { playing = true }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.92f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.PlayArrow, "Reproduzir vídeo", tint = Color(0xFF166534), modifier = Modifier.size(44.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text("Vídeo da atividade", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val controls = MediaController(ctx)
                        controls.setAnchorView(this)
                        setMediaController(controls)
                        setVideoURI(Uri.parse(url))
                        setOnPreparedListener { mp -> mp.isLooping = true; start() }
                    }
                },
                onRelease = { it.stopPlayback() },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SplitsCard(splits: List<SplitRow>, cycling: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val full = splits.filter { it.meters >= (if (cycling) 5000.0 else 1000.0) - 1 }.ifEmpty { splits }
    val fastest = full.minOf { it.paceSecPerKm }
    val slowest = full.maxOf { it.paceSecPerKm }
    val hasElev = splits.any { it.elevDeltaM != null }
    SectionCard {
        Title("Parciais")
        Spacer(Modifier.height(10.dp))
        Row {
            Text(if (cycling) "Trecho" else "Km", Modifier.width(72.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (cycling) "Veloc." else "Ritmo", Modifier.width(72.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            if (hasElev) Text("Elev", Modifier.width(52.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        splits.forEach { s ->
            Spacer(Modifier.height(8.dp))
            val partial = s.meters < (if (cycling) 5000.0 else 1000.0) - 1
            val best = !partial && s.paceSecPerKm == fastest && full.size > 1
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (partial) (if (s.meters >= 1000) "%.1f".format(PtBr, s.meters / 1000) else "${s.meters.toInt()} m") else if (cycling) "${s.index * 5}" else "${s.index}",
                    Modifier.width(72.dp), fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (cycling) RunMath.formatSpeedKmh(s.speedKmh) else RunMath.formatPace(s.paceSecPerKm),
                    Modifier.width(72.dp).padding(end = 8.dp), fontWeight = FontWeight.Bold, color = if (best) primary else MaterialTheme.colorScheme.onSurface,
                )
                // barra: maior = mais rápido
                val span = max(1, slowest - fastest)
                val frac = (0.35f + 0.65f * (slowest - s.paceSecPerKm).coerceAtLeast(0) / span.toFloat()).coerceIn(0.2f, 1f)
                Box(Modifier.weight(1f).height(14.dp)) {
                    Box(Modifier.fillMaxWidth(frac).fillMaxSize().clip(RoundedCornerShape(7.dp)).background(if (best) primary else primary.copy(alpha = 0.35f)))
                }
                if (hasElev) Text(
                    s.elevDeltaM?.let { (if (it >= 0) "+" else "") + "%.0f".format(it) } ?: "",
                    Modifier.width(52.dp).padding(start = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ChartsCard(pace: List<SeriesPoint>, elevation: List<SeriesPoint>, cycling: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    SectionCard {
        if (pace.size >= 2) {
            Title(if (cycling) "Velocidade" else "Ritmo")
            val values = if (cycling) pace.map { 3600.0 / it.value } else pace.map { it.value }
            val best = if (cycling) values.max() else values.min()
            Text(
                if (cycling) "Máxima: ${RunMath.formatSpeedKmh(best)} km/h" else "Mais rápido: ${RunMath.formatPace(best.toInt())} /km",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            // ritmo: mais rápido fica em cima (eixo invertido)
            // escala mínima de 1:30 /km (ou 10 km/h) para pequenas variações não parecerem enormes
            LineChart(pace.map { it.km }, values, primary, invert = !cycling, fill = false, minSpan = if (cycling) 10.0 else 90.0)
            Spacer(Modifier.height(16.dp))
        }
        if (elevation.size >= 2) {
            Title("Elevação")
            val lo = elevation.minOf { it.value }; val hi = elevation.maxOf { it.value }
            Text("De %.0f a %.0f m".format(lo, hi), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            LineChart(elevation.map { it.km }, elevation.map { it.value }, ElevColor, invert = false, fill = true, minSpan = 20.0)
        }
        val totalKm = (pace.lastOrNull()?.km ?: elevation.lastOrNull()?.km ?: 0.0)
        if (totalKm > 0) Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text("0 km", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("%.1f km".format(PtBr, max(totalKm, elevation.lastOrNull()?.km ?: 0.0)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LineChart(xs: List<Double>, ys: List<Double>, color: Color, invert: Boolean, fill: Boolean, minSpan: Double = 0.0) {
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        if (xs.size < 2) return@Canvas
        val x0 = xs.first(); val x1 = xs.last()
        var lo = ys.min(); var hi = ys.max()
        if (hi - lo < minSpan) { val mid = (hi + lo) / 2; lo = mid - minSpan / 2; hi = mid + minSpan / 2 }
        if (hi - lo < 1e-6) { lo -= 1; hi += 1 }
        val pad = (hi - lo) * 0.1; lo -= pad; hi += pad
        for (g in 0..2) drawLine(grid, Offset(0f, size.height * g / 2f), Offset(size.width, size.height * g / 2f), 1.5f)
        val pts = xs.indices.map { i ->
            val fx = if (x1 > x0) ((xs[i] - x0) / (x1 - x0)).toFloat() else i / (xs.size - 1f)
            val fy = ((ys[i] - lo) / (hi - lo)).toFloat()
            Offset(fx * size.width, if (invert) fy * size.height else (1 - fy) * size.height)
        }
        if (fill) {
            val area = Path().apply { moveTo(pts.first().x, size.height); pts.forEach { lineTo(it.x, it.y) }; lineTo(pts.last().x, size.height); close() }
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.45f), color.copy(alpha = 0.05f))))
        }
        val line = Path().apply { pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        drawPath(line, color, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
    }
}

@Composable
private fun NotesCard(notes: String) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Title("Suas anotações")
        }
        Spacer(Modifier.height(6.dp))
        Text(notes)
    }
}
