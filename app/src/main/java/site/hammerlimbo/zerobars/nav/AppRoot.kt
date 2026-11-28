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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
@Serializable data class ChatRoute(val chatId: String = "", val mode: String = "assistant")
@Serializable data class GuideRoute(val id: String)
@Serializable object StatusRoute
@Serializable object DevRoute
@Serializable object MemoryRoute

@Composable
fun AppRoot(container: AppContainer, showIntro: Boolean) {
    val imperial by container.prefs.imperial.collectAsStateWithLifecycle()
    androidx.compose.runtime.CompositionLocalProvider(site.hammerlimbo.zerobars.core.geo.LocalImperial provides imperial) { AppContent(container, showIntro) }
}

@Composable
private fun AppContent(container: AppContainer, showIntro: Boolean) {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    var intro by rememberSaveable { mutableStateOf(showIntro) }
    var onboard by rememberSaveable { mutableStateOf(!container.prefs.onboarded) }
    val dial: () -> Unit = {
        ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${container.emergencyNumber}")))
    }
    // Back never pops the home screen itself: a double tap on ← (or a keyboard's Space on a focused ←) left a blank app.
    val back: () -> Unit = { if (nav.previousBackStackEntry != null) nav.popBackStack() }
    val open by site.hammerlimbo.zerobars.MainActivity.pendingOpen.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(open) {
        if (open == site.hammerlimbo.zerobars.MainActivity.OPEN_ASK) {
            nav.navigate(TrailRoute(TrailTab.Ask.name)) { popUpTo<HomeRoute> { inclusive = false } }
            site.hammerlimbo.zerobars.MainActivity.pendingOpen.value = null
        }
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
                    openModeChat = { id, mode -> nav.navigate(ChatRoute(id.orEmpty(), mode)) },
                    openGuide = { nav.navigate(GuideRoute(it)) },
                    openStatus = { nav.navigate(StatusRoute) },
                    openDeveloper = { nav.navigate(DevRoute) },
                )
            }
            composable<DevRoute> {
                val online by container.connectivity.online.collectAsStateWithLifecycle()
                Box(Modifier.fillMaxSize().background(LocalZb.current.paper).statusBarsPadding()) {
                    site.hammerlimbo.zerobars.feature.dev.DeveloperScreen(container, online, onBack = back)
                }
            }
            composable<ChatRoute> { entry ->
                val r = entry.toRoute<ChatRoute>()
                site.hammerlimbo.zerobars.feature.assistant.ChatScreen(
                    container = container,
                    chatId = r.chatId,
                    mode = site.hammerlimbo.zerobars.feature.assistant.ChatMode.of(r.mode),
                    openGuide = { nav.navigate(GuideRoute(it)) },
                    openStatus = { nav.navigate(StatusRoute) },
                    onBack = back,
                    openTriage = { nav.navigate(TrailRoute(TrailTab.Triage.name)) },
                    openSos = { nav.navigate(TrailRoute(TrailTab.Sos.name)) },
                    dialEmergency = dial,
                    openMemory = { nav.navigate(MemoryRoute) },
                )
            }
            composable<GuideRoute> { entry ->
                site.hammerlimbo.zerobars.feature.assistant.GuideScreen(container, entry.toRoute<GuideRoute>().id, onBack = back, dialEmergency = dial)
            }
            composable<StatusRoute> {
                site.hammerlimbo.zerobars.feature.assistant.StatusScreen(container, onBack = back)
            }
            composable<MemoryRoute> {
                site.hammerlimbo.zerobars.feature.assistant.MemoryScreen(container, onBack = back)
            }
            composable<TrailRoute> { entry ->
                val route = entry.toRoute<TrailRoute>()
                TrailShell(
                    container = container,
                    startTab = TrailTab.valueOf(route.tab),
                    onExit = back,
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
