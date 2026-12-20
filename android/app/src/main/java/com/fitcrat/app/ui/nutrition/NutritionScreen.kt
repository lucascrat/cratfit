package com.fitcrat.app.ui.nutrition

import com.fitcrat.app.i18n.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitcrat.app.data.MealDto
import com.fitcrat.app.data.MealItemDto
import com.fitcrat.app.nutrition.NutritionMath
import java.time.LocalDate
import androidx.compose.foundation.clickable
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val Blue = Color(0xFF4DA3FF)

@Composable
fun NutritionScreen(vm: NutritionViewModel = viewModel(factory = NutritionViewModel.Factory)) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    var addOpen by rememberSaveable { mutableStateOf(false) }
    var addMeal by rememberSaveable { mutableStateOf(NutritionMath.mealForHour(java.time.LocalTime.now().hour)) }
    var goalsOpen by rememberSaveable { mutableStateOf(false) }
    var historyOpen by rememberSaveable { mutableStateOf(false) }
    var exerciseOpen by rememberSaveable { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<MealItemDto?>(null) }
    var addMode by rememberSaveable { mutableStateOf("ai") }
    var autoCamera by rememberSaveable { mutableStateOf(false) }

    // a Home pediu para abrir a câmera do prato
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.fitcrat.app.FitCratApp
    val snap by app.container.openSnap.collectAsStateWithLifecycle()
    LaunchedEffect(snap) {
        if (snap) {
            app.container.openSnap.value = false
            vm.clearAi()
            addMeal = NutritionMath.mealForHour(java.time.LocalTime.now().hour)
            addMode = "ai"; autoCamera = true; addOpen = true
        }
    }
    fun openSnap() { vm.clearAi(); addMeal = NutritionMath.mealForHour(java.time.LocalTime.now().hour); addMode = "ai"; autoCamera = true; addOpen = true }

    LaunchedEffect(Unit) { vm.load() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                com.fitcrat.app.ui.theme.HeroImage(com.fitcrat.app.ui.theme.Photos.Food, height = 130.dp) {
                    Text(
                        tr("Nutrição"), Modifier.align(Alignment.BottomStart).padding(20.dp),
                        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
            item { DayHeader(ui.date, ui.loading, vm::changeDay, vm::goToday, onGoals = { goalsOpen = true }) }
            item { com.fitcrat.app.ui.components.SnapMealBanner(onClick = ::openSnap) }
            item { SummaryCard(ui.totals.calories, ui.goals.calories, ui.totals.protein, ui.goals.protein, ui.totals.carbs, ui.goals.carbs, ui.totals.fats, ui.goals.fats, ui.goalsSaved) { goalsOpen = true } }
            item { WaterCard(ui.waterMl, ui.goals.waterMl, vm::addWater) }
            item { ExerciseCard(ui.exerciseKcal) { exerciseOpen = true } }
            item { TrendCard(ui.trend, ui.restingKcal != null) { historyOpen = true } }

            val byName = ui.meals.groupBy { it.name ?: tr("Refeição") }
            val names = NutritionMath.MEAL_ORDER + byName.keys.filter { it !in NutritionMath.MEAL_ORDER }
            items(names, key = { it }) { name ->
                MealSection(
                    name = tr(name), // gravada em português
                    meals = byName[name].orEmpty(),
                    onAdd = { addMeal = name; addMode = "ai"; autoCamera = false; addOpen = true },
                    onDelete = { toDelete = it },
                )
            }
        }

        // câmera flutuante: o atalho principal da tela. A busca fica ao lado (e não em cima)
        // para não cobrir os botões dos cartões da água e das refeições.
        Row(Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.SmallFloatingActionButton(
                onClick = { addMeal = NutritionMath.mealForHour(java.time.LocalTime.now().hour); addMode = "search"; autoCamera = false; addOpen = true },
                containerColor = Color.White, contentColor = MaterialTheme.colorScheme.primary,
            ) { Icon(Icons.Filled.Add, contentDescription = tr("Buscar alimento")) }
            Box(Modifier.clickable(onClick = ::openSnap)) { com.fitcrat.app.ui.components.SnapCameraButton() }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp, start = 16.dp, end = 16.dp))
    }

    if (addOpen) AddFoodSheet(vm, initialMeal = addMeal, onDismiss = { addOpen = false; autoCamera = false }, initialMode = addMode, autoCamera = autoCamera)
    if (goalsOpen) GoalsDialog(vm, ui.goals, onDismiss = { goalsOpen = false })
    if (historyOpen) HistoryDialog(
        ui.history, ui.trend, ui.restingKcal != null,
        onPick = { historyOpen = false; vm.goTo(it) },
        onDismiss = { historyOpen = false },
    )
    if (exerciseOpen) AddExerciseDialog(
        vm.weightKg,
        onAdd = { type, label, minutes, kcal -> vm.addExercise(type, label, minutes, kcal) { exerciseOpen = false } },
        onDismiss = { exerciseOpen = false },
    )

    toDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(tr("Remover item?")) },
            text = { Text(tr("{0} será removido do diário.", item.name ?: tr("Item"))) },
            confirmButton = { TextButton(onClick = { vm.deleteItem(item.id); toDelete = null }) { Text(tr("Remover"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(tr("Cancelar")) } },
        )
    }
}

@Composable
private fun DayHeader(
    date: LocalDate,
    loading: Boolean,
    onChange: (Long) -> Unit,
    onToday: () -> Unit,
    onGoals: () -> Unit,
) {
    val label = when (date) {
        LocalDate.now() -> tr("Hoje")
        LocalDate.now().minusDays(1) -> tr("Ontem")
        else -> date.format(DateTimeFormatter.ofPattern(tr("EEE, dd/MM"), com.fitcrat.app.i18n.I18n.locale))
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tr("Dia anterior")) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (date != LocalDate.now()) TextButton(onClick = onToday) { Text(tr("Voltar para hoje")) }
            else if (loading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        }
        IconButton(onClick = { onChange(1) }, enabled = date.isBefore(LocalDate.now())) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Próximo dia")) }
        IconButton(onClick = onGoals) { Icon(Icons.Filled.Settings, tr("Metas")) }
    }
}

@Composable
private fun SummaryCard(
    kcal: Double, kcalGoal: Int,
    protein: Double, proteinGoal: Int,
    carbs: Double, carbsGoal: Int,
    fats: Double, fatsGoal: Int,
    goalsSaved: Boolean,
    onEditGoals: () -> Unit,
) {
    val remaining = kcalGoal - kcal.roundToInt()
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${kcal.roundToInt()}", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = if (remaining < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                Text(" / $kcalGoal kcal", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
            }
            ProgressBar(kcal / kcalGoal.coerceAtLeast(1), if (remaining < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            Text(
                if (remaining >= 0) tr("Restam {0} kcal", remaining) else tr("{0} kcal acima da meta", -remaining),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Macro(tr("Proteína"), protein, proteinGoal, Color(0xFF6C8CFF), Modifier.weight(1f))
                Macro(tr("Carbo"), carbs, carbsGoal, Color(0xFFFF9F43), Modifier.weight(1f))
                Macro(tr("Gordura"), fats, fatsGoal, Color(0xFFFFD43B), Modifier.weight(1f))
            }
            if (!goalsSaved) {
                TextButton(onClick = onEditGoals) { Text(tr("Defina suas metas pelo seu perfil")) }
            }
        }
    }
}

@Composable
private fun ProgressBar(fraction: Double, color: Color) {
    LinearProgressIndicator(
        progress = { fraction.toFloat().coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(8.dp),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
    )
}

@Composable
private fun Macro(label: String, value: Double, goal: Int, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ProgressBar(value / goal.coerceAtLeast(1), color)
        Text("${value.roundToInt()} / $goal g", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun WaterCard(ml: Int, goalMl: Int, onAdd: (Int) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.WaterDrop, null, tint = Blue)
                Text(tr(" Água"), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("$ml / $goalMl ml", color = Blue, fontWeight = FontWeight.Bold)
            }
            ProgressBar(ml / goalMl.coerceAtLeast(1).toDouble(), Blue)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onAdd(-250) }, enabled = ml > 0, modifier = Modifier.weight(1f)) { Text("−250") }
                OutlinedButton(onClick = { onAdd(250) }, modifier = Modifier.weight(1f)) { Text("+250") }
                OutlinedButton(onClick = { onAdd(500) }, modifier = Modifier.weight(1f)) { Text("+500") }
            }
        }
    }
}

@Composable
private fun MealSection(name: String, meals: List<MealDto>, onAdd: () -> Unit, onDelete: (MealItemDto) -> Unit) {
    val items = meals.flatMap { it.items }
    val kcal = items.sumOf { it.calories ?: 0.0 }.roundToInt()
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, bottom = 8.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, fontWeight = FontWeight.Bold)
                    if (items.isNotEmpty()) Text("$kcal kcal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onAdd) { Icon(Icons.Filled.Add, tr("Adicionar em {0}", name), tint = MaterialTheme.colorScheme.primary) }
            }
            items.forEach { item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name ?: tr("Item"))
                        item.portion_desc?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Text("${(item.calories ?: 0.0).roundToInt()} kcal")
                    IconButton(onClick = { onDelete(item) }) { Icon(Icons.Filled.Close, tr("Remover"), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}
