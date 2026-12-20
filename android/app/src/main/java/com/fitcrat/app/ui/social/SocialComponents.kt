package com.fitcrat.app.ui.social

import com.fitcrat.app.i18n.tr
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.material.icons.filled.EmojiEvents
import com.fitcrat.app.data.AchievementDto
import com.fitcrat.app.data.CommentDto
import com.fitcrat.app.run.ActivityMath
import com.fitcrat.app.run.Effort
import com.fitcrat.app.ui.components.MediaCarousel
import com.fitcrat.app.ui.components.mediaPages
import com.fitcrat.app.data.FeedItemDto
import com.fitcrat.app.data.PersonDto
import com.fitcrat.app.nutrition.SocialMath
import kotlinx.coroutines.launch

private val Green = Color(0xFF16A34A)
private val Like = Color(0xFFEF4444)

/** Foto de perfil redonda; sem foto mostra as iniciais sobre verde. */
@Composable
fun Avatar(url: String?, name: String?, size: Dp, modifier: Modifier = Modifier, ring: Boolean = false) {
    val base = modifier.size(size).let { if (ring) it.border(2.dp, Brush.linearGradient(listOf(Color(0xFF22C55E), Color(0xFFFBBF24))), CircleShape).padding(3.dp) else it }
    Box(base.clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF22C55E), Color(0xFF15803D)))), contentAlignment = Alignment.Center) {
        val initials = name.orEmpty().trim().split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
        Text(initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp)
        if (!url.isNullOrBlank()) AsyncImage(url, name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

fun typeIcon(type: String): ImageVector = when (type) {
    "cycling" -> Icons.AutoMirrored.Filled.DirectionsBike
    "walking" -> Icons.AutoMirrored.Filled.DirectionsWalk
    "gym" -> Icons.Filled.FitnessCenter
    else -> Icons.AutoMirrored.Filled.DirectionsRun
}

fun distanceText(a: FeedItemDto) = a.distance_km?.takeIf { it > 0 }?.let { "%.2f km".format(com.fitcrat.app.i18n.I18n.locale, it) }

fun durationText(sec: Int): String {
    val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** Post do feed no estilo Instagram: cabeçalho, imagem grande (toque duplo curte), ações e legenda. */
@Composable
fun PostCard(
    a: FeedItemDto,
    isMine: Boolean,
    onLike: () -> Unit,
    onComments: () -> Unit,
    onOpenUser: (String) -> Unit,
    onFollow: (() -> Unit)?,
    onShare: () -> Unit,
    onDelete: (() -> Unit)? = null,
    /** Abre a página da atividade (mapa, parciais, conquistas). */
    onOpen: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val burst = remember { Animatable(0f) }
    val heart = remember { Animatable(1f) }
    var menu by remember { mutableStateOf(false) }
    if (a.user_id != null && a.user_id in com.fitcrat.app.ui.safety.BlockedUsers.ids) return

    fun likeWithBounce() {
        onLike()
        scope.launch { heart.snapTo(0.7f); heart.animateTo(1f, spring(dampingRatio = Spring.DampingRatioHighBouncy)) }
    }

    Column(Modifier.fillMaxWidth().background(Color.White)) {
        // cabeçalho
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(a.user_avatar_url, a.user_name, 40.dp, Modifier.clickable { a.user_id?.let(onOpenUser) }, ring = true)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).clickable { a.user_id?.let(onOpenUser) }) {
                Text(a.user_name ?: tr("Atleta"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${SocialMath.typeLabel(a.type)} • ${SocialMath.ago(a.created_at)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onFollow != null && !a.author_followed && !isMine) {
                TextButton(onClick = onFollow) { Text(tr("Seguir"), fontWeight = FontWeight.Bold, color = Green) }
            }
            if (isMine && onDelete != null) {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, tr("Opções")) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text(tr("Tirar do feed")) }, onClick = { menu = false; onDelete() })
                    }
                }
            }
            if (!isMine) com.fitcrat.app.ui.safety.SafetyMenu("post", a.id, a.user_id, a.user_name)
        }

        // imagem, fotos e vídeo em carrossel (toque duplo curte com coração explodindo)
        val pages = remember(a.id, a.map_image_url, a.photo_urls, a.video_url) { mediaPages(a.map_image_url, a.photo_urls, a.video_url) }
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 5f).background(Color(0xFFE8F5EC)), contentAlignment = Alignment.Center) {
            MediaCarousel(
                pages, Modifier.fillMaxSize(),
                onDoubleTap = {
                    if (!a.liked_by_me) likeWithBounce()
                    scope.launch { burst.snapTo(0f); burst.animateTo(1f, tween(650)); burst.snapTo(0f) }
                },
                fallback = { StatsArt(a) },
                overlay = { page -> if (page == 0 && a.achievements.isNotEmpty()) AchievementBadge(a.achievements, Modifier.align(Alignment.TopStart).padding(10.dp)) },
            )
            val b = burst.value
            if (b > 0f) {
                Icon(
                    Icons.Filled.Favorite, null, tint = Color.White,
                    modifier = Modifier.size(120.dp).graphicsLayer {
                        val s = if (b < 0.35f) b / 0.35f * 1.2f else 1.2f - (b - 0.35f) * 0.3f
                        scaleX = s; scaleY = s; alpha = if (b > 0.75f) (1f - b) / 0.25f else 1f
                    },
                )
            }
        }

        // ações
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = ::likeWithBounce) {
                Icon(
                    if (a.liked_by_me) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    if (a.liked_by_me) tr("Descurtir") else tr("Curtir"),
                    tint = if (a.liked_by_me) Like else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(28.dp).scale(heart.value),
                )
            }
            IconButton(onClick = onComments) { Icon(Icons.Filled.ChatBubbleOutline, tr("Comentar"), Modifier.size(26.dp)) }
            IconButton(onClick = onShare) { Icon(Icons.Filled.Share, tr("Compartilhar"), Modifier.size(24.dp)) }
        }
        Column(Modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (a.likes > 0) Text(if (a.likes == 1) tr("1 curtida") else tr("{0} curtidas", a.likes), fontWeight = FontWeight.Bold)
            Text(buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(a.user_name ?: tr("Atleta")) }
                append("  ")
                append(a.title ?: SocialMath.typeLabel(a.type))
            })
            a.description?.takeIf { it.isNotBlank() }?.let { Text(it, maxLines = 4, overflow = TextOverflow.Ellipsis) }
            Row(
                Modifier.then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier).padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    listOfNotNull(distanceText(a), durationText(a.duration_seconds), a.calories.takeIf { it > 0 }?.let { "$it kcal" }).joinToString(" • "),
                    color = Green, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (onOpen != null) {
                    Spacer(Modifier.width(10.dp))
                    Text(tr("Ver atividade ›"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (a.comments > 0) {
                Text(
                    if (a.comments == 1) tr("Ver 1 comentário") else tr("Ver todos os {0} comentários", a.comments),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onComments).padding(vertical = 2.dp),
                )
            }
            Spacer(Modifier.size(10.dp))
        }
    }
}

/**
 * Selo do post: a melhor conquista ("RP 400 m", "2º 1 km") e quantas mais houver.
 * Recorde em dourado; 2º e 3º em prata e bronze.
 */
@Composable
fun AchievementBadge(list: List<AchievementDto>, modifier: Modifier = Modifier) {
    val best = list.minByOrNull { it.rank } ?: return
    val effort = Effort.byKey(best.effort) ?: return
    val color = when (best.rank) { 1 -> Color(0xFFF2B705); 2 -> Color(0xFF9AA4AD); else -> Color(0xFFCD7F4A) }
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.EmojiEvents, null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(
            "${ActivityMath.rankLabel(best.rank)} ${effort.label}" + if (list.size > 1) "  +${list.size - 1}" else "",
            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
        )
    }
}

/** Sem imagem: arte com os números da atividade. */
@Composable
fun StatsArt(a: FeedItemDto, compact: Boolean = false) {
    Box(
        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF0F2A1C), Color(0xFF14532D), Color(0xFF16A34A)))),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(typeIcon(a.type), null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(if (compact) 26.dp else 56.dp))
            val big = distanceText(a) ?: durationText(a.duration_seconds)
            Text(big, color = Color.White, fontWeight = FontWeight.Black, fontSize = if (compact) 18.sp else 56.sp)
            if (!compact) {
                Text(
                    listOfNotNull(durationText(a.duration_seconds).takeIf { distanceText(a) != null }, a.pace?.let { "$it /km" }, a.calories.takeIf { it > 0 }?.let { "$it kcal" }).joinToString("  •  "),
                    color = Color.White.copy(alpha = 0.85f), fontSize = 18.sp,
                )
            }
        }
    }
}

/** Linha de pessoa (busca, seguidores) com botão seguir. */
@Composable
fun PersonRow(p: PersonDto, isMe: Boolean, onOpen: () -> Unit, onFollow: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(p.avatar_url, p.name, 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name ?: tr("Atleta"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            p.followers_count?.toInt()?.let { Text(if (it == 1) tr("1 seguidor") else tr("{0} seguidores", it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (!isMe) FollowButton(p.is_following, onFollow, small = true)
    }
}

@Composable
fun FollowButton(following: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, small: Boolean = false) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(12.dp),
        color = if (following) Color(0xFFF2F8F4) else Green,
        contentColor = if (following) MaterialTheme.colorScheme.onSurface else Color.White,
        modifier = modifier,
    ) {
        Text(
            if (following) tr("Seguindo") else tr("Seguir"),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = if (small) 16.dp else 24.dp, vertical = if (small) 7.dp else 10.dp),
        )
    }
}

/** Comentários num painel de baixo, com fotos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(c: CommentsUi, onSend: (String) -> Unit, onClose: () -> Unit, onOpenUser: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
            Text(tr("Comentários"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
            Box(Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 420.dp)) {
                when {
                    c.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    c.items.isEmpty() -> Text(tr("Seja o primeiro a comentar. 💬"), Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
                        items(c.items, key = { it.id }) { m -> CommentRow(m, onOpenUser) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    text, { text = it.take(500) }, Modifier.weight(1f),
                    placeholder = { Text(tr("Adicione um comentário…")) }, maxLines = 3, shape = RoundedCornerShape(24.dp),
                )
                IconButton(onClick = { onSend(text); text = "" }, enabled = text.isNotBlank() && !c.sending) {
                    if (c.sending) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.AutoMirrored.Filled.Send, tr("Enviar"), tint = Green)
                }
            }
        }
    }
}

@Composable
private fun CommentRow(m: CommentDto, onOpenUser: (String) -> Unit) {
    if (m.users?.id != null && m.users.id in com.fitcrat.app.ui.safety.BlockedUsers.ids) return
    val myId = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.fitcrat.app.FitCratApp).container.auth.user.value?.id
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Avatar(m.users?.avatar_url, m.users?.name, 36.dp, Modifier.clickable { m.users?.id?.let(onOpenUser) })
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.users?.name ?: tr("Atleta")) }
                withStyle(SpanStyle(color = Color(0xFF5C6F63), fontSize = 12.sp)) { append("  " + SocialMath.ago(m.created_at)) }
            })
            Text(m.content)
        }
        if (m.users?.id != myId) com.fitcrat.app.ui.safety.SafetyMenu("comment", m.id, m.users?.id, m.users?.name, Modifier.size(32.dp))
    }
}
