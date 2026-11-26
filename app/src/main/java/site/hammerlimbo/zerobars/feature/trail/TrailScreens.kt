package site.hammerlimbo.zerobars.feature.trail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.design.EmptyState
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.design.ZbButtonStyle
import site.hammerlimbo.zerobars.core.design.ZbTopBar

@Composable
fun TripsScreen(container: AppContainer, online: Boolean, openMap: () -> Unit) {
    val p = site.hammerlimbo.zerobars.core.design.LocalZb.current
    val trips by container.trips.trips.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ZbTopBar("Trips", online)
        if (trips.isEmpty()) {
            EmptyState(
                "No trip packs yet",
                "A trip pack is made while you have signal: the trail, an offline map, water, bail-out points and a short " +
                    "brief. Once it is saved, everything here works with no signal.",
            )
        } else {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                site.hammerlimbo.zerobars.core.design.HeavyRule()
                trips.forEach { t ->
                    androidx.compose.foundation.layout.Row(
                        Modifier.padding(top = 16.dp, bottom = 10.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        if (t.offlineReady) site.hammerlimbo.zerobars.core.design.Stamp("Offline ready · ${formatBytes(t.bytesOnDisk)} on this phone")
                        else site.hammerlimbo.zerobars.core.design.Stamp("Not ready: parts missing", color = p.modInk)
                    }
                    TripCard(t, onOpen = openMap)
                    if (t.pack.weatherSummary.isNotBlank()) {
                        androidx.compose.material3.Text(
                            t.pack.weatherSummary, Modifier.padding(top = 10.dp),
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = p.ink2,
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun MapScreen(container: AppContainer, online: Boolean, openSos: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ZbTopBar("Map", online)
        EmptyState(
            "No offline map yet",
            "The map comes with a trip pack. Save one while you have signal and it opens here in airplane mode.",
        ) { ZbButton("Draft SOS", openSos, style = ZbButtonStyle.Line, icon = R.drawable.ic_sms) }
    }
}

@Composable
fun AskScreen(container: AppContainer, online: Boolean) {
    Column(Modifier.fillMaxSize()) {
        ZbTopBar("Ask", online)
        EmptyState(
            "Ask about your trail",
            "Questions are answered on this phone from your trip pack, with no signal. Save a trip pack first so the " +
                "answers know your trail.",
        )
    }
}

@Composable
fun TriageScreen(container: AppContainer, online: Boolean, openSos: () -> Unit, dialEmergency: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ZbTopBar("Triage", online)
        EmptyState(
            "What happened?",
            "Triage asks one question at a time and tells you what to do now and when to get help. " +
                "Guidance only — not a diagnosis. Call emergency services if in doubt.",
        ) {
            Column {
                ZbButton("Call ${container.emergencyNumber}", dialEmergency, style = ZbButtonStyle.LineAlarm, icon = R.drawable.ic_call)
                Spacer(Modifier.height(10.dp))
                ZbButton("Draft SOS", openSos, style = ZbButtonStyle.Line, icon = R.drawable.ic_sms)
            }
        }
    }
}

@Composable
fun LogScreen(container: AppContainer, online: Boolean, openDeveloper: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ZbTopBar("Log", online)
        EmptyState(
            "Nothing logged yet",
            "Your questions, triage sessions and SOS drafts appear here, with where each answer was made.",
        ) { ZbButton("Developer details", openDeveloper, style = ZbButtonStyle.Line) }
    }
}

@Composable
fun SosScreen(container: AppContainer, online: Boolean, onBack: () -> Unit, dialEmergency: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ZbTopBar("SOS message", online, onBack = onBack)
        EmptyState(
            "Draft an SOS text",
            "A message of at most 160 characters with your exact coordinates, drafted on this phone and sent from " +
                "your Messages app.",
        ) { ZbButton("Call ${container.emergencyNumber}", dialEmergency, style = ZbButtonStyle.LineAlarm, icon = R.drawable.ic_call) }
    }
}
