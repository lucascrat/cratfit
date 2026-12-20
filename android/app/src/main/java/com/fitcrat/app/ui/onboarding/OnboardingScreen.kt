package com.fitcrat.app.ui.onboarding

import com.fitcrat.app.i18n.tr
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.fitcrat.app.nutrition.FitnessGoal
import com.fitcrat.app.nutrition.NutritionMath
import com.fitcrat.app.nutrition.OnboardingData
import com.fitcrat.app.nutrition.OnboardingStep
import com.fitcrat.app.ui.theme.Photos
import java.util.Locale
import kotlin.math.roundToInt

/** Foto do topo de cada passo. */
private fun stepPhoto(step: OnboardingStep) = when (step) {
    OnboardingStep.Gender -> Photos.Coach
    OnboardingStep.Age -> Photos.Runner
    OnboardingStep.Weight -> Photos.Dumbbell
    OnboardingStep.Height -> Photos.Pullup
    OnboardingStep.Level -> Photos.Gym
    OnboardingStep.Goal -> Photos.Barbell
    OnboardingStep.Days -> Photos.Shoes
}

@Composable
fun OnboardingScreen(onLogout: () -> Unit, vm: OnboardingViewModel = viewModel(factory = OnboardingViewModel.Factory)) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val d = ui.data
    BackHandler(enabled = ui.step.ordinal > 0) { vm.back() }

    // Passos numéricos começam num valor comum, para o controle deslizante já ter de onde partir.
    LaunchedEffect(ui.step) {
        when (ui.step) {
            OnboardingStep.Age -> if (d.age.isEmpty()) vm.edit { it.copy(age = "25") }
            OnboardingStep.Weight -> if (d.weight.isEmpty()) vm.edit { it.copy(weight = if (d.male == false) "62.0" else "75.0") }
            OnboardingStep.Height -> if (d.height.isEmpty()) vm.edit { it.copy(height = if (d.male == false) "163" else "175") }
            else -> Unit
        }
    }

    Column(Modifier.fillMaxSize().background(Color.White).imePadding()) {
        // ---- foto do passo, com contador e "pular" por cima
        Box(Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))) {
            Crossfade(targetState = ui.step, animationSpec = tween(450), label = "photo") { step ->
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF16A34A), Color(0xFF4ADE80))))) {
                    AsyncImage(stepPhoto(step), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x66000000), Color.Transparent, Color(0x99000000)))))
            Row(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Passo {0} de {1}", ui.step.ordinal + 1, OnboardingStep.entries.size), color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = vm::skip, enabled = !ui.saving) { Text(tr("Pular"), color = Color.White) }
            }
            StepBar(ui.step.ordinal, Modifier.align(Alignment.BottomCenter).padding(20.dp))
        }

        // ---- pergunta + resposta, deslizando para o lado ao trocar de passo
        AnimatedContent(
            targetState = ui.step,
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                (slideInHorizontally(tween(350)) { if (forward) it else -it } + fadeIn(tween(350))) togetherWith
                    (slideOutHorizontally(tween(350)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(200)))
            },
            label = "step",
            modifier = Modifier.weight(1f),
        ) { step ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(step.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(step.hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                StepBody(step, d, vm)
                ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }

        // ---- navegação
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (ui.step.ordinal > 0) {
                    Surface(
                        onClick = vm::back, enabled = !ui.saving, shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface, modifier = Modifier.height(56.dp).weight(1f),
                    ) { Box(contentAlignment = Alignment.Center) { Text(tr("Voltar"), fontWeight = FontWeight.SemiBold) } }
                }
                Button(onClick = vm::next, enabled = ui.canAdvance && !ui.saving, modifier = Modifier.weight(2f).height(56.dp)) {
                    if (ui.saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                    else Text(if (ui.isLast) tr("Concluir") else tr("Continuar"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
            TextButton(onClick = onLogout, Modifier.fillMaxWidth()) { Text(tr("Sair da conta"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** Barra segmentada de progresso: um traço por passo. */
@Composable
private fun StepBar(current: Int, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OnboardingStep.entries.forEachIndexed { i, _ ->
            val color by animateColorAsState(if (i <= current) Color.White else Color.White.copy(alpha = 0.35f), label = "seg")
            Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(color))
        }
    }
}

@Composable
private fun StepBody(step: OnboardingStep, d: OnboardingData, vm: OnboardingViewModel) {
    when (step) {
        OnboardingStep.Gender -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigChoice(tr("Masculino"), Icons.Filled.Male, d.male == true, Modifier.weight(1f)) { vm.edit { it.copy(male = true) } }
            BigChoice(tr("Feminino"), Icons.Filled.Female, d.male == false, Modifier.weight(1f)) { vm.edit { it.copy(male = false) } }
        }
        OnboardingStep.Age -> NumberPicker(
            value = d.age.toDoubleOrNull() ?: 25.0, unit = tr("anos"), min = 10.0, max = 100.0, step = 1.0, decimals = 0,
        ) { v -> vm.edit { it.copy(age = v.roundToInt().toString()) } }
        OnboardingStep.Weight -> NumberPicker(
            value = NutritionMath.parseDecimal(d.weight) ?: 75.0, unit = "kg", min = 30.0, max = 250.0, step = 0.5, decimals = 1,
        ) { v -> vm.edit { it.copy(weight = "%.1f".format(Locale.US, v)) } }
        OnboardingStep.Height -> NumberPicker(
            value = NutritionMath.parseDecimal(d.height) ?: 175.0, unit = "cm", min = 120.0, max = 230.0, step = 1.0, decimals = 0,
        ) { v -> vm.edit { it.copy(height = v.roundToInt().toString()) } }
        OnboardingStep.Level -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Triple("beginner", tr("Iniciante"), tr("Estou começando agora")) to Photos.Runner,
                Triple("intermediate", tr("Intermediário"), tr("Treino há alguns meses")) to Photos.Dumbbell,
                Triple("advanced", tr("Avançado"), tr("Treino há anos")) to Photos.Barbell,
            ).forEach { (info, photo) ->
                PhotoChoice(info.second, info.third, photo, d.level == info.first) { vm.edit { it.copy(level = info.first) } }
            }
        }
        OnboardingStep.Goal -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Triple(FitnessGoal.WeightLoss, tr("Emagrecer"), tr("Perder gordura com déficit calórico")) to Photos.Runner,
                Triple(FitnessGoal.MuscleGain, tr("Ganhar massa"), tr("Mais força e músculo")) to Photos.Barbell,
                Triple(FitnessGoal.Maintenance, tr("Manter o peso"), tr("Saúde e disposição")) to Photos.Food,
            ).forEach { (info, photo) ->
                PhotoChoice(info.second, info.third, photo, d.goal == info.first) { vm.edit { it.copy(goal = info.first) } }
            }
        }
        OnboardingStep.Days -> Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (1..7).forEach { n ->
                    val selected = d.days == n
                    val bg by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, label = "day")
                    Surface(onClick = { vm.edit { it.copy(days = n) } }, shape = CircleShape, color = bg, modifier = Modifier.size(42.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("$n", fontWeight = FontWeight.Bold, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            d.days?.let { n ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text(
                        when {
                            n <= 2 -> tr("Ótimo para começar e criar o hábito.")
                            n <= 4 -> tr("Equilíbrio ideal entre treino e descanso.")
                            n <= 5 -> tr("Rotina forte: capriche no sono e na alimentação.")
                            else -> tr("Ritmo de atleta: inclua dias leves para recuperar.")
                        },
                        Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

/** Cartão grande com ícone (sexo). */
@Composable
private fun BigChoice(label: String, icon: ImageVector, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, label = "bg")
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    val scale by animateFloatAsState(if (selected) 1f else 0.96f, label = "scale")
    Card(
        onClick = onClick,
        modifier = modifier.aspectRatio(0.9f),
        colors = CardDefaults.cardColors(containerColor = bg, contentColor = fg),
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, Modifier.size((64 * scale).dp))
            Spacer(Modifier.height(8.dp))
            Text(label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Cartão com foto à esquerda, título e descrição; borda verde quando escolhido. */
@Composable
private fun PhotoChoice(title: String, subtitle: String, photo: String, selected: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        ),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary)) {
                AsyncImage(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 6.dp))
        }
    }
}

/** Número grande com botões − / + e controle deslizante. */
@Composable
private fun NumberPicker(
    value: Double, unit: String, min: Double, max: Double, step: Double, decimals: Int,
    onChange: (Double) -> Unit,
) {
    fun set(v: Double) = onChange((Math.round(v / step) * step).coerceIn(min, max))
    val text = if (decimals == 0) value.roundToInt().toString() else "%.${decimals}f".format(com.fitcrat.app.i18n.I18n.locale, value)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = { set(value - step) }, modifier = Modifier.size(56.dp)) { Icon(Icons.Filled.Remove, tr("Menos")) }
            Spacer(Modifier.width(20.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(text, fontSize = 64.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(unit, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 14.dp))
            }
            Spacer(Modifier.width(20.dp))
            FilledTonalIconButton(onClick = { set(value + step) }, modifier = Modifier.size(56.dp)) { Icon(Icons.Filled.Add, tr("Mais")) }
        }
        Spacer(Modifier.height(12.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { set(it.toDouble()) },
            valueRange = min.toFloat()..max.toFloat(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth()) {
            Text("${min.roundToInt()} $unit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("${max.roundToInt()} $unit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
        }
    }
}
