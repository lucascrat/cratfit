package com.fitcrat.app.data

import com.fitcrat.app.run.RoutePoint
import com.fitcrat.app.run.RunSnapshot
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Cópia em disco da atividade em andamento, para recuperá-la se o Android fechar o app ou a bateria
 * acabar. Os pontos do GPS só são acrescentados ao arquivo (uma linha cada); os números ficam num
 * arquivo pequeno, trocado de uma vez.
 */
class RunCheckpointStore(private val dir: File, private val json: Json) {
    private val stateFile = File(dir, "run_state.json")
    private val pointsFile = File(dir, "run_points.jsonl")
    private var writtenId: String? = null
    private var writtenPoints = 0

    @Synchronized
    fun save(s: RunSnapshot, route: List<RoutePoint>) {
        dir.mkdirs()
        if (s.id != writtenId || route.size < writtenPoints) {
            pointsFile.writeText("")
            writtenId = s.id
            writtenPoints = 0
        }
        if (route.size > writtenPoints) {
            val text = buildString {
                for (i in writtenPoints until route.size) append(json.encodeToString(RoutePoint.serializer(), route[i])).append('\n')
            }
            pointsFile.appendText(text)
            writtenPoints = route.size
        }
        val tmp = File(dir, "run_state.tmp")
        tmp.writeText(json.encodeToString(RunSnapshot.serializer(), s.copy(points = route.size)))
        if (!tmp.renameTo(stateFile)) { stateFile.delete(); tmp.renameTo(stateFile) }
    }

    /** Atividade interrompida, ou null. Uma última linha cortada ao meio é ignorada. */
    @Synchronized
    fun load(): Pair<RunSnapshot, List<RoutePoint>>? {
        if (!stateFile.exists()) return null
        val s = runCatching { json.decodeFromString(RunSnapshot.serializer(), stateFile.readText()) }.getOrNull() ?: return null
        val route = if (!pointsFile.exists()) emptyList() else pointsFile.useLines { lines ->
            lines.take(s.points).mapNotNull { runCatching { json.decodeFromString(RoutePoint.serializer(), it) }.getOrNull() }.toList()
        }
        writtenId = null // a próxima gravação refaz o arquivo de pontos do zero
        return s to route
    }

    @Synchronized
    fun clear() {
        stateFile.delete()
        pointsFile.delete()
        writtenId = null
        writtenPoints = 0
    }
}
