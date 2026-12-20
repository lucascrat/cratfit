package com.fitcrat.app.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.i18n.I18n
import com.fitcrat.app.i18n.tr

/** Idioma do app: segue o celular ou fica fixo no que a pessoa escolher. */
@Composable
fun LanguageSettings() {
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    val chosen = I18n.chosen(context)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(tr("Idioma"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            (listOf(null to tr("Automático (idioma do celular)")) + I18n.LANGUAGES).forEach { (code, name) ->
                val pick = {
                    if (code != chosen) {
                        I18n.setChosen(context, code)
                        (context.applicationContext as FitCratApp).container.voice.languageChanged()
                        activity?.recreate() // redesenha todas as telas no novo idioma
                    }
                }
                Row(Modifier.fillMaxWidth().clickable(onClick = pick), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = code == chosen, onClick = pick)
                    Text(name, Modifier.weight(1f))
                }
            }
        }
    }
}
