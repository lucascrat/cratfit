package com.fitcrat.app.ui.nutrition

import com.fitcrat.app.i18n.tr
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fitcrat.app.nutrition.DayBalance
import com.fitcrat.app.nutrition.HistoryMath
import com.fitcrat.app.nutrition.TrendSummary
import com.fitcrat.app.nutrition.WeightTrend
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val Deficit = Color(0xFF22C55E)
private val Surplus = Color(0xFFFF9F43)

private fun trendTitle(t: WeightTrend) = when (t) {
    WeightTrend.Losing -> tr("Você está emagrecendo")
    WeightTrend.Gaining -> tr("Você está engordando")
    WeightTrend.Stable -> tr("Seu peso está estável")
    WeightTrend.NotEnoughData -> tr("Ainda sem tendência")
}

private fun trendDetail(s: TrendSummary, profileOk: Boolean): String = when {
    !profileOk -> tr("Complete peso, altura, nascimento e sexo no seu perfil para calcular.")
    s.trend == WeightTrend.NotEnoughData ->
        tr("Registre a comida de pelo menos {0} dias completos ({1} até agora).", HistoryMath.MIN_DAYS, s.countedDays)
    else -> {
        val kg = String.format(com.fitcrat.app.i18n.I18n.locale, "%.2f", abs(s.kgPerWeek))
        val sign = if (s.avgBalance < 0) "−" else "+"
        tr("Média de {0}{1} kcal por dia, cerca de {2}{3} kg por semana ({4} dias).", sign, abs(s.avgBalance), sign, kg, s.countedDays)
    }
}

private fun balanceColor(balance: Int) = if (balance <= 0) Deficit else Surplus

@Composable
fun TrendCard(trend: TrendSummary, profileOk: Boolean, onOpen: () -> Unit) {
    Card(Modifier.clickable(onClick = onOpen), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                trendTitle(trend.trend), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
                color = when (trend.trend) {
                    WeightTrend.Losing -> Deficit
                    WeightTrend.Gaining -> Surplus
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            Text(trendDetail(trend, profileOk), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onOpen) { Text(tr("Ver histórico dia a dia")) }
        }
    }
}

/** Exercício do dia mostrado, com o botão para lançar o que faltou. */
@Composable
fun ExerciseCard(kcal: Int, onAdd: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Exercício"), fontWeight = FontWeight.Bold)
                Text(tr("{0} kcal gastas", kcal), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = onAdd) { Text(tr("Adicionar")) }
        }
    }
}

@Composable
fun HistoryDialog(
    days: List<DayBalance>,
    trend: TrendSummary,
    profileOk: Boolean,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            LazyColumn(
                Modifier.fillMaxSize().statusBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Histórico (30 dias)"), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, tr("Fechar")) }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(trendTitle(trend.trend), fontWeight = FontWeight.Bold)
                        Text(trendDetail(trend, profileOk), style = MaterialTheme.typography.bodySmall)
                        BalanceChart(days)
                        Text(
                            tr("Verde: gastou mais do que comeu. Laranja: comeu mais do que gastou. É uma estimativa; a balança é quem confirma."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(tr("Toque em um dia para ver ou incluir o que esqueceu."), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
                items(days, key = { it.date.toString() }) { day -> DayRow(day) { onPick(day.date) } }
            }
        }
    }
}

/** Uma barra por dia (mais antigo à esquerda): para baixo é déficit, para cima é excesso. */
@Composable
private fun BalanceChart(days: List<DayBalance>) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val ordered = days.asReversed()
    val top = ordered.filter { it.counts }.maxOfOrNull { abs(it.balance ?: 0) }?.coerceAtLeast(500) ?: 500
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val mid = size.height / 2
        val slot = size.width / ordered.size.coerceAtLeast(1)
        drawLine(line, Offset(0f, mid), Offset(size.width, mid), 2f)
        ordered.forEachIndexed { i, day ->
            val balance = day.balance
            if (day.counts && balance != null) {
                val h = (abs(balance).toFloat() / top) * mid
                drawRect(balanceColor(balance), Offset(i * slot + slot * 0.15f, if (balance > 0) mid - h else mid), Size(slot * 0.7f, h))
            }
        }
    }
}

@Composable
private fun DayRow(day: DayBalance, onClick: () -> Unit) {
    val today = LocalDate.now()
    val label = when (day.date) {
        today -> tr("Hoje (em andamento)")
        today.minusDays(1) -> tr("Ontem")
        else -> day.date.format(DateTimeFormatter.ofPattern(tr("EEE, dd/MM"), com.fitcrat.app.i18n.I18n.locale)).replaceFirstChar { it.uppercase() }
    }
    Card(Modifier.clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, fontWeight = FontWeight.Bold)
                Text(
                    if (day.eaten == 0 && day.exercise == 0) tr("Nada registrado")
                    else tr("Comeu {0} kcal • Exercício {1} kcal", day.eaten, day.exercise),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val balance = day.balance
            when {
                day.counts && balance != null ->
                    Text(if (balance > 0) "+$balance" else "$balance", fontWeight = FontWeight.Bold, color = balanceColor(balance))
                day.eaten > 0 && day.date != today ->
                    Text(tr("incompleto"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private val EXERCISES get() = listOf(
    // tipo da API, nome, MET
    Triple("gym", tr("Academia"), 5.0),
    Triple("running", tr("Corrida"), 9.0),
    Triple("walking", tr("Caminhada"), 3.5),
    Triple("cycling", tr("Pedal"), 7.0),
)

@Composable
fun AddExerciseDialog(weightKg: Double, onAdd: (type: String, label: String, minutes: Int, kcal: Int) -> Unit, onDismiss: () -> Unit) {
    var selected by remember { mutableStateOf(EXERCISES.first()) }
    var minutes by remember { mutableStateOf("30") }
    var custom by remember { mutableStateOf("") }
    val mins = minutes.toIntOrNull()?.takeIf { it in 1..1440 }
    val estimate = ((mins ?: 0) / 60.0 * selected.third * weightKg).roundToInt()
    val kcal = custom.toIntOrNull()?.takeIf { it in 1..10000 } ?: estimate
    val numeric = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Adicionar exercício")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EXERCISES.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { e -> FilterChip(selected = selected == e, onClick = { selected = e }, label = { Text(e.second) }) }
                    }
                }
                OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit).take(4) }, label = { Text(tr("Minutos")) }, singleLine = true, keyboardOptions = numeric)
                OutlinedTextField(
                    custom, { custom = it.filter(Char::isDigit).take(5) },
                    label = { Text(tr("Calorias (opcional)")) }, placeholder = { Text(tr("{0} estimadas", estimate)) }, singleLine = true, keyboardOptions = numeric,
                )
            }
        },
        confirmButton = { TextButton(enabled = mins != null, onClick = { onAdd(selected.first, selected.second, mins ?: 0, kcal) }) { Text(tr("Adicionar")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}
