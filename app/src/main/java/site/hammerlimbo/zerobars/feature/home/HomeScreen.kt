package site.hammerlimbo.zerobars.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.selection.toggleable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.ai.AiStatusLine
import site.hammerlimbo.zerobars.core.design.BarsMark
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.HeavyRule
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.SignalChip
import site.hammerlimbo.zerobars.core.design.Stamp
import site.hammerlimbo.zerobars.feature.trail.TripCard
import site.hammerlimbo.zerobars.core.design.Sym
import site.hammerlimbo.zerobars.core.design.Wordmark
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.design.ZbButtonStyle
import site.hammerlimbo.zerobars.core.prefs.Prefs
import site.hammerlimbo.zerobars.feature.trail.TrailTab

@Composable
fun HomeScreen(container: AppContainer, openTrail: (TrailTab) -> Unit, dialEmergency: () -> Unit) {
    val p = LocalZb.current
    val online by container.connectivity.online.collectAsStateWithLifecycle()
    val notify by container.prefs.notifyModes.collectAsStateWithLifecycle()
    val trips by container.trips.trips.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(p.paper).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(start = 16.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarsMark(Modifier.size(width = 30.dp, height = 26.dp), color = if (p.dark) p.mint else p.forest)
            Spacer(Modifier.width(10.dp))
            Wordmark()
            Spacer(Modifier.weight(1f))
            SignalChip(online)
        }
        HeavyRule()
        AiStatusLine(container.ai)
        Hairline()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
                Text("Something wrong out here?", style = MaterialTheme.typography.displaySmall, color = p.ink)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Triage, an SOS text and your map all work with no signal.",
                    style = MaterialTheme.typography.bodyLarge, color = p.ink2,
                )
                Spacer(Modifier.height(18.dp))
                ZbButton("Start triage", { openTrail(TrailTab.Triage) }, style = ZbButtonStyle.Alarm,
                    icon = R.drawable.ic_medical_services_fill, height = 64.dp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ZbButton("Draft SOS", { openTrail(TrailTab.Sos) }, Modifier.weight(1f), ZbButtonStyle.Line, R.drawable.ic_sms)
                    ZbButton("Call ${container.emergencyNumber}", dialEmergency, Modifier.weight(1f), ZbButtonStyle.LineAlarm, R.drawable.ic_call)
                }
                Spacer(Modifier.height(16.dp))
                Hairline()
                Row(Modifier.height(IntrinsicSize.Min)) {
                    LoopStep("1", "Triage", "on this phone, step by step", Modifier.weight(1f))
                    LoopDivider()
                    LoopStep("2", "SOS", "a text with your exact spot", Modifier.weight(1f))
                    LoopDivider()
                    LoopStep("3", "Re-check", "online when signal returns", Modifier.weight(1f))
                }
            }
            HeavyRule(Modifier.padding(top = 8.dp))
            val trip = container.activeTrip.collectAsStateWithLifecycle().value
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Trail mode", style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp), color = p.ink)
                Spacer(Modifier.weight(1f))
                if (trip?.offlineReady == true) Stamp("Offline ready")
            }
            if (trip != null) TripCard(trip, onOpen = { openTrail(TrailTab.Map) }, Modifier.padding(horizontal = 20.dp))
            else TrailPanel(onOpen = { openTrail(TrailTab.Trips) })
            Text(
                "Coming soon", Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight(700)), color = p.ink2,
            )
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComingSoon(Prefs.Mode.Flight, R.drawable.ic_flight, Prefs.Mode.Flight in notify, Modifier.weight(1f)) { container.prefs.toggleNotify(it) }
                ComingSoon(Prefs.Mode.Disaster, R.drawable.ic_flood, Prefs.Mode.Disaster in notify, Modifier.weight(1f)) { container.prefs.toggleNotify(it) }
                ComingSoon(Prefs.Mode.RemoteWork, R.drawable.ic_engineering, Prefs.Mode.RemoteWork in notify, Modifier.weight(1f)) { container.prefs.toggleNotify(it) }
            }
            val ctx = androidx.compose.ui.platform.LocalContext.current
            Text(
                "Privacy policy", Modifier.padding(start = 20.dp, top = 22.dp).heightIn(min = 48.dp)
                    .clickable { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://zerobars-ai.web.app/privacy"))) }
                    .padding(vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium.copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline), color = p.moss,
            )
            Text(
                "Guidance only — not a diagnosis. Call emergency services if in doubt. Map data © OpenStreetMap contributors.",
                Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall, color = p.ink3,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun LoopStep(n: String, title: String, body: String, modifier: Modifier) {
    val p = LocalZb.current
    Column(modifier.padding(top = 12.dp, bottom = 14.dp, end = 8.dp, start = if (n == "1") 0.dp else 10.dp)) {
        Row {
            Text(n, style = MaterialTheme.typography.titleSmall, color = p.moss)
            Spacer(Modifier.width(4.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = p.ink)
        }
        Text(body, style = MaterialTheme.typography.bodySmall, color = p.ink2)
    }
}

@Composable
private fun LoopDivider() = Box(Modifier.width(1.dp).fillMaxHeight().background(LocalZb.current.rule))

@Composable
private fun TrailPanel(onOpen: () -> Unit) {
    val p = LocalZb.current
    Surface(
        onClick = onOpen,
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = p.paper,
        border = BorderStroke(1.5.dp, p.ink),
    ) {
        Row(Modifier.padding(16.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Trips", style = MaterialTheme.typography.titleLarge, color = p.ink)
                Text(
                    "Prepare a trip pack while you have signal: the trail, an offline map, water and bail-out points.",
                    style = MaterialTheme.typography.bodyMedium, color = p.ink2,
                )
            }
            Sym(R.drawable.ic_chevron_right, tint = p.moss, size = 28.dp)
        }
    }
}

@Composable
private fun ComingSoon(mode: Prefs.Mode, icon: Int, on: Boolean, modifier: Modifier, toggle: (Prefs.Mode) -> Unit) {
    val p = LocalZb.current
    Column(
        modifier
            .heightIn(min = 84.dp)
            .drawBehind {
                drawRoundRect(
                    color = if (on) p.moss else p.ink3,
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
                    cornerRadius = CornerRadius(10.dp.toPx()),
                )
            }
            .toggleable(value = on, role = Role.Switch, onValueChange = { toggle(mode) })
            .semantics { stateDescription = if (on) "You'll be told when it's ready" else "Tap to be told when it's ready" }
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Sym(icon, tint = p.ink3)
        Text(mode.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight(700)), color = p.ink2)
        Text(if (on) "We'll tell you" else "Notify me", style = MaterialTheme.typography.labelSmall, color = if (on) p.moss else p.ink3)
    }
}
