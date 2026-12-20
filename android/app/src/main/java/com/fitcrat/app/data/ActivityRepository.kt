package com.fitcrat.app.data

import com.fitcrat.app.i18n.tr
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/** Fila de atividades que não puderam ser enviadas (sem internet). Fica em arquivo privado do app. */
class PendingActivityStore(context: Context, private val json: Json) {
    private val file = File(context.filesDir, "pending_activities.json")
    private val serializer = ListSerializer(CreateActivityRequest.serializer())
    private val _count = MutableStateFlow(0)
    val count: StateFlow<Int> = _count.asStateFlow()

    init { _count.value = all().size }

    @Synchronized
    fun all(): List<CreateActivityRequest> =
        if (!file.exists()) emptyList()
        else runCatching { json.decodeFromString(serializer, file.readText()) }.getOrDefault(emptyList())

    @Synchronized
    fun add(item: CreateActivityRequest) = write(all() + item)

    @Synchronized
    fun remove(item: CreateActivityRequest) = write(all().filterNot { it == item })

    private fun write(list: List<CreateActivityRequest>) {
        // grava ao lado e troca de uma vez: fechar o app no meio não estraga a fila
        val tmp = File(file.path + ".tmp")
        tmp.writeText(json.encodeToString(serializer, list))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        _count.value = list.size
    }
}

sealed interface SaveResult {
    /** Enviada ao servidor (id da atividade criada, para postar no feed). */
    data class Sent(val id: String? = null) : SaveResult
    /** Sem conexão: guardada no aparelho e enviada depois. */
    data object Queued : SaveResult
    data class Failed(val message: String) : SaveResult
}

class ActivityRepository(private val client: ApiClient, val pending: PendingActivityStore) {

    suspend fun save(request: CreateActivityRequest): SaveResult {
        val req = request.copy(
            performed_at = request.performed_at ?: java.time.Instant.now().toString(),
            client_id = request.client_id ?: java.util.UUID.randomUUID().toString(),
        )
        return send(req)
    }

    private suspend fun send(req: CreateActivityRequest): SaveResult = try {
        val resp = client.api.createActivity(req)
        if (resp.isSuccessful) SaveResult.Sent(resp.body()?.data?.id) else SaveResult.Failed(client.errorMessage(resp))
    } catch (_: IOException) {
        pending.add(req)
        SaveResult.Queued
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e // cancelado (ex.: novo toque): não é erro
    } catch (e: Exception) {
        SaveResult.Failed(e.message ?: tr("Erro inesperado"))
    }

    /** Reenvia as pendentes. Para no primeiro erro de rede; descarta as que o servidor recusa de vez (4xx). */
    suspend fun syncPending(): Int = syncLock.withLock { sendPending() }

    private val syncLock = Mutex() // um envio da fila por vez

    private suspend fun sendPending(): Int {
        var sent = 0
        for (item in pending.all()) {
            try {
                val resp = client.api.createActivity(stamped(item))
                if (resp.isSuccessful || resp.code() in 400..499 && resp.code() != 401 && resp.code() != 429) {
                    pending.remove(item)
                    if (resp.isSuccessful) sent++
                } else return sent
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                return sent // sem rede ou resposta estranha: tenta de novo depois
            }
        }
        return sent
    }

    /** Pendentes gravadas por versões antigas não têm data nem identificador: usa o último ponto do GPS. */
    private fun stamped(item: CreateActivityRequest) = item.copy(
        performed_at = item.performed_at ?: item.route_data.lastOrNull()?.let { java.time.Instant.ofEpochMilli(it.timestamp).toString() },
        client_id = item.client_id ?: java.util.UUID.nameUUIDFromBytes(item.toString().toByteArray()).toString(),
    )

    suspend fun recent(limit: Int = 20): Result<List<ActivityDto>> = try {
        val resp = client.api.myActivities(limit)
        val list = resp.body()?.data
        if (resp.isSuccessful && list != null) Result.success(list)
        else Result.failure(Exception(client.errorMessage(resp)))
    } catch (_: IOException) {
        Result.failure(Exception(tr("Sem conexão")))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e // cancelado (ex.: novo toque): não é erro
    } catch (e: Exception) {
        Result.failure(Exception(e.message ?: tr("Erro inesperado")))
    }

    private suspend fun <T> call(block: suspend () -> retrofit2.Response<Envelope<T>>): Result<T> = try {
        val resp = block()
        val data = resp.body()?.data
        if (resp.isSuccessful && data != null) Result.success(data)
        else Result.failure(Exception(client.errorMessage(resp)))
    } catch (_: IOException) {
        Result.failure(Exception(tr("Sem conexão")))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e // cancelado (ex.: novo toque): não é erro
    } catch (e: Exception) {
        Result.failure(Exception(e.message ?: tr("Erro inesperado")))
    }

    suspend fun detail(id: String): Result<ActivityDetailDto> = call { client.api.activityDetail(id) }

    /** Análise do Crati (gera na primeira vez; refresh = gerar de novo). */
    suspend fun analysis(id: String, refresh: Boolean = false): Result<String> =
        call { client.api.activityAnalysis(id, if (refresh) 1 else null) }.map { it.analysis }

    /** Histórico enxuto de um tipo (corrida, caminhada, ciclismo) para a tela de Progresso. */
    suspend fun stats(type: String): Result<List<com.fitcrat.app.run.StatActivity>> = try {
        val resp = client.api.activityStats(type)
        val list = resp.body()?.data
        if (resp.isSuccessful && list != null) Result.success(list.mapNotNull { it.toStat() })
        else Result.failure(Exception(client.errorMessage(resp)))
    } catch (_: IOException) {
        Result.failure(Exception(tr("Sem conexão")))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e // cancelado (ex.: novo toque): não é erro
    } catch (e: Exception) {
        Result.failure(Exception(e.message ?: tr("Erro inesperado")))
    }
}
