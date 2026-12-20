package com.fitcrat.app.ui.components

import com.fitcrat.app.i18n.tr
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/**
 * Fotos para o carrossel do post: miniaturas com X para tirar e um botão para escolher
 * mais na galeria (seletor do sistema, sem pedir permissão). `photos` são Uris locais ou links.
 */
@Composable
fun <T : Any> PhotoPickerRow(
    photos: List<T>,
    onChange: (List<T>) -> Unit,
    enabled: Boolean = true,
    max: Int = 6,
    toModel: (T) -> Any = { it },
    onPick: ((List<Uri>) -> Unit)? = null,
) {
    val left = (max - photos.size).coerceAtLeast(0)
    // PickMultipleVisualMedia exige no mínimo 2; com 1 vaga usa o seletor de uma foto
    val many = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(max.coerceAtLeast(2))) { uris ->
        handle(uris.take(left), photos, onChange, onPick)
    }
    val one = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        handle(listOfNotNull(uri), photos, onChange, onPick)
    }
    val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(photos, key = { it.toString() }) { p ->
            Box(Modifier.size(76.dp)) {
                AsyncImage(toModel(p), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)))
                if (enabled) Box(
                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f))
                        .clickable { onChange(photos - p) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Close, tr("Tirar foto"), tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
        }
        if (left > 0) item {
            Column(
                Modifier.size(76.dp).clip(RoundedCornerShape(14.dp))
                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .clickable(enabled = enabled) { if (left >= 2) many.launch(request) else one.launch(request) },
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, null, tint = MaterialTheme.colorScheme.primary)
                Text(if (photos.isEmpty()) tr("Fotos") else tr("{0} vagas", left), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Suppress("UNCHECKED_CAST")
private fun <T : Any> handle(uris: List<Uri>, photos: List<T>, onChange: (List<T>) -> Unit, onPick: ((List<Uri>) -> Unit)?) {
    if (uris.isEmpty()) return
    if (onPick != null) onPick(uris) else onChange(photos + (uris as List<T>))
}
