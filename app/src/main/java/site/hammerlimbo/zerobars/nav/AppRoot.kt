package site.hammerlimbo.zerobars.nav

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.LogoIntro
import site.hammerlimbo.zerobars.feature.home.HomeScreen
import site.hammerlimbo.zerobars.feature.trail.TrailShell
import site.hammerlimbo.zerobars.feature.trail.TrailTab

@Serializable object HomeRoute
@Serializable data class TrailRoute(val tab: String = TrailTab.Trips.name)
@Serializable data class ChatRoute(val chatId: String = "")
@Serializable object MemoryRoute

@Composable
fun AppRoot(container: AppContainer, showIntro: Boolean) {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    var intro by rememberSaveable { mutableStateOf(showIntro) }
    var onboard by rememberSaveable { mutableStateOf(!container.prefs.onboarded) }
    val dial: () -> Unit = {
        ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${container.emergencyNumber}")))
    }
    Box(Modifier.fillMaxSize().background(LocalZb.current.paper)) {
        NavHost(nav, startDestination = HomeRoute) {
            composable<HomeRoute> {
                HomeScreen(
                    container = container,
                    openTrail = { tab -> nav.navigate(TrailRoute(tab.name)) },
                    dialEmergency = dial,
                    openChat = { id -> nav.navigate(ChatRoute(id.orEmpty())) },
                    openMemory = { nav.navigate(MemoryRoute) },
                )
            }
            composable<ChatRoute> { entry ->
                site.hammerlimbo.zerobars.feature.assistant.ChatScreen(
                    container = container,
                    chatId = entry.toRoute<ChatRoute>().chatId,
                    onBack = { nav.popBackStack() },
                    openTriage = { nav.navigate(TrailRoute(TrailTab.Triage.name)) },
                    openSos = { nav.navigate(TrailRoute(TrailTab.Sos.name)) },
                    dialEmergency = dial,
                    openMemory = { nav.navigate(MemoryRoute) },
                )
            }
            composable<MemoryRoute> {
                site.hammerlimbo.zerobars.feature.assistant.MemoryScreen(container, onBack = { nav.popBackStack() })
            }
            composable<TrailRoute> { entry ->
                val route = entry.toRoute<TrailRoute>()
                TrailShell(
                    container = container,
                    startTab = TrailTab.valueOf(route.tab),
                    onExit = { nav.popBackStack() },
                    dialEmergency = dial,
                )
            }
        }
        if (onboard) {
            site.hammerlimbo.zerobars.feature.onboarding.OnboardingScreen(container) { container.prefs.onboarded = true; onboard = false }
        }
        AnimatedVisibility(visible = intro, exit = fadeOut(tween(220))) {
            Box(Modifier.fillMaxSize().background(LocalZb.current.paper)) { LogoIntro(onDone = { intro = false }) }
        }
    }
}
