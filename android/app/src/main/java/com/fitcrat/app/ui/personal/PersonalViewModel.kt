package com.fitcrat.app.ui.personal

import com.fitcrat.app.i18n.tr
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.data.ChatMessageDto
import com.fitcrat.app.data.PersonalRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatUi(
    val messages: List<ChatMessageDto> = emptyList(),
    val sending: Boolean = false,
    val error: String? = null,
)

class PersonalViewModel(private val repo: PersonalRepository) : ViewModel() {

    private val _ui = MutableStateFlow(ChatUi())
    val ui: StateFlow<ChatUi> = _ui.asStateFlow()

    fun send(text: String) {
        val t = text.trim().take(1500)
        if (t.isEmpty() || _ui.value.sending) return
        _ui.update { it.copy(messages = it.messages + ChatMessageDto("user", t), sending = true, error = null) }
        request()
    }

    /** Tenta de novo a última pergunta depois de um erro (ela continua no histórico). */
    fun retry() {
        val s = _ui.value
        if (s.sending || s.messages.lastOrNull()?.role != "user") return
        _ui.update { it.copy(sending = true, error = null) }
        request()
    }

    private fun request() {
        viewModelScope.launch {
            repo.send(_ui.value.messages)
                .onSuccess { reply -> _ui.update { it.copy(messages = it.messages + ChatMessageDto("assistant", reply), sending = false) } }
                .onFailure { e -> _ui.update { it.copy(sending = false, error = e.message ?: tr("Falha ao conversar")) } }
        }
    }

    fun clear() { if (!_ui.value.sending) _ui.value = ChatUi() }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                PersonalViewModel(app.container.personal)
            }
        }
    }
}
