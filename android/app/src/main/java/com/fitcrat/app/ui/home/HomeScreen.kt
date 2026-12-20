package com.fitcrat.app.ui.home

import com.fitcrat.app.i18n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.fitcrat.app.data.ActivityDto
import com.fitcrat.app.nutrition.HomeMath
import com.fitcrat.app.ui.theme.HeroImage
import com.fitcrat.app.ui.theme.Photos
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    name: String?,
    onOpenProfile: () -> Unit,
    onOpenPersonal: () -> Unit,
    onOpenFasting: () -> Unit,
    onOpenSocial: () -> Unit,
    onSnapMeal: () -> Unit = {},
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
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // ---- topo com foto ----
        HeroImage(Photos.Runner, height = 190.dp) {
            Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                Text(
                    DateTimeFormatter.ofPattern(tr("EEEE, d 'de' MMMM"), com.fitcrat.app.i18n.I18n.locale).format(LocalDate.now()).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f),
                )
                Text(
                    "${HomeMath.greeting(java.time.LocalTime.now().hour)}, ${name?.substringBefore(' ') ?: tr("atleta")}!",
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White,
                )
            }
        }

        ui.error?.let {
            Text(tr("Sem dados agora: {0}", it), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = vm::refresh) { Text(tr("Tentar de novo")) }
        }

        if (ui.profileLoaded && ui.profile?.weight_kg == null) {
            Card(onClick = onOpenProfile, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(tr("Complete seu perfil"), fontWeight = FontWeight.Bold)
                    Text(tr("Com peso, altura e objetivo o app calcula suas metas de calorias. Toque para abrir."), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        com.fitcrat.app.ui.components.SnapMealCard(onSnapMeal)

        CaloriesCard(ui)

        // ---- atalhos ----
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Shortcut(tr("Personal IA"), onOpenPersonal, Modifier.weight(1f), photo = Photos.Coach)
            Shortcut(tr("Jejum"), onOpenFasting, Modifier.weight(1f), icon = Icons.Filled.Timer)
            Shortcut(tr("Comunidade"), onOpenSocial, Modifier.weight(1f), icon = Icons.Filled.Groups)
        }

        WeekCard(ui)

        ui.lastRun?.let { LastCard(tr("Última atividade"), it) }
        ui.lastWorkout?.let { LastCard(tr("Último treino"), it) }
    }
}

@Composable
private fun Shortcut(label: String, onClick: () -> Unit, modifier: Modifier, photo: String? = null, icon: ImageVector? = null) {
    Card(onClick = onClick, modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(86.dp).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                if (photo != null) {
                    AsyncImage(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else if (icon != null) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                }
            }
            Text(label, Modifier.padding(vertical = 10.dp), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun CaloriesCard(ui: HomeUi) {
    val eaten = ui.totals.calories.roundToInt()
    val goal = ui.goals.calories
    // cartão verde cheio: o destaque principal da tela
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Hoje"), style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
            Text("$eaten / $goal kcal", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(
                progress = { (eaten.toFloat() / goal).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = Color.White, trackColor = Color.White.copy(alpha = 0.3f),
            )
            Text(
                if (eaten <= goal) tr("Restam {0} kcal", goal - eaten) else tr("{0} kcal acima da meta", eaten - goal),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                tr("P {0}/{1}g  •  C {2}/{3}g  •  G {4}/{5}g", ui.totals.protein.roundToInt(), ui.goals.protein, ui.totals.carbs.roundToInt(), ui.goals.carbs, ui.totals.fats.roundToInt(), ui.goals.fats),
                style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f),
            )
            Text(tr("Água: {0} / {1} ml", ui.waterMl, ui.goals.waterMl), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
        }
    }
}

@Composable
private fun WeekCard(ui: HomeUi) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Esta semana"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("%.1f km".format(com.fitcrat.app.i18n.I18n.locale, ui.week.runKm), if (ui.week.runs == 1) tr("1 corrida") else tr("{0} corridas", ui.week.runs))
                Stat("${ui.week.workouts}", tr("treinos"))
                Stat("${ui.week.kcalBurned}", tr("kcal gastas"))
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LastCard(heading: String, a: ActivityDto) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(heading, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(a.title ?: tr("Atividade"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            val dist = if (a.type != "gym" && a.distanceKm > 0) "%.2f km • ".format(com.fitcrat.app.i18n.I18n.locale, a.distanceKm) else ""
            Text(
                "${a.created_at?.take(10) ?: ""} • $dist${a.duration_seconds / 60} min • ${a.calories} kcal",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
