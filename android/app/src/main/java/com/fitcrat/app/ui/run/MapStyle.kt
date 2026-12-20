package com.fitcrat.app.ui.run

import com.fitcrat.app.i18n.trKey

import com.fitcrat.app.i18n.tr
import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.MapType

/** Estilos de mapa que a pessoa pode escolher (vale para todos os mapas do app e para o vídeo). */
enum class MapStyle(private val labelPt: String, val type: MapType, val json: String? = null) {
    Standard(trKey("Padrão"), MapType.NORMAL),
    Satellite(trKey("Satélite"), MapType.SATELLITE),
    Hybrid(trKey("Satélite com ruas"), MapType.HYBRID),
    Terrain(trKey("Relevo"), MapType.TERRAIN),
    Dark(trKey("Escuro"), MapType.NORMAL, DARK_JSON),
    Clean(trKey("Minimalista"), MapType.NORMAL, CLEAN_JSON);

    val label get() = tr(labelPt)
    val options: MapStyleOptions? get() = json?.let { MapStyleOptions(it) }
}

/** Estilo atual, guardado nas preferências. */
object MapStyles {
    private const val PREFS = "map_prefs"
    private const val KEY = "style"
    private var state = mutableStateOf<MapStyle?>(null)

    fun current(context: Context): MapStyle {
        state.value?.let { return it }
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        val s = MapStyle.entries.firstOrNull { it.name == saved } ?: MapStyle.Standard
        state.value = s
        return s
    }

    fun set(context: Context, style: MapStyle) {
        state.value = style
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, style.name).apply()
    }
}

/** Botão de camadas que abre a lista de estilos de mapa. */
@Composable
fun MapStyleButton(modifier: Modifier = Modifier, compact: Boolean = false) {
    val context = LocalContext.current
    val current = MapStyles.current(context)
    var open by remember { mutableStateOf(false) }
    Surface(onClick = { open = true }, shape = RoundedCornerShape(20.dp), color = Color.White.copy(alpha = 0.94f), shadowElevation = 2.dp, modifier = modifier) {
        Row(Modifier.padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Layers, tr("Estilo do mapa"), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            if (!compact) {
                Spacer(Modifier.width(6.dp))
                Text(current.label, fontWeight = FontWeight.Bold, color = Color(0xFF14231A), style = MaterialTheme.typography.labelLarge)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MapStyle.entries.forEach { s ->
                DropdownMenuItem(
                    text = { Text(s.label, fontWeight = if (s == current) FontWeight.Bold else FontWeight.Normal) },
                    trailingIcon = { if (s == current) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { MapStyles.set(context, s); open = false },
                )
            }
        }
    }
}

private const val DARK_JSON = """[
{"elementType":"geometry","stylers":[{"color":"#1d2c25"}]},
{"elementType":"labels.text.fill","stylers":[{"color":"#8ec3a0"}]},
{"elementType":"labels.text.stroke","stylers":[{"color":"#1a2620"}]},
{"featureType":"poi","stylers":[{"visibility":"off"}]},
{"featureType":"road","elementType":"geometry","stylers":[{"color":"#38463f"}]},
{"featureType":"road","elementType":"geometry.stroke","stylers":[{"color":"#212a26"}]},
{"featureType":"road.highway","elementType":"geometry","stylers":[{"color":"#4f6158"}]},
{"featureType":"transit","stylers":[{"visibility":"off"}]},
{"featureType":"water","elementType":"geometry","stylers":[{"color":"#0e1a24"}]},
{"featureType":"landscape.natural","elementType":"geometry","stylers":[{"color":"#20342a"}]}
]"""

private const val CLEAN_JSON = """[
{"featureType":"poi","stylers":[{"visibility":"off"}]},
{"featureType":"transit","stylers":[{"visibility":"off"}]},
{"featureType":"road","elementType":"labels.icon","stylers":[{"visibility":"off"}]},
{"elementType":"geometry","stylers":[{"color":"#f4f6f5"}]},
{"featureType":"road","elementType":"geometry","stylers":[{"color":"#ffffff"}]},
{"featureType":"water","elementType":"geometry","stylers":[{"color":"#cfe8f3"}]},
{"featureType":"landscape.natural","elementType":"geometry","stylers":[{"color":"#e3f1e7"}]},
{"elementType":"labels.text.fill","stylers":[{"color":"#7a8a80"}]}
]"""
