package com.fitcrat.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitcrat.app.ui.auth.AuthViewModel
import com.fitcrat.app.ui.auth.LoginScreen
import com.fitcrat.app.ui.nav.MainShell
import com.fitcrat.app.ui.onboarding.OnboardingScreen
import com.fitcrat.app.ui.theme.FitCratTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.fitcrat.app.i18n.I18n.load(this)
        // tema claro: ícones escuros nas barras do sistema, mesmo se o celular estiver no modo escuro
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        // anúncios (plano grátis): consentimento e início do SDK do AdMob
        com.fitcrat.app.monetization.Ads.init(this)
        setContent {
            FitCratTheme {
                val authVm: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
                val user = authVm.user.collectAsStateWithLifecycle().value
                if (user == null) {
                    LoginScreen(authVm)
                } else if (user.onboarding_completed != true) {
                    OnboardingScreen(onLogout = authVm::logout)
                } else {
                    MainShell(user = user, onLogout = authVm::logout)
                }
            }
        }
    }
}
