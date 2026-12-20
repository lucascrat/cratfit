package com.fitcrat.app.data

import com.fitcrat.app.i18n.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

class AuthRepository(private val client: ApiClient, private val tokens: TokenStore) {

    private val _user = MutableStateFlow(
        if (tokens.accessToken != null || tokens.refreshToken != null) tokens.loadUser() else null
    )
    /** Usuário logado (null = deslogado). Restaurado do armazenamento no start do app. */
    val user: StateFlow<User?> = _user.asStateFlow()

    suspend fun login(email: String, password: String): Result<User> =
        authCall { client.api.login(LoginRequest(email.trim().lowercase(), password)) }

    suspend fun register(name: String, email: String, password: String): Result<User> =
        authCall { client.api.register(RegisterRequest(email.trim().lowercase(), password, name.trim().ifEmpty { null })) }

    suspend fun loginWithGoogle(idToken: String): Result<User> =
        authCall { client.api.google(GoogleRequest(idToken)) }

    /** Marca o cadastro de perfil como concluído (PUT /users/me) e atualiza o usuário local. */
    suspend fun completeOnboarding(): Result<Unit> = try {
        val resp = client.api.updateMe(UpdateMeRequest(onboarding_completed = true))
        val updated = resp.body()?.data
        if (resp.isSuccessful && updated != null) {
            tokens.saveUser(updated)
            _user.value = updated
            Result.success(Unit)
        } else Result.failure(Exception(client.errorMessage(resp)))
    } catch (_: IOException) {
        Result.failure(Exception(tr("Sem conexão com o servidor.")))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e // cancelado (ex.: novo toque): não é erro
    } catch (e: Exception) {
        Result.failure(Exception(e.message ?: tr("Erro inesperado")))
    }

    /** Atualiza o usuário guardado (ex.: nova foto de perfil). */
    fun updateUser(u: User) {
        tokens.saveUser(u)
        _user.value = u
    }

    fun logout() {
        tokens.clear()
        _user.value = null
    }

    private suspend fun authCall(
        block: suspend () -> retrofit2.Response<Envelope<AuthData>>,
    ): Result<User> = try {
        val resp = block()
        val data = resp.body()?.data
        if (resp.isSuccessful && data != null) {
            tokens.saveTokens(data.session.access_token, data.session.refresh_token)
            tokens.saveUser(data.user)
            _user.value = data.user
            Result.success(data.user)
        } else {
            Result.failure(Exception(client.errorMessage(resp)))
        }
    } catch (_: IOException) {
        Result.failure(Exception(tr("Sem conexão com o servidor. Verifique sua internet.")))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e // cancelado (ex.: novo toque): não é erro
    } catch (e: Exception) {
        Result.failure(Exception(e.message ?: tr("Erro inesperado")))
    }
}
