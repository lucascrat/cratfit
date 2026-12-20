package com.fitcrat.app.ui.progress

import com.fitcrat.app.i18n.tr
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitcrat.app.run.Effort
import com.fitcrat.app.run.Mark
import com.fitcrat.app.run.Prediction
import com.fitcrat.app.run.ProgressMath
import com.fitcrat.app.run.RunMath
import com.fitcrat.app.run.StatActivity
import com.fitcrat.app.run.WeekSummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.sqrt

private val PtBr: Locale get() = com.fitcrat.app.i18n.I18n.locale
private val Gold = Color(0xFFF2B705)
private val Silver = Color(0xFFB8C0C7)
private val Bronze = Color(0xFFCD7F4A)
private val Flame = Color(0xFFFF6A13)
private val Better = Color(0xFF15803D)
private val Worse = Color(0xFFDC2626)

private fun typeLabel(t: String) = when (t) { "walking" -> tr("Caminhada"); "cycling" -> tr("Ciclismo"); else -> tr("Corrida") }
private fun plural(n: Int, one: String, many: String) = if (n == 1) "$n $one" else "$n $many"

@Composable
fun ProgressScreen(initialType: String, onBack: () -> Unit, onOpenActivity: (String) -> Unit = {}) {
    val vm: ProgressViewModel = viewModel(factory = ProgressViewModel.factory(initialType))
    val ui by vm.ui.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    val acts = ui.acts

    val thisWeek = remember(acts) { ProgressMath.week(acts, today) }
    val weeks = remember(acts) { ProgressMath.lastWeeks(acts, today) }
    val streak = remember(acts) { ProgressMath.streakWeeks(acts, today) }
    val monthDays = remember(acts) { ProgressMath.monthActiveDays(acts, today) }
    val predictions = remember(acts) { ProgressMath.predictions(acts, today) }
    val marks = remember(acts) {
        Effort.entries.map { it to ProgressMath.bestMarks(acts, it) }.filter { it.second.isNotEmpty() }
    }
    var goalDialog by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) }
                Text(tr("Progresso"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (ui.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("running", "walking", "cycling").forEach { t ->
                    FilterChip(selected = ui.type == t, onClick = { vm.selectType(t) }, label = { Text(typeLabel(t)) })
                }
            }
        }

        ui.error?.let { err ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Não foi possível carregar: {0}", err), Modifier.weight(1f))
                        TextButton(onClick = vm::load) { Text(tr("Tentar de novo")) }
                    }
                }
            }
        }

        item { ThisWeekCard(thisWeek, weeks) }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GoalCard(thisWeek.count, ui.weeklyGoal, ui.type, Modifier.weight(1f)) { goalDialog = true }
                StreakCard(streak, monthDays, today, Modifier.weight(1f))
            }
        }

        item { TrainingLogCard(thisWeek, today) }

        if (ui.type != "cycling") {
            item { PredictionsCard(predictions) }
            item { BestMarksCard(marks, loading = ui.loading, onOpenActivity) }
        }
    }

    if (goalDialog) GoalDialog(ui.weeklyGoal, ui.type, onPick = { vm.setWeeklyGoal(it); goalDialog = false }, onDismiss = { goalDialog = false })
}

// ------------------------------------------------------------------ cartões

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) { Column(Modifier.fillMaxWidth().padding(18.dp)) { content() } }
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun ThisWeekCard(w: WeekSummary, weeks: List<WeekSummary>) {
    SectionCard {
        Title(tr("Esta semana"))
        Spacer(Modifier.height(10.dp))
        Row {
            Stat(tr("Distância"), ProgressMath.formatKm(w.distanceM), Modifier.weight(1f))
            Stat(tr("Tempo"), ProgressMath.formatHoursMin(w.durationSec), Modifier.weight(1f))
            Stat(tr("Elevação"), "%.0f m".format(w.elevationM), Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Text(tr("Últimas 12 semanas"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        WeeksChart(weeks)
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

/** Linha com área das distâncias semanais; o ponto da semana atual fica destacado. */
@Composable
private fun WeeksChart(weeks: List<WeekSummary>) {
    val primary = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val maxKm = max(1.0, weeks.maxOfOrNull { it.distanceM / 1000 } ?: 1.0)
    val top = niceCeil(maxKm)
    Row {
        Canvas(Modifier.weight(1f).height(140.dp)) {
            val n = weeks.size
            if (n < 2) return@Canvas
            for (g in 0..2) {
                val y = size.height * g / 2f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
            }
            val pts = weeks.mapIndexed { i, w ->
                Offset(size.width * i / (n - 1), (size.height * (1 - (w.distanceM / 1000 / top))).toFloat())
            }
            val area = Path().apply {
                moveTo(pts.first().x, size.height)
                pts.forEach { lineTo(it.x, it.y) }
                lineTo(pts.last().x, size.height)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(primary.copy(alpha = 0.30f), primary.copy(alpha = 0.02f))))
            val line = Path().apply { pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
            drawPath(line, primary, style = Stroke(width = 5f, cap = StrokeCap.Round))
            pts.dropLast(1).forEach {
                drawCircle(Color.White, 7f, it)
                drawCircle(primary, 7f, it, style = Stroke(3.5f))
            }
            drawCircle(primary.copy(alpha = 0.25f), 20f, pts.last())
            drawCircle(primary, 10f, pts.last())
        }
        Column(Modifier.height(140.dp).padding(start = 8.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text("${top.toInt()} km", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${(top / 2).toInt()} km", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("0 km", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    // meses embaixo, no começo de cada mês
    Row(Modifier.fillMaxWidth().padding(end = 40.dp, top = 4.dp)) {
        weeks.forEachIndexed { i, w ->
            val newMonth = i == 0 || weeks[i - 1].start.month != w.start.month
            Text(
                if (newMonth && i < weeks.size - 1) w.start.month.getDisplayName(java.time.format.TextStyle.SHORT, PtBr).uppercase().trimEnd('.') else "",
                Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false,
            )
        }
    }
}

/** Arredonda para cima em valores "redondos" (5, 10, 20, 25, 50...) para o eixo do gráfico. */
private fun niceCeil(v: Double): Double {
    val steps = listOf(2.0, 4.0, 6.0, 10.0, 12.0, 16.0, 20.0, 24.0, 30.0, 40.0, 50.0, 60.0, 80.0, 100.0, 150.0, 200.0, 300.0, 500.0)
    return steps.firstOrNull { it >= v } ?: (kotlin.math.ceil(v / 100) * 100)
}

@Composable
private fun GoalCard(done: Int, goal: Int, type: String, modifier: Modifier, onEdit: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    Card(
        modifier.clickable(onClick = onEdit), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Title(tr("Meta semanal"))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 9.dp.toPx()
                    drawArc(track, 0f, 360f, false, style = Stroke(sw))
                    drawArc(primary, -90f, 360f * (done.coerceAtMost(goal) / goal.toFloat()), false, style = Stroke(sw, cap = StrokeCap.Round))
                }
                Text("$done/$goal", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (done >= goal) tr("Meta batida! 🎉") else tr("Faltam {0}", goal - done),
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
            )
            Text(
                tr("{0} • toque para mudar", plural(done, typeLabel(type).lowercase(), if (type == "running") tr("corridas") else if (type == "walking") tr("caminhadas") else tr("pedaladas"))),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StreakCard(weeks: Int, monthDays: Set<Int>, today: LocalDate, modifier: Modifier) {
    Card(
        modifier, shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Title(tr("Sequência"))
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val tint = if (weeks > 0) Flame else MaterialTheme.colorScheme.outline
                Icon(Icons.Filled.LocalFireDepartment, null, tint = tint, modifier = Modifier.size(44.dp))
                Spacer(Modifier.width(4.dp))
                Column {
                    Text("$weeks", color = tint, fontWeight = FontWeight.Black, fontSize = 28.sp, lineHeight = 28.sp)
                    Text(if (weeks == 1) tr("semana") else tr("semanas"), color = tint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(8.dp))
            MonthDots(monthDays, today)
        }
    }
}

/** Pontinhos do mês (segunda a domingo): cheio = treinou, contorno = hoje. */
@Composable
private fun MonthDots(active: Set<Int>, today: LocalDate) {
    val first = today.withDayOfMonth(1)
    val offset = first.dayOfWeek.value - 1 // segunda = 0
    val days = today.lengthOfMonth()
    val cells = offset + days
    val rows = (cells + 6) / 7
    val ink = MaterialTheme.colorScheme.onSurface
    val faint = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (r in 0 until rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in 0 until 7) {
                    val day = r * 7 + c - offset + 1
                    val base = Modifier.size(11.dp).clip(CircleShape)
                    Box(
                        when {
                            day < 1 || day > days -> base
                            day in active -> base.background(ink)
                            day == today.dayOfMonth -> base.border(2.dp, ink, CircleShape)
                            else -> base.background(faint.copy(alpha = if (day > today.dayOfMonth) 0.15f else 0.35f))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TrainingLogCard(w: WeekSummary, today: LocalDate) {
    val primary = MaterialTheme.colorScheme.primary
    val fmt = DateTimeFormatter.ofPattern(tr("d MMM"), PtBr)
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Title(tr("Controle de treino"))
                Text("${w.start.format(fmt)} – ${w.start.plusDays(6).format(fmt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(ProgressMath.formatKm(w.distanceM), fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        val maxDay = max(1.0, w.dayDistanceM.maxOrNull() ?: 1.0)
        Row(Modifier.fillMaxWidth()) {
            java.time.DayOfWeek.entries.map { it.getDisplayName(java.time.format.TextStyle.NARROW_STANDALONE, PtBr) }.forEachIndexed { i, label ->
                val isToday = w.start.plusDays(i.toLong()) == today
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, fontWeight = if (isToday) FontWeight.Black else FontWeight.Normal,
                        color = if (isToday) primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                        val km = w.dayDistanceM[i] / 1000
                        if (w.dayActive[i]) {
                            // área proporcional à distância: o raio cresce com a raiz
                            val frac = (sqrt(w.dayDistanceM[i] / maxDay)).toFloat().coerceIn(0.32f, 1f)
                            Box(
                                Modifier.size((54 * frac).dp).clip(CircleShape)
                                    .background(Brush.verticalGradient(listOf(primary.copy(alpha = 0.55f), primary.copy(alpha = 0.25f)))),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (frac > 0.6f) Text("%.1f".format(PtBr, km), fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PredictionsCard(list: List<Prediction>) {
    SectionCard {
        Title(tr("Previsões de desempenho"))
        Text(tr("Tempo estimado para a próxima prova, pelos seus melhores esforços dos últimos 90 dias."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        if (list.isEmpty()) {
            Text(tr("Grave uma atividade de pelo menos 1 km para ver as previsões."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        list.forEachIndexed { i, p ->
            if (i > 0) Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Badge(when (p.target) { Effort.K5 -> tr("5K"); Effort.K10 -> tr("10K"); else -> tr("21K") })
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(RunMath.formatDuration(p.sec.toLong()), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${RunMath.formatPace(p.paceSecPerKm)}/km", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                p.deltaSec?.let { DeltaChip(it) }
            }
        }
    }
}

@Composable
private fun Badge(text: String) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary) }
}

/** Variação da previsão: verde quando o tempo caiu (melhorou), vermelho quando subiu. */
@Composable
private fun DeltaChip(deltaSec: Int) {
    val better = deltaSec < 0
    val color = if (better) Better else Worse
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (better) Icons.AutoMirrored.Filled.TrendingDown else Icons.AutoMirrored.Filled.TrendingUp, null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(ProgressMath.formatDelta(deltaSec), color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BestMarksCard(marks: List<Pair<Effort, List<Mark>>>, loading: Boolean, onOpenActivity: (String) -> Unit) {
    val fmt = DateTimeFormatter.ofPattern(tr("d MMM yyyy"), PtBr)
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.EmojiEvents, null, tint = Gold)
            Spacer(Modifier.width(8.dp))
            Title(tr("Melhores marcas"))
        }
        Spacer(Modifier.height(4.dp))
        if (marks.isEmpty() && !loading) {
            Text(tr("Seus melhores tempos em 400 m, 1 km, milha, 5 km e 10 km aparecem aqui depois que você grava atividades."),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        marks.forEach { (effort, top) ->
            Spacer(Modifier.height(14.dp))
            Text(effort.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            top.forEachIndexed { i, m ->
                Spacer(Modifier.height(8.dp))
                Row(Modifier.clip(RoundedCornerShape(12.dp)).clickable { onOpenActivity(m.activityId) }, verticalAlignment = Alignment.CenterVertically) {
                    Medal(i + 1)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when (i) { 0 -> tr("RP de {0}", effort.label); else -> tr("{0}º melhor tempo", i + 1) },
                            fontWeight = if (i == 0) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (i == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(m.date.format(fmt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(RunMath.formatDuration(m.sec.toLong()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        color = if (i == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun Medal(place: Int) {
    val color = when (place) { 1 -> Gold; 2 -> Silver; else -> Bronze }
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) { Text(if (place == 1) tr("RP") else "$place", color = Color.White, fontWeight = FontWeight.Black, fontSize = if (place == 1) 13.sp else 16.sp, textAlign = TextAlign.Center) }
}

@Composable
private fun GoalDialog(current: Int, type: String, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Meta semanal • {0}", typeLabel(type))) },
        text = {
            Column {
                Text(tr("Quantas atividades por semana?"))
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { n ->
                        val sel = n == current
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).clip(CircleShape)
                                .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onPick(n) },
                            contentAlignment = Alignment.Center,
                        ) { Text("$n", fontWeight = FontWeight.Bold, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Fechar")) } },
    )
}

/** Cartão pequeno da tela de Corrida que abre o Progresso. */
@Composable
fun ProgressEntryCard(acts: List<StatActivity>, type: String, onClick: () -> Unit) {
    val today = remember { LocalDate.now() }
    val w = remember(acts) { ProgressMath.week(acts, today) }
    val streak = remember(acts) { ProgressMath.streakWeeks(acts, today) }
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Seu progresso • {0}", typeLabel(type)), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(4.dp))
                Text(
                    tr("Esta semana: {0} • {1}", ProgressMath.formatKm(w.distanceM), plural(w.count, tr("atividade"), tr("atividades"))),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(tr("Previsões, melhores marcas e meta semanal"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val tint = if (streak > 0) Flame else MaterialTheme.colorScheme.outline
                Icon(Icons.Filled.LocalFireDepartment, null, tint = tint, modifier = Modifier.size(36.dp))
                Text(if (streak == 1) tr("1 semana") else tr("{0} semanas", streak), color = tint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
