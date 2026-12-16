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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.contentDescription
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
fun HomeScreen(
    container: AppContainer,
    openTrail: (TrailTab) -> Unit,
    dialEmergency: () -> Unit,
    openChat: (String?) -> Unit = {},
    openMemory: () -> Unit = {},
    openModeChat: (String?, String) -> Unit = { id, _ -> openChat(id) },
    openGuide: (String) -> Unit = {},
    openStatus: () -> Unit = {},
    openDeveloper: () -> Unit = {},
) {
    val p = LocalZb.current
    val online by container.connectivity.online.collectAsStateWithLifecycle()
    var tab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(container.prefs.homeTab) }
    val drawer = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.material3.ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModeDrawer(
                current = tab,
                pick = { tab = it; container.prefs.homeTab = it; scope.launch { drawer.close() } },
                openMemory = { scope.launch { drawer.close() }; openMemory() },
                openDeveloper = { scope.launch { drawer.close() }; openDeveloper() },
                openPrivacy = { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://zerobars-ai.web.app/privacy"))) },
            )
        },
    ) {
    Column(Modifier.fillMaxSize().background(p.paper).statusBarsPadding()) {
        // The brand bar follows the phone's font size up to 130%, then holds, so the name never clips or wraps.
        val density = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale.coerceAtMost(1.3f)),
        ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = { scope.launch { drawer.open() } }, shape = androidx.compose.foundation.shape.CircleShape,
                color = androidx.compose.ui.graphics.Color.Transparent,
                modifier = Modifier.size(48.dp).semantics { contentDescription = "Modes and settings" },
            ) { Box(contentAlignment = Alignment.Center) { Sym(R.drawable.ic_menu, tint = p.ink) } }
            Spacer(Modifier.width(4.dp))
            BarsMark(Modifier.size(width = 26.dp, height = 22.dp), color = if (p.dark) p.mint else p.forest)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Wordmark()
                Text(modeTitle(tab) + " mode", style = MaterialTheme.typography.labelMedium, color = p.ink2, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            // Chat modes get the same Auto / Online / On this phone switch as their chats; Trail keeps the signal chip.
            if (site.hammerlimbo.zerobars.feature.assistant.ChatMode.entries.any { it.key == tab }) {
                Spacer(Modifier.width(8.dp))
                site.hammerlimbo.zerobars.feature.assistant.ModelSwitch(container)
            } else SignalChip(online)
        }
        }
        HeavyRule()
        AiStatusLine(container.ai)
        Hairline()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            val chatMode = site.hammerlimbo.zerobars.feature.assistant.ChatMode.entries.firstOrNull { it.key == tab }
            if (chatMode != null) {
                site.hammerlimbo.zerobars.feature.assistant.AssistantHome(
                    container, { id -> openModeChat(id, chatMode.key) }, openMemory, chatMode,
                    openModes = if (chatMode == site.hammerlimbo.zerobars.feature.assistant.ChatMode.Assistant) ({ scope.launch { drawer.open() } }) else null,
                ) {
                    when (chatMode) {
                        site.hammerlimbo.zerobars.feature.assistant.ChatMode.Flight -> site.hammerlimbo.zerobars.feature.assistant.FlightPanel(container)
                        site.hammerlimbo.zerobars.feature.assistant.ChatMode.Disaster -> site.hammerlimbo.zerobars.feature.assistant.DisasterPanel(container, openGuide, openStatus)
                        site.hammerlimbo.zerobars.feature.assistant.ChatMode.Field -> site.hammerlimbo.zerobars.feature.assistant.FieldPanel(container)
                        else -> Unit
                    }
                }
            } else {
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
            val allTrips by container.trips.trips.collectAsStateWithLifecycle()
            val sample = allTrips.firstOrNull { it.pack.tripId in site.hammerlimbo.zerobars.feature.trail.SAMPLE_TRIPS }
            val mine = allTrips.filter { it.pack.tripId !in site.hammerlimbo.zerobars.feature.trail.SAMPLE_TRIPS }
            // The person's own trip, never the bundled sample: the sample sits behind "View the sample trail".
            val current = trip?.takeIf { it.pack.tripId !in site.hammerlimbo.zerobars.feature.trail.SAMPLE_TRIPS } ?: mine.firstOrNull()
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (current != null) "Your trip" else "Your trips", style = MaterialTheme.typography.titleLarge, color = p.ink)
                Spacer(Modifier.weight(1f))
                if (current?.offlineReady == true) Stamp("Offline ready")
            }
            if (current != null) {
                TripCard(current, onOpen = { container.prefs.setActiveTrip(current.pack.tripId); openTrail(TrailTab.Map) }, Modifier.padding(horizontal = 20.dp))
            } else {
                Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().background(p.paper2, RoundedCornerShape(14.dp)).padding(16.dp)) {
                    Text("No trip planned yet", style = MaterialTheme.typography.titleMedium, color = p.ink)
                    Text(
                        "Before you go, while you have signal, save any trail in the world: the map, water, bail-out points, " +
                            "sunset and a short brief. Then it all works with no signal.",
                        style = MaterialTheme.typography.bodyMedium, color = p.ink2,
                    )
                }
            }
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZbButton("Trails near me", { openTrail(TrailTab.NearMe) }, Modifier.weight(1f), ZbButtonStyle.Primary, R.drawable.ic_my_location)
                ZbButton("Plan a trip", { openTrail(TrailTab.Plan) }, Modifier.weight(1f), ZbButtonStyle.Line, R.drawable.ic_add)
            }
            Text(
                "Search any trail OpenStreetMap knows, anywhere, or import your own from a GPX file.",
                Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp), style = MaterialTheme.typography.bodySmall, color = p.ink2,
            )
            val others = mine.filter { it.pack.tripId != current?.pack?.tripId }
            if (others.isNotEmpty()) {
                Text("Other saved trips", Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, color = p.ink)
                others.forEach { t ->
                    Surface(onClick = { container.prefs.setActiveTrip(t.pack.tripId) }, color = androidx.compose.ui.graphics.Color.Transparent,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.pack.name, style = MaterialTheme.typography.bodyLarge, color = p.ink, maxLines = 1)
                                Text(t.pack.region.substringBefore(",") + " · tap to use this trip", style = MaterialTheme.typography.bodySmall, color = p.ink2, maxLines = 1)
                            }
                            Sym(R.drawable.ic_chevron_right, tint = p.ink3)
                        }
                    }
                }
            }
            if (sample != null) {
                Hairline(Modifier.padding(top = 16.dp))
                Surface(
                    onClick = { container.prefs.setActiveTrip(sample.pack.tripId); openTrail(TrailTab.Map) }, color = androidx.compose.ui.graphics.Color.Transparent,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Sym(R.drawable.ic_explore, tint = p.moss)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("View the sample trail", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(700)), color = p.moss)
                            Text("${sample.pack.name}, ${sample.pack.region.substringAfter(", ")} · see how a saved trip works offline",
                                style = MaterialTheme.typography.bodySmall, color = p.ink2)
                        }
                        Sym(R.drawable.ic_chevron_right, tint = p.ink3)
                    }
                }
            }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    }
}

private fun modeTitle(key: String) = if (key == "trail") "Trail" else site.hammerlimbo.zerobars.feature.assistant.ChatMode.of(key).title

/** The side panel, opened from the menu button: every mode (Assistant first, the default), memory and privacy. */
@Composable
private fun ModeDrawer(current: String, pick: (String) -> Unit, openMemory: () -> Unit, openDeveloper: () -> Unit, openPrivacy: () -> Unit) {
    val p = LocalZb.current
    val modes = site.hammerlimbo.zerobars.feature.assistant.ChatMode.entries
    val rows = listOf(Triple(modes[0].key, modes[0].title, modes[0].icon to modes[0].iconOn) to "Ask anything, with or without signal",
        Triple("trail", "Trail", R.drawable.ic_hiking to R.drawable.ic_hiking_fill) to "Hiking: first aid, an SOS text, an offline map") +
        modes.drop(1).map { Triple(it.key, it.title, it.icon to it.iconOn) to when (it) {
            site.hammerlimbo.zerobars.feature.assistant.ChatMode.Flight -> "Help in the air; online tasks wait for landing"
            site.hammerlimbo.zerobars.feature.assistant.ChatMode.Disaster -> "When the network is down: safety guides, an \"I'm safe\" text"
            else -> "Your guide at work far from signal, on land or at sea"
        } }
    androidx.compose.material3.ModalDrawerSheet(drawerContainerColor = p.paper, modifier = Modifier.width(310.dp)) {
        Column(Modifier.fillMaxHeight().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(start = 20.dp, top = 18.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                BarsMark(Modifier.size(width = 30.dp, height = 26.dp), color = if (p.dark) p.mint else p.forest)
                Spacer(Modifier.width(10.dp))
                Wordmark()
            }
            HeavyRule()
            Text("MODES", Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.labelSmall, color = p.ink2)
            rows.forEach { (m, sub) ->
                val (key, label, icons) = m
                val on = key == current
                Surface(
                    onClick = { pick(key) }, shape = RoundedCornerShape(12.dp), color = if (on) p.greenTint else androidx.compose.ui.graphics.Color.Transparent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp).fillMaxWidth().heightIn(min = 60.dp)
                        .semantics { stateDescription = if (on) "Selected" else "Not selected" },
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Sym(if (on) icons.second else icons.first, tint = if (on) (if (p.dark) p.moss else p.forest) else p.ink2)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight(if (on) 700 else 600)), color = p.ink)
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = p.ink2)
                        }
                    }
                }
            }
            Hairline(Modifier.padding(top = 10.dp))
            DrawerLink(R.drawable.ic_psychology, "Memory", openMemory)
            UnitsRow()
            DrawerLink(R.drawable.ic_history, "Developer details", openDeveloper)
            DrawerLink(R.drawable.ic_check_circle, "Privacy policy", openPrivacy)
            Spacer(Modifier.weight(1f))
            Text(
                "Guidance only — not a diagnosis. Call emergency services if in doubt. Map data © OpenStreetMap contributors.",
                Modifier.padding(20.dp), style = MaterialTheme.typography.bodySmall, color = p.ink3,
            )
        }
    }
}

/** Kilometres or miles, everywhere in the app (heights and temperatures follow). */
@Composable
private fun UnitsRow() {
    val p = LocalZb.current
    val prefs = site.hammerlimbo.zerobars.prefsOf(androidx.compose.ui.platform.LocalContext.current)
    val imperial by prefs.imperial.collectAsStateWithLifecycle()
    Row(Modifier.padding(horizontal = 22.dp, vertical = 10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Sym(R.drawable.ic_explore, tint = p.ink2)
        Spacer(Modifier.width(14.dp))
        Text("Units", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = p.ink)
        Row(Modifier.border(1.5.dp, p.rule, RoundedCornerShape(10.dp))) {
            listOf(false to "km", true to "miles").forEach { (v, label) ->
                val on = imperial == v
                Surface(onClick = { prefs.setImperial(v) }, shape = RoundedCornerShape(10.dp), color = if (on) p.greenTint else androidx.compose.ui.graphics.Color.Transparent,
                    modifier = Modifier.heightIn(min = 44.dp).semantics { stateDescription = if (on) "Selected" else "Not selected" }) {
                    Box(Modifier.padding(horizontal = 14.dp).heightIn(min = 44.dp), contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight(if (on) 700 else 500)), color = if (on) p.ink else p.ink2)
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerLink(icon: Int, label: String, onClick: () -> Unit) {
    val p = LocalZb.current
    Surface(onClick = onClick, color = androidx.compose.ui.graphics.Color.Transparent, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Row(Modifier.padding(horizontal = 22.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Sym(icon, tint = p.ink2)
            Spacer(Modifier.width(14.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge, color = p.ink)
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
