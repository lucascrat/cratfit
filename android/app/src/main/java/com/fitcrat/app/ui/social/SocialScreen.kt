package com.fitcrat.app.ui.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitcrat.app.data.CommunityDto
import com.fitcrat.app.data.EventDto
import com.fitcrat.app.data.FeedItemDto
import com.fitcrat.app.nutrition.SocialMath
import java.util.Locale

@Composable
fun SocialScreen(onBack: () -> Unit, vm: SocialViewModel = viewModel(factory = SocialViewModel.Factory)) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val message by vm.message.collectAsStateWithLifecycle()
    val comments by vm.comments.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.messageShown() } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                Text("Comunidade", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                listOf("Feed", "Comunidades", "Eventos").forEachIndexed { i, l -> Tab(tab == i, { tab = i }, text = { Text(l) }) }
            }
            when (tab) {
                0 -> FeedTab(vm)
                1 -> CommunitiesTab(vm)
                else -> EventsTab(vm)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(8.dp))
    }

    comments?.let { CommentsDialog(vm, it) }
}

@Composable
private fun <T> Loading(section: Section<T>, retry: () -> Unit, empty: String, content: @Composable () -> Unit) {
    when {
        section.loading && section.items.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        section.error != null && section.items.isEmpty() -> Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(section.error, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = retry) { Text("Tentar de novo") }
        }
        section.items.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) { Text(empty, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        else -> content()
    }
}

// ---------------------------------------------------------------- feed

@Composable
private fun FeedTab(vm: SocialViewModel) {
    val feed by vm.feed.collectAsStateWithLifecycle()
    Loading(feed, vm::loadFeed, "Ainda não há atividades públicas. Registre uma corrida pública para aparecer aqui!") {
        LazyColumn(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(feed.items, key = { it.id }) { item -> FeedCard(item, onLike = { vm.toggleLike(item) }, onComments = { vm.openComments(item) }) }
        }
    }
}

@Composable
private fun FeedCard(a: FeedItemDto, onLike: () -> Unit, onComments: () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(a.user_name ?: "Atleta", fontWeight = FontWeight.Bold)
            Text(
                "${SocialMath.typeLabel(a.type)} • ${SocialMath.ago(a.created_at)}",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(a.title ?: SocialMath.typeLabel(a.type), style = MaterialTheme.typography.titleMedium)
            val dist = a.distance_km?.takeIf { it > 0 }?.let { "%.2f km • ".format(Locale.US, it) }.orEmpty()
            Text("$dist${a.duration_seconds / 60} min • ${a.calories} kcal", color = MaterialTheme.colorScheme.primary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onLike) {
                    Icon(
                        if (a.liked_by_me) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        if (a.liked_by_me) "Descurtir" else "Curtir",
                        tint = if (a.liked_by_me) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("${a.likes}")
                Box(Modifier.size(12.dp))
                IconButton(onClick = onComments) { Icon(Icons.Filled.ChatBubbleOutline, "Comentários") }
                Text("${a.comments}")
            }
        }
    }
}

@Composable
private fun CommentsDialog(vm: SocialViewModel, c: CommentsUi) {
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = vm::closeComments,
        title = { Text("Comentários") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.heightIn(max = 260.dp)) {
                    when {
                        c.loading -> CircularProgressIndicator(Modifier.size(24.dp))
                        c.items.isEmpty() -> Text("Seja o primeiro a comentar.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(c.items, key = { it.id }) { m ->
                                Column {
                                    Text("${m.users?.name ?: "Atleta"} • ${SocialMath.ago(m.created_at)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(m.content)
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(text, { text = it.take(500) }, Modifier.weight(1f), placeholder = { Text("Escreva um comentário") }, maxLines = 3)
                    IconButton(onClick = { vm.sendComment(text); text = "" }, enabled = text.isNotBlank() && !c.sending) {
                        Icon(Icons.AutoMirrored.Filled.Send, "Enviar", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = vm::closeComments) { Text("Fechar") } },
    )
}

// ---------------------------------------------------------------- comunidades

@Composable
private fun CommunitiesTab(vm: SocialViewModel) {
    val s by vm.communities.collectAsStateWithLifecycle()
    val mine by vm.mine.collectAsStateWithLifecycle()
    Loading(s, vm::loadCommunities, "Nenhuma comunidade criada ainda.") {
        LazyColumn(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(s.items, key = { it.id }) { c -> CommunityCard(c, joined = c.id in mine, onToggle = { vm.toggleCommunity(c) }) }
        }
    }
}

@Composable
private fun CommunityCard(c: CommunityDto, joined: Boolean, onToggle: () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(c.name, fontWeight = FontWeight.Bold)
                c.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                Text(
                    "${c.members_count} membros" + if (c.is_private) " • privada" else "",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (joined) OutlinedButton(onClick = onToggle) { Text("Sair") }
            else Button(onClick = onToggle, enabled = !c.is_private) { Text(if (c.is_private) "Convite" else "Entrar") }
        }
    }
}

// ---------------------------------------------------------------- eventos

@Composable
private fun EventsTab(vm: SocialViewModel) {
    val s by vm.events.collectAsStateWithLifecycle()
    Loading(s, vm::loadEvents, "Nenhum evento marcado por enquanto.") {
        LazyColumn(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(s.items, key = { it.id }) { e -> EventCard(e, onToggle = { vm.toggleEvent(e) }) }
        }
    }
}

@Composable
private fun EventCard(e: EventDto, onToggle: () -> Unit) {
    val left = SocialMath.spotsLeft(e.max_participants, e.participants)
    val full = left == 0 && !e.joined_by_me
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(e.title, fontWeight = FontWeight.Bold)
                Text(SocialMath.eventWhen(e.event_date), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                e.location?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Text(
                    "${e.participants} confirmados" + (left?.let { " • $it vagas" } ?: ""),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (e.joined_by_me) OutlinedButton(onClick = onToggle) { Text("Cancelar") }
            else Button(onClick = onToggle, enabled = !full) { Text(if (full) "Lotado" else "Participar") }
        }
    }
}
