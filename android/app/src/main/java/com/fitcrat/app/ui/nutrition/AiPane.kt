package com.fitcrat.app.ui.nutrition

import com.fitcrat.app.i18n.tr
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.fitcrat.app.ui.components.AiMascot
import com.fitcrat.app.ui.components.MascotMood
import com.fitcrat.app.ui.components.SnapCameraButton
import kotlinx.coroutines.delay

/** Aba "IA" do diário: a câmera em destaque; a IA reconhece o prato e estima calorias e macros. */
@Composable
fun AiPane(vm: NutritionViewModel, meal: String, saving: Boolean, onDone: () -> Unit, autoCamera: Boolean = false) {
    val ai by vm.ai.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var description by rememberSaveable { mutableStateOf("") }
    var photoUri by rememberSaveable { mutableStateOf<String?>(null) }
    var autoDone by rememberSaveable { mutableStateOf(false) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = photoUri
        if (ok && uri != null) vm.analyzePhoto(Uri.parse(uri))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.analyzePhoto(uri)
    }

    val mon = com.fitcrat.app.ui.monetization.rememberMonetization()

    fun openCamera() {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "refeicao_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        photoUri = uri.toString()
        camera.launch(uri)
    }
    // plano grátis: cada análise custa 1 moeda; sem moedas, vídeo premiado antes de abrir a câmera
    fun takePhoto() = mon.requireCoin(tr("a foto do prato")) { openCamera() }

    // vindo do botão "Fotografar prato" da Home: abre a câmera direto
    LaunchedEffect(autoCamera) {
        if (autoCamera && !autoDone && !ai.loading && ai.result == null) { autoDone = true; takePhoto() }
    }

    val result = ai.result
    if (result != null && result.items.isNotEmpty()) {
        AnalysisResult(vm, result.items, result.analysis_comment, meal, saving, onDone, ai.photo)
        return
    }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (ai.loading) {
            Scanning(ai.photo)
            return@Column
        }

        // saldo de moedas do plano grátis (ou selo Premium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            com.fitcrat.app.ui.monetization.CoinChip()
        }
        // mascote com balão de fala
        Row(verticalAlignment = Alignment.CenterVertically) {
            AiMascot(size = 92.dp, mood = MascotMood.Waving)
            Spacer(Modifier.width(8.dp))
            SpeechBubble(
                when {
                    ai.error != null -> tr("Ops! {0}", ai.error)
                    result != null -> tr("Não achei alimentos nessa foto. Tenta mais de perto e com boa luz?")
                    else -> tr("Tira uma foto do seu prato que eu reconheço os alimentos e calculo tudo pra você!")
                },
                Modifier.weight(1f),
            )
        }

        // botão principal: câmera
        Surface(
            onClick = ::takePhoto,
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primary, contentColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                SnapCameraButton(size = 56.dp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Fotografar prato"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    Text(tr("Calorias e macros em segundos"), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                }
            }
        }
        OutlinedButton(
            onClick = { mon.requireCoin(tr("a foto do prato")) { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } },
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Icon(Icons.Filled.PhotoLibrary, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(tr("Escolher foto da galeria"))
        }

        Text(tr("ou descreva o que comeu"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
        OutlinedTextField(
            value = description,
            onValueChange = { description = it.take(500) },
            label = { Text(tr("Ex.: 2 ovos mexidos e pão com manteiga")) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(
            onClick = { mon.requireCoin(tr("a análise da refeição")) { vm.analyzeText(description) } },
            enabled = description.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(tr("Analisar descrição"), fontWeight = FontWeight.Bold) }
        Text(
            tr("A IA faz uma estimativa. Confira as porções antes de adicionar."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SpeechBubble(text: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp),
        color = MaterialTheme.colorScheme.primaryContainer, modifier = modifier,
    ) {
        Text(text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

/** Foto do prato com uma linha de escaneamento passando e o mascote pensando. */
@Composable
private fun Scanning(photo: Uri?) {
    val t = rememberInfiniteTransition(label = "scan")
    val y by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse), label = "y")
    val steps = listOf(tr("Identificando os alimentos…"), tr("Estimando as porções…"), tr("Calculando calorias e macros…"))
    var step by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1800); step = (step + 1) % steps.size } }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF0F2A1C))) {
            if (photo != null) AsyncImage(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Color(0x3316A34A))
                val ly = size.height * y
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0x8822C55E)), startY = ly - 70f, endY = ly),
                    topLeft = Offset(0f, ly - 70f), size = Size(size.width, 70f),
                )
                drawLine(Color(0xFF4ADE80), Offset(0f, ly), Offset(size.width, ly), 5f)
                // cantos de mira
                val c = 46f; val w = 6f; val m = 24f
                val green = Color.White
                listOf(Offset(m, m) to Offset(1f, 1f), Offset(size.width - m, m) to Offset(-1f, 1f), Offset(m, size.height - m) to Offset(1f, -1f), Offset(size.width - m, size.height - m) to Offset(-1f, -1f)).forEach { (p, d) ->
                    drawLine(green, p, p + Offset(c * d.x, 0f), w, StrokeCap.Round)
                    drawLine(green, p, p + Offset(0f, c * d.y), w, StrokeCap.Round)
                }
            }
            AiMascot(Modifier.align(Alignment.BottomEnd).padding(8.dp), size = 84.dp, mood = MascotMood.Thinking)
        }
        AnimatedContent(steps[step], label = "step") { Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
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
    photo: Uri? = null,
) {
    val selected = remember(items) { items.map { true }.toMutableStateList() }
    val chosen = items.filterIndexed { i, _ -> selected[i] }
    val kcal = chosen.sumOf { it.calories }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth()) {
            if (photo != null) {
                AsyncImage(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)))
            }
            Row(
                Modifier.fillMaxWidth().padding(top = if (photo != null) 110.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AiMascot(size = 76.dp, mood = MascotMood.Happy)
                Spacer(Modifier.width(6.dp))
                SpeechBubble(tr("Encontrei {0} {1}: {2} kcal no total. Desmarque o que não comeu.", items.size, if (items.size == 1) tr("alimento") else tr("alimentos"), kcal), Modifier.weight(1f))
            }
        }
        LazyColumn(Modifier.weight(1f, fill = false)) {
            itemsIndexed(items) { i, it ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = selected[i], onCheckedChange = { selected[i] = it })
                    Column(Modifier.weight(1f)) {
                        Text(it.name)
                        Text(
                            tr("{0} • P {1}g • C {2}g • G {3}g", it.portion, "%.1f".format(it.protein), "%.1f".format(it.carbs), "%.1f".format(it.fats)),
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
            else Text(tr("Adicionar {0} kcal em {1}", kcal, tr(meal)), fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = vm::clearAi, modifier = Modifier.fillMaxWidth()) { Text(tr("Refazer análise")) }
    }
}
