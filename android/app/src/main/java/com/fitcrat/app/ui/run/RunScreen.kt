package com.fitcrat.app.ui.run

import com.fitcrat.app.i18n.tr
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitcrat.app.data.ActivityDto
import androidx.compose.foundation.lazy.itemsIndexed
import com.fitcrat.app.monetization.AdPacing
import com.fitcrat.app.ui.monetization.NativeAdCard
import com.fitcrat.app.run.Effort
import com.fitcrat.app.run.NewRecord
import com.fitcrat.app.run.RecordsMath
import com.fitcrat.app.run.RunMath
import com.fitcrat.app.run.RunPhase
import com.fitcrat.app.run.RunState
import com.fitcrat.app.run.TypeRecords
import com.fitcrat.app.ui.theme.HeroImage
import com.fitcrat.app.ui.theme.Photos
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.graphics.asImageBitmap
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fitcrat.app.video.VideoExport
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val EFFORTS get() = listOf(
    1 to tr("😌 Muito leve"), 2 to tr("🙂 Leve"), 3 to tr("😐 Moderado"), 4 to tr("😤 Intenso"), 5 to tr("🔥 Máximo"),
)
private val Dark = Color(0xFF14231A)
private val Warn = Color(0xFFF59E0B)
private val Stop = Color(0xFFDC2626)

@Composable
fun RunScreen(onOpenProgress: (String) -> Unit = {}, onOpenActivity: (String) -> Unit = {}, onOpenFeed: () -> Unit = {}, onOpenCoach: () -> Unit = {}, vm: RunViewModel = viewModel(factory = RunViewModel.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.clearMessage() }
    }

    // Treino escolhido com outra atividade aberta: avisa em vez de começar sozinho depois.
    val armed by vm.armed.collectAsStateWithLifecycle()
    LaunchedEffect(armed?.id, state.phase) {
        if (armed != null && state.phase != RunPhase.Idle) { vm.disarm(); vm.showMessage(tr("Termine a atividade aberta antes de começar o treino.")) }
    }

    // Mantém a tela acesa enquanto grava.
    val view = LocalView.current
    DisposableEffect(state.isActive) {
        view.keepScreenOn = state.isActive
        onDispose { view.keepScreenOn = false }
    }

    val screen = when (state.phase) {
        RunPhase.Idle -> 0
        RunPhase.Running, RunPhase.Paused -> 1
        RunPhase.Review -> 2
    }
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = { (fadeIn() + slideInVertically { it / 6 }) togetherWith fadeOut() },
            label = "run-phase",
        ) { target ->
            when (target) {
                0 -> IdleContent(vm, onOpenProgress, onOpenActivity, onOpenFeed, onOpenCoach)
                1 -> ActiveContent(state, vm)
                else -> ReviewContent(state, vm)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
    VideoDialogs(vm)
    PostOfferSheet(vm)
}

private fun isCycling(type: String) = type == "cycling"

private fun typeIcon(type: String): ImageVector = when (type) {
    "walking" -> Icons.AutoMirrored.Filled.DirectionsWalk
    "cycling" -> Icons.AutoMirrored.Filled.DirectionsBike
    else -> Icons.AutoMirrored.Filled.DirectionsRun
}

// ================================================================ início: esporte, ajustes, recordes, histórico

@Composable
private fun IdleContent(vm: RunViewModel, onOpenProgress: (String) -> Unit, onOpenActivity: (String) -> Unit, onOpenFeed: () -> Unit, onOpenCoach: () -> Unit) {
    val type by vm.selectedType.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val pending by vm.pendingCount.collectAsStateWithLifecycle()
    val autoPause by vm.autoPause.collectAsStateWithLifecycle()
    val voice by vm.voice.collectAsStateWithLifecycle()
    val records by vm.personalRecords.collectAsStateWithLifecycle()
    val newRecords by vm.newRecords.collectAsStateWithLifecycle()
    val splitM by vm.splitDistanceM.collectAsStateWithLifecycle()
    val lastRun by vm.lastRun.collectAsStateWithLifecycle()

    val permissions = remember {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.ACCESS_FINE_LOCATION] == true) vm.start()
        else { vm.disarm(); vm.showMessage(tr("Precisamos da localização precisa para gravar sua atividade.")) }
    }
    // veio do Treinador com um treino escolhido: começa direto
    val armed by vm.armed.collectAsStateWithLifecycle()
    LaunchedEffect(armed?.id) { if (armed != null) launcher.launch(permissions) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            HeroImage(Photos.Shoes, height = 170.dp) {
                Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                    Text(tr("Gravar"), style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                    Text(tr("Nova atividade"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White)
                }
                // atalho para o feed da comunidade (onde as atividades postadas aparecem)
                Surface(
                    onClick = onOpenFeed, shape = RoundedCornerShape(20.dp), color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Groups, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Feed"), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (newRecords.isNotEmpty()) item { RecordsCelebration(newRecords, vm::dismissRecords) }
        lastRun?.let { last -> item { LastVideoCard(last.input.title) { vm.makeVideo(last.input, last.shot) } } }

        item { com.fitcrat.app.ui.coach.CoachEntryCard(onOpenCoach) }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("running", "walking", "cycling").forEach { t ->
                    SportCard(t, selected = type == t, Modifier.weight(1f)) { vm.selectType(t) }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ToggleRow(tr("Pausa automática"), tr("Para o relógio quando você para"), autoPause, vm::setAutoPause)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ToggleRow(tr("Avisos de voz"), tr("Tempo e ritmo a cada km"), voice, vm::setVoice)
                }
            }
        }

        item { SplitPicker(splitM, vm::setSplitDistance) }

        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Surface(
                    onClick = { launcher.launch(permissions) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(120.dp).shadow(12.dp, CircleShape),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(tr("INICIAR"), color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                    }
                }
            }
            if (pending > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("{0} atividade(s) aguardando envio (sem internet).", pending),
                    color = Warn, style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item { com.fitcrat.app.ui.progress.ProgressEntryCard(stats, type) { onOpenProgress(type) } }

        item { RecordsSection(type, records[type]) }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Histórico"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else TextButton(onClick = vm::refresh) { Text(tr("Atualizar")) }
            }
        }
        val runs = history.filter { it.type != "gym" }
        if (runs.isEmpty() && !loading) {
            item { Text(tr("Nenhuma atividade ainda. Bora começar!"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        itemsIndexed(runs, key = { _, r -> r.id }) { i, r ->
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                HistoryItem(r) { onOpenActivity(r.id) }
                AdPacing.nativeSlotAfter(i)?.let { NativeAdCard("corridas-${it % 2}") }
            }
        }
    }
}

@Composable
private fun SportCard(type: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    Card(onClick = onClick, modifier = modifier, colors = CardDefaults.cardColors(containerColor = bg, contentColor = fg)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(typeIcon(type), null, Modifier.size(30.dp))
            Spacer(Modifier.height(4.dp))
            Text(RunViewModel.typeLabel(type), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun LastVideoCard(title: String, onMake: () -> Unit) {
    Surface(onClick = onMake, shape = RoundedCornerShape(24.dp), color = Dark, contentColor = Color.White) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Movie, null, tint = Color.White)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Crie o vídeo da sua atividade"), fontWeight = FontWeight.Bold)
                Text(title, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
            }
            Icon(Icons.Filled.PlayArrow, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Depois de salvar: "Postar no feed da comunidade?" com a prévia do post e uma legenda. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostOfferSheet(vm: RunViewModel) {
    val offer by vm.postOffer.collectAsStateWithLifecycle()
    val o = offer ?: return
    var caption by rememberSaveable(o.activityId) { mutableStateOf("") }
    var preview by remember(o.activityId) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var photos by remember(o.activityId) { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    LaunchedEffect(o.activityId) {
        preview = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { com.fitcrat.app.video.PostImage.render(o.input, o.shot) }.getOrNull()
        }
    }
    ModalBottomSheet(
        onDismissRequest = { if (!o.posting) vm.dismissPost() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.fitcrat.app.ui.components.AiMascot(size = 64.dp, mood = com.fitcrat.app.ui.components.MascotMood.Happy)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(tr("Mandou bem! 🎉"), fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge)
                    Text(tr("Quer postar no feed da comunidade?"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Box(Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                val b = preview
                if (b != null) androidx.compose.foundation.Image(b.asImageBitmap(), tr("Prévia do post"), Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                else CircularProgressIndicator()
            }
            com.fitcrat.app.ui.components.PhotoPickerRow(
                photos, onChange = { photos = it }, enabled = !o.posting,
                max = com.fitcrat.app.data.SocialRepository.MAX_PHOTOS,
            )
            OutlinedTextField(
                caption, { caption = it.take(500) }, Modifier.fillMaxWidth(),
                placeholder = { Text(tr("Escreva uma legenda… (opcional)")) }, minLines = 2, shape = RoundedCornerShape(16.dp),
            )
            Button(
                onClick = { vm.publish(caption, preview, photos) }, enabled = !o.posting,
                modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp),
            ) {
                if (o.posting) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                else Text(tr("Postar no feed"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            TextButton(onClick = vm::dismissPost, enabled = !o.posting, modifier = Modifier.fillMaxWidth()) { Text(tr("Agora não")) }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Progresso, erro e prévia do vídeo, com WhatsApp, salvar na galeria e compartilhar. */
@Composable
private fun VideoDialogs(vm: RunViewModel) {
    val v by vm.video.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    v.progress?.let { p ->
        AlertDialog(
            onDismissRequest = {},
            icon = { Icon(Icons.Filled.Movie, null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(tr("Criando seu vídeo")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape))
                    Text(tr("{0}% • desenhando a rota e as parciais", (p * 100).toInt()))
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = vm::cancelVideo) { Text(tr("Cancelar")) } },
        )
    }
    v.error?.let { msg ->
        AlertDialog(
            onDismissRequest = vm::closeVideo,
            title = { Text(tr("Vídeo não criado")) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = vm::closeVideo) { Text("OK") } },
        )
    }
    v.file?.let { com.fitcrat.app.ui.components.VideoShareDialog(it, vm::closeVideo, vm::showMessage) }
}

/** Escolha da distância das parciais: atalhos comuns de treino + ajuste fino de 50 em 50 m. */
@Composable
private fun SplitPicker(value: Int, onChange: (Int) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Parciais a cada"), fontWeight = FontWeight.SemiBold)
                    Text(tr("Use 100-400 m para treino de tiro"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(RunMath.formatSplitDistance(value), fontSize = 26.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(50, 100, 200, 400, 500, 1000)) { m ->
                    FilterChip(selected = value == m, onClick = { onChange(m) }, label = { Text(RunMath.formatSplitDistance(m)) })
                }
            }
            androidx.compose.material3.Slider(
                value = value.toFloat(),
                onValueChange = { onChange(it.roundToInt()) },
                valueRange = RunMath.SPLIT_MIN.toFloat()..RunMath.SPLIT_MAX.toFloat(),
                steps = (RunMath.SPLIT_MAX - RunMath.SPLIT_MIN) / RunMath.SPLIT_STEP - 1,
            )
            Row {
                Text("50 m", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("1 km", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RecordsCelebration(list: List<NewRecord>, onClose: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF4D6), contentColor = Color(0xFF5B4300))) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.EmojiEvents, null, tint = Color(0xFFF2A900), modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    if (list.size == 1) tr("Novo recorde pessoal!") else tr("{0} recordes pessoais!", list.size),
                    fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, tr("Fechar")) }
            }
            list.forEach { r ->
                Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text(r.label, Modifier.weight(1f))
                    Text(r.value, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun RecordsSection(type: String, r: TypeRecords?) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.EmojiEvents, null, tint = Color(0xFFF2A900))
            Spacer(Modifier.width(8.dp))
            Text(tr("Melhores marcas • {0}", RunViewModel.typeLabel(type)), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        val tiles = buildList {
            RecordsMath.effortsFor(type).forEach { e ->
                add(e.label to (r?.efforts?.get(e.name)?.let { RunMath.formatDuration(it.toLong()) } ?: "—"))
            }
            add(tr("Maior distância") to (r?.longestM?.takeIf { it > 0 }?.let { "%.2f km".format(com.fitcrat.app.i18n.I18n.locale, it / 1000) } ?: "—"))
            add(tr("Maior duração") to (r?.longestSec?.takeIf { it > 0 }?.let { RunMath.formatDuration(it) } ?: "—"))
            if (isCycling(type)) {
                add(tr("Maior subida") to (r?.mostElevationM?.takeIf { it > 0 }?.let { "%.0f m".format(it) } ?: "—"))
            } else {
                add(tr("Ritmo médio") to (r?.fastestPaceSecPerKm?.let { "${RunMath.formatPace(it)} /km" } ?: "—"))
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(tiles) { (label, value) ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.width(124.dp).padding(14.dp)) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge,
                            color = if (value == "—") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
        if (r?.efforts.isNullOrEmpty() && RecordsMath.effortsFor(type).isNotEmpty()) {
            Text(
                tr("Seus melhores tempos em 400 m, 1 km, milha, 5 km e 10 km aparecem depois que você grava atividades."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HistoryItem(a: ActivityDto, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { Icon(typeIcon(a.type), null, tint = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(a.title ?: RunViewModel.typeLabel(a.type), fontWeight = FontWeight.Bold)
                Text(formatDate(a.created_at), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    MiniStat(tr("Distância"), "%.2f km".format(com.fitcrat.app.i18n.I18n.locale, a.distanceKm))
                    MiniStat(tr("Tempo"), RunMath.formatDuration(a.duration_seconds.toLong()))
                    if (isCycling(a.type)) {
                        val kmh = if (a.duration_seconds > 0) a.distanceKm / a.duration_seconds * 3600 else 0.0
                        MiniStat(tr("Velocidade"), "%.1f km/h".format(com.fitcrat.app.i18n.I18n.locale, kmh))
                    } else MiniStat(tr("Ritmo"), a.pace ?: "--:--")
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ================================================================ gravando: mapa em tela cheia + cartões

@Composable
private fun ActiveContent(s: RunState, vm: RunViewModel) {
    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    val paused = s.phase == RunPhase.Paused
    val cycling = isCycling(s.type)
    val guide by vm.guide.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
        RouteView(s.route, follow = true, modifier = Modifier.fillMaxSize(), bottomInset = 380.dp)

        // ---- topo: esporte + GPS e aviso de pausa
        Column(Modifier.statusBarsPadding().padding(12.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Pill {
                    Icon(typeIcon(s.type), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(RunViewModel.typeLabel(s.type), fontWeight = FontWeight.Bold)
                }
                GpsPill(s.gpsAccuracyM)
            }
            guide?.takeIf { it.runId == s.id }?.let { GuideCard(it, s, vm::skipStep) }
            AnimatedVisibility(paused || s.autoPaused, enter = fadeIn() + slideInVertically(), exit = fadeOut() + slideOutVertically()) {
                Surface(shape = RoundedCornerShape(14.dp), color = Warn, contentColor = Color.White, shadowElevation = 6.dp) {
                    Text(
                        if (paused) tr("PAUSADO") else tr("PAUSA AUTOMÁTICA • ande para continuar"),
                        Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // ---- base: cartão de métricas + controles
        Surface(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = Color.White,
            shadowElevation = 18.dp,
        ) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline))
                Spacer(Modifier.height(10.dp))
                Text(tr("Tempo"), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    RunMath.formatDuration(s.elapsedSec), Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center, fontSize = 52.sp, fontWeight = FontWeight.Black, color = Dark,
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    BigMetric(tr("Distância (km)"), "%.2f".format(com.fitcrat.app.i18n.I18n.locale, s.distanceM / 1000), Modifier.weight(1f))
                    if (cycling) BigMetric(tr("Velocidade (km/h)"), RunMath.formatSpeedKmh(s.currentSpeedKmh), Modifier.weight(1f))
                    else BigMetric(tr("Ritmo atual (/km)"), RunMath.formatPace(s.currentPaceSecPerKm), Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    if (cycling) SmallMetric(tr("Média"), "${RunMath.formatSpeedKmh(s.averageSpeedKmh)} km/h", Modifier.weight(1f))
                    else SmallMetric(tr("Ritmo médio"), RunMath.formatPace(s.averagePaceSecPerKm), Modifier.weight(1f))
                    SmallMetric(tr("Kcal"), s.calories.toString(), Modifier.weight(1f))
                    SmallMetric(tr("Subida"), "%.0f m".format(s.elevationGainM), Modifier.weight(1f))
                    SmallMetric(tr("Vel. máx"), RunMath.formatSpeedKmh(s.maxSpeedKmh), Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                // recuperada depois de o app fechar: a permissão "só desta vez" já não vale
                val resumeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
                    if (ok) vm.resume() else vm.showMessage(tr("Precisamos da localização precisa para continuar gravando."))
                }
                CurrentKm(s)
                Spacer(Modifier.height(16.dp))
                Controls(
                    paused = paused,
                    onPause = vm::pause,
                    onResume = { resumeLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                    onFinish = { confirmFinish = true },
                )
            }
        }
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text(tr("Finalizar atividade?")) },
            text = { Text(tr("Você poderá revisar e salvar em seguida.")) },
            confirmButton = { TextButton(onClick = { confirmFinish = false; vm.finish() }) { Text(tr("Finalizar")) } },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text(tr("Continuar")) } },
        )
    }
}

/** Etapa atual do treino guiado: o que fazer, quanto falta e o ritmo pedido. */
@Composable
private fun GuideCard(g: com.fitcrat.app.run.coach.GuideState, s: RunState, onSkip: () -> Unit) {
    val step = g.step
    val color = when (step?.kind) {
        com.fitcrat.app.run.coach.StepKind.Work -> Stop
        null -> Color(0xFF7C3AED)
        else -> Color(0xFF16A34A)
    }
    Surface(shape = RoundedCornerShape(20.dp), color = color, contentColor = Color.White, shadowElevation = 8.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (step == null) {
                Text(tr("Treino concluído! 🎉"), fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge)
                Text(tr("Pause e finalize para salvar no seu plano."))
                return@Column
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        com.fitcrat.app.run.coach.CoachText.name(step, g.session.type) + if ((step.reps ?: 1) > 1) tr(" {0} de {1}", step.rep, step.reps) else "",
                        fontWeight = FontWeight.Bold,
                    )
                    Text(g.remaining(s), fontSize = 34.sp, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.End) {
                    com.fitcrat.app.run.coach.CoachText.paceRange(step)?.let { Text(tr("Alvo: {0}", it), fontWeight = FontWeight.SemiBold) }
                    g.stepPace(s)?.let { Text(tr("Agora: {0} /km", RunMath.formatPace(it))) }
                    TextButton(onClick = onSkip) { Text(tr("Pular etapa"), color = Color.White) }
                }
            }
            LinearProgressIndicator(progress = { g.progress(s) }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = Color.White, trackColor = Color.White.copy(alpha = 0.3f))
            g.next?.let {
                Spacer(Modifier.height(6.dp))
                Text(tr("Depois: {0} • {1}", com.fitcrat.app.run.coach.CoachText.name(it, g.session.type).lowercase(), com.fitcrat.app.run.coach.CoachText.length(it)), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Pill(content: @Composable () -> Unit) {
    Surface(shape = CircleShape, color = Color.White, shadowElevation = 6.dp) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { content() }
    }
}

@Composable
private fun GpsPill(accuracy: Float?) {
    val (text, color) = when {
        accuracy == null -> tr("Buscando GPS") to MaterialTheme.colorScheme.onSurfaceVariant
        accuracy <= 15f -> tr("GPS ótimo") to MaterialTheme.colorScheme.primary
        accuracy <= 40f -> tr("GPS bom") to Warn
        else -> tr("GPS fraco") to Stop
    }
    Pill {
        Icon(Icons.Filled.GpsFixed, null, Modifier.size(16.dp), tint = color)
        Spacer(Modifier.width(6.dp))
        Text(text + (accuracy?.let { " ±${it.toInt()} m" } ?: ""), style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
private fun BigMetric(label: String, value: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Dark)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SmallMetric(label: String, value: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Dark, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** Progresso do km em andamento e a última parcial. */
@Composable
private fun CurrentKm(s: RunState) {
    val progress by animateFloatAsState((s.currentSplitM / s.splitDistanceM).toFloat().coerceIn(0f, 1f), label = "split")
    val km = s.splitDistanceM == 1000
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row {
                Text(if (km) tr("Km {0}", s.splits.size + 1) else tr("Parcial {0} • {1}", s.splits.size + 1, RunMath.formatSplitDistance(s.splitDistanceM)), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("${s.currentSplitM.toInt()} m • ${RunMath.formatDuration(s.currentSplitSec)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                trackColor = MaterialTheme.colorScheme.primaryContainer,
            )
            s.splits.lastOrNull()?.let {
                Spacer(Modifier.height(6.dp))
                Text(
                    if (km) tr("Km {0} em {1}", s.splits.size, RunMath.formatPace(it))
                    else tr("Parcial {0}: {1} ({2}/km)", s.splits.size, RunMath.formatSplitTime(it), RunMath.formatPace(RunMath.splitPace(it, s.splitDistanceM))),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Gravando: um botão de pausa. Pausado: retomar (verde) e finalizar (escuro), como no Strava. */
@Composable
private fun Controls(paused: Boolean, onPause: () -> Unit, onResume: () -> Unit, onFinish: () -> Unit) {
    AnimatedContent(
        targetState = paused,
        transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith fadeOut() },
        label = "controls",
        modifier = Modifier.fillMaxWidth(),
    ) { isPaused ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            if (!isPaused) {
                RoundButton(Icons.Filled.Pause, tr("Pausar"), Dark, 84.dp, onPause)
            } else {
                RoundButton(Icons.Filled.PlayArrow, tr("Retomar"), MaterialTheme.colorScheme.primary, 84.dp, onResume)
                RoundButton(Icons.Filled.Stop, tr("Finalizar"), Stop, 84.dp, onFinish)
            }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, color: Color, size: Dp, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(onClick = onClick, shape = CircleShape, color = color, contentColor = Color.White, shadowElevation = 8.dp, modifier = Modifier.size(size)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size(size / 2)) }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
    }
}

// ================================================================ revisão / salvar

@Composable
private fun ReviewContent(s: RunState, vm: RunViewModel) {
    val saving by vm.saving.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf(vm.defaultTitle(s.type)) }
    var effort by rememberSaveable { mutableStateOf<Int?>(null) }

    var notes by rememberSaveable { mutableStateOf("") }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val cycling = isCycling(s.type)
    val summary = remember(s.route.size, s.type) { RecordsMath.summarize(s) }
    val capture = remember { MapCapture() }
    val scope = rememberCoroutineScope()
    var capturing by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box {
            RouteView(
                s.route, follow = false,
                modifier = Modifier.fillMaxWidth().height(380.dp)
                    .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)),
                capture = capture,
            )
            Box(Modifier.statusBarsPadding().padding(12.dp)) {
                Pill {
                    Icon(typeIcon(s.type), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Resumo da atividade"), fontWeight = FontWeight.Bold)
                }
            }
        }

        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // ---- métricas em cartões
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(tr("Distância"), "%.2f km".format(com.fitcrat.app.i18n.I18n.locale, s.distanceM / 1000), Modifier.weight(1f), highlight = true)
                MetricCard(tr("Tempo"), RunMath.formatDuration(s.elapsedSec), Modifier.weight(1f), highlight = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (cycling) MetricCard(tr("Vel. média"), "${RunMath.formatSpeedKmh(s.averageSpeedKmh)} km/h", Modifier.weight(1f))
                else MetricCard(tr("Ritmo médio"), "${RunMath.formatPace(s.averagePaceSecPerKm)} /km", Modifier.weight(1f))
                MetricCard(tr("Vel. máx"), "${RunMath.formatSpeedKmh(s.maxSpeedKmh)} km/h", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(tr("Calorias"), "${s.calories} kcal", Modifier.weight(1f))
                MetricCard(tr("Subida"), "%.0f m".format(s.elevationGainM), Modifier.weight(1f))
            }

            // vídeo estilo Relive
            Surface(
                onClick = {
                    if (capturing) return@Surface
                    capturing = true
                    scope.launch {
                        val shot = capture.capture()
                        capturing = false
                        vm.makeVideo(vm.videoInput(s, title), shot)
                    }
                },
                enabled = s.route.size >= 2,
                shape = RoundedCornerShape(20.dp),
                color = Dark, contentColor = Color.White,
            ) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Movie, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr("Criar vídeo da atividade"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (s.route.size >= 2) tr("Rota animada com as parciais • WhatsApp ou galeria") else tr("Rota curta demais para o vídeo"),
                            style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f),
                        )
                    }
                    if (capturing) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                }
            }

            if (s.splits.isNotEmpty()) SplitsChart(s.splits, s.splitDistanceM, cycling)

            if (summary.efforts.isNotEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("Melhores esforços"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Effort.entries.forEach { e ->
                            summary.efforts[e]?.let { sec ->
                                Row {
                                    Text(e.label, Modifier.weight(1f))
                                    Text(RunMath.formatDuration(sec.toLong()), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            Text(tr("Detalhes"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = title, onValueChange = { title = it.take(200) },
                label = { Text(tr("Título")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )

            Text(tr("Como foi o esforço?"), fontWeight = FontWeight.Bold)
            EFFORTS.chunked(3).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowItems.forEach { (level, label) ->
                        FilterChip(
                            selected = effort == level,
                            onClick = { effort = if (effort == level) null else level },
                            label = { Text(label) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes, onValueChange = { notes = it.take(1000) },
                label = { Text(tr("Notas (opcional)")) }, modifier = Modifier.fillMaxWidth(), minLines = 2,
            )

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                }
            }

            if (s.distanceM < 50) {
                Text(tr("Distância muito curta (menos de 50 m). Você pode descartar esta atividade."), color = Warn)
            }

            Button(
                onClick = {
                    // guarda a foto do mapa junto, para poder gerar o vídeo depois de salvar
                    scope.launch { vm.save(title, effort, false, notes, capture.capture()) }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().height(58.dp),
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                else Text(tr("Salvar atividade"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
            TextButton(onClick = { confirmDiscard = true }, enabled = !saving, modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                Text(tr("Descartar"), color = Stop)
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(tr("Descartar atividade?")) },
            text = { Text(tr("Os dados desta atividade serão perdidos e não poderão ser recuperados.")) },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; vm.discard() }) { Text(tr("Descartar"), color = Stop) } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(tr("Voltar")) } },
        )
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier, highlight: Boolean = false) {
    val bg = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (highlight) Color.White else MaterialTheme.colorScheme.onSurface
    Card(modifier, colors = CardDefaults.cardColors(containerColor = bg, contentColor = fg)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = fg.copy(alpha = 0.75f))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

/** Parciais por km em barras: quanto mais rápido, maior a barra; o km mais rápido fica em verde forte. */
@Composable
private fun SplitsChart(splits: List<Int>, splitM: Int, cycling: Boolean) {
    val fastest = splits.min()
    val slowest = splits.max()
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Parciais"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(tr("a cada {0}", RunMath.formatSplitDistance(splitM)), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            }
            if (splits.size > 1) {
                val avg = splits.average()
                Text(
                    tr("Mais rápida: {0} • média {1} • mais lenta: {2}", RunMath.formatSplitTime(fastest), RunMath.formatSplitTime(avg.toInt()), RunMath.formatSplitTime(slowest)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            splits.forEachIndexed { i, sec ->
                // barra proporcional à velocidade: o mais lento ainda aparece com 35%
                val frac = if (slowest == fastest) 1f else 0.35f + 0.65f * (slowest - sec).toFloat() / (slowest - fastest)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", Modifier.width(28.dp), fontWeight = FontWeight.Bold)
                    Box(Modifier.weight(1f).height(22.dp)) {
                        Box(
                            Modifier.fillMaxHeight().fillMaxWidth(frac).clip(RoundedCornerShape(6.dp))
                                .background(if (sec == fastest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.width(92.dp), horizontalAlignment = Alignment.End) {
                        Text(RunMath.formatSplitTime(sec), fontWeight = FontWeight.Bold)
                        Text(
                            if (cycling) "${RunMath.formatSpeedKmh(RunMath.splitSpeedKmh(sec, splitM))} km/h"
                            else "${RunMath.formatPace(RunMath.splitPace(sec, splitM))}/km",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// ================================================================ utilidades

private fun formatDate(iso: String?): String = runCatching {
    OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern(tr("dd/MM/yyyy • HH:mm")))
}.getOrDefault("")
