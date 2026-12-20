package com.fitcrat.app.ui.profile

import com.fitcrat.app.i18n.tr
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitcrat.app.data.User
import com.fitcrat.app.nutrition.FitnessGoal

@Composable
fun ProfileScreen(user: User, onLogout: () -> Unit, onOpenPublic: () -> Unit = {}, vm: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory)) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.messageShown() } }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            com.fitcrat.app.ui.theme.HeroImage(com.fitcrat.app.ui.theme.Photos.Barbell, height = 190.dp) {
                Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                    com.fitcrat.app.ui.social.Avatar(user.avatar_url, user.name, 64.dp, androidx.compose.ui.Modifier.clickable(onClick = onOpenPublic), ring = true)
                    Text(
                        user.name ?: tr("Atleta"), style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White,
                    )
                    Text(
                        user.email, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f),
                        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }

            // atalho para o perfil público: foto, seguidores e posts
            Card(onClick = onOpenPublic, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = androidx.compose.ui.graphics.Color.White)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Meu perfil na comunidade"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(tr("Foto, bio, seguidores e suas atividades postadas"), style = MaterialTheme.typography.bodySmall)
                    }
                    Text("›", style = MaterialTheme.typography.headlineMedium)
                }
            }

            com.fitcrat.app.ui.monetization.PlanCard()

            if (ui.loading) {
                Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() }
            } else {
                ui.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = vm::load) { Text(tr("Tentar de novo")) }
                }
                Form(vm, ui)
            }

            LanguageSettings()
            VoiceSettings()

            OutlinedButton(onClick = onLogout, Modifier.fillMaxWidth()) { Text(tr("Sair da conta")) }
            com.fitcrat.app.ui.monetization.PrivacyLinks()
            com.fitcrat.app.ui.safety.DeleteAccountButton(onDeleted = onLogout)
            Spacer(Modifier.height(8.dp))
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(8.dp))
    }
}

@Composable
private fun Form(vm: ProfileViewModel, ui: ProfileUi) {
    val f = ui.form
    Text(tr("Seus dados"), fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            f.weight, { v -> vm.edit { it.copy(weight = v.take(6)) } }, Modifier.weight(1f), singleLine = true,
            label = { Text(tr("Peso (kg)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
            f.height, { v -> vm.edit { it.copy(height = v.take(6)) } }, Modifier.weight(1f), singleLine = true,
            label = { Text(tr("Altura (cm)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
    }
    OutlinedTextField(
        f.birth, { v -> vm.edit { it.copy(birth = v.filter { c -> c.isDigit() || c == '/' }.take(10)) } },
        Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Nascimento (dd/mm/aaaa)")) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )

    Text(tr("Sexo"), style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(f.male, { vm.edit { it.copy(male = true) } }, { Text(tr("Masculino")) })
        FilterChip(!f.male, { vm.edit { it.copy(male = false) } }, { Text(tr("Feminino")) })
    }

    Text(tr("Objetivo"), style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FitnessGoal.entries.forEach { g -> FilterChip(f.goal == g, { vm.edit { it.copy(goal = g) } }, { Text(g.label) }) }
    }

    Text(tr("Nível"), style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("beginner" to tr("Iniciante"), "intermediate" to tr("Intermediário"), "advanced" to tr("Avançado")).forEach { (id, label) ->
            FilterChip(f.level == id, { vm.edit { it.copy(level = id) } }, { Text(label) })
        }
    }

    Text(tr("Dias de treino por semana"), style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..7).forEach { d -> FilterChip(f.days == d, { vm.edit { it.copy(days = d) } }, { Text("$d") }) }
    }

    Button(onClick = vm::save, enabled = !ui.saving, modifier = Modifier.fillMaxWidth().height(52.dp)) {
        if (ui.saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        else Text(tr("Salvar perfil"), fontWeight = FontWeight.Bold)
    }

    ui.suggestion?.let { g ->
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Metas sugeridas por dia"), fontWeight = FontWeight.Bold)
                Text(tr("{0} kcal • P {1}g • C {2}g • G {3}g • água {4} ml", g.calories, g.protein, g.carbs, g.fats, g.waterMl))
                TextButton(onClick = vm::applyGoals) { Text(tr("Usar como metas da Nutrição")) }
            }
        }
    }
}
