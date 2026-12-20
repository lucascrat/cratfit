package com.fitcrat.app.ui.auth

import com.fitcrat.app.i18n.tr
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.BuildConfig
import com.fitcrat.app.data.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val registerMode: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
)

class AuthViewModel(private val repo: AuthRepository) : ViewModel() {

    val user = repo.user

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun toggleMode() = _state.update { it.copy(registerMode = !it.registerMode, error = null) }

    fun submit(name: String, email: String, password: String) {
        if (_state.value.loading) return

        val error = validate(name, email, password, _state.value.registerMode)
        if (error != null) {
            _state.update { it.copy(error = error) }
            return
        }

        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val result = if (_state.value.registerMode) repo.register(name, email, password)
            else repo.login(email, password)
            _state.update { it.copy(loading = false, error = result.exceptionOrNull()?.message) }
        }
    }

    val googleEnabled: Boolean get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    /** Login com Google. [activityContext] deve ser a Activity (só é usado durante a chamada). */
    fun googleSignIn(activityContext: Context) {
        if (_state.value.loading) return
        if (!googleEnabled) {
            _state.update { it.copy(error = tr("Login com Google não configurado neste build.")) }
            return
        }
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = GoogleSignIn.requestIdToken(activityContext, BuildConfig.GOOGLE_WEB_CLIENT_ID)) {
                is GoogleResult.Token ->
                    _state.update { it.copy(loading = false, error = repo.loginWithGoogle(r.idToken).exceptionOrNull()?.message) }
                GoogleResult.Cancelled -> _state.update { it.copy(loading = false) }
                is GoogleResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun logout() = repo.logout()

    private fun validate(name: String, email: String, password: String, register: Boolean): String? = when {
        !android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> tr("Informe um e-mail válido.")
        register && name.isBlank() -> tr("Informe seu nome.")
        register && password.length < 8 -> tr("A senha deve ter pelo menos 8 caracteres.")
        password.isEmpty() -> tr("Informe a senha.")
        else -> null
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                AuthViewModel(app.container.auth)
            }
        }
    }
}
