package com.fitcrat.app.ui.nutrition

import com.fitcrat.app.i18n.tr
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcrat.app.data.FoodDto
import com.fitcrat.app.nutrition.NutritionMath
import kotlin.math.max
import kotlin.math.roundToInt

private val CATEGORY_LABELS get() = mapOf(
    "grains" to tr("Cereais"), "proteins" to tr("Proteínas"), "dairy" to tr("Laticínios"), "fruits" to tr("Frutas"),
    "vegetables" to tr("Verduras"), "fats" to tr("Gorduras"), "beverages" to tr("Bebidas"), "sweets" to tr("Doces"),
    "prepared" to tr("Preparações"), "fast_food" to tr("Fast food"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFoodSheet(vm: NutritionViewModel, initialMeal: String, onDismiss: () -> Unit, initialMode: String = "ai", autoCamera: Boolean = false) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var meal by rememberSaveable { mutableStateOf(initialMeal) }
    var mode by rememberSaveable { mutableStateOf(initialMode) } // ai (padrão: foto do prato) | search | manual
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<FoodDto?>(null) }
    var portions by remember { mutableStateOf(1.0) }

    val results by vm.searchResults.collectAsStateWithLifecycle()
    val popular by vm.popular.collectAsStateWithLifecycle()
    val searching by vm.searching.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.loadPopular(); vm.setQuery(query) }
    fun close() { vm.setQuery(""); onDismiss() }

    ModalBottomSheet(onDismissRequest = ::close, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding().imePadding().heightIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(tr("Adicionar alimento"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NutritionMath.MEAL_ORDER) { name ->
                    FilterChip(selected = meal == name, onClick = { meal = name }, label = { Text(tr(name)) })
                }
            }

            val food = selected
            if (food != null) {
                FoodDetail(
                    food = food, portions = portions, meal = meal, saving = saving,
                    onPortions = { portions = it },
                    onBack = { selected = null },
                    onAdd = { vm.addFood(meal, food, portions, ::close) },
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == "ai", onClick = { mode = "ai" },
                        label = { Text(tr("Foto com IA"), fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Filled.PhotoCamera, null, Modifier.size(18.dp)) },
                    )
                    FilterChip(selected = mode == "search", onClick = { mode = "search" }, label = { Text(tr("Buscar")) })
                    FilterChip(selected = mode == "manual", onClick = { mode = "manual" }, label = { Text(tr("Manual")) })
                }
                if (mode == "ai") {
                    AiPane(vm, meal, saving, ::close, autoCamera = autoCamera)
                } else if (mode == "manual") {
                    ManualForm(meal, saving, vm, ::close)
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it; vm.setQuery(it) },
                        label = { Text(tr("Ex.: arroz, banana, frango")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val showingSearch = query.trim().length >= 2
                    val list = if (showingSearch) results else popular
                    if (!showingSearch && popular.isNotEmpty()) {
                        Text(tr("Mais usados por você"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    when {
                        searching -> CircularProgressIndicator(Modifier.size(24.dp).align(Alignment.CenterHorizontally), strokeWidth = 2.dp)
                        showingSearch && list.isEmpty() -> Text(
                            tr("Nenhum alimento encontrado. Use a aba Manual para cadastrar."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        else -> LazyColumn(Modifier.weight(1f, fill = false)) {
                            items(list, key = { it.id }) { f ->
                                FoodRow(f) { selected = f; portions = 1.0 }
                                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun FoodRow(food: FoodDto, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(food.name)
            Text(
                listOfNotNull(food.serving_desc, CATEGORY_LABELS[food.category] ?: food.category).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text("${(food.calories ?: 0.0).roundToInt()} kcal", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun FoodDetail(
    food: FoodDto, portions: Double, meal: String, saving: Boolean,
    onPortions: (Double) -> Unit, onBack: () -> Unit, onAdd: () -> Unit,
) {
    fun v(x: Double?) = (x ?: 0.0) * portions
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text(food.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                tr("Porção de referência: {0} • {1}", food.serving_desc ?: tr("1 porção"), food.source ?: "TACO"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            MacroValue(tr("Calorias"), "${v(food.calories).roundToInt()}", "kcal")
            MacroValue(tr("Proteína"), "%.1f".format(v(food.protein_g)), "g")
            MacroValue(tr("Carbo"), "%.1f".format(v(food.carbs_g)), "g")
            MacroValue(tr("Gordura"), "%.1f".format(v(food.fats_g)), "g")
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            OutlinedButton(onClick = { onPortions(max(0.5, portions - 0.5)) }, enabled = portions > 0.5) { Text("−") }
            Column(Modifier.padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(NutritionViewModel.formatPortions(portions), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(if (portions == 1.0) tr("porção") else tr("porções"), style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = { onPortions(portions + 0.5) }, enabled = portions < 20) { Text("+") }
        }
        Button(onClick = onAdd, enabled = !saving, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(tr("Adicionar em {0}", tr(meal)), fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(tr("Voltar à busca")) }
    }
}

@Composable
private fun MacroValue(label: String, value: String, unit: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("$label ($unit)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ManualForm(meal: String, saving: Boolean, vm: NutritionViewModel, onDone: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    var carbs by rememberSaveable { mutableStateOf("") }
    var fats by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val decimal = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(name, { name = it.take(100) }, label = { Text(tr("Nome do alimento")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(kcal, { kcal = it }, label = { Text(tr("Calorias (kcal)")) }, singleLine = true, keyboardOptions = decimal, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(protein, { protein = it }, label = { Text(tr("Prot. (g)")) }, singleLine = true, keyboardOptions = decimal, modifier = Modifier.weight(1f))
            OutlinedTextField(carbs, { carbs = it }, label = { Text(tr("Carbo (g)")) }, singleLine = true, keyboardOptions = decimal, modifier = Modifier.weight(1f))
            OutlinedTextField(fats, { fats = it }, label = { Text(tr("Gord. (g)")) }, singleLine = true, keyboardOptions = decimal, modifier = Modifier.weight(1f))
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                val k = NutritionMath.parseDecimal(kcal)
                val p = if (protein.isBlank()) 0.0 else NutritionMath.parseDecimal(protein)
                val c = if (carbs.isBlank()) 0.0 else NutritionMath.parseDecimal(carbs)
                val f = if (fats.isBlank()) 0.0 else NutritionMath.parseDecimal(fats)
                error = when {
                    name.isBlank() -> tr("Informe o nome.")
                    k == null || k < 0 || k > 5000 -> tr("Calorias inválidas (0 a 5000).")
                    p == null || c == null || f == null || p < 0 || c < 0 || f < 0 -> tr("Macros inválidos.")
                    else -> null
                }
                if (error == null) vm.addManual(meal, name, k!!.roundToInt(), p!!, c!!, f!!, onDone)
            },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(tr("Adicionar em {0}", tr(meal)), fontWeight = FontWeight.Bold) }
    }
}
