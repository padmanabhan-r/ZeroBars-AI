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
fun LogScreen(container: AppContainer, online: Boolean, openDeveloper: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ZbTopBar("Log", online)
        EmptyState(
            "Nothing logged yet",
            "Your questions, triage sessions and SOS drafts appear here, with where each answer was made.",
        ) { ZbButton("Developer details", openDeveloper, style = ZbButtonStyle.Line) }
    }
}

