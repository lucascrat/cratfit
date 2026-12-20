package com.fitcrat.app.data

import com.fitcrat.app.i18n.tr
import kotlinx.serialization.Serializable
import java.io.IOException

@Serializable
data class ChatMessageDto(val role: String, val content: String)

@Serializable
data class ChatRequest(val messages: List<ChatMessageDto>)

@Serializable
data class ChatReply(val message: String)

class PersonalRepository(private val client: ApiClient) {
    /** Envia o histórico (o servidor injeta o perfil do usuário e a persona do personal). */
    suspend fun send(history: List<ChatMessageDto>): Result<String> = try {
        val r = client.api.personalChat(ChatRequest(history.takeLast(20)))
        val reply = r.body()?.data?.message
        if (r.isSuccessful && reply != null) Result.success(reply) else Result.failure(Exception(client.errorMessage(r)))
    } catch (_: IOException) {
        Result.failure(Exception(tr("Sem conexão com o servidor.")))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e // cancelado (ex.: novo toque): não é erro
    } catch (e: Exception) {
        Result.failure(Exception(e.message ?: tr("Erro inesperado")))
    }
}
