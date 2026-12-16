package site.hammerlimbo.zerobars.feature.trail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Sym

/** Trail mode's destinations. The first five are the navigation bar; SOS opens over them. */
enum class TrailTab(val label: String, val icon: Int, val iconOn: Int) {
    Trips("Trips", R.drawable.ic_hiking, R.drawable.ic_hiking_fill),
    Map("Map", R.drawable.ic_explore, R.drawable.ic_explore_fill),
    Ask("Ask", R.drawable.ic_forum, R.drawable.ic_forum_fill),
    Triage("Triage", R.drawable.ic_medical_services, R.drawable.ic_medical_services_fill),
    Log("Log", R.drawable.ic_history, R.drawable.ic_history_fill),
    Sos("SOS", R.drawable.ic_sms, R.drawable.ic_sms_fill),
    /** Opens Plan trip over the tabs (from Home). */
    Plan("Plan", R.drawable.ic_add, R.drawable.ic_add_fill),
    /** Opens Plan trip already looking for trails near the person. */
    NearMe("Near me", R.drawable.ic_my_location, R.drawable.ic_my_location_fill),
}

private val barTabs = TrailTab.entries.filter { it != TrailTab.Sos && it != TrailTab.Plan && it != TrailTab.NearMe }

@Composable
fun TrailShell(container: AppContainer, startTab: TrailTab, onExit: () -> Unit, dialEmergency: () -> Unit) {
    val p = LocalZb.current
    val online by container.connectivity.online.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(when (startTab) { TrailTab.Sos -> TrailTab.Triage; TrailTab.Plan, TrailTab.NearMe -> TrailTab.Trips; else -> startTab }) }
    var sos by rememberSaveable { mutableStateOf(startTab == TrailTab.Sos) }
    var dev by rememberSaveable { mutableStateOf(false) }
    var plan by rememberSaveable { mutableStateOf(startTab == TrailTab.Plan || startTab == TrailTab.NearMe) }
    val nearMe = startTab == TrailTab.NearMe

    BackHandler {
        when {
            plan -> plan = false
            dev -> dev = false
            sos -> sos = false
            else -> onExit()
        }
    }

    if (plan) {
        Box(Modifier.fillMaxSize().background(p.paper).statusBarsPadding()) {
            PlanTripScreen(container, online, onBack = { plan = false }, onDone = { plan = false; tab = TrailTab.Map }, nearMe = nearMe)
        }
        return
    }

    if (dev) {
        Box(Modifier.fillMaxSize().background(p.paper).statusBarsPadding()) {
            site.hammerlimbo.zerobars.feature.dev.DeveloperScreen(container, online, onBack = { dev = false })
        }
        return
    }

    if (sos) {
        Box(Modifier.fillMaxSize().background(p.paper).statusBarsPadding()) {
            SosScreen(container, online, onBack = { sos = false }, dialEmergency = dialEmergency)
        }
        return
    }

    Scaffold(
        containerColor = p.paper,
        bottomBar = {
            Column {
                Hairline()
                NavigationBar(containerColor = p.paper, tonalElevation = androidx.compose.ui.unit.Dp(0f)) {
                    barTabs.forEach { t ->
                        val selected = t == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { tab = t },
                            icon = { Sym(if (selected) t.iconOn else t.icon) },
                            label = {
                                Text(t.label, style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight(700) else FontWeight(500)))
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = if (p.dark) p.moss else p.forest,
                                selectedTextColor = p.ink,
                                indicatorColor = p.greenTint,
                                unselectedIconColor = p.ink2,
                                unselectedTextColor = p.ink2,
                            ),
                        )
                    }
                }
            }
        },
    ) { inner ->
        AnimatedContent(
            targetState = tab,
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(90)) },
            modifier = Modifier.padding(inner), // inner already holds the status bar: adding it again left a gap above every tab
            label = "trail-tab",
        ) { t ->
            when (t) {
                TrailTab.Trips -> TripsScreen(container, online, openMap = { id -> container.prefs.setActiveTrip(id); tab = TrailTab.Map }, openPlan = { plan = true })
                TrailTab.Map -> MapScreen(container, online, openSos = { sos = true })
                TrailTab.Ask -> AskScreen(container, online, openTriage = { tab = TrailTab.Triage })
                TrailTab.Triage -> TriageScreen(container, online, openSos = { sos = true }, dialEmergency = dialEmergency)
                TrailTab.Log -> LogScreen(container, online, openDeveloper = { dev = true })
                TrailTab.Sos, TrailTab.Plan, TrailTab.NearMe -> Unit
            }
        }
    }
}
