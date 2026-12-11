package com.fitcrat.app.ui.nutrition

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File

/** Aba "IA" do diário: descreve a refeição em texto ou foto e a IA estima calorias e macros. */
@Composable
fun AiPane(vm: NutritionViewModel, meal: String, saving: Boolean, onDone: () -> Unit) {
    val ai by vm.ai.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var description by rememberSaveable { mutableStateOf("") }
    var photoUri by rememberSaveable { mutableStateOf<String?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = photoUri
        if (ok && uri != null) vm.analyzePhoto(Uri.parse(uri))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.analyzePhoto(uri)
    }

    fun takePhoto() {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "refeicao_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        photoUri = uri.toString()
        camera.launch(uri)
    }

    val result = ai.result
    if (result != null && result.items.isNotEmpty()) {
        AnalysisResult(vm, result.items, result.analysis_comment, meal, saving, onDone)
        return
    }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = description,
            onValueChange = { description = it.take(500) },
            label = { Text("O que você comeu? Ex.: 2 ovos mexidos e pão com manteiga") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
            enabled = !ai.loading,
        )
        Button(
            onClick = { vm.analyzeText(description) },
            enabled = description.isNotBlank() && !ai.loading,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Analisar texto", fontWeight = FontWeight.Bold) }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = ::takePhoto, enabled = !ai.loading, modifier = Modifier.weight(1f)) { Text("Tirar foto") }
            OutlinedButton(
                onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !ai.loading, modifier = Modifier.weight(1f),
            ) { Text("Galeria") }
        }

        if (ai.loading) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                Text("  Analisando… pode levar alguns segundos", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        ai.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (result != null && result.items.isEmpty()) {
            Text("Não encontrei alimentos. Tente descrever melhor ou use outra foto.", color = MaterialTheme.colorScheme.tertiary)
        }
        Text(
            "A IA faz uma estimativa. Confira as porções antes de adicionar.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AnalysisResult(
    vm: NutritionViewModel,
    items: List<com.fitcrat.app.data.AnalysisItem>,
    comment: String?,
    meal: String,
    saving: Boolean,
    onDone: () -> Unit,
) {
    val selected = remember(items) { items.map { true }.toMutableStateList() }
    val chosen = items.filterIndexed { i, _ -> selected[i] }
    val kcal = chosen.sumOf { it.calories }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Resultado da IA (estimativa)", fontWeight = FontWeight.Bold)
        LazyColumn(Modifier.weight(1f, fill = false)) {
            itemsIndexed(items) { i, it ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = selected[i], onCheckedChange = { selected[i] = it })
                    Column(Modifier.weight(1f)) {
                        Text(it.name)
                        Text(
                            "${it.portion} • P ${"%.1f".format(it.protein)}g • C ${"%.1f".format(it.carbs)}g • G ${"%.1f".format(it.fats)}g",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("${it.calories} kcal", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        comment?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(
            onClick = { vm.addAnalysis(meal, chosen, onDone) },
            enabled = chosen.isNotEmpty() && !saving,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text("Adicionar $kcal kcal em $meal", fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = vm::clearAi, modifier = Modifier.fillMaxWidth()) { Text("Refazer análise") }
    }
}
