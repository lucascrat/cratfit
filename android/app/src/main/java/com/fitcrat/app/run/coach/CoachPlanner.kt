package com.fitcrat.app.run.coach

import com.fitcrat.app.i18n.trKey

import com.fitcrat.app.run.ProgressMath
import com.fitcrat.app.run.StatActivity
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Monta e adapta o plano, semana a semana. Regras, e de onde vêm:
 * - maior parte do volume leve e 1 ou 2 treinos fortes por semana, nunca em dias seguidos quando há escolha;
 * - nenhum treino passa de 110% da corrida mais longa dos últimos 30 dias (Frandsen et al., BJSM 2025);
 * - polimento com 41-60% menos volume, mantendo a intensidade (Bosquet et al., 2007);
 * - ritmos pelo VDOT atual (Daniels & Gilbert), recalculado com as corridas de verdade;
 * - uma semana leve a cada quatro. A próxima semana depende do que foi feito nesta.
 */
object CoachPlanner {
    const val SAFE_STEP = 1.10
    /** Semanas boas para liberar o próximo nível. */
    const val WEEKS_TO_LEVEL_UP = 3

    private val GROWTH = listOf(1.06, 1.07, 1.08, 1.09, 1.10)
    private val PEAK_KM = mapOf(
        Goal.Fitness to listOf(14, 20, 28, 36, 45),
        Goal.K5 to listOf(16, 26, 36, 50, 65),
        Goal.K10 to listOf(20, 30, 42, 58, 75),
        Goal.Half to listOf(26, 38, 50, 68, 85),
        Goal.Marathon to listOf(36, 48, 62, 80, 100),
    )
    /** Corre e anda: segundos correndo, andando e repetições (cerca de 25 a 35 minutos). */
    private val WALK_RUN = listOf(
        Triple(60, 120, 8), Triple(90, 90, 8), Triple(120, 60, 8), Triple(180, 60, 6), Triple(300, 60, 5), Triple(600, 60, 3),
    )

    // ---------------------------------------------------------------- criar

    fun create(goal: Goal, level: Int, days: List<Int>, acts: List<StatActivity>, today: LocalDate): CoachPlan {
        require(days.size in 2..6 && days.all { it in 1..7 })
        val f = FitnessMath.assess(acts, today)
        val vdot = f.vdot ?: FitnessMath.DEFAULT_VDOT
        val sorted = days.distinct().sorted()
        val base = maxOf(f.weeklyM, minOf(f.longest30M * sorted.size * 0.6, f.weeklyM * 1.3 + 3_000))
        val draft = CoachPlan(
            goal = goal, level = level.coerceIn(1, 5), days = sorted, vdot = vdot, startVdot = vdot, baseM = base,
            walkStage = if (f.longest30M < 3_000) 0 else null,
            week = CoachWeek(0, today.toString(), Phase.Base, sessions = emptyList()),
        )
        // sem dia de treino sobrando nesta semana: começa na segunda que vem
        val monday = ProgressMath.weekStart(today)
        val start = if (sorted.any { it >= today.dayOfWeek.value }) monday else monday.plusWeeks(1)
        val week = buildWeek(draft, acts, start, today, 1)
        return draft.copy(week = week.copy(sessions = week.sessions.filter { !it.day.isBefore(today) }))
    }

    // ---------------------------------------------------------------- avançar

    /** Liga as corridas aos treinos e, se a semana acabou, fecha e cria a próxima. Pode ser chamado sempre. */
    fun sync(plan: CoachPlan, acts: List<StatActivity>, today: LocalDate): CoachPlan {
        val p = link(plan, acts)
        if (p.finished || !today.isAfter(p.week.startDay.plusDays(6))) return p
        val closed = close(p, acts)
        if (closed.finished) return closed
        // ficou semanas fora: não percorre as semanas perdidas, recomeça nesta com o condicionamento atual
        val start = ProgressMath.weekStart(today)
        val away = ChronoUnit.WEEKS.between(p.week.startDay, start)
        val next = if (away < 3) closed else {
            val f = FitnessMath.assess(acts, today)
            closed.copy(
                vdot = (closed.vdot - 0.5 * (away - 2).coerceAtMost(6)).coerceAtLeast(f.vdot ?: FitnessMath.MIN_VDOT),
                baseM = minOf(closed.baseM * 0.6, maxOf(f.weeklyM * 1.1, 6_000.0)), goodWeeks = 0,
            )
        }
        return link(next.copy(week = buildWeek(next, acts, start, start, p.week.seq + 1)), acts)
    }

    fun link(plan: CoachPlan, acts: List<StatActivity>): CoachPlan {
        val w = plan.week
        val used = w.sessions.mapNotNull { it.activityId }.toMutableSet()
        val runs = acts.filter { !it.date.isBefore(w.startDay) && !it.date.isAfter(w.startDay.plusDays(6)) }.sortedBy { it.date }
        val sessions = w.sessions.toMutableList()
        fun mark(i: Int, a: StatActivity) { used += a.id; sessions[i] = sessions[i].copy(done = true, activityId = a.id, doneM = a.distanceM.roundToInt()) }
        // treino guiado salvo sem internet: a corrida aparece depois no histórico; não pode valer por outro treino
        sessions.forEachIndexed { i, s ->
            if (s.done && s.activityId == null) runs.filter { it.id !in used }.minByOrNull { abs(it.distanceM - (s.doneM ?: 0)) }
                ?.takeIf { abs(it.distanceM - (s.doneM ?: 0)) < 50 }?.let { a -> used += a.id; sessions[i] = s.copy(activityId = a.id) }
        }
        fun fits(s: CoachSession, a: StatActivity) = a.id !in used && a.distanceM >= s.distanceM * 0.6
        sessions.indices.forEach { i -> if (!sessions[i].done) runs.firstOrNull { it.date == sessions[i].day && fits(sessions[i], it) }?.let { mark(i, it) } }
        // corrida em outro dia da semana vale para rodagem ou longão
        sessions.indices.forEach { i ->
            val s = sessions[i]
            if (!s.done && !s.type.quality) runs.firstOrNull { fits(s, it) && sessions.none { o -> !o.done && o.day == it.date } }?.let { mark(i, it) }
        }
        return if (sessions == w.sessions) plan else plan.copy(week = w.copy(sessions = sessions))
    }

    /** Treino guiado terminado. */
    fun complete(plan: CoachPlan, sessionId: String, meters: Int, hit: Double?, effort: Int?, activityId: String?): CoachPlan {
        val w = plan.week
        return plan.copy(week = w.copy(sessions = w.sessions.map {
            if (it.id == sessionId) it.copy(done = true, doneM = meters, hit = hit, effort = effort, activityId = activityId) else it
        }))
    }

    private fun close(p: CoachPlan, acts: List<StatActivity>): CoachPlan {
        val w = p.week
        val end = w.startDay.plusDays(6)
        val total = w.sessions.size
        val done = w.sessions.count { it.done }
        val rate = if (total == 0) 0.0 else done.toDouble() / total
        val hits = w.sessions.mapNotNull { it.hit }
        val hit = if (hits.isEmpty()) null else hits.average()
        val tooHard = (hit != null && hit < 0.5) || w.sessions.count { it.effort == 5 && it.type != SessionType.Test } >= 2
        val good = rate >= 0.8 && !tooHard && !w.eased
        val meters = acts.filter { !it.date.isBefore(w.startDay) && !it.date.isAfter(end) }.sumOf { it.distanceM }.roundToInt()

        // ritmos: sobem com resultado medido (no máximo 1,5 ponto por semana) ou quando os trechos fortes saem no alvo
        val measured = FitnessMath.assess(acts, end).vdot ?: p.vdot
        val vdot = when {
            measured > p.vdot -> minOf(measured, p.vdot + 1.5)
            tooHard -> p.vdot - 0.5
            good && hit != null && hit >= 0.8 -> p.vdot + 0.4
            else -> p.vdot
        }.coerceIn(FitnessMath.MIN_VDOT, FitnessMath.MAX_VDOT)

        val peak = peakM(p)
        val base = when {
            p.walkStage != null || w.recovery || w.phase == Phase.Taper -> p.baseM
            good -> if (p.baseM >= peak) p.baseM else minOf(p.baseM * GROWTH[p.level - 1], peak)
            rate >= 0.5 -> p.baseM
            else -> p.baseM * 0.85
        }
        val stage = p.walkStage?.let { if (good) it + 1 else it }
        val adaptDone = stage != null && stage > WALK_RUN.lastIndex
        val nextNo = if (p.walkStage != null) p.weekNo else if (rate < 0.5 && w.phase != Phase.Taper) p.weekNo else p.weekNo + 1
        return p.copy(
            vdot = vdot,
            baseM = if (adaptDone) maxOf(base, meters.toDouble(), 3_000.0 * p.days.size) else base,
            walkStage = if (adaptDone) null else stage,
            weekNo = nextNo,
            finished = nextNo > p.goal.weeks,
            goodWeeks = when { good -> p.goodWeeks + 1; rate < 0.5 -> 0; else -> p.goodWeeks },
            history = (p.history + WeekResult(w.seq, w.start, done, total, meters, good)).takeLast(60),
        )
    }

    // ---------------------------------------------------------------- escolhas do usuário

    fun canLevelUp(p: CoachPlan) = p.level < 5 && p.walkStage == null && p.goodWeeks >= WEEKS_TO_LEVEL_UP

    /** Muda o nível e refaz os treinos que faltam nesta semana. Subir exige [canLevelUp]; descer pode sempre. */
    fun setLevel(p: CoachPlan, level: Int, acts: List<StatActivity>, today: LocalDate): CoachPlan {
        val up = level > p.level
        if (level !in 1..5 || level == p.level || (up && (level != p.level + 1 || !canLevelUp(p)))) return p
        val next = p.copy(level = level, goodWeeks = 0, baseM = if (up) p.baseM * 1.08 else minOf(p.baseM * 0.85, peakM(p.copy(level = level))))
        val fresh = buildWeek(next, acts, p.week.startDay, today, p.week.seq)
        val kept = p.week.sessions.filter { it.done || it.day.isBefore(today) }
        val days = kept.map { it.date }.toSet()
        val planned = p.week.sessions.map { it.date }.toSet() // semana que começou pela metade continua pela metade
        val changed = fresh.sessions.filter { it.date in planned && it.date !in days }
        return next.copy(week = fresh.copy(eased = p.week.eased, sessions = (kept + changed).sortedBy { it.date }))
    }

    /** Dor ou cansaço: o que falta nesta semana vira rodagem leve e mais curta. */
    fun ease(p: CoachPlan, today: LocalDate): CoachPlan {
        if (p.week.eased) return p
        val easy = FitnessMath.zones(p.vdot).easy
        return p.copy(week = p.week.copy(eased = true, sessions = p.week.sessions.map {
            if (it.done || it.day.isBefore(today) || it.type == SessionType.WalkRun) it
            else easySession(it.id, it.day, maxOf(roundM(it.distanceM * 0.6), minOf(2_000, it.distanceM)), easy).copy(note = trKey("Semana aliviada. Se doer, pare e descanse."))
        }))
    }

    // ---------------------------------------------------------------- semana

    fun phaseOf(goal: Goal, weekNo: Int): Phase {
        val work = goal.weeks - goal.taper
        return when {
            weekNo > work -> Phase.Taper
            weekNo <= (work * 0.35).roundToInt() -> Phase.Base
            weekNo <= (work * 0.72).roundToInt() -> Phase.Build
            else -> Phase.Specific
        }
    }

    private fun isRecovery(goal: Goal, weekNo: Int) = weekNo % 4 == 0 && phaseOf(goal, weekNo) != Phase.Taper

    private fun peakM(p: CoachPlan): Double {
        val byDays = when (p.days.size) { 2 -> 0.5; 3 -> 0.7; 4 -> 0.85; 5 -> 1.0; else -> 1.1 }
        return PEAK_KM.getValue(p.goal)[p.level - 1] * 1000 * byDays
    }

    /** Longão no fim de semana (domingo, senão sábado); sem fim de semana, no último dia escolhido. */
    fun longDay(days: List<Int>) = days.firstOrNull { it == 7 } ?: days.firstOrNull { it == 6 } ?: days.max()

    /** Dias dos treinos fortes: os mais afastados do longão e entre si (a semana dá a volta). */
    fun qualityDays(days: List<Int>, n: Int): List<Int> {
        val long = longDay(days)
        val free = days - long
        fun gap(a: Int, b: Int) = abs(a - b).let { minOf(it, 7 - it) }
        return when (n.coerceAtMost(free.size)) {
            0 -> emptyList()
            1 -> listOf(free.maxBy { gap(it, long) })
            else -> free.flatMap { a -> free.filter { it > a }.map { a to it } }
                .maxBy { (a, b) -> minOf(gap(a, b), gap(a, long), gap(b, long)) * 10 + gap(a, b) }.toList()
        }
    }

    private fun buildWeek(p: CoachPlan, acts: List<StatActivity>, start: LocalDate, asOf: LocalDate, seq: Int): CoachWeek {
        val z = FitnessMath.zones(p.vdot)
        fun day(d: Int) = start.plusDays(d - 1L)
        fun id(d: Int) = "s$seq-$d"
        val longDay = longDay(p.days)

        p.walkStage?.let { stage ->
            val (run, walk, reps) = WALK_RUN[stage]
            return CoachWeek(seq, start.toString(), Phase.Adapt, sessions = p.days.map { d -> walkRun(id(d), day(d), run, walk, if (d == longDay) reps + 1 else reps, z) })
        }

        val f = FitnessMath.assess(acts, asOf)
        // trava de segurança: nada passa de 110% da corrida mais longa dos últimos 30 dias
        val longest = maxOf(f.longest30M, minOf(f.longest90M * 0.5, 8_000.0), 2_500.0)
        val cap = longest * SAFE_STEP
        val phase = phaseOf(p.goal, p.weekNo)
        val recovery = isRecovery(p.goal, p.weekNo)
        val raceWeek = p.weekNo == p.goal.weeks
        val vol = p.baseM * when { phase == Phase.Taper -> if (raceWeek) 0.45 else 0.58; recovery -> 0.72; else -> 1.0 }

        val nQuality = when {
            raceWeek || p.days.size <= 2 -> if (raceWeek && p.days.size > 2) 1 else 0
            recovery || p.days.size == 3 || p.level <= 2 -> 1
            else -> 2
        }
        val twoDaysQuality = p.days.size == 2 && !raceWeek && !recovery && p.weekNo % 2 == 0
        // meia e maratona: nas fases principais o longão pesa mais, senão nunca chega perto da prova
        val raceShare = if (phase == Phase.Base) 0.0 else when (p.goal) { Goal.Half -> 0.38; Goal.Marathon -> 0.44; else -> 0.0 }
        val share = maxOf(raceShare, when (p.days.size) { 2 -> 0.60; 3 -> 0.45; 4 -> 0.36; else -> 0.30 })
        val easyMid = (z.easy.first + z.easy.last) / 2.0
        val maxByTime = (if (p.goal == Goal.Marathon) 180 else 150) * 60_000 / easyMid
        val scale = when { phase == Phase.Taper -> 0.6; recovery -> 0.75; else -> 1.0 }
        val longM = roundM(maxOf(minOf(vol * share, cap * scale, p.goal.longCapM * scale, maxByTime), minOf(2_000.0, cap)))

        val sessions = ArrayList<CoachSession>()
        if (raceWeek) sessions += test(id(longDay), day(longDay), p.goal, longest, z)
        else sessions += longSession(id(longDay), day(longDay), longM, p, phase, z)

        val kinds = qualityKinds(p.goal, phase, p.weekNo, p.level)
        val qDays = qualityDays(p.days, if (twoDaysQuality) 1 else nQuality)
        qDays.forEachIndexed { i, d ->
            val light = recovery || phase == Phase.Taper
            (quality(id(d), day(d), kinds[i % kinds.size], p, light, minOf(cap, maxOf(vol * 0.4, 3_500.0)), z))?.let { sessions += it }
        }
        val rest = p.days.filter { d -> sessions.none { it.id == id(d) } }
        if (rest.isNotEmpty()) {
            val top = minOf(longM * 0.8, cap).coerceAtLeast(minOf(2_000.0, cap))
            val each = ((vol - sessions.sumOf { it.distanceM }) / rest.size).coerceIn(minOf(2_000.0, top), top)
            rest.forEach { d -> sessions += easySession(id(d), day(d), roundM(each), z.easy) }
        }
        return CoachWeek(seq, start.toString(), phase, recovery, sessions = sessions.sortedBy { it.date })
    }

    /** Arredonda para baixo: 100 m até 10 km, 500 m acima. */
    private fun roundM(m: Double): Int = (if (m < 10_000) 100 else 500).let { (m / it + 1e-6).toInt() * it }

    // ---------------------------------------------------------------- treinos

    private fun qualityKinds(goal: Goal, phase: Phase, weekNo: Int, level: Int): List<SessionType> {
        val odd = weekNo % 2 == 1
        val speed = goal == Goal.K5 || goal == Goal.Fitness
        return when (phase) {
            Phase.Adapt, Phase.Base -> if (odd) listOf(SessionType.Fartlek, SessionType.Tempo) else listOf(SessionType.Strides, SessionType.Tempo)
            Phase.Build -> if (level == 1) listOf(if (odd) SessionType.Fartlek else SessionType.Interval)
                else if (goal == Goal.Half || goal == Goal.Marathon) (if (odd) listOf(SessionType.Tempo, SessionType.Interval) else listOf(SessionType.Interval, SessionType.Tempo))
                else if (odd) listOf(SessionType.Interval, SessionType.Tempo) else listOf(if (speed) SessionType.Strides else SessionType.Tempo, SessionType.Interval)
            Phase.Specific -> when {
                speed -> if (odd) listOf(SessionType.Interval, SessionType.Strides) else listOf(SessionType.Interval, SessionType.Tempo)
                goal == Goal.K10 -> if (odd) listOf(SessionType.Interval, SessionType.Tempo) else listOf(SessionType.Tempo, SessionType.Interval)
                else -> listOf(SessionType.Tempo, if (odd) SessionType.Interval else SessionType.Fartlek)
            }
            Phase.Taper -> listOf(if (speed || goal == Goal.K10) SessionType.Interval else SessionType.Tempo)
        }
    }

    private fun easyStep(kind: StepKind, easy: IntRange, meters: Int? = null, seconds: Int? = null) =
        CoachStep(kind, meters, seconds, easy.first, easy.last)

    private fun easySession(id: String, day: LocalDate, m: Int, easy: IntRange) =
        CoachSession(id, day.toString(), SessionType.Easy, listOf(easyStep(StepKind.Easy, easy, meters = m)), m, trKey("Ritmo de conversa: se não dá para falar, vá mais devagar."))

    private fun longSession(id: String, day: LocalDate, m: Int, p: CoachPlan, phase: Phase, z: Zones): CoachSession {
        val finish = phase == Phase.Specific && p.level >= 3 && m >= 10_000 && (p.goal == Goal.Half || p.goal == Goal.Marathon)
        val hard = if (finish) roundM(m * 0.25) else 0
        val steps = buildList {
            add(easyStep(StepKind.Easy, z.easy, meters = m - hard))
            if (hard > 0) add(CoachStep(StepKind.Work, meters = hard, paceFast = z.steady.first, paceSlow = z.steady.last, rep = 1, reps = 1))
        }
        val note = if (finish) trKey("Leve no começo e firme no final, para acostumar a correr cansado.") else trKey("O objetivo é o tempo em pé, não a velocidade. Leve água.")
        return CoachSession(id, day.toString(), SessionType.Long, steps, m, note)
    }

    private fun walkRun(id: String, day: LocalDate, run: Int, walk: Int, reps: Int, z: Zones): CoachSession {
        val steps = buildList {
            add(CoachStep(StepKind.Warmup, seconds = 300))
            for (i in 1..reps) {
                add(CoachStep(StepKind.Work, seconds = run, rep = i, reps = reps))
                if (i < reps) add(CoachStep(StepKind.Recover, seconds = walk))
            }
            add(CoachStep(StepKind.Cooldown, seconds = 300))
        }
        return CoachSession(id, day.toString(), SessionType.WalkRun, steps, estimate(steps, z), trKey("Corra devagar, sem olhar o ritmo. Caminhar faz parte do treino."))
    }

    private fun test(id: String, day: LocalDate, goal: Goal, longest: Double, z: Zones): CoachSession {
        // só a distância da meta se os longões sustentam; senão, um teste mais curto
        val m = if (longest >= goal.raceM * (if (goal == Goal.Marathon) 0.6 else 0.7)) goal.raceM else listOf(10_000, 5_000, 3_000, 2_000).first { it <= maxOf(longest, 2_000.0) && it <= goal.raceM }
        val steps = buildList {
            if (m <= 10_000) add(easyStep(StepKind.Warmup, z.easy, seconds = 600))
            add(CoachStep(StepKind.Work, meters = m, rep = 1, reps = 1))
            if (m <= 10_000) add(easyStep(StepKind.Cooldown, z.easy, seconds = 300))
        }
        return CoachSession(id, day.toString(), SessionType.Test, steps, estimate(steps, z), trKey("Comece controlado e acelere na metade final. O resultado ajusta o próximo ciclo."))
    }

    /** Treino forte que cabe em [limitM]; null quando nem a versão menor cabe (vira rodagem leve). */
    private fun quality(id: String, day: LocalDate, type: SessionType, p: CoachPlan, light: Boolean, limitM: Double, z: Zones): CoachSession? {
        val l = p.level - 1
        val more = if (light) -1 else (p.weekNo - 1) / 3 // a cada 3 semanas, uma repetição a mais
        data class Set(val reps: Int, val meters: Int?, val seconds: Int?, val rest: Int, val pace: IntRange)
        val s = when (type) {
            SessionType.Strides -> Set(listOf(6, 8, 10, 8, 10)[l] + more, listOf(100, 200, 200, 400, 400)[l], null, listOf(75, 90, 90, 150, 135)[l], z.rep)
            SessionType.Interval -> Set(listOf(5, 6, 5, 5, 6)[l] + more.coerceAtMost(2), listOf(400, 400, 800, 1000, 1000)[l], null, listOf(120, 105, 135, 150, 135)[l], z.interval)
            SessionType.Tempo -> Set((if (light) 2 else listOf(2, 3, 3, 3, 4)[l]), null, listOf(5, 6, 8, 10, 10)[l] * 60 + more.coerceIn(0, 3) * 60, listOf(120, 90, 90, 75, 60)[l], z.tempo)
            else -> Set(listOf(6, 7, 8, 9, 10)[l] + more, null, listOf(45, 60, 60, 90, 120)[l], listOf(105, 120, 90, 90, 90)[l], z.interval)
        }
        val minReps = if (type == SessionType.Tempo) 1 else 3
        for (warm in listOf(600, 360)) for (reps in maxOf(s.reps, minReps) downTo minReps) {
            val steps = buildList {
                add(easyStep(StepKind.Warmup, z.easy, seconds = warm))
                for (i in 1..reps) {
                    add(CoachStep(StepKind.Work, s.meters, s.seconds, s.pace.first, s.pace.last, i, reps))
                    if (i < reps) add(CoachStep(StepKind.Recover, seconds = s.rest))
                }
                add(easyStep(StepKind.Cooldown, z.easy, seconds = 300))
            }
            val m = estimate(steps, z)
            if (m <= limitM) return CoachSession(id, day.toString(), type, steps, m, NOTES.getValue(type))
        }
        return null
    }

    private val NOTES = mapOf(
        SessionType.Strides to trKey("Rápido e solto, sem se matar. Recupere andando ou trotando."),
        SessionType.Interval to trKey("Forte e igual do primeiro ao último. Se o ritmo cair muito, encerre."),
        SessionType.Tempo to trKey("Confortavelmente difícil: dá para falar só frases curtas."),
        SessionType.Fartlek to trKey("Alterne forte e leve sem parar de se mover."),
    )

    /** Distância estimada do treino: o tempo leve conta no ritmo leve e a recuperação, andando ou trotando. */
    private fun estimate(steps: List<CoachStep>, z: Zones): Int = steps.sumOf { s ->
        val easy = (z.easy.first + z.easy.last) / 2.0
        s.meters?.toDouble() ?: (s.seconds!! / when {
            s.kind == StepKind.Recover || (s.kind != StepKind.Work && s.paceFast == null) -> 660.0
            s.paceFast != null -> (s.paceFast + s.paceSlow!!) / 2.0
            else -> easy
        } * 1000)
    }.let { (it / 100).roundToInt() * 100 }
}
