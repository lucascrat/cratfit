package com.fitcrat.app.ui.gym

import com.fitcrat.app.i18n.tr
import android.os.Build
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.fitcrat.app.data.ActivityDto
import com.fitcrat.app.data.ExerciseDto
import com.fitcrat.app.gym.GymMath
import com.fitcrat.app.gym.WorkoutDraft
import com.fitcrat.app.monetization.AdPacing
import com.fitcrat.app.ui.monetization.NativeAdCard
import kotlinx.coroutines.delay

@Composable
fun GymScreen(onWorkoutSaved: () -> Unit = {}, vm: GymViewModel = viewModel(factory = GymViewModel.Factory)) {
    val draft by vm.draft.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(if (draft != null) 0 else 1) }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.messageShown() }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                listOf(tr("Treino") + if (draft != null) " •" else "", tr("Exercícios"), tr("Histórico")).forEachIndexed { i, label ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
                }
            }
            when (tab) {
                0 -> ActiveWorkout(vm, draft, onPick = { tab = 1 }, onSaved = onWorkoutSaved)
                1 -> Library(vm, hasWorkout = draft != null, onAdded = { tab = 0 })
                else -> History(vm)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(8.dp))
    }
}

// ---------------------------------------------------------------- treino ativo

@Composable
private fun ActiveWorkout(vm: GymViewModel, draft: WorkoutDraft?, onPick: () -> Unit, onSaved: () -> Unit) {
    val saving by vm.saving.collectAsStateWithLifecycle()
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    if (draft == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Text(tr("Nenhum treino em andamento"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                tr("Escolha exercícios na biblioteca para montar o treino de hoje."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onPick) { Text(tr("Escolher exercícios")) }
        }
        return
    }

    // cronômetro: recalcula a cada segundo a partir do horário de início (não perde tempo em segundo plano)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val elapsed = ((now - draft.startedAt) / 1000).coerceAtLeast(0)

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "%02d:%02d:%02d".format(elapsed / 3600, elapsed % 3600 / 60, elapsed % 60),
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    tr("{0} séries • {1} kg de volume", GymMath.doneSets(draft), GymMath.fmtKg(GymMath.volumeKg(draft))),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { confirmDiscard = true }) { Text(tr("Descartar"), color = MaterialTheme.colorScheme.error) }
        }

        LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(draft.exercises, key = { _, e -> e.id }) { ei, ex ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(ex.name, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { vm.removeExercise(ei) }) { Icon(Icons.Filled.Close, tr("Remover exercício")) }
                        }
                        Row {
                            Text(tr("Série"), Modifier.weight(0.8f), style = MaterialTheme.typography.labelSmall)
                            Text("kg", Modifier.weight(1.4f), style = MaterialTheme.typography.labelSmall)
                            Text(tr("Reps"), Modifier.weight(1.4f), style = MaterialTheme.typography.labelSmall)
                            Text(tr("Feita"), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.size(40.dp))
                        }
                        ex.sets.forEachIndexed { si, set ->
                            SetRow(
                                index = si + 1, total = ex.sets.size, kg = set.kg, reps = set.reps, done = set.done,
                                onKg = { v -> vm.updateSet(ei, si) { it.copy(kg = v) } },
                                onReps = { v -> vm.updateSet(ei, si) { it.copy(reps = v) } },
                                onDone = { v -> vm.updateSet(ei, si) { it.copy(done = v) } },
                                onRemove = { vm.removeSet(ei, si) },
                            )
                        }
                        TextButton(onClick = { vm.addSet(ei) }) {
                            Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Text(tr(" Adicionar série"))
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = onPick, Modifier.fillMaxWidth()) { Text(tr("+ Adicionar exercício")) }
                Spacer(Modifier.height(8.dp))
            }
        }

        Button(
            onClick = { vm.finish(onSaved) },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth().padding(12.dp).height(52.dp),
        ) {
            if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text(tr("Finalizar treino"), fontWeight = FontWeight.Bold)
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(tr("Descartar treino?")) },
            text = { Text(tr("As séries registradas serão perdidas.")) },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; vm.discard() }) { Text(tr("Descartar")) } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(tr("Continuar treinando")) } },
        )
    }
}

@Composable
private fun SetRow(
    index: Int, total: Int, kg: Double, reps: Int, done: Boolean,
    onKg: (Double) -> Unit, onReps: (Int) -> Unit, onDone: (Boolean) -> Unit, onRemove: () -> Unit,
) {
    // texto local para o usuário poder digitar "22," sem o campo reescrever o valor a cada tecla
    var kgText by remember(index, total) { mutableStateOf(if (kg == 0.0) "" else GymMath.fmtKg(kg)) }
    var repsText by remember(index, total) { mutableStateOf(if (reps == 0) "" else reps.toString()) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("$index", Modifier.weight(0.8f), fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = kgText, onValueChange = { kgText = it.take(6); onKg(GymMath.parseKg(it)) },
            modifier = Modifier.weight(1.4f), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
            value = repsText,
            onValueChange = { s -> val d = s.filter(Char::isDigit).take(3); repsText = d; onReps(d.toIntOrNull() ?: 0) },
            modifier = Modifier.weight(1.4f), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Checkbox(checked = done, onCheckedChange = onDone, modifier = Modifier.weight(1f))
        IconButton(onClick = onRemove, Modifier.size(40.dp)) { Icon(Icons.Filled.Close, tr("Remover série"), Modifier.size(18.dp)) }
    }
}

// ---------------------------------------------------------------- biblioteca

@Composable
private fun rememberGifLoader(): ImageLoader {
    val context = LocalContext.current
    return remember {
        ImageLoader.Builder(context).components {
            if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
        }.build()
    }
}

@Composable
private fun Library(vm: GymViewModel, hasWorkout: Boolean, onAdded: () -> Unit) {
    val lib by vm.lib.collectAsStateWithLifecycle()
    val loader = rememberGifLoader()
    var detail by remember { mutableStateOf<ExerciseDto?>(null) }

    LaunchedEffect(Unit) { if (lib.items.isEmpty() && !lib.loading) vm.retryLibrary() }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        OutlinedTextField(
            value = lib.query, onValueChange = vm::setQuery, singleLine = true,
            label = { Text(tr("Buscar exercício, músculo ou equipamento")) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            items(lib.groups, key = { it.id }) { g ->
                FilterChip(selected = lib.group == g.id, onClick = { vm.setGroup(g.id) }, label = { Text(g.name) })
            }
        }
        when {
            lib.loading && lib.items.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            lib.error != null && lib.items.isEmpty() -> Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(lib.error ?: "", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = vm::retryLibrary) { Text(tr("Tentar de novo")) }
            }
            lib.items.isEmpty() -> Text(tr("Nenhum exercício encontrado."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(lib.items, key = { it.id }) { ex ->
                    Card(
                        onClick = { detail = ex },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AsyncImage(
                                model = ex.media_url, imageLoader = loader, contentDescription = ex.name,
                                contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(ex.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(ex.primary_muscle, ex.equipment).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { vm.addExercise(ex); if (!hasWorkout) onAdded() }) { Icon(Icons.Filled.Add, tr("Adicionar ao treino")) }
                        }
                    }
                }
            }
        }
    }

    detail?.let { ex ->
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(ex.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AsyncImage(
                        model = ex.media_url, imageLoader = loader, contentDescription = ex.name,
                        contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(200.dp),
                    )
                    Text(
                        listOfNotNull(ex.primary_muscle, ex.equipment, ex.difficulty).joinToString(" • "),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                    )
                    ex.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    ex.tips?.takeIf { it.isNotBlank() }?.let { Text(tr("Dica: {0}", it), style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = { Button(onClick = { vm.addExercise(ex); detail = null; onAdded() }) { Text(tr("Adicionar ao treino")) } },
            dismissButton = { TextButton(onClick = { detail = null }) { Text(tr("Fechar")) } },
        )
    }
}

// ---------------------------------------------------------------- histórico

@Composable
private fun History(vm: GymViewModel) {
    val history by vm.history.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadHistory() }
    if (history.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
            Text(tr("Seus treinos finalizados aparecem aqui."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(history, key = { _, a -> a.id }) { i, a ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryCard(a)
                AdPacing.nativeSlotAfter(i)?.let { NativeAdCard("treinos-${it % 2}") }
            }
        }
    }
}

@Composable
private fun HistoryCard(a: ActivityDto) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp)) {
            Text(a.title ?: tr("Treino"), fontWeight = FontWeight.Bold)
            Text(
                "${a.created_at?.take(10) ?: ""} • ${a.duration_seconds / 60} min • ${a.calories} kcal",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
