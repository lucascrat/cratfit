package com.fitcrat.app.ui.profile

import com.fitcrat.app.i18n.tr
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.ui.components.AiMascot
import com.fitcrat.app.ui.components.MascotMood

/** Voz do Crati e dos avisos da corrida: escolher entre as vozes do aparelho e ouvir antes. */
@Composable
fun VoiceSettings() {
    val context = LocalContext.current
    val voice = (context.applicationContext as FitCratApp).container.voice
    val options by voice.options.collectAsStateWithLifecycle()
    val selected by voice.selected.collectAsStateWithLifecycle()
    val talks by voice.mascotTalks.collectAsStateWithLifecycle()
    val rate by voice.rate.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { voice.warmUp() }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AiMascot(size = 64.dp, mood = MascotMood.Happy)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Voz do app"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(tr("Usada pelo Crati e nos avisos da corrida"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Crati fala o resultado da foto do prato"), Modifier.weight(1f))
                Switch(checked = talks, onCheckedChange = voice::setMascotTalks)
            }
            Text(tr("Velocidade da fala"), style = MaterialTheme.typography.labelLarge)
            Slider(value = rate, onValueChange = voice::setRate, valueRange = 0.7f..1.4f, steps = 6)

            val shown = if (expanded) options else options.take(4)
            if (options.isEmpty()) {
                Text(tr("Carregando vozes do aparelho…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // a voz salva pode ser de outro idioma: aí vale a melhor do idioma atual
            val current = selected?.takeIf { s -> options.any { it.name == s } } ?: options.firstOrNull()?.name
            shown.forEach { o ->
                Row(
                    Modifier.fillMaxWidth().clickable { voice.select(o.name) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = o.name == current, onClick = { voice.select(o.name) })
                    Text(o.label, Modifier.weight(1f))
                    Icon(Icons.Filled.RecordVoiceOver, tr("Ouvir"), tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (options.size > 4) TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) tr("Mostrar menos") else tr("Ver todas as {0} vozes", options.size)) }
            Text(
                tr("Dica: as vozes \"muito natural\" do Google soam mais reais. Para baixar mais vozes, abra as configurações de voz do aparelho."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = {
                runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) { Text(tr("Abrir configurações de voz do aparelho")) }
        }
    }
}
