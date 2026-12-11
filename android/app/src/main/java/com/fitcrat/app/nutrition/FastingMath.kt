package com.fitcrat.app.nutrition

import kotlinx.serialization.Serializable

data class FastingPlan(val id: String, val title: String, val desc: String, val fastingHours: Int, val eatingHours: Int)

data class FastingStage(val startH: Int, val endH: Int, val title: String, val desc: String, val bullets: List<String>)

@Serializable
data class FastingEntry(val startedAt: Long, val endedAt: Long, val planId: String, val completed: Boolean)

/** Regras portadas de fastingStore.ts e das telas de jejum do app web. */
object FastingMath {
    const val DEFAULT_PLAN = "16:8"

    val PLANS = listOf(
        FastingPlan("12:12", "Iniciante (12:12)", "Ideal para começar. Janela de alimentação normal.", 12, 12),
        FastingPlan("14:10", "Leve (14:10)", "Um pouco mais desafiador, ótimo para perder peso gradual.", 14, 10),
        FastingPlan("16:8", "Clássico (16:8)", "O método mais popular. Pule o café da manhã ou o jantar.", 16, 8),
        FastingPlan("18:6", "Intermediário (18:6)", "Para quem já está acostumado. Potencializa a queima de gordura.", 18, 6),
        FastingPlan("20:4", "Guerreiro (20:4)", "Jejum prolongado. Janela curta para refeições densas.", 20, 4),
        FastingPlan("23:1", "OMAD (23:1)", "Uma refeição ao dia. Extremo, para usuários avançados.", 23, 1),
    )

    val STAGES = listOf(
        FastingStage(0, 4, "Digestão ativa", "Seu corpo está digerindo a última refeição. A insulina está alta e você usa a glicose do alimento como energia.", listOf("Insulina alta", "Glicose como energia", "Não é jejum ainda")),
        FastingStage(4, 8, "Queda da insulina", "A insulina começa a cair e o corpo passa a usar o glicogênio armazenado no fígado.", listOf("Insulina cai", "Uso de glicogênio", "Fome inicial")),
        FastingStage(8, 12, "Início do jejum real", "O glicogênio do fígado está acabando. O corpo começa, timidamente, a usar gordura.", listOf("Fim do glicogênio", "Aumento do glucagon", "Início da queima de gordura")),
        FastingStage(12, 18, "Queima de gordura", "O corpo entra no modo de queima de gordura e começa a produzir corpos cetônicos. O GH aumenta.", listOf("Queima de gordura ativa", "Produção de cetonas", "GH aumenta")),
        FastingStage(18, 24, "Autofagia começa", "Reciclagem celular: o corpo começa a limpar células velhas e danificadas. A insulina está muito baixa.", listOf("Autofagia", "Cetose iniciando", "Modo economia")),
        FastingStage(24, 36, "Cetose profunda", "A queima de gordura está acelerada e a autofagia aumenta. A fome costuma diminuir.", listOf("Cetose eficiente", "Fome diminui", "Alta queima de gordura")),
        FastingStage(36, 48, "Pico de autofagia", "A limpeza celular é significativa. O corpo usa gordura como combustível principal.", listOf("Autofagia máxima", "Queima acelerada", "Cuidado com eletrólitos")),
        FastingStage(48, 72, "Estado avançado", "Níveis altos de corpos cetônicos. Exige cuidado extremo.", listOf("Hormônio do crescimento alto", "Proteção de massa magra", "Metabolismo mais lento")),
    )

    fun plan(id: String?): FastingPlan = PLANS.firstOrNull { it.id == id } ?: PLANS.first { it.id == DEFAULT_PLAN }

    fun goalMillis(planId: String): Long = plan(planId).fastingHours * 3_600_000L

    fun endOf(startedAt: Long, planId: String): Long = startedAt + goalMillis(planId)

    /** Etapa pelo tempo decorrido; depois de 72 h continua na última. */
    fun stageFor(elapsedMillis: Long): FastingStage {
        val h = elapsedMillis / 3_600_000.0
        return STAGES.firstOrNull { h >= it.startH && h < it.endH } ?: STAGES.last()
    }

    fun progress(elapsedMillis: Long, planId: String): Float =
        (elapsedMillis.toFloat() / goalMillis(planId)).coerceIn(0f, 1f)

    fun isComplete(startedAt: Long, endedAt: Long, planId: String) = endedAt - startedAt >= goalMillis(planId)

    fun clock(millis: Long): String {
        val s = (millis / 1000).coerceAtLeast(0)
        return "%02d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60)
    }

    /** "16h 30min" */
    fun duration(millis: Long): String {
        val m = (millis / 60_000).coerceAtLeast(0)
        return if (m / 60 == 0L) "${m}min" else "${m / 60}h ${"%02d".format(m % 60)}min"
    }
}
