package com.fitcrat.app.ui.safety

import com.fitcrat.app.i18n.I18n
import com.fitcrat.app.i18n.tr
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fitcrat.app.BuildConfig
import com.fitcrat.app.FitCratApp
import kotlinx.coroutines.launch

/** Quem foi bloqueado nesta sessão: some da tela na hora (o servidor já filtra nas próximas cargas). */
object BlockedUsers {
    val ids = mutableStateListOf<String>()
}

private val REASONS get() = listOf(
    "spam" to tr("Spam ou golpe"), "ofensivo" to tr("Ofensivo ou de ódio"), "nudez" to tr("Nudez ou conteúdo sexual"),
    "violencia" to tr("Violência"), "assedio" to tr("Assédio"), "perigoso" to tr("Incentiva algo perigoso"),
    "errado" to tr("Informação errada"), "outro" to tr("Outro motivo"),
)

@Composable
private fun rememberSafety() = (LocalContext.current.applicationContext as FitCratApp).container.safety

/** Escolha do motivo e envio da denúncia. type: post, comment, user ou ai. */
@Composable
fun ReportDialog(type: String, targetId: String, details: String? = null, onClose: () -> Unit) {
    val repo = rememberSafety()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reason by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr("Denunciar")) },
        text = {
            Column {
                REASONS.forEach { (key, label) ->
                    Row(Modifier.fillMaxWidth().clickable { reason = key }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = reason == key, onClick = { reason = key })
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = reason != null && !sending, onClick = {
                sending = true
                scope.launch {
                    repo.report(type, targetId, reason!!, details)
                        .onSuccess { Toast.makeText(context, tr("Denúncia enviada. Obrigado."), Toast.LENGTH_SHORT).show(); onClose() }
                        .onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show(); sending = false }
                }
            }) { Text(tr("Enviar")) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Cancelar")) } },
    )
}

/** Menu de três pontos em conteúdo de outra pessoa: denunciar e bloquear. */
@Composable
fun SafetyMenu(
    type: String, targetId: String, authorId: String?, authorName: String?,
    modifier: Modifier = Modifier, tint: Color = Color.Unspecified, blocked: Boolean = false,
) {
    val repo = rememberSafety()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    var isBlocked by remember(authorId, blocked) { mutableStateOf(blocked) }

    fun toggleBlock() {
        val id = authorId ?: return
        scope.launch {
            repo.toggleBlock(id)
                .onSuccess { now ->
                    isBlocked = now
                    if (now) BlockedUsers.ids.add(id) else BlockedUsers.ids.remove(id)
                    Toast.makeText(context, if (now) tr("Pessoa bloqueada.") else tr("Pessoa desbloqueada."), Toast.LENGTH_SHORT).show()
                }
                .onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
        }
    }

    Box(modifier) {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, tr("Denunciar ou bloquear"), tint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else tint)
        }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(text = { Text(tr("Denunciar")) }, onClick = { open = false; reporting = true })
            if (authorId != null) DropdownMenuItem(
                text = { Text(if (isBlocked) tr("Desbloquear") else tr("Bloquear {0}", authorName?.substringBefore(' ') ?: tr("usuário"))) },
                onClick = { open = false; if (isBlocked) toggleBlock() else confirmBlock = true },
            )
        }
    }
    if (reporting) ReportDialog(type, targetId) { reporting = false }
    if (confirmBlock) AlertDialog(
        onDismissRequest = { confirmBlock = false },
        title = { Text(tr("Bloquear {0}?", authorName ?: tr("esta pessoa"))) },
        text = { Text(tr("Vocês deixam de se seguir e um não vê mais as publicações e comentários do outro.")) },
        confirmButton = { TextButton(onClick = { confirmBlock = false; toggleBlock() }) { Text(tr("Bloquear")) } },
        dismissButton = { TextButton(onClick = { confirmBlock = false }) { Text(tr("Cancelar")) } },
    )
}

/** Link discreto embaixo de respostas da IA. */
@Composable
fun ReportAiLink(feature: String, answer: String, modifier: Modifier = Modifier) {
    var reporting by remember { mutableStateOf(false) }
    Text(
        tr("Denunciar resposta"),
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.clickable { reporting = true }.padding(vertical = 4.dp, horizontal = 2.dp),
    )
    if (reporting) ReportDialog("ai", feature, answer) { reporting = false }
}

/** Página do site (termos, privacidade) no idioma do app. */
internal fun sitePage(path: String) = BuildConfig.API_BASE_URL.substringBefore("/api/") + path + "?lang=" + I18n.locale.language

/** "Ao criar a conta você concorda com..." com os links. */
@Composable
fun TermsNotice(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    fun open(path: String) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sitePage(path)))) } }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            tr("Ao criar uma conta ou entrar, você concorda com:"),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = { open("/termos") }) { Text(tr("Termos de uso")) }
            TextButton(onClick = { open("/privacidade") }) { Text(tr("Privacidade")) }
        }
    }
}

/** Botão "Excluir minha conta" com confirmação por escrito. */
@Composable
fun DeleteAccountButton(onDeleted: () -> Unit) {
    val repo = rememberSafety()
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    TextButton(onClick = { open = true; typed = ""; error = null }, modifier = Modifier.fillMaxWidth()) {
        Text(tr("Excluir minha conta"), color = MaterialTheme.colorScheme.error)
    }
    val word = tr("EXCLUIR##digitar") // só confere aqui; o servidor recebe sempre "EXCLUIR"
    if (open) AlertDialog(
        onDismissRequest = { if (!sending) open = false },
        title = { Text(tr("Excluir a conta?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Isso apaga para sempre seus treinos, corridas, refeições, publicações, fotos e vídeos. Não dá para desfazer."))
                Text(tr("Tem assinatura Premium? Cancele antes em Google Play › Assinaturas: excluir a conta não cancela a cobrança."), fontWeight = FontWeight.Bold)
                OutlinedTextField(typed, { typed = it }, label = { Text(tr("Digite {0}", word)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = typed.trim().equals(word, ignoreCase = true) && !sending, onClick = {
                sending = true
                scope.launch {
                    repo.deleteAccount()
                        .onSuccess { open = false; onDeleted() }
                        .onFailure { error = it.message }
                    sending = false
                }
            }) { Text(tr("Excluir"), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(enabled = !sending, onClick = { open = false }) { Text(tr("Cancelar")) } },
    )
}
