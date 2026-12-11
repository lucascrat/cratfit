package com.fitcrat.app.ui.run

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitcrat.app.data.ActivityDto
import com.fitcrat.app.run.RunMath
import com.fitcrat.app.run.RunPhase
import com.fitcrat.app.run.RunState
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val EFFORTS = listOf(
    1 to "😌 Muito leve", 2 to "🙂 Leve", 3 to "😐 Moderado", 4 to "😤 Intenso", 5 to "🔥 Máximo",
)

@Composable
fun RunScreen(vm: RunViewModel = viewModel(factory = RunViewModel.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.clearMessage() }
    }

    // Mantém a tela acesa enquanto grava.
    val view = LocalView.current
    DisposableEffect(state.isActive) {
        view.keepScreenOn = state.isActive
        onDispose { view.keepScreenOn = false }
    }

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        when (state.phase) {
            RunPhase.Idle -> IdleContent(vm)
            RunPhase.Running, RunPhase.Paused -> ActiveContent(state, vm)
            RunPhase.Review -> ReviewContent(state, vm)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

// ---------------------------------------------------------------- início + histórico

@Composable
private fun IdleContent(vm: RunViewModel) {
    val type by vm.selectedType.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val pending by vm.pendingCount.collectAsStateWithLifecycle()

    val permissions = remember {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.ACCESS_FINE_LOCATION] == true) vm.start()
        else vm.showMessage("Precisamos da localização precisa para gravar sua atividade.")
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            com.fitcrat.app.ui.theme.HeroImage(com.fitcrat.app.ui.theme.Photos.Shoes, height = 150.dp) {
                Text(
                    "Atividade", Modifier.align(Alignment.BottomStart).padding(20.dp),
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                    color = androidx.compose.ui.graphics.Color.White,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("running", "walking", "cycling").forEach { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = { vm.selectType(t) },
                        label = { Text(RunViewModel.typeLabel(t)) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { launcher.launch(permissions) },
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) { Text("INICIAR", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            if (pending > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "$pending atividade(s) aguardando envio (sem internet).",
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Histórico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else TextButton(onClick = vm::refresh) { Text("Atualizar") }
            }
        }
        if (history.isEmpty() && !loading) {
            item { Text("Nenhuma atividade ainda. Bora começar!", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(history, key = { it.id }) { HistoryItem(it) }
    }
}

@Composable
private fun HistoryItem(a: ActivityDto) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(a.title ?: RunViewModel.typeLabel(a.type), fontWeight = FontWeight.Bold)
            Text(formatDate(a.created_at), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Stat("Distância", "%.2f km".format(a.distanceKm), small = true)
                Stat("Tempo", RunMath.formatDuration(a.duration_seconds.toLong()), small = true)
                Stat("Pace", (a.pace ?: "--:--"), small = true)
                Stat("Kcal", a.calories.toString(), small = true)
            }
        }
    }
}

// ---------------------------------------------------------------- gravando

@Composable
private fun ActiveContent(s: RunState, vm: RunViewModel) {
    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    val paused = s.phase == RunPhase.Paused

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (paused) "PAUSADO" else RunViewModel.typeLabel(s.type).uppercase(),
            color = if (paused) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Text(
            RunMath.formatDuration(s.elapsedSec),
            fontSize = 64.sp, fontWeight = FontWeight.Bold,
        )
        Text("%.2f".format(s.distanceM / 1000.0), fontSize = 72.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("quilômetros", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat("Pace atual", RunMath.formatPace(s.currentPaceSecPerKm))
            Stat("Pace médio", RunMath.formatPace(s.averagePaceSecPerKm))
            Stat("Kcal", s.calories.toString())
        }
        Spacer(Modifier.height(12.dp))
        GpsLabel(s.gpsAccuracyM)
        Spacer(Modifier.height(12.dp))

        RouteView(s.route, follow = true)

        if (s.splits.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("Parciais", fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
            s.splits.forEachIndexed { i, sec ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text("km ${i + 1}", Modifier.weight(1f))
                    Text(RunMath.formatPace(sec))
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = { if (paused) vm.resume() else vm.pause() },
                modifier = Modifier.weight(1f).height(56.dp),
            ) { Text(if (paused) "Retomar" else "Pausar") }
            Button(
                onClick = { confirmFinish = true },
                modifier = Modifier.weight(1f).height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
            ) { Text("Finalizar") }
        }
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Finalizar atividade?") },
            text = { Text("Você poderá revisar e salvar em seguida.") },
            confirmButton = { TextButton(onClick = { confirmFinish = false; vm.finish() }) { Text("Finalizar") } },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Continuar") } },
        )
    }
}

@Composable
private fun GpsLabel(accuracy: Float?) {
    val (text, color) = when {
        accuracy == null -> "Buscando sinal de GPS…" to MaterialTheme.colorScheme.onSurfaceVariant
        accuracy <= 15f -> "GPS ótimo (±${accuracy.toInt()} m)" to MaterialTheme.colorScheme.primary
        accuracy <= 40f -> "GPS bom (±${accuracy.toInt()} m)" to MaterialTheme.colorScheme.tertiary
        else -> "GPS fraco (±${accuracy.toInt()} m)" to MaterialTheme.colorScheme.error
    }
    Text(text, color = color, style = MaterialTheme.typography.bodySmall)
}

// ---------------------------------------------------------------- revisão / salvar

@Composable
private fun ReviewContent(s: RunState, vm: RunViewModel) {
    val saving by vm.saving.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf(vm.defaultTitle(s.type)) }
    var effort by rememberSaveable { mutableStateOf<Int?>(null) }
    var isPublic by rememberSaveable { mutableStateOf(true) }
    var notes by rememberSaveable { mutableStateOf("") }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Resumo", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat("Distância", "%.2f km".format(s.distanceM / 1000.0))
            Stat("Tempo", RunMath.formatDuration(s.elapsedSec))
            Stat("Pace", RunMath.formatPace(s.averagePaceSecPerKm))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat("Kcal", s.calories.toString())
            Stat("Subida", "%.0f m".format(s.elevationGainM))
        }
        RouteView(s.route, follow = false)

        OutlinedTextField(
            value = title, onValueChange = { title = it.take(200) },
            label = { Text("Título") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )

        Text("Como foi o esforço?", fontWeight = FontWeight.Bold)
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
            label = { Text("Notas (opcional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Atividade pública")
                Text("Aparece no feed da comunidade", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = isPublic, onCheckedChange = { isPublic = it })
        }

        if (s.distanceM < 50) {
            Text(
                "Distância muito curta (menos de 50 m). Você pode descartar esta atividade.",
                color = MaterialTheme.colorScheme.tertiary, textAlign = TextAlign.Start,
            )
        }

        Button(
            onClick = { vm.save(title, effort, isPublic, notes) },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            if (saving) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text("Salvar atividade", fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = { confirmDiscard = true }, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
            Text("Descartar", color = MaterialTheme.colorScheme.error)
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Descartar atividade?") },
            text = { Text("Os dados desta atividade serão perdidos e não poderão ser recuperados.") },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; vm.discard() }) { Text("Descartar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Voltar") } },
        )
    }
}

// ---------------------------------------------------------------- utilidades

@Composable
private fun Stat(label: String, value: String, small: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = if (small) 16.sp else 24.sp, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatDate(iso: String?): String = runCatching {
    OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
}.getOrDefault("")
