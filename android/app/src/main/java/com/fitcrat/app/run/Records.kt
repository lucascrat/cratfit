package com.fitcrat.app.run

import com.fitcrat.app.i18n.trKey

import com.fitcrat.app.i18n.tr
import kotlinx.serialization.Serializable

/** Distâncias dos "melhores esforços" (como no Strava). Os nomes são as chaves usadas na API (best_efforts). */
enum class Effort(val meters: Double, private val labelPt: String, private val shortPt: String) {
    M400(400.0, "400 m", "400 m"),
    K1(1000.0, "1 km", "1 km"),
    Mile(1609.344, trKey("1 milha"), trKey("milha")),
    K5(5000.0, "5 km", "5 km"),
    K10(10_000.0, "10 km", "10 km"),
    Half(21_097.5, trKey("Meia maratona"), trKey("meia")),
    Marathon(42_195.0, trKey("Maratona"), trKey("maratona")),
    ;

    val label get() = tr(labelPt)
    val short get() = tr(shortPt)

    companion object {
        fun byKey(key: String): Effort? = entries.firstOrNull { it.name == key }
    }
}

/** Recordes de um tipo de atividade (corrida, caminhada, ciclismo). Tempos em segundos. */
@Serializable
data class TypeRecords(
    val efforts: Map<String, Int> = emptyMap(), // Effort.name -> segundos
    val longestM: Double = 0.0,
    val longestSec: Long = 0,
    val mostElevationM: Double = 0.0,
    val fastestPaceSecPerKm: Int? = null, // ritmo médio da atividade inteira (>= 1 km)
)

/** Um recorde quebrado nesta atividade, para mostrar na revisão. */
data class NewRecord(val label: String, val value: String)

/** Resumo de uma atividade, usado para comparar com os recordes. */
data class ActivitySummary(
    val type: String,
    val distanceM: Double,
    val elapsedSec: Long,
    val elevationM: Double,
    val efforts: Map<Effort, Int> = emptyMap(),
)

object RecordsMath {

    /** Esforços só fazem sentido em corrida e caminhada (no ciclismo as distâncias são outras). */
    fun effortsFor(type: String) = if (type == "cycling") emptyList() else Effort.entries.toList()

    fun summarize(s: RunState): ActivitySummary = ActivitySummary(
        type = s.type,
        distanceM = s.distanceM,
        elapsedSec = s.elapsedSec,
        elevationM = s.elevationGainM,
        efforts = effortsFor(s.type).mapNotNull { e -> RunMath.bestEffortSec(s.route, e.meters)?.let { e to it } }.toMap(),
    )

    /** Junta a atividade aos recordes; devolve os recordes novos e o que foi quebrado. */
    fun merge(old: TypeRecords, a: ActivitySummary): Pair<TypeRecords, List<NewRecord>> {
        val broken = ArrayList<NewRecord>()
        val efforts = old.efforts.toMutableMap()
        for ((e, sec) in a.efforts) {
            val prev = efforts[e.name]
            if (prev == null || sec < prev) {
                efforts[e.name] = sec
                broken += NewRecord(tr("Melhor {0}", e.label), RunMath.formatDuration(sec.toLong()))
            }
        }
        var longestM = old.longestM
        if (a.distanceM > old.longestM && a.distanceM >= 100) {
            longestM = a.distanceM
            broken += NewRecord(tr("Maior distância"), "%.2f km".format(com.fitcrat.app.i18n.I18n.locale, a.distanceM / 1000))
        }
        var longestSec = old.longestSec
        if (a.elapsedSec > old.longestSec && a.elapsedSec >= 60) {
            longestSec = a.elapsedSec
            broken += NewRecord(tr("Maior duração"), RunMath.formatDuration(a.elapsedSec))
        }
        var elev = old.mostElevationM
        if (a.elevationM > old.mostElevationM && a.elevationM >= 10) {
            elev = a.elevationM
            broken += NewRecord(tr("Maior subida"), "%.0f m".format(a.elevationM))
        }
        var fastest = old.fastestPaceSecPerKm
        val pace = RunMath.averagePace(a.elapsedSec, a.distanceM)
        if (a.distanceM >= 1000 && pace != null && (fastest == null || pace < fastest)) {
            fastest = pace
            broken += NewRecord(tr("Ritmo médio mais rápido"), "${RunMath.formatPace(pace)} /km")
        }
        // A primeira atividade de um tipo "quebra" tudo; só vale comemorar a partir da segunda.
        val firstEver = old == TypeRecords()
        return TypeRecords(efforts, longestM, longestSec, elev, fastest) to (if (firstEver) emptyList() else broken)
    }
}
