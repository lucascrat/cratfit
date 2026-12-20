package com.fitcrat.app.ui.nav

import com.fitcrat.app.i18n.trKey

import com.fitcrat.app.i18n.tr
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fitcrat.app.data.User
import com.fitcrat.app.ui.fasting.FastingScreen
import com.fitcrat.app.ui.gym.GymScreen
import com.fitcrat.app.ui.home.HomeScreen
import com.fitcrat.app.ui.personal.PersonalScreen
import com.fitcrat.app.ui.profile.ProfileScreen
import com.fitcrat.app.ui.social.SocialScreen
import com.fitcrat.app.ui.nutrition.NutritionScreen
import com.fitcrat.app.ui.run.RunScreen
import com.fitcrat.app.ui.monetization.findActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Tab(val route: String, private val labelPt: String, val icon: ImageVector, private val soonPt: String) {
    Home("home", trKey("Início"), Icons.Filled.Home, trKey("Resumo do dia: calorias, treino e última corrida.")),
    Run("run", trKey("Corrida"), Icons.AutoMirrored.Filled.DirectionsRun, trKey("Gravação por GPS com mapa e histórico.")),
    Nutrition("nutrition", trKey("Nutrição"), Icons.Filled.Restaurant, trKey("Diário alimentar, contagem de calorias e água.")),
    Gym("gym", trKey("Treino"), Icons.Filled.FitnessCenter, trKey("Biblioteca de exercícios, treino ativo e histórico.")),
    Profile("profile", trKey("Perfil"), Icons.Filled.Person, "");

    val label get() = tr(labelPt)
    val soon get() = tr(soonPt)
}

@Composable
fun MainShell(user: User, onLogout: () -> Unit) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    // Gravando uma atividade: a barra de abas some e o mapa ocupa a tela inteira (como no Strava).
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.fitcrat.app.FitCratApp
    val run by app.container.runTracker.state.collectAsState()
    val hideBar = current == Tab.Run.route && run.phase != com.fitcrat.app.run.RunPhase.Idle
    // freemium: saldo de moedas, loja do Google Play e vídeo premiado pré-carregado
    androidx.compose.runtime.LaunchedEffect(user.id) { app.container.monetization.start(user.id) }
    com.fitcrat.app.ui.monetization.MonetizationHost()
    // pausas naturais do plano grátis: ao fechar os detalhes de uma atividade ou a evolução, e ao salvar o treino
    val activity = androidx.compose.ui.platform.LocalContext.current.findActivity()
    val pause: (Long) -> Unit = { wait ->
        scope.launch { delay(wait); if (app.container.runTracker.state.value.phase == com.fitcrat.app.run.RunPhase.Idle) activity?.let(app.container.monetization::naturalBreak) }
    }
    var previous by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(current) {
        if ((previous == "activity/{id}" || previous == "progress/{type}") && Tab.entries.any { it.route == current }) pause(400)
        previous = current
    }
    // atividades feitas sem internet: envia ao abrir e assim que a conexão voltar
    androidx.compose.runtime.LaunchedEffect(user.id) {
        app.networkAvailable().collect { app.container.activities.syncPending() }
    }
    val recovered by app.container.runRecovered.collectAsState()
    if (recovered) androidx.compose.material3.AlertDialog(
        onDismissRequest = {},
        title = { Text(tr("Atividade recuperada")) },
        text = {
            Text(
                tr("O app foi fechado durante uma atividade. Guardamos %.2f km em %s. Você pode continuar de onde parou ou finalizar e salvar.")
                    .format(run.distanceM / 1000, com.fitcrat.app.run.RunMath.formatDuration(run.elapsedSec)),
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                app.container.runRecovered.value = false
                nav.navigate(Tab.Run.route) { popUpTo(Tab.Home.route) { saveState = true }; launchSingleTop = true; restoreState = true }
            }) { Text(tr("Ver atividade")) }
        },
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // Cada tela já aplica o espaço da barra de status; sem isso ele era somado duas vezes.
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        bottomBar = {
            AnimatedVisibility(!hideBar, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            Column {
            // plano grátis: banner do AdMob acima das abas (some no Premium)
            com.fitcrat.app.ui.monetization.AdBanner()
            NavigationBar(containerColor = androidx.compose.ui.graphics.Color.White, tonalElevation = 0.dp) {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab.route,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo(Tab.Home.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
            }
            }
        },
    ) { padding ->
        NavHost(
            nav, startDestination = Tab.Home.route, modifier = Modifier.padding(padding),
            // transições suaves entre telas
            enterTransition = { fadeIn(tween(240)) + slideInVertically(tween(280)) { it / 24 } },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(240)) },
            popExitTransition = { fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 24 } },
        ) {
            Tab.entries.filter { it != Tab.Home && it != Tab.Profile && it != Tab.Run && it != Tab.Nutrition && it != Tab.Gym }.forEach { tab ->
                composable(tab.route) { ComingSoon(tab.label, tab.soon) }
            }
            composable(Tab.Home.route) {
                HomeScreen(
                    user.name,
                    onOpenProfile = { nav.navigate(Tab.Profile.route) { launchSingleTop = true } },
                    onOpenPersonal = { nav.navigate("personal") { launchSingleTop = true } },
                    onOpenFasting = { nav.navigate("fasting") { launchSingleTop = true } },
                    onOpenSocial = { nav.navigate("social") { launchSingleTop = true } },
                    onSnapMeal = {
                        app.container.openSnap.value = true
                        nav.navigate(Tab.Nutrition.route) { popUpTo(Tab.Home.route) { saveState = true }; launchSingleTop = true; restoreState = true }
                    },
                )
            }
            val openActivity: (String) -> Unit = { nav.navigate("activity/$it") }
            composable("social") { SocialScreen(onBack = { nav.popBackStack() }, onOpenUser = { nav.navigate("user/$it") }, onOpenActivity = openActivity) }
            composable("user/{id}") { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                com.fitcrat.app.ui.social.UserProfileScreen(id, onBack = { nav.popBackStack() }, onOpenUser = { nav.navigate("user/$it") }, onOpenActivity = openActivity)
            }
            composable("activity/{id}") { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                com.fitcrat.app.ui.activity.ActivityDetailScreen(
                    id, onBack = { nav.popBackStack() }, onOpenUser = { nav.navigate("user/$it") },
                    onOpenFeed = { nav.navigate("social") { launchSingleTop = true } },
                )
            }
            composable("fasting") { FastingScreen(onBack = { nav.popBackStack() }) }
            composable("personal") { PersonalScreen(onBack = { nav.popBackStack() }) }
            composable(Tab.Run.route) { RunScreen(onOpenProgress = { nav.navigate("progress/$it") }, onOpenActivity = openActivity, onOpenFeed = { nav.navigate("social") { launchSingleTop = true } }, onOpenCoach = { nav.navigate("coach") { launchSingleTop = true } }) }
            composable("coach") {
                com.fitcrat.app.ui.coach.CoachScreen(onBack = { nav.popBackStack() }, onStart = {
                    nav.navigate(Tab.Run.route) { popUpTo(Tab.Run.route) { inclusive = false }; launchSingleTop = true }
                })
            }
            composable("progress/{type}") { entry ->
                com.fitcrat.app.ui.progress.ProgressScreen(entry.arguments?.getString("type") ?: "running", onBack = { nav.popBackStack() }, onOpenActivity = openActivity)
            }
            composable(Tab.Nutrition.route) { NutritionScreen() }
            composable(Tab.Gym.route) { GymScreen(onWorkoutSaved = { pause(1500) }) }
            composable(Tab.Profile.route) { ProfileScreen(user, onLogout, onOpenPublic = { nav.navigate("user/${user.id}") }) }
        }
    }
}

@Composable
private fun ComingSoon(title: String, description: String) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(description, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(tr("Em construção"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
    }
}
