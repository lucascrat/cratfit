package com.fitcrat.app.ui.social

import com.fitcrat.app.i18n.tr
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
import androidx.compose.foundation.lazy.itemsIndexed
import com.fitcrat.app.monetization.AdPacing
import com.fitcrat.app.ui.monetization.NativeAdCard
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fitcrat.app.data.PersonDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialScreen(
    onBack: () -> Unit,
    onOpenUser: (String) -> Unit = {},
    onOpenActivity: (String) -> Unit = {},
    vm: SocialViewModel = viewModel(factory = SocialViewModel.Factory),
) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var searching by rememberSaveable { mutableStateOf(false) }
    val message by vm.message.collectAsStateWithLifecycle()
    val comments by vm.comments.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val me by (context.applicationContext as com.fitcrat.app.FitCratApp).container.auth.user.collectAsStateWithLifecycle()
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.messageShown() } }
    LaunchedEffect(tab) { if (tab == 1 && vm.following.value.items.isEmpty()) vm.refresh(true) }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) }
                Text(tr("Comunidade"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                IconButton(onClick = { searching = true; vm.searchPeople("") }) { Icon(Icons.Filled.PersonSearch, tr("Buscar pessoas")) }
                me?.let { u -> Avatar(u.avatar_url, u.name, 34.dp, Modifier.clickable { onOpenUser(u.id) }) }
            }
            TabRow(selectedTabIndex = tab, containerColor = Color.White) {
                listOf(tr("Para você"), tr("Seguindo"), tr("Grupos"), tr("Eventos")).forEachIndexed { i, l ->
                    Tab(tab == i, { tab = i }, text = { Text(l, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal, maxLines = 1) })
                }
            }
            when (tab) {
                0 -> FeedList(vm, following = false, onOpenUser = onOpenUser, onOpenActivity = onOpenActivity)
                1 -> FeedList(vm, following = true, onOpenUser = onOpenUser, onOpenActivity = onOpenActivity)
                2 -> CommunitiesTab(vm)
                else -> EventsTab(vm)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(8.dp))
    }

    if (searching) SearchPeople(vm, onClose = { searching = false }, onOpenUser = { searching = false; onOpenUser(it) })
    comments?.let { CommentsSheet(it, vm::sendComment, vm::closeComments, onOpenUser = { id -> vm.closeComments(); onOpenUser(id) }) }
}

@Composable
private fun <T> Loading(section: Section<T>, retry: () -> Unit, empty: String, content: @Composable () -> Unit) {
    when {
        section.loading && section.items.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        section.error != null && section.items.isEmpty() -> Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(section.error, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = retry) { Text(tr("Tentar de novo")) }
        }
        section.items.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) { Text(empty, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        else -> content()
    }
}

// ---------------------------------------------------------------- feed

/** Compartilhar um post fora do app (texto + link da imagem). */
fun sharePost(context: android.content.Context, a: FeedItemDto) {
    val what = listOfNotNull(distanceText(a), durationText(a.duration_seconds)).joinToString(tr(" em "))
    val text = tr("{0} fez {1} de {2} no FitCrat 💪", a.user_name ?: tr("Atleta"), SocialMath.typeLabel(a.type).lowercase(), what) +
        (a.map_image_url?.let { "\n$it" } ?: "")
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
    context.startActivity(android.content.Intent.createChooser(send, tr("Compartilhar")))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedList(vm: SocialViewModel, following: Boolean, onOpenUser: (String) -> Unit, onOpenActivity: (String) -> Unit) {
    val s by (if (following) vm.following else vm.forYou).collectAsStateWithLifecycle()
    val suggested by vm.suggested.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val list = rememberLazyListState()

    // rolagem infinita: carrega mais quando faltam 3 posts
    val nearEnd by remember { derivedStateOf { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= list.layoutInfo.totalItemsCount - 4 } ?: false } }
    LaunchedEffect(nearEnd, s.items.size) { if (nearEnd) vm.loadMore(following) }

    PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = { vm.refresh(following, pull = true) }, modifier = Modifier.fillMaxSize()) {
        when {
            s.loading && s.items.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            s.error != null && s.items.isEmpty() -> Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(s.error ?: "", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { vm.refresh(following) }) { Text(tr("Tentar de novo")) }
            }
            else -> LazyColumn(state = list, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!following && suggested.isNotEmpty()) item("sug") { Suggestions(suggested, vm.myId, onOpenUser, vm::toggleFollow) }
                if (s.items.isEmpty()) item("vazio") {
                    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Groups, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            if (following) tr("Siga amigos para ver as atividades deles aqui.") else tr("Ainda não há posts. Termine uma atividade e poste no feed!"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                        )
                    }
                }
                itemsIndexed(s.items, key = { _, p -> p.id }) { i, item ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PostCard(
                        item, isMine = item.user_id == vm.myId,
                        onLike = { vm.toggleLike(item) },
                        onComments = { vm.openComments(item) },
                        onOpenUser = onOpenUser,
                        onFollow = item.user_id?.let { id -> { vm.toggleFollow(id) } },
                        onShare = { sharePost(context, item) },
                        onDelete = { vm.unpublish(item) },
                        onOpen = { onOpenActivity(item.id) },
                    )
                    AdPacing.nativeSlotAfter(i)?.let { NativeAdCard((if (following) "seguindo-" else "feed-") + it % 3) }
                    }
                }
                if (s.loadingMore) item("mais") { Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp)) } }
                if (s.end && s.items.isNotEmpty()) item("fim") {
                    Text(tr("Você viu tudo por aqui ✅"), Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Suggestions(people: List<PersonDto>, myId: String?, onOpenUser: (String) -> Unit, onFollow: (String) -> Unit) {
    Column(Modifier.padding(vertical = 10.dp)) {
        Text(tr("Sugestões para seguir"), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(people, key = { it.id }) { p ->
                Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFFF2F8F4), modifier = Modifier.width(140.dp).clickable { onOpenUser(p.id) }) {
                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Avatar(p.avatar_url, p.name, 64.dp, ring = true)
                        Text(p.name ?: tr("Atleta"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (p.id != myId) FollowButton(p.is_following, { onFollow(p.id) }, small = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchPeople(vm: SocialViewModel, onClose: () -> Unit, onOpenUser: (String) -> Unit) {
    val s by vm.search.collectAsStateWithLifecycle()
    var q by rememberSaveable { mutableStateOf("") }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color.White) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) }
                    OutlinedTextField(
                        q, { q = it; vm.searchPeople(it) }, Modifier.weight(1f),
                        placeholder = { Text(tr("Buscar pessoas pelo nome")) }, singleLine = true, shape = RoundedCornerShape(24.dp),
                    )
                }
                when {
                    s.loading && s.items.isEmpty() -> Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() }
                    s.items.isEmpty() -> Text(s.error ?: tr("Ninguém encontrado."), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> LazyColumn {
                        items(s.items, key = { it.id }) { p -> PersonRow(p, p.id == vm.myId, onOpen = { onOpenUser(p.id) }, onFollow = { vm.toggleFollow(p.id) }) }
                    }
                }
            }
        }
    }
}
// ---------------------------------------------------------------- comunidades

@Composable
private fun CommunitiesTab(vm: SocialViewModel) {
    val s by vm.communities.collectAsStateWithLifecycle()
    val mine by vm.mine.collectAsStateWithLifecycle()
    Loading(s, vm::loadCommunities, tr("Nenhuma comunidade criada ainda.")) {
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
                    tr("{0} membros", c.members_count) + if (c.is_private) tr(" • privada") else "",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (joined) OutlinedButton(onClick = onToggle) { Text(tr("Sair")) }
            else Button(onClick = onToggle, enabled = !c.is_private) { Text(if (c.is_private) tr("Convite") else tr("Entrar##grupo")) }
        }
    }
}

// ---------------------------------------------------------------- eventos

@Composable
private fun EventsTab(vm: SocialViewModel) {
    val s by vm.events.collectAsStateWithLifecycle()
    Loading(s, vm::loadEvents, tr("Nenhum evento marcado por enquanto.")) {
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
                    tr("{0} confirmados", e.participants) + (left?.let { tr(" • {0} vagas", it) } ?: ""),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (e.joined_by_me) OutlinedButton(onClick = onToggle) { Text(tr("Cancelar##participação")) }
            else Button(onClick = onToggle, enabled = !full) { Text(if (full) tr("Lotado") else tr("Participar")) }
        }
    }
}
