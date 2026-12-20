package com.fitcrat.app.ui.personal

import com.fitcrat.app.i18n.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitcrat.app.nutrition.ChatText

private val GREETING get() = tr("Olá! 👋 Sou o **FITCRAT AI**, seu personal trainer virtual.\n\n") +
    tr("Posso ajudar com treinos de musculação, corrida, emagrecimento, técnica dos exercícios e nutrição esportiva básica. ") +
    tr("Uso o seu perfil para personalizar as respostas.\n\nComo posso te ajudar hoje?")

private fun styled(text: String): AnnotatedString = buildAnnotatedString {
    ChatText.spans(text).forEach { s ->
        if (s.bold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(s.text) } else append(s.text)
    }
}

@Composable
fun PersonalScreen(onBack: () -> Unit, vm: PersonalViewModel = viewModel(factory = PersonalViewModel.Factory)) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    val mon = com.fitcrat.app.ui.monetization.rememberMonetization()

    // rola até a última mensagem (ou o indicador "digitando")
    val count = ui.messages.size + 1 + if (ui.sending || ui.error != null) 1 else 0
    LaunchedEffect(count) { list.animateScrollToItem(count - 1) }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) }
            Column(Modifier.weight(1f)) {
                Text(tr("Personal IA"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(tr("Online 24h"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            com.fitcrat.app.ui.monetization.CoinChip()
            IconButton(onClick = vm::clear, enabled = ui.messages.isNotEmpty() && !ui.sending) { Icon(Icons.Filled.Delete, tr("Limpar conversa")) }
        }

        LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp), state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Bubble(GREETING, mine = false) }
            itemsIndexed(ui.messages) { _, m ->
                Column(Modifier.fillMaxWidth()) {
                    Bubble(m.content, mine = m.role == "user")
                    if (m.role != "user") com.fitcrat.app.ui.safety.ReportAiLink("personal_chat", m.content)
                }
            }
            if (ui.messages.isEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChatText.QUICK.forEach { q -> AssistChip(onClick = { mon.requireCoin(tr("o Personal IA")) { vm.send(q) } }, label = { Text(q) }) }
                    }
                }
            }
            if (ui.sending) item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(tr("  Pensando…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ui.error?.let { err ->
                item {
                    Column {
                        Text(err, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { mon.requireCoin(tr("o Personal IA")) { vm.retry() } }) { Text(tr("Tentar de novo")) }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = input, onValueChange = { input = it.take(1500) }, modifier = Modifier.weight(1f),
                placeholder = { Text(tr("Pergunte ao seu personal…")) }, maxLines = 4,
            )
            IconButton(
                onClick = { val text = input; mon.requireCoin(tr("o Personal IA")) { vm.send(text); input = "" } },
                enabled = input.isNotBlank() && !ui.sending,
            ) { Icon(Icons.AutoMirrored.Filled.Send, tr("Enviar"), tint = MaterialTheme.colorScheme.primary) }
        }
    }
}

@Composable
private fun Bubble(text: String, mine: Boolean) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        ) {
            Text(styled(text), Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}
