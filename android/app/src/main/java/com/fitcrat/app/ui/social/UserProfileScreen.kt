package com.fitcrat.app.ui.social

import com.fitcrat.app.i18n.tr
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.fitcrat.app.data.FeedItemDto

/** Perfil de um atleta (ou o meu): foto, números, seguir e a grade de atividades postadas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(userId: String, onBack: () -> Unit, onOpenUser: (String) -> Unit, onOpenActivity: (String) -> Unit = {}) {
    val vm: UserProfileViewModel = viewModel(key = "user-$userId", factory = UserProfileViewModel.factory(userId))
    val ui by vm.ui.collectAsStateWithLifecycle()
    val people by vm.people.collectAsStateWithLifecycle()
    val comments by vm.comments.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var openPost by remember { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.messageShown() } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(vm::changeAvatar) }
    fun pickPhoto() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    Box(Modifier.fillMaxSize().background(Color.White)) {
        val u = ui.user
        when {
            ui.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            u == null -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ui.error ?: tr("Perfil não encontrado"), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { vm.load() }) { Text(tr("Tentar de novo")) }
            }
            else -> LazyVerticalGrid(
                GridCells.Fixed(3), Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                item(span = { GridItemSpan(3) }) {
                    Column {
                        // capa verde com a foto sobreposta
                        Box(Modifier.fillMaxWidth().height(150.dp)) {
                            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF0F2A1C), Color(0xFF16A34A)))))
                            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar"), tint = Color.White) }
                                Spacer(Modifier.weight(1f))
                                if (!u.is_me) com.fitcrat.app.ui.safety.SafetyMenu("user", u.id, u.id, u.name, tint = Color.White, blocked = u.is_blocked)
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).offset(y = (-48).dp), verticalAlignment = Alignment.Bottom) {
                            Box {
                                Surface(shape = CircleShape, color = Color.White, modifier = Modifier.size(104.dp)) {
                                    Box(Modifier.padding(4.dp)) {
                                        Avatar(u.avatar_url, u.name, 96.dp, if (u.is_me) Modifier.clickable { pickPhoto() } else Modifier)
                                    }
                                }
                                if (u.is_me) {
                                    Box(
                                        Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape).background(Color(0xFF16A34A)).clickable { pickPhoto() },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (ui.uploading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                        else Icon(Icons.Filled.CameraAlt, tr("Trocar foto"), tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            if (u.is_me) {
                                Surface(onClick = { editing = true }, shape = RoundedCornerShape(12.dp), color = Color(0xFFF2F8F4)) {
                                    Text(tr("Editar perfil"), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
                                }
                            } else {
                                FollowButton(u.is_following, vm::toggleFollow)
                            }
                        }
                        Column(Modifier.padding(horizontal = 16.dp).offset(y = (-36).dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(u.name ?: tr("Atleta"), fontWeight = FontWeight.Black, fontSize = 24.sp)
                            u.bio?.takeIf { it.isNotBlank() }?.let { Text(it) }
                                ?: if (u.is_me) Text(tr("Toque em Editar perfil para escrever sua bio."), color = MaterialTheme.colorScheme.onSurfaceVariant) else Unit
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                Count(u.posts, tr("atividades")) {}
                                Count(u.followers, if (u.followers == 1) tr("seguidor") else tr("seguidores")) { vm.openPeople(true) }
                                Count(u.followingN, tr("seguindo")) { vm.openPeople(false) }
                                Count(null, tr("km postados"), (u.posts_km ?: 0.0).let { km -> if (km < 10) "%.1f".format(com.fitcrat.app.i18n.I18n.locale, km) else "%.0f".format(com.fitcrat.app.i18n.I18n.locale, km) }) {}
                            }
                        }
                    }
                }
                if (ui.posts.isEmpty()) item(span = { GridItemSpan(3) }) {
                    Text(
                        if (u.is_me) tr("Você ainda não postou atividades. Ao terminar uma corrida, toque em Postar no feed.") else tr("Nenhuma atividade postada ainda."),
                        Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(ui.posts, key = { it.id }) { p -> GridTile(p) { openPost = p.id } }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(8.dp))
    }

    // post aberto (toque na grade)
    openPost?.let { id ->
        ui.posts.firstOrNull { it.id == id }?.let { p ->
            Dialog(onDismissRequest = { openPost = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(Modifier.fillMaxSize(), color = Color.White) {
                    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { openPost = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) }
                            Text(tr("Publicação"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        }
                        PostCard(
                            p, isMine = p.user_id == vm.myId,
                            onLike = { vm.toggleLike(p) },
                            onComments = { vm.openComments(p) },
                            onOpenUser = { if (it != userId) { openPost = null; onOpenUser(it) } },
                            onFollow = null,
                            onShare = { sharePost(context, p) },
                            onDelete = { openPost = null; vm.unpublish(p) },
                            onOpen = { openPost = null; onOpenActivity(p.id) },
                        )
                    }
                }
            }
        }
    }

    people?.let { pl ->
        ModalBottomSheet(onDismissRequest = vm::closePeople, containerColor = Color.White) {
            Text(pl.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
            when {
                pl.loading -> Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() }
                pl.items.isEmpty() -> Text(tr("Ninguém por aqui ainda."), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> LazyColumn(Modifier.fillMaxWidth().height(420.dp)) {
                    items(pl.items, key = { it.id }) { p ->
                        PersonRow(p, p.id == vm.myId, onOpen = { vm.closePeople(); if (p.id != userId) onOpenUser(p.id) }, onFollow = { vm.followFromList(p.id) })
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    comments?.let { CommentsSheet(it, vm::sendComment, vm::closeComments, onOpenUser = { id -> vm.closeComments(); openPost = null; if (id != userId) onOpenUser(id) }) }

    if (editing) {
        var bio by rememberSaveable { mutableStateOf(ui.user?.bio.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(tr("Editar perfil")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(ui.user?.avatar_url, ui.user?.name, 64.dp)
                        Spacer(Modifier.width(12.dp))
                        TextButton(onClick = ::pickPhoto) { Text(if (ui.uploading) tr("Enviando foto…") else tr("Trocar foto de perfil")) }
                    }
                    OutlinedTextField(bio, { bio = it.take(160) }, label = { Text(tr("Bio (até 160 letras)")) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { TextButton(onClick = { vm.saveBio(bio); editing = false }) { Text(tr("Salvar"), fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { editing = false }) { Text(tr("Cancelar")) } },
        )
    }
}

@Composable
private fun Count(n: Int?, label: String, text: String? = null, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text ?: "${n ?: 0}", fontWeight = FontWeight.Black, fontSize = 20.sp)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TileIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, tint: Color = Color.White) {
    Icon(
        icon, desc, tint = tint,
        modifier = Modifier.size(20.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.4f)).padding(3.dp),
    )
}

@Composable
private fun GridTile(p: FeedItemDto, onClick: () -> Unit) {
    Box(Modifier.aspectRatio(1f).clickable(onClick = onClick)) {
        val cover = p.map_image_url?.takeIf { it.isNotBlank() } ?: p.photo_urls.firstOrNull()
        if (cover != null) AsyncImage(cover, p.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else StatsArt(p, compact = true)
        // canto de cima: vídeo, várias fotos e recorde (como no Instagram)
        val count = (if (p.map_image_url.isNullOrBlank()) 0 else 1) + p.photo_urls.size
        Row(Modifier.align(Alignment.TopEnd).padding(5.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (p.achievements.any { it.rank == 1 }) TileIcon(Icons.Filled.EmojiEvents, tr("Recorde"), Color(0xFFF2B705))
            if (count > 1) TileIcon(Icons.Filled.Collections, tr("Várias fotos"))
            if (!p.video_url.isNullOrBlank()) TileIcon(Icons.Filled.PlayArrow, tr("Vídeo"))
        }
        if (p.likes > 0) Row(
            Modifier.align(Alignment.BottomStart).padding(6.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Favorite, null, tint = Color.White, modifier = Modifier.size(12.dp))
            Text(" ${p.likes}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
