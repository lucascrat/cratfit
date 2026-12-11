package com.fitcrat.app.ui.nav

import androidx.compose.foundation.layout.Arrangement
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

private enum class Tab(val route: String, val label: String, val icon: ImageVector, val soon: String) {
    Home("home", "Início", Icons.Filled.Home, "Resumo do dia: calorias, treino e última corrida."),
    Run("run", "Corrida", Icons.AutoMirrored.Filled.DirectionsRun, "Gravação por GPS com mapa e histórico."),
    Nutrition("nutrition", "Nutrição", Icons.Filled.Restaurant, "Diário alimentar, contagem de calorias e água."),
    Gym("gym", "Treino", Icons.Filled.FitnessCenter, "Biblioteca de exercícios, treino ativo e histórico."),
    Profile("profile", "Perfil", Icons.Filled.Person, ""),
}

@Composable
fun MainShell(user: User, onLogout: () -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // Cada tela já aplica o espaço da barra de status; sem isso ele era somado duas vezes.
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        bottomBar = {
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
        },
    ) { padding ->
        NavHost(nav, startDestination = Tab.Home.route, modifier = Modifier.padding(padding)) {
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
                )
            }
            composable("social") { SocialScreen(onBack = { nav.popBackStack() }) }
            composable("fasting") { FastingScreen(onBack = { nav.popBackStack() }) }
            composable("personal") { PersonalScreen(onBack = { nav.popBackStack() }) }
            composable(Tab.Run.route) { RunScreen() }
            composable(Tab.Nutrition.route) { NutritionScreen() }
            composable(Tab.Gym.route) { GymScreen() }
            composable(Tab.Profile.route) { ProfileScreen(user, onLogout) }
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
        Text("Em construção", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
    }
}
