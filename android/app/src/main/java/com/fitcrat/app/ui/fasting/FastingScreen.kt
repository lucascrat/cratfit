package com.fitcrat.app.ui.fasting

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.nutrition.FastingEntry
import com.fitcrat.app.nutrition.FastingMath
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dayFmt = DateTimeFormatter.ofPattern("dd/MM HH:mm")

@Composable
fun FastingScreen(onBack: () -> Unit) {
    val store = (LocalContext.current.applicationContext as FitCratApp).container.fasting
    val st by store.state.collectAsStateWithLifecycle()
    var confirmEnd by remember { mutableStateOf(false) }

    // relógio: recalcula a cada segundo a partir do horário de início (não deriva em segundo plano)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }

    val start = st.startedAt
    val elapsed = if (start != null) (now - start).coerceAtLeast(0) else 0L
    val plan = FastingMath.plan(st.planId)

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
            Text("Jejum intermitente", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        // ---- cronômetro ----
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { if (start != null) FastingMath.progress(elapsed, st.planId) else 0f }, modifier = Modifier.size(220.dp), strokeWidth = 12.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(FastingMath.clock(elapsed), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                if (start != null) {
                    val left = FastingMath.goalMillis(st.planId) - elapsed
                    Text(
                        if (left > 0) "faltam ${FastingMath.duration(left)}" else "meta atingida! 🎉",
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium,
                    )
                } else Text("Meta: ${plan.fastingHours} h de jejum", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (start != null) {
            Button(onClick = { confirmEnd = true }, Modifier.fillMaxWidth().height(52.dp)) { Text("Encerrar jejum", fontWeight = FontWeight.Bold) }
            val stage = FastingMath.stageFor(elapsed)
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Etapa atual • ${stage.startH}–${stage.endH} h", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stage.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(stage.desc, style = MaterialTheme.typography.bodySmall)
                    stage.bullets.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                }
            }
            Text(
                "Iniciado em ${fmt(start)} • termina em ${fmt(FastingMath.endOf(start, st.planId))}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Button(onClick = { store.start() }, Modifier.fillMaxWidth().height(52.dp)) { Text("Iniciar jejum", fontWeight = FontWeight.Bold) }
        }

        // ---- plano ----
        Text("Plano", fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FastingMath.PLANS.take(3).forEach { p -> FilterChip(st.planId == p.id, { store.setPlan(p.id) }, { Text(p.id) }) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FastingMath.PLANS.drop(3).forEach { p -> FilterChip(st.planId == p.id, { store.setPlan(p.id) }, { Text(p.id) }) }
        }
        Text(plan.title, fontWeight = FontWeight.Bold)
        Text(plan.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (plan.fastingHours >= 20) {
            Text(
                "Jejuns longos não são indicados para gestantes, diabéticos, pessoas com histórico de transtorno alimentar ou em uso de medicação. Consulte um profissional de saúde.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
            )
        }

        // ---- histórico ----
        if (st.history.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("Histórico (${st.history.count { it.completed }} de ${st.history.size} concluídos)", fontWeight = FontWeight.Bold)
            st.history.forEach { e -> HistoryRow(e) { store.deleteHistory(e) } }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (confirmEnd) {
        val reached = start != null && FastingMath.isComplete(start, now, st.planId)
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text(if (reached) "Encerrar jejum?" else "Encerrar antes da meta?") },
            text = { Text(if (reached) "Você atingiu a meta de ${plan.fastingHours} h. Parabéns!" else "Você ainda não chegou às ${plan.fastingHours} h. Ele ficará no histórico como não concluído.") },
            confirmButton = { TextButton(onClick = { confirmEnd = false; store.end() }) { Text("Encerrar") } },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Continuar") } },
        )
    }
}

private fun fmt(millis: Long): String = dayFmt.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

@Composable
private fun HistoryRow(e: FastingEntry, onDelete: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text("${FastingMath.duration(e.endedAt - e.startedAt)} • ${e.planId}", fontWeight = FontWeight.Bold)
                Text(
                    "${fmt(e.startedAt)} → ${fmt(e.endedAt)} • ${if (e.completed) "concluído ✅" else "interrompido"}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Close, "Apagar do histórico") }
        }
    }
}
