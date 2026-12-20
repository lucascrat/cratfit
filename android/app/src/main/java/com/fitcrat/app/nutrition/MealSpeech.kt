package com.fitcrat.app.nutrition

import com.fitcrat.app.i18n.tr

/** Frases naturais que o mascote fala sobre o prato. */
object MealSpeech {
    fun summary(items: List<Pair<String, Int>>): String {
        if (items.isEmpty()) return tr("Hmm, não consegui reconhecer os alimentos. Tenta uma foto mais de perto?")
        val names = items.map { it.first.trim().lowercase() }.filter { it.isNotEmpty() }
        val total = items.sumOf { it.second }
        val list = when (names.size) {
            0 -> tr("seu prato")
            1 -> names[0]
            2 -> tr("{0} e {1}", names[0], names[1])
            3 -> tr("{0}, {1} e {2}", names[0], names[1], names[2])
            else -> tr("{0}, {1}, {2} e mais {3} {4}", names[0], names[1], names[2], names.size - 3, if (names.size - 3 == 1) tr("item") else tr("itens"))
        }
        val kcal = when {
            total < 20 -> tr("quase nada de calorias")
            else -> tr("cerca de {0} calorias", roundNice(total))
        }
        return tr("Prontinho! Encontrei {0}. Dá {1}. Confere as porções e é só adicionar.", list, kcal)
    }

    /** 623 → 620; 1287 → 1290: número redondo soa mais natural falado. */
    fun roundNice(kcal: Int): Int = if (kcal < 100) kcal else ((kcal + 5) / 10) * 10
}
