package com.fitcrat.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitcrat.app.data.ActivityDto
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    name: String?,
    onOpenProfile: () -> Unit,
    onOpenPersonal: () -> Unit,
    onOpenFasting: () -> Unit,
    onOpenSocial: () -> Unit,
    vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()

    // atualiza ao voltar para a tela (ex.: depois de registrar uma refeição ou treino)
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) vm.refresh() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "${com.fitcrat.app.nutrition.HomeMath.greeting(java.time.LocalTime.now().hour)}, ${name?.substringBefore(' ') ?: "atleta"}!",
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
        )

        ui.error?.let {
            Text("Sem dados agora: $it", color = MaterialTheme.colorScheme.error)
            TextButton(onClick = vm::refresh) { Text("Tentar de novo") }
        }

        if (ui.profileLoaded && ui.profile?.weight_kg == null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Complete seu perfil", fontWeight = FontWeight.Bold)
                    Text("Com peso, altura e objetivo o app calcula suas metas de calorias.", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onOpenProfile) { Text("Abrir perfil") }
                }
            }
        }

        Card(onClick = onOpenPersonal, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Personal IA", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("Tire dúvidas e peça treinos personalizados, 24h.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card(onClick = onOpenFasting, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Jejum intermitente", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("Cronômetro, etapas do corpo e histórico.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card(onClick = onOpenSocial, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Comunidade", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("Feed de atividades, comunidades e eventos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        CaloriesCard(ui)
        WeekCard(ui)

        ui.lastRun?.let { LastCard("Última atividade", it) }
        ui.lastWorkout?.let { LastCard("Último treino", it) }
    }
}

@Composable
private fun CaloriesCard(ui: HomeUi) {
    val eaten = ui.totals.calories.roundToInt()
    val goal = ui.goals.calories
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Hoje", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$eaten / $goal kcal", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            LinearProgressIndicator(progress = { (eaten.toFloat() / goal).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
            Text(
                if (eaten <= goal) "Restam ${goal - eaten} kcal" else "${eaten - goal} kcal acima da meta",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "P ${ui.totals.protein.roundToInt()}/${ui.goals.protein}g • C ${ui.totals.carbs.roundToInt()}/${ui.goals.carbs}g • G ${ui.totals.fats.roundToInt()}/${ui.goals.fats}g",
                style = MaterialTheme.typography.bodySmall,
            )
            Text("Água: ${ui.waterMl} / ${ui.goals.waterMl} ml", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun WeekCard(ui: HomeUi) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Esta semana", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("%.1f km".format(Locale.US, ui.week.runKm), if (ui.week.runs == 1) "1 corrida" else "${ui.week.runs} corridas")
                Stat("${ui.week.workouts}", "treinos")
                Stat("${ui.week.kcalBurned}", "kcal gastas")
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LastCard(heading: String, a: ActivityDto) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) {
            Text(heading, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(a.title ?: "Atividade", fontWeight = FontWeight.Bold)
            val dist = if (a.type != "gym" && a.distanceKm > 0) "%.2f km • ".format(Locale.US, a.distanceKm) else ""
            Text(
                "${a.created_at?.take(10) ?: ""} • $dist${a.duration_seconds / 60} min • ${a.calories} kcal",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
