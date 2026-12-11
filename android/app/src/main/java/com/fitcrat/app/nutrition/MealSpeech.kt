package com.fitcrat.app.nutrition

/** Frases naturais que o mascote fala sobre o prato. */
object MealSpeech {
    fun summary(items: List<Pair<String, Int>>): String {
        if (items.isEmpty()) return "Hmm, não consegui reconhecer os alimentos. Tenta uma foto mais de perto?"
        val names = items.map { it.first.trim().lowercase() }.filter { it.isNotEmpty() }
        val total = items.sumOf { it.second }
        val list = when (names.size) {
            0 -> "seu prato"
            1 -> names[0]
            2 -> "${names[0]} e ${names[1]}"
            3 -> "${names[0]}, ${names[1]} e ${names[2]}"
            else -> "${names[0]}, ${names[1]}, ${names[2]} e mais ${names.size - 3} ${if (names.size - 3 == 1) "item" else "itens"}"
        }
        val kcal = when {
            total < 20 -> "quase nada de calorias"
            else -> "cerca de ${roundNice(total)} calorias"
        }
        return "Prontinho! Encontrei $list. Dá $kcal. Confere as porções e é só adicionar."
    }

    /** 623 → 620; 1287 → 1290: número redondo soa mais natural falado. */
    fun roundNice(kcal: Int): Int = if (kcal < 100) kcal else ((kcal + 5) / 10) * 10
}
