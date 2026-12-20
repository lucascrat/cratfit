package com.fitcrat.app.ui.nutrition

import com.fitcrat.app.i18n.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcrat.app.nutrition.FitnessGoal
import com.fitcrat.app.nutrition.Goals
import com.fitcrat.app.nutrition.NutritionMath

@Composable
fun GoalsDialog(vm: NutritionViewModel, current: Goals, onDismiss: () -> Unit) {
    val saving by vm.saving.collectAsStateWithLifecycle()
    var kcal by rememberSaveable { mutableStateOf(current.calories.toString()) }
    var protein by rememberSaveable { mutableStateOf(current.protein.toString()) }
    var carbs by rememberSaveable { mutableStateOf(current.carbs.toString()) }
    var fats by rememberSaveable { mutableStateOf(current.fats.toString()) }
    var water by rememberSaveable { mutableStateOf(current.waterMl.toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    // calculadora (Mifflin-St Jeor, igual ao app web)
    var weight by rememberSaveable { mutableStateOf("") }
    var height by rememberSaveable { mutableStateOf("") }
    var age by rememberSaveable { mutableStateOf("") }
    var days by rememberSaveable { mutableStateOf("3") }
    var male by rememberSaveable { mutableStateOf(true) }
    var goal by rememberSaveable { mutableStateOf(FitnessGoal.Maintenance) }
    val numeric = KeyboardOptions(keyboardType = KeyboardType.Number)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Metas diárias")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Calcular pelo meu perfil"), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(weight, { weight = it }, label = { Text(tr("Peso (kg)")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(height, { height = it }, label = { Text(tr("Altura (cm)")) }, singleLine = true, keyboardOptions = numeric, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(age, { age = it }, label = { Text(tr("Idade")) }, singleLine = true, keyboardOptions = numeric, modifier = Modifier.weight(1f))
                    OutlinedTextField(days, { days = it }, label = { Text(tr("Treinos/sem.")) }, singleLine = true, keyboardOptions = numeric, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(male, { male = true }, label = { Text(tr("Homem")) })
                    FilterChip(!male, { male = false }, label = { Text(tr("Mulher")) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FitnessGoal.entries.forEach { g -> FilterChip(goal == g, { goal = g }, label = { Text(g.label) }) }
                }
                OutlinedButton(
                    onClick = {
                        val w = NutritionMath.parseDecimal(weight)
                        val h = NutritionMath.parseDecimal(height)
                        val a = age.toIntOrNull()
                        val d = days.toIntOrNull()
                        if (w == null || w !in 30.0..300.0 || h == null || h !in 100.0..250.0 || a == null || a !in 10..100 || d == null || d !in 0..7) {
                            error = tr("Confira peso (30–300), altura (100–250), idade (10–100) e treinos (0–7).")
                        } else {
                            val g = NutritionMath.goalsFor(w, h, a, male, d, goal)
                            kcal = g.calories.toString(); protein = g.protein.toString()
                            carbs = g.carbs.toString(); fats = g.fats.toString(); water = g.waterMl.toString()
                            error = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(tr("Calcular metas")) }

                Text(tr("Metas"), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                OutlinedTextField(kcal, { kcal = it }, label = { Text(tr("Calorias (kcal)")) }, singleLine = true, keyboardOptions = numeric, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(protein, { protein = it }, label = { Text(tr("Prot. (g)")) }, singleLine = true, keyboardOptions = numeric, modifier = Modifier.weight(1f))
                    OutlinedTextField(carbs, { carbs = it }, label = { Text(tr("Carbo (g)")) }, singleLine = true, keyboardOptions = numeric, modifier = Modifier.weight(1f))
                    OutlinedTextField(fats, { fats = it }, label = { Text(tr("Gord. (g)")) }, singleLine = true, keyboardOptions = numeric, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(water, { water = it }, label = { Text(tr("Água (ml)")) }, singleLine = true, keyboardOptions = numeric, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val g = Goals(
                        calories = kcal.toIntOrNull() ?: -1, protein = protein.toIntOrNull() ?: -1,
                        carbs = carbs.toIntOrNull() ?: -1, fats = fats.toIntOrNull() ?: -1, waterMl = water.toIntOrNull() ?: -1,
                    )
                    if (g.calories !in 800..8000 || g.protein !in 0..1000 || g.carbs !in 0..1500 || g.fats !in 0..500 || g.waterMl !in 500..10000) {
                        error = tr("Valores fora do intervalo (calorias 800–8000, água 500–10000 ml).")
                    } else vm.saveGoals(g, onDismiss)
                },
            ) { Text(tr("Salvar")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}
