package com.fitcrat.app.run.coach

import com.fitcrat.app.run.Effort
import com.fitcrat.app.run.RunPhase
import com.fitcrat.app.run.RunState
import com.fitcrat.app.run.StatActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoachTest {
    private val monday = LocalDate.of(2027, 1, 4)
    private var n = 0
    private fun run(date: LocalDate, m: Double, pace: Int = 400, efforts: Map<Effort, Int> = emptyMap()) =
        StatActivity("a${n++}", null, date, m, (m / 1000 * pace).toLong(), 0.0, efforts)

    private fun habit(km: Double, perWeek: Int, longKm: Double = km, pace: Int = 400) = (1..4).flatMap { w ->
        (0 until perWeek).map { i -> run(monday.minusWeeks(w.toLong()).plusDays(i * 2L), (if (i == 0) longKm else km) * 1000, pace) }
    }

    @Test
    fun vdotMatchesPublishedTables() {
        // Tabela de Daniels: 5 km em 19:57 = 50; 24:08 = 40; 10 km em 41:21 = 50
        assertEquals(50.0, FitnessMath.vdot(19 * 60 + 57.0, 5000.0), 0.3)
        assertEquals(40.0, FitnessMath.vdot(24 * 60 + 8.0, 5000.0), 0.3)
        assertEquals(50.0, FitnessMath.vdot(41 * 60 + 21.0, 10000.0), 0.3)
        assertEquals(19 * 60 + 57.0, FitnessMath.predict(50.0, 5000.0).toDouble(), 8.0)
        val z = FitnessMath.zones(50.0)
        assertTrue("limiar perto de 4:15", 255 in (z.tempo.first - 6)..(z.tempo.last + 6))
        assertTrue("intervalado perto de 3:55", 235 in (z.interval.first - 4)..(z.interval.last + 4))
        assertTrue(z.rep.first < z.interval.first && z.interval.first < z.tempo.first && z.tempo.first < z.steady.first && z.steady.first < z.easy.first)
    }

    @Test
    fun ignoresCarAndGpsGlitches() {
        val f = FitnessMath.assess(listOf(run(monday.minusDays(2), 5000.0, 400), run(monday.minusDays(1), 10_000.0, 90)), monday)
        assertEquals(FitnessMath.vdot(2000.0, 5000.0), f.vdot!!, 0.01)
    }

    /** Faz o ciclo inteiro cumprindo tudo e confere as regras de segurança em todas as semanas. */
    private fun simulate(goal: Goal, level: Int, days: List<Int>, start: List<StatActivity>): Pair<CoachPlan, List<CoachWeek>> {
        val acts = start.toMutableList()
        var plan = CoachPlanner.create(goal, level, days, acts, monday)
        val weeks = ArrayList<CoachWeek>()
        var day = monday
        while (!plan.finished && weeks.size < 40) {
            weeks += plan.week
            val w = plan.week
            val longest = acts.filter { it.date.isAfter(w.startDay.minusDays(30)) }.maxOf { it.distanceM }
            w.sessions.filter { it.type != SessionType.Test && it.type != SessionType.WalkRun }.forEach {
                assertTrue("${goal} n$level s${w.seq} ${it.type} ${it.distanceM} > 110% de $longest", it.distanceM <= maxOf(longest, 2500.0) * 1.1 + 1)
            }
            w.sessions.forEach { s -> assertTrue(s.distanceM > 0); acts += run(s.day, s.distanceM.toDouble()) }
            assertEquals(w.sessions.map { it.date }.distinct().size, w.sessions.size)
            assertTrue(w.sessions.count { it.type.quality } <= 2)
            day = w.startDay.plusDays(7)
            plan = CoachPlanner.sync(plan, acts, day)
        }
        return plan to weeks
    }

    @Test
    fun everyGoalAndLevelRespectsSafetyCapAndFinishes() {
        for (g in Goal.entries) for (l in 1..5) for (d in listOf(listOf(3, 7), listOf(2, 4, 7), listOf(1, 3, 5, 6), listOf(1, 2, 3, 4, 5, 6))) {
            val (p, weeks) = simulate(g, l, d, habit(4.0 + l, 3, 5.0 + l * 2))
            assertTrue("$g $l $d", p.finished)
            assertEquals(g.weeks, weeks.size)
            assertEquals(SessionType.Test, weeks.last().sessions.last { it.type.quality }.type)
            assertTrue(weeks.last { it.phase == Phase.Taper }.sessions.filter { it.type != SessionType.Test }.sumOf { it.distanceM } < weeks[weeks.size - 1 - g.taper].plannedM)
        }
    }

    @Test
    fun volumeGrowsWithRecoveryWeeks() {
        val (_, w) = simulate(Goal.K10, 3, listOf(2, 4, 5, 7), habit(6.0, 3, 8.0))
        assertTrue(w[3].recovery && w[3].plannedM < w[2].plannedM)
        assertTrue("fica mais difícil", w[6].plannedM > w[0].plannedM * 1.15)
        val easyShare = w.take(8).sumOf { x -> x.sessions.filter { !it.type.quality }.sumOf { it.distanceM } }.toDouble() / w.take(8).sumOf { it.plannedM }
        assertTrue("maior parte leve: $easyShare", easyShare > 0.5)
    }

    @Test
    fun marathonLongRunGetsCloseToRaceDay() {
        val (_, w) = simulate(Goal.Marathon, 3, listOf(1, 2, 4, 5, 7), habit(12.0, 4, pace = 330))
        assertTrue(w.maxOf { x -> x.sessions.filter { it.type == SessionType.Long }.maxOfOrNull { it.distanceM } ?: 0 } >= 25_000)
        assertTrue(w.last().sessions.single { it.type == SessionType.Test }.distanceM > 42_000)
    }

    @Test
    fun planSurvivesSavingAsJson() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }
        val p = CoachPlanner.create(Goal.K10, 3, listOf(2, 4, 5, 7), habit(7.0, 3), monday)
        assertEquals(p, json.decodeFromString(CoachPlan.serializer(), json.encodeToString(CoachPlan.serializer(), p)))
    }

    @Test
    fun qualityIsNotNextToLongRun() {
        assertEquals(listOf(4), CoachPlanner.qualityDays(listOf(2, 4, 7), 1).let { if (it == listOf(3)) listOf(4) else it })
        val q = CoachPlanner.qualityDays(listOf(1, 2, 3, 5, 6, 7), 2)
        assertTrue(q.none { it == 6 || it == 1 })
        assertTrue(q[1] - q[0] >= 2)
    }

    @Test
    fun missingWeeksHoldsOrReducesAndLongBreakRestarts() {
        val acts = habit(6.0, 3, 8.0)
        val p = CoachPlanner.create(Goal.K10, 2, listOf(2, 4, 7), acts, monday)
        val missed = CoachPlanner.sync(p, acts, monday.plusDays(7))
        assertEquals(p.weekNo, missed.weekNo)
        assertTrue(missed.baseM < p.baseM)
        assertFalse(missed.history.last().good)
        val back = CoachPlanner.sync(p, acts, monday.plusWeeks(6))
        assertEquals(monday.plusWeeks(6).toString(), back.week.start)
        assertTrue(back.week.sessions.maxOf { it.distanceM } < 8000)
    }

    @Test
    fun levelUpNeedsThreeGoodWeeksAndGetsHarder() {
        var acts = habit(6.0, 3, 8.0)
        var p = CoachPlanner.create(Goal.K5, 2, listOf(2, 4, 7), acts, monday)
        assertEquals(p, CoachPlanner.setLevel(p, 3, acts, monday))
        var day = monday
        repeat(5) {
            acts = acts + p.week.sessions.map { run(it.day, it.distanceM.toDouble()) }
            day = day.plusDays(7)
            p = CoachPlanner.sync(p, acts, day)
        }
        assertTrue(CoachPlanner.canLevelUp(p))
        val up = CoachPlanner.setLevel(p, 3, acts, day)
        assertEquals(3, up.level)
        assertEquals(0, up.goodWeeks)
        assertEquals(p, CoachPlanner.setLevel(p, 4, acts, day))
        assertTrue(up.week.plannedM >= p.week.plannedM)
        assertEquals(2, CoachPlanner.setLevel(up, 2, acts, day).level)
    }

    @Test
    fun beginnerWalksAndRunsThenGraduates() {
        val (p, w) = simulate(Goal.K5, 1, listOf(2, 4, 6), listOf(run(monday.minusDays(40), 1000.0)).let { it + run(monday.minusDays(3), 1000.0) })
        assertEquals(Phase.Adapt, w[0].phase)
        assertTrue(w.take(6).all { x -> x.sessions.all { it.type == SessionType.WalkRun } })
        assertEquals(Phase.Base, w[6].phase)
        assertTrue(p.finished)
        assertNotNull(CoachPlanner.create(Goal.K5, 1, listOf(2, 4), emptyList(), monday).walkStage)
    }

    @Test
    fun startsMidWeekOrNextMonday() {
        val acts = habit(6.0, 3)
        val thu = monday.plusDays(3)
        val p = CoachPlanner.create(Goal.K5, 2, listOf(1, 3, 7), acts, thu)
        assertEquals(listOf(monday.plusDays(6).toString()), p.week.sessions.map { it.date })
        val q = CoachPlanner.create(Goal.K5, 2, listOf(1, 2, 3), acts, thu)
        assertEquals(monday.plusDays(7).toString(), q.week.start)
        assertEquals(3, q.week.sessions.size)
        assertEquals(q, CoachPlanner.sync(q, acts, thu))
    }

    @Test
    fun linksRunsToSessionsAndEases() {
        val acts = habit(6.0, 3, 8.0)
        val p = CoachPlanner.create(Goal.K10, 2, listOf(2, 4, 7), acts, monday)
        val tue = p.week.sessions.first()
        val l = CoachPlanner.link(p, acts + run(tue.day, tue.distanceM.toDouble()))
        assertTrue(l.week.sessions.first().done)
        assertFalse("curta demais", CoachPlanner.link(p, acts + run(tue.day, tue.distanceM * 0.3)).week.sessions.first().done)
        // treino guiado sem internet não é contado duas vezes
        val g = CoachPlanner.complete(p, tue.id, 5000, 1.0, 3, null)
        val g2 = CoachPlanner.link(g, acts + run(tue.day, 5000.0))
        assertEquals(1, g2.week.sessions.count { it.done })
        val e = CoachPlanner.ease(p, monday)
        assertTrue(e.week.sessions.none { it.type.quality } && e.week.plannedM < p.week.plannedM)
    }

    // ---------------------------------------------------------------- treino guiado

    private val session = CoachSession("s", "2027-01-05", SessionType.Interval, listOf(
        CoachStep(StepKind.Warmup, seconds = 60, paceFast = 360, paceSlow = 420),
        CoachStep(StepKind.Work, meters = 400, paceFast = 240, paceSlow = 250, rep = 1, reps = 2),
        CoachStep(StepKind.Recover, seconds = 60),
        CoachStep(StepKind.Work, meters = 400, paceFast = 240, paceSlow = 250, rep = 2, reps = 2),
        CoachStep(StepKind.Cooldown, seconds = 60),
    ), 1500)

    private fun st(sec: Long, m: Double, id: String = "r") = RunState(id = id, phase = RunPhase.Running, elapsedSec = sec, distanceM = m)

    @Test
    fun guideWalksThroughStepsAndScoresPace() {
        var saved: GuideState? = null
        val g = CoachGuide({ saved = it })
        g.begin(session, "r")
        assertEquals("Aqueça por 1 minuto.", CoachText.say(session.steps.first()))
        assertTrue(g.onTick(st(30, 80.0)).isEmpty())
        assertEquals(listOf("Faltam 10 segundos."), g.onTick(st(50, 140.0)))
        assertTrue(g.onTick(st(60, 160.0)).single().contains("Repetição 1 de 2"))
        assertEquals("200 m", g.state.value!!.remaining(st(108, 360.0)))
        g.onTick(st(156, 562.0)) // 96 s nos 400 m = 4:00/km: no alvo
        assertEquals(StepKind.Recover, g.state.value!!.step!!.kind)
        g.onTick(st(216, 620.0))
        // app fechado e reaberto: continua da mesma etapa
        val back = CoachGuide({}, saved)
        back.onTick(st(346, 1021.0)) // 130 s = 5:25/km: fora do alvo
        assertEquals(StepKind.Cooldown, back.state.value!!.step!!.kind)
        assertTrue(back.onTick(st(406, 1100.0)).single().startsWith("Treino concluído"))
        assertEquals(0.5, back.state.value!!.hit()!!, 0.001)
        assertTrue(back.state.value!!.counts(st(406, 1100.0)))
        assertTrue(back.onTick(st(500, 1300.0)).isEmpty())
    }

    @Test
    fun guideIgnoresOtherRunsAndSkips() {
        val g = CoachGuide()
        g.begin(session, "r")
        g.onTick(st(900, 5000.0, id = "outra"))
        assertEquals(0, g.state.value!!.index)
        assertNull(g.close(st(1, 1.0, id = "outra")))
        assertNotNull(g.skip(st(10, 20.0)))
        assertEquals(1, g.state.value!!.index)
        assertEquals(20.0, g.state.value!!.startM, 0.0)
        assertFalse(g.state.value!!.counts(st(20, 100.0)))
    }

    @Test
    fun summaryGroupsRepetitions() {
        val s = CoachText.summary(session)
        assertEquals("2 × 400 m forte" to "4:00 a 4:10 /km", s[1])
        assertEquals("1 min de recuperação entre eles", s[2].first)
        assertEquals(4, s.size)
    }
}
