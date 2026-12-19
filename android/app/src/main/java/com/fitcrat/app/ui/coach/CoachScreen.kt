package com.fitcrat.app.ui.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.data.CoachRepository
import com.fitcrat.app.run.ProgressMath
import com.fitcrat.app.run.RunMath
import com.fitcrat.app.run.coach.CoachPlan
import com.fitcrat.app.run.coach.CoachPlanner
import com.fitcrat.app.run.coach.CoachSession
import com.fitcrat.app.run.coach.CoachText
import com.fitcrat.app.run.coach.FitnessMath
import com.fitcrat.app.run.coach.Goal
import com.fitcrat.app.run.coach.LEVELS
import com.fitcrat.app.run.coach.SessionType
import com.fitcrat.app.run.coach.levelName
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

private val DAYS = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
private val Dark = Color(0xFF14231A)

private fun typeColor(t: SessionType) = when (t) {
    SessionType.Easy, SessionType.WalkRun -> Color(0xFF16A34A)
    SessionType.Long -> Color(0xFF2563EB)
    SessionType.Tempo, SessionType.Fartlek -> Color(0xFFD97706)
    SessionType.Strides, SessionType.Interval -> Color(0xFFDC2626)
    SessionType.Test -> Color(0xFF7C3AED)
}

@Composable
private fun rememberCoach(): CoachRepository {
    val app = LocalContext.current.applicationContext as FitCratApp
    return app.container.coach
}

/** Treino em destaque: o de hoje; sem treino hoje, o próximo que falta. */
private fun nextSession(p: CoachPlan, today: LocalDate): CoachSession? =
    p.week.sessions.firstOrNull { !it.done && it.day == today } ?: p.week.sessions.firstOrNull { !it.done && it.day.isAfter(today) }

private fun dayLabel(d: LocalDate, today: LocalDate) = when (d) {
    today -> "Hoje"
    today.plusDays(1) -> "Amanhã"
    else -> DAYS[d.dayOfWeek.value - 1] + " %02d/%02d".format(d.dayOfMonth, d.monthValue)
}

/** Cartão da tela de Corrida. */
@Composable
fun CoachEntryCard(onOpen: () -> Unit) {
    val coach = rememberCoach()
    val s by coach.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { coach.load() }
    val today = LocalDate.now()
    val p = s.plan
    Card(onClick = onOpen, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Dark, contentColor = Color.White)) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Sports, null, tint = Color.White)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                val soft = Color.White.copy(alpha = 0.75f)
                if (p == null) {
                    Text("Treinador", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text("Monte um plano com tiros, intervalados e longão, feito das suas corridas", style = MaterialTheme.typography.bodySmall, color = soft)
                } else {
                    val n = nextSession(p, today)
                    Text(
                        when { p.finished -> "Ciclo concluído! 🎉"; n == null -> "Treinos da semana feitos 👏"; else -> "${dayLabel(n.day, today)}: ${n.type.label} • ${CoachText.distance(n.distanceM)}" },
                        fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
                    )
                    Text("Treinador • ${p.goal.label} • ${p.week.sessions.count { it.done }} de ${p.week.sessions.size} nesta semana", style = MaterialTheme.typography.bodySmall, color = soft)
                }
            }
            Text("›", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun CoachScreen(onBack: () -> Unit, onStart: () -> Unit) {
    val coach = rememberCoach()
    val s by coach.state.collectAsStateWithLifecycle()
    var remake by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { coach.load() }

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (remake) remake = false else onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
            Text("Treinador", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            if (s.loading) CircularProgressIndicator(Modifier.padding(end = 16.dp).size(20.dp), strokeWidth = 2.dp)
        }
        val plan = s.plan
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (plan != null && !remake) PlanContent(plan, coach, onStart, onRemake = { remake = true })
            // sem o histórico não dá para montar um plano seguro
            else if (s.acts == null) {
                if (s.loading) Text("Analisando suas corridas…", Modifier.fillMaxWidth().padding(40.dp), textAlign = TextAlign.Center)
                else Retry(s.error, coach)
            } else Setup(coach, s, plan) { remake = false }
        }
    }
}

@Composable
private fun Retry(error: String?, coach: CoachRepository) {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Preciso das suas corridas para montar o plano. ${error ?: ""}", textAlign = TextAlign.Center)
        TextButton(onClick = { scope.launch { coach.load() } }) { Text("Tentar de novo") }
    }
}

// ---------------------------------------------------------------- montar o plano

@Composable
private fun Setup(coach: CoachRepository, s: CoachRepository.State, current: CoachPlan?, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val f = remember(s.acts) { FitnessMath.assess(s.acts.orEmpty(), LocalDate.now()) }
    // quem já subiu de nível no plano não volta ao começo no próximo ciclo
    val suggested = remember(f, current?.level) { maxOf(FitnessMath.suggestLevel(f), current?.level ?: 1) }
    var goal by rememberSaveable { mutableStateOf(current?.goal ?: Goal.K5) }
    var level by rememberSaveable(suggested) { mutableStateOf(suggested) }
    var days by rememberSaveable { mutableStateOf((current?.days ?: listOf(2, 4, 7)).joinToString(",")) }
    var busy by remember { mutableStateOf(false) }
    val chosen = days.split(",").mapNotNull { it.toIntOrNull() }

    Panel(MaterialTheme.colorScheme.primaryContainer) {
        Text("De onde você parte", fontWeight = FontWeight.Bold)
        if (f.runs30 == 0) Text("Não achei corridas nos últimos 30 dias. O plano começa com corre e anda e avança conforme você treina.")
        else {
            Text("Últimas 4 semanas: ${CoachText.distance(f.weeklyM.roundToInt())} por semana • maior corrida: ${CoachText.distance(f.longest30M.roundToInt())}")
            f.vdot?.let { Text("5 km estimado hoje: ${RunMath.formatDuration(FitnessMath.predict(it, 5000.0).toLong())}") }
        }
    }

    Section("Qual é a sua meta?")
    Goal.entries.forEach { g -> Choice(g.label, "${g.detail} • ${g.weeks} semanas", goal == g) { goal = g } }

    Section("Nível do treino")
    Text("Pelo que você já corre, sugiro ${LEVELS[suggested - 1]}.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    LEVELS.forEachIndexed { i, name -> Choice(name, LEVEL_DETAIL[i], level == i + 1, tag = if (suggested == i + 1) "Sugerido" else null) { level = i + 1 } }
    if (level > suggested) Notice("Acima do que você corre hoje. As distâncias continuam limitadas pela sua maior corrida recente, mas os treinos fortes ficam mais pesados.")

    Section("Em que dias você pode correr?")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DAYS.forEachIndexed { i, d ->
            val on = i + 1 in chosen
            Surface(
                onClick = { days = (if (on) chosen - (i + 1) else chosen + (i + 1)).sorted().joinToString(",") },
                shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp),
                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                contentColor = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
            ) { Box(contentAlignment = Alignment.Center) { Text(d, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1) } }
        }
    }
    val valid = chosen.size in 2..6
    Text(
        if (valid) "${chosen.size} dias por semana • longão: ${DAYS[CoachPlanner.longDay(chosen) - 1]}" else "Escolha de 2 a 6 dias, para sobrar descanso.",
        color = if (valid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
    )
    if (current != null) Notice("O plano atual será substituído. Suas corridas não mudam.")
    Button(
        onClick = { busy = true; scope.launch { coach.create(goal, level, chosen); busy = false; onDone() } },
        enabled = valid && !busy, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(18.dp),
    ) { Text("Criar meu plano", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }
    Disclaimer()
}

private val LEVEL_DETAIL = listOf(
    "Começando ou voltando a correr", "Corre de 10 a 22 km por semana", "Corre de 22 a 38 km por semana",
    "Corre de 38 a 58 km por semana", "Mais de 58 km por semana",
)

@Composable
private fun Choice(title: String, detail: String, on: Boolean, tag: String? = null, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(18.dp),
        color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (on) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            tag?.let { Text(it, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
            if (on) { Spacer(Modifier.width(8.dp)); Icon(Icons.Filled.Check, "Escolhido", tint = MaterialTheme.colorScheme.primary) }
        }
    }
}

// ---------------------------------------------------------------- plano em andamento

@Composable
private fun PlanContent(p: CoachPlan, coach: CoachRepository, onStart: () -> Unit, onRemake: () -> Unit) {
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    var confirm by remember { mutableStateOf<String?>(null) }

    // ---- ciclo
    Panel(Dark, Color.White) {
        Text(p.goal.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text(
            if (p.finished) "Ciclo concluído" else if (p.walkStage != null) "Adaptação • etapa ${p.walkStage + 1} de 6" else "Semana ${p.weekNo} de ${p.goal.weeks} • ${p.week.phase.label}" + if (p.week.recovery) " (semana leve)" else "",
            fontWeight = FontWeight.SemiBold,
        )
        LinearProgressIndicator(
            progress = { if (p.finished) 1f else if (p.walkStage != null) p.walkStage / 6f else (p.weekNo - 1f) / p.goal.weeks },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(8.dp).clip(CircleShape), trackColor = Color.White.copy(alpha = 0.2f),
        )
        Text(
            when {
                p.finished -> "Você terminou o ciclo. Hora de uma nova meta."
                p.week.recovery -> "Menos volume de propósito: é no descanso que o corpo evolui."
                else -> p.week.phase.detail
            },
            style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f),
        )
    }

    if (p.finished) {
        Button(onClick = onRemake, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp)) { Text("Escolher a próxima meta", fontWeight = FontWeight.Bold) }
    } else {
        val start: (CoachSession) -> Unit = { coach.armed.value = it; onStart() }
        // ---- próximo treino
        val n = nextSession(p, today)
        if (n != null) {
            Section(if (n.day == today) "Treino de hoje" else "Próximo treino • ${dayLabel(n.day, today)}")
            Panel(MaterialTheme.colorScheme.surface) {
                SessionBody(n)
                Button(onClick = { start(n) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(54.dp), shape = RoundedCornerShape(18.dp)) {
                    Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(6.dp))
                    Text(if (n.day == today) "Iniciar treino guiado" else "Fazer agora", fontWeight = FontWeight.Bold)
                }
            }
        }

        // ---- semana
        Section("Sua semana • ${p.week.sessions.count { it.done }} de ${p.week.sessions.size} feitos")
        p.week.sessions.forEach { WeekRow(it, today, highlight = it.id == n?.id) { start(it) } }
        Text("A próxima semana aparece na segunda-feira, montada com o que você fizer nesta.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    LevelCard(p, onUp = { confirm = "up" }, onDown = { confirm = "down" })
    Evolution(p)

    if (!p.finished && !p.week.eased && p.week.sessions.any { !it.done && !it.day.isBefore(today) }) {
        OutlinedButton(onClick = { confirm = "ease" }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Estou cansado ou com dor") }
    }
    Why()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        TextButton(onClick = onRemake) { Text("Refazer plano") }
        TextButton(onClick = { confirm = "remove" }) { Text("Encerrar plano", color = MaterialTheme.colorScheme.error) }
    }
    Disclaimer()

    confirm?.let { c ->
        val (title, text, action) = when (c) {
            "up" -> Triple("Subir para ${levelName(p.level + 1)}?", "Os treinos que faltam nesta semana são refeitos, com mais volume e treinos fortes mais puxados. Dá para voltar quando quiser.", "Subir de nível")
            "down" -> Triple("Voltar para ${levelName(p.level - 1)}?", "Os treinos que faltam nesta semana ficam mais leves.", "Voltar")
            "ease" -> Triple("Aliviar a semana?", "O que falta vira corrida leve e mais curta, e a próxima semana não aumenta. Se a dor continuar ou piorar, pare e procure um profissional de saúde.", "Aliviar")
            else -> Triple("Encerrar o plano?", "Suas corridas continuam salvas. Você pode criar outro plano depois.", "Encerrar")
        }
        AlertDialog(
            onDismissRequest = { confirm = null }, title = { Text(title) }, text = { Text(text) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    scope.launch { when (c) { "up" -> coach.setLevel(p.level + 1); "down" -> coach.setLevel(p.level - 1); "ease" -> coach.ease(); else -> coach.remove() } }
                }) { Text(action) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SessionBody(s: CoachSession) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(typeColor(s.type)))
        Spacer(Modifier.width(8.dp))
        Text(s.type.label, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        Text(CoachText.distance(s.distanceM), fontWeight = FontWeight.Bold)
    }
    CoachText.summary(s).forEach { (what, pace) ->
        Column(Modifier.padding(vertical = 2.dp)) {
            Text(what, fontWeight = FontWeight.SemiBold)
            pace?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    if (s.note.isNotBlank()) Text(s.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun WeekRow(s: CoachSession, today: LocalDate, highlight: Boolean, onStart: () -> Unit) {
    var open by rememberSaveable(s.id) { mutableStateOf(false) }
    val missed = !s.done && s.day.isBefore(today)
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(if (s.done) MaterialTheme.colorScheme.primary else typeColor(s.type).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) { if (s.done) Icon(Icons.Filled.Check, "Feito", tint = Color.White) else Box(Modifier.size(12.dp).clip(CircleShape).background(typeColor(s.type))) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${dayLabel(s.day, today)} • ${s.type.label}", fontWeight = if (highlight) FontWeight.Black else FontWeight.SemiBold)
                    Text(
                        when {
                            s.done -> "Feito: ${CoachText.distance(s.doneM ?: s.distanceM)}" + (s.hit?.let { " • ${(it * 100).roundToInt()}% no ritmo" } ?: "")
                            missed -> "Não feito • ${CoachText.distance(s.distanceM)}"
                            else -> CoachText.distance(s.distanceM)
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (open) "Fechar" else "Ver treino", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (open) {
                SessionBody(s)
                if (!s.done && !highlight) TextButton(onClick = onStart) { Text("Fazer agora") }
            }
        }
    }
}

@Composable
private fun LevelCard(p: CoachPlan, onUp: () -> Unit, onDown: () -> Unit) {
    val can = CoachPlanner.canLevelUp(p)
    Panel(if (can) Color(0xFFFFF4D6) else MaterialTheme.colorScheme.surface) {
        Text("Nível ${p.level} • ${levelName(p.level)}", fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
        when {
            p.level == 5 -> Text("Você está no nível mais alto.")
            can -> {
                Text("Você cumpriu ${CoachPlanner.WEEKS_TO_LEVEL_UP} semanas boas. Já pode treinar mais forte, se quiser.")
                Button(onClick = onUp, modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF5B301), contentColor = Color(0xFF3D2A00))) {
                    Text("Subir para ${levelName(p.level + 1)}", fontWeight = FontWeight.Bold)
                }
            }
            else -> {
                val n = p.goodWeeks.coerceAtMost(CoachPlanner.WEEKS_TO_LEVEL_UP)
                Text(if (p.walkStage != null) "Termine a adaptação para liberar o próximo nível." else "Semanas boas: $n de ${CoachPlanner.WEEKS_TO_LEVEL_UP} para liberar ${levelName(p.level + 1)}.")
                LinearProgressIndicator(progress = { n / CoachPlanner.WEEKS_TO_LEVEL_UP.toFloat() }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape))
                Text("Semana boa: pelo menos 80% dos treinos feitos, sem exagerar no esforço.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (p.level > 1 && p.walkStage == null && !p.finished) TextButton(onClick = onDown) { Text("Está pesado: voltar um nível") }
    }
}

@Composable
private fun Evolution(p: CoachPlan) {
    val z = FitnessMath.zones(p.vdot)
    val now = FitnessMath.predict(p.vdot, 5000.0)
    val gain = FitnessMath.predict(p.startVdot, 5000.0) - now
    Panel(MaterialTheme.colorScheme.surface) {
        Text("Sua evolução", fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
        Text("5 km estimado: ${RunMath.formatDuration(now.toLong())}" + if (gain >= 5) " • ${ProgressMath.formatDelta(gain)} mais rápido que no início" else "", fontWeight = FontWeight.SemiBold)
        listOf("Leve" to z.easy, "Ritmo" to z.tempo, "Intervalado" to z.interval, "Tiros" to z.rep).forEach { (name, r) ->
            Row(Modifier.fillMaxWidth()) {
                Text(name, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${CoachText.pace(r.first)} a ${CoachText.pace(r.last)} /km", fontWeight = FontWeight.SemiBold)
            }
        }
        p.history.takeLast(4).reversed().forEach { w ->
            val d = LocalDate.parse(w.start)
            Text("Semana de %02d/%02d: ${w.done} de ${w.total} treinos • ${CoachText.distance(w.meters)}${if (w.good) " ✓" else ""}".format(d.dayOfMonth, d.monthValue), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Why() {
    var open by rememberSaveable { mutableStateOf(false) }
    Panel(MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Text("Como o plano é montado", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (open) "Fechar" else "Abrir")
        }
        if (open) listOf(
            "Nenhum treino do plano passa de 10% acima da sua corrida mais longa dos últimos 30 dias. Em um estudo com 5.205 corredores, passar disso aumentou as lesões (Frandsen, 2025). O teste da meta é a exceção.",
            "Os ritmos vêm do seu melhor desempenho recente, pela fórmula de Daniels e Gilbert (1979), e mudam quando você melhora.",
            "A maior parte é leve, com 1 ou 2 treinos fortes por semana separados por descanso.",
            "A cada quatro semanas, uma é mais leve. Antes do teste, o volume cai cerca de metade e a intensidade fica (Bosquet, 2007).",
        ).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun Disclaimer() = Text(
    "O plano é uma orientação geral e não substitui um treinador ou médico. Se você tem alguma condição de saúde ou está parado há muito tempo, converse com um médico antes. Pare se sentir dor no peito, tontura ou falta de ar fora do normal.",
    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun Section(title: String) = Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 4.dp))

@Composable
private fun Notice(text: String) = Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFFFFF4D6), contentColor = Color(0xFF5B4300)) {
    Text(text, Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Panel(color: Color, content: Color = MaterialTheme.colorScheme.onSurface, body: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), color = color, contentColor = content) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { body() }
    }
}
