package com.fitcrat.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitcrat.app.nutrition.FitnessGoal
import com.fitcrat.app.nutrition.OnboardingStep

@Composable
fun OnboardingScreen(onLogout: () -> Unit, vm: OnboardingViewModel = viewModel(factory = OnboardingViewModel.Factory)) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val d = ui.data
    BackHandler(enabled = ui.step.ordinal > 0) { vm.back() }

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(20.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text("Passo ${ui.step.ordinal + 1} de ${OnboardingStep.entries.size}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = vm::skip, enabled = !ui.saving) { Text("Pular") }
        }
        LinearProgressIndicator(progress = { ui.progress }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val photos = com.fitcrat.app.ui.theme.Photos.let { listOf(it.Coach, it.Runner, it.Dumbbell, it.Pullup, it.Gym, it.Barbell, it.Shoes) }
            com.fitcrat.app.ui.theme.HeroImage(photos[ui.step.ordinal % photos.size], height = 150.dp, scrim = false)
            Text(ui.step.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(ui.step.hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))

            when (ui.step) {
                OnboardingStep.Gender -> {
                    Choice("Masculino", d.male == true) { vm.edit { it.copy(male = true) } }
                    Choice("Feminino", d.male == false) { vm.edit { it.copy(male = false) } }
                }
                OnboardingStep.Age -> NumberField(d.age, "Idade (anos)", KeyboardType.Number) { v -> vm.edit { it.copy(age = v.filter(Char::isDigit).take(3)) } }
                OnboardingStep.Weight -> NumberField(d.weight, "Peso (kg)", KeyboardType.Decimal) { v -> vm.edit { it.copy(weight = v.take(6)) } }
                OnboardingStep.Height -> NumberField(d.height, "Altura (cm)", KeyboardType.Decimal) { v -> vm.edit { it.copy(height = v.take(6)) } }
                OnboardingStep.Level -> listOf(
                    "beginner" to "Iniciante — estou começando",
                    "intermediate" to "Intermediário — treino há alguns meses",
                    "advanced" to "Avançado — treino há anos",
                ).forEach { (id, label) -> Choice(label, d.level == id) { vm.edit { it.copy(level = id) } } }
                OnboardingStep.Goal -> listOf(
                    FitnessGoal.WeightLoss to "Emagrecer",
                    FitnessGoal.MuscleGain to "Ganhar massa muscular",
                    FitnessGoal.Maintenance to "Manter o peso",
                ).forEach { (g, label) -> Choice(label, d.goal == g) { vm.edit { it.copy(goal = g) } } }
                OnboardingStep.Days -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { n -> FilterChip(d.days == n, { vm.edit { it.copy(days = n) } }, { Text("$n") }) }
                }
            }
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (ui.step.ordinal > 0) {
                OutlinedButton(onClick = vm::back, enabled = !ui.saving, modifier = Modifier.weight(1f).height(52.dp)) { Text("Voltar") }
            }
            Button(onClick = vm::next, enabled = ui.canAdvance && !ui.saving, modifier = Modifier.weight(2f).height(52.dp)) {
                if (ui.saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(if (ui.isLast) "Concluir" else "Continuar", fontWeight = FontWeight.Bold)
            }
        }
        TextButton(onClick = onLogout, Modifier.fillMaxWidth()) { Text("Sair da conta") }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label, Modifier.padding(vertical = 10.dp)) }, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun NumberField(value: String, label: String, type: KeyboardType, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = type),
    )
}
