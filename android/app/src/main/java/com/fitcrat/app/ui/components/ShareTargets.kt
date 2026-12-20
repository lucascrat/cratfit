package com.fitcrat.app.ui.components

import com.fitcrat.app.i18n.tr
import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.fitcrat.app.video.VideoExport
import kotlinx.coroutines.launch
import java.io.File

/** App instalado para onde dá para mandar a atividade, com o ícone dele mesmo. */
class ShareApp(val label: String, val pkg: String, val icon: ImageBitmap)

object ShareApps {
    private val known = listOf(
        "WhatsApp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "Instagram" to listOf("com.instagram.android"),
        "Facebook" to listOf("com.facebook.katana", "com.facebook.lite"),
        "TikTok" to listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
        "Telegram" to listOf("org.telegram.messenger"),
        "Messenger" to listOf("com.facebook.orca"),
    )

    fun installed(context: Context): List<ShareApp> {
        val pm = context.packageManager
        return known.mapNotNull { (label, pkgs) ->
            pkgs.firstNotNullOfOrNull { pkg ->
                runCatching {
                    val icon = pm.getApplicationIcon(pkg).toBitmap(128, 128).asImageBitmap()
                    ShareApp(label, pkg, icon)
                }.getOrNull()
            }
        }
    }
}

/**
 * Linha de ícones: os apps instalados (WhatsApp, Instagram, Facebook...), Salvar na galeria e Outros.
 * @param mime "video/mp4" ou "image/jpeg"
 */
@Composable
fun ShareIconsRow(file: File, mime: String, onMessage: (String) -> Unit, dark: Boolean = false, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apps = remember { ShareApps.installed(context) }
    var saved by remember(file) { mutableStateOf(false) }
    val labelColor = if (dark) Color.White else MaterialTheme.colorScheme.onSurface
    fun save() = scope.launch {
        VideoExport.saveToGallery(context, file)
            .onSuccess { saved = true; onMessage(if (mime.startsWith("image")) tr("Imagem salva na galeria (Imagens/FitCrat).") else tr("Vídeo salvo na galeria (Filmes/FitCrat).")) }
            .onFailure { onMessage(tr("Não foi possível salvar: {0}", it.message)) }
    }
    val storage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) save() else onMessage(tr("Sem permissão para salvar na galeria."))
    }

    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        apps.forEach { app ->
            ShareCircle(app.label, labelColor, onClick = {
                if (!VideoExport.shareFile(context, file, mime, app.pkg)) VideoExport.shareFile(context, file, mime, null)
            }) { Image(app.icon, null, Modifier.size(58.dp).clip(CircleShape)) }
        }
        ShareCircle(if (saved) tr("Salvo") else tr("Salvar"), labelColor, onClick = {
            if (Build.VERSION.SDK_INT < 29) storage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else save()
        }) { RoundIcon(if (saved) Icons.Filled.Check else Icons.Filled.Download, MaterialTheme.colorScheme.primary) }
        ShareCircle(tr("Outros"), labelColor, onClick = { VideoExport.shareFile(context, file, mime, null) }) {
            RoundIcon(Icons.Filled.MoreHoriz, if (dark) Color(0xFF3A4A40) else Color(0xFF5C6F63))
        }
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, color: Color) {
    Surface(shape = CircleShape, color = color, contentColor = Color.White, modifier = Modifier.size(58.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(28.dp)) }
    }
}

@Composable
private fun ShareCircle(label: String, labelColor: Color, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.width(70.dp).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            icon()
            Spacer(Modifier.height(6.dp))
            Text(label.uppercase(), color = labelColor, fontWeight = FontWeight.Bold, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

/** Folha de baixo com a imagem do post e os ícones para compartilhar. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ImageShareSheet(file: File, onClose: () -> Unit, onMessage: (String) -> Unit) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.padding(bottom = 24.dp)) {
            coil.compose.AsyncImage(
                model = file, contentDescription = tr("Imagem da atividade"),
                modifier = Modifier.padding(horizontal = 24.dp).align(Alignment.CenterHorizontally)
                    .size(260.dp).clip(MaterialTheme.shapes.large),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
            Text(
                tr("Compartilhe sua atividade"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 12.dp),
            )
            ShareIconsRow(file, "image/jpeg", onMessage)
        }
    }
}