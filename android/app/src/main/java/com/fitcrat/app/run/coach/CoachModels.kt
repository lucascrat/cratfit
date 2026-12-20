package com.fitcrat.app.run.coach

import com.fitcrat.app.i18n.trKey

import com.fitcrat.app.i18n.tr
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Meta do plano. [longCapM]: maior longão do ciclo; [weeks]: duração do ciclo; [taper]: semanas de alívio antes da prova. */
enum class Goal(private val labelPt: String, private val detailPt: String, val raceM: Int, val weeks: Int, val taper: Int, val longCapM: Int) {
    Fitness(trKey("Condicionamento"), trKey("Correr bem e criar o hábito"), 5_000, 8, 1, 10_000),
    K5("5 km", trKey("Completar ou baixar o tempo"), 5_000, 8, 1, 12_000),
    K10("10 km", trKey("Completar ou baixar o tempo"), 10_000, 10, 1, 16_000),
    Half(trKey("Meia maratona"), "21,1 km", 21_098, 12, 2, 22_000),
    Marathon(trKey("Maratona"), "42,2 km", 42_195, 16, 2, 32_000);

    val label get() = tr(labelPt)
    val detail get() = tr(detailPt)
}

enum class Phase(private val labelPt: String, private val detailPt: String) {
    Adapt(trKey("Adaptação"), trKey("Corre e anda até conseguir correr direto")),
    Base(trKey("Base"), trKey("Volume leve e primeiros estímulos")),
    Build(trKey("Construção"), trKey("Intervalados e ritmo para ganhar fôlego")),
    Specific(trKey("Específica"), trKey("Treinos com a cara da sua meta")),
    Taper(trKey("Polimento"), trKey("Menos volume para chegar descansado"));

    val label get() = tr(labelPt)
    val detail get() = tr(detailPt)
}

enum class SessionType(private val labelPt: String, val quality: Boolean) {
    Easy(trKey("Rodagem leve"), false),
    Long(trKey("Longão"), false),
    WalkRun(trKey("Corre e anda"), false),
    Fartlek(trKey("Fartlek"), true),
    Strides(trKey("Tiros"), true),
    Interval(trKey("Intervalado"), true),
    Tempo(trKey("Ritmo##treino"), true),
    Test(trKey("Teste da meta"), true);

    val label get() = tr(labelPt)
}

enum class StepKind { Warmup, Easy, Work, Recover, Cooldown }

/** Um trecho do treino: por distância ([meters]) ou por tempo ([seconds]). Ritmos em s/km; [paceFast] é o menor. */
@Serializable
data class CoachStep(
    val kind: StepKind,
    val meters: Int? = null,
    val seconds: Int? = null,
    val paceFast: Int? = null,
    val paceSlow: Int? = null,
    val rep: Int? = null,
    val reps: Int? = null,
)

@Serializable
data class CoachSession(
    val id: String,
    val date: String, // yyyy-MM-dd
    val type: SessionType,
    val steps: List<CoachStep>,
    val distanceM: Int, // distância estimada do treino inteiro
    val note: String = "",
    val done: Boolean = false,
    val activityId: String? = null,
    val doneM: Int? = null,
    /** Fração dos trechos fortes feitos no ritmo pedido (só no treino guiado). */
    val hit: Double? = null,
    val effort: Int? = null,
) {
    val day: LocalDate get() = LocalDate.parse(date)
}

@Serializable
data class CoachWeek(
    val seq: Int,
    val start: String, // segunda-feira
    val phase: Phase,
    val recovery: Boolean = false,
    val eased: Boolean = false,
    val sessions: List<CoachSession>,
) {
    val startDay: LocalDate get() = LocalDate.parse(start)
    val plannedM: Int get() = sessions.sumOf { it.distanceM }
}

@Serializable
data class WeekResult(val seq: Int, val start: String, val done: Int, val total: Int, val meters: Int, val good: Boolean)

/** Plano salvo na conta. A semana atual é concreta; a próxima só nasce quando esta termina, conforme o que foi feito. */
@Serializable
data class CoachPlan(
    val v: Int = 1,
    val goal: Goal,
    val level: Int, // 1..5
    val days: List<Int>, // 1 = segunda ... 7 = domingo
    val vdot: Double,
    val startVdot: Double,
    /** Volume semanal de referência, em metros (sem o desconto das semanas leves). */
    val baseM: Double,
    val weekNo: Int = 1, // posição no ciclo; não anda durante a adaptação
    /** Etapa do corre e anda (0..5); null = já corre direto. */
    val walkStage: Int? = null,
    val goodWeeks: Int = 0,
    val finished: Boolean = false,
    val week: CoachWeek,
    val history: List<WeekResult> = emptyList(),
)

val LEVELS get() = listOf(tr("Iniciante"), tr("Básico"), tr("Intermediário"), tr("Avançado"), tr("Performance"))
fun levelName(level: Int) = LEVELS[(level - 1).coerceIn(0, LEVELS.lastIndex)]
