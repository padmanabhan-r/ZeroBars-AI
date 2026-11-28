package site.hammerlimbo.zerobars.feature.trail

import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.design.EmptyState
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Sym
import site.hammerlimbo.zerobars.core.design.ZbTopBar
import site.hammerlimbo.zerobars.core.geo.Geo
import site.hammerlimbo.zerobars.core.geo.LocationPermissionButton
import site.hammerlimbo.zerobars.core.geo.Sun
import site.hammerlimbo.zerobars.core.trip.LatLon
import site.hammerlimbo.zerobars.core.trip.Topo
import site.hammerlimbo.zerobars.core.trip.TrailFacts
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

@Composable
fun MapScreen(container: AppContainer, online: Boolean, openSos: () -> Unit) {
    val p = LocalZb.current
    val ctx = LocalContext.current
    val trips by container.trips.trips.collectAsStateWithLifecycle()
    val trip = container.activeTrip.collectAsStateWithLifecycle().value
    val fix by container.location.fix.collectAsStateWithLifecycle()
    if (trip == null) {
        Column(Modifier.fillMaxSize()) {
            ZbTopBar("Map", online)
            EmptyState("No offline map yet", "The map comes with a trip pack. Save one while you have signal and it opens here in airplane mode.")
        }
        return
    }
    val topo by produceState<Topo?>(null, trip) { value = Topo.load(trip) }
    val view = remember(trip) {
        MapView(trip.pack.trailhead.let { LatLon(it.lat, it.lon) }).apply {
            // Frame the whole route at first.
            val pts = trip.trail
            val xs = pts.map { mx(it) }; val ys = pts.map { my(it) }
            cx = (xs.min() + xs.max()) / 2; cy = (ys.min() + ys.max()) / 2 + 300f
            mpp = 6.5f
        }
    }
    var followed by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { container.location.start(); onDispose { container.location.stop() } }

    val zone = trip.zone()
    val sunset = remember(trip) { Sun.sunset(trip.pack.trailhead.lat, trip.pack.trailhead.lon, LocalDate.now(zone)) }
    // Far from the trail (planning at home, say): keep the trail in view and show how far away it is, not trail progress.
    val awayM = fix?.let { f -> TrailFacts.awayM(trip, f.at) }
    val facts = fix?.takeIf { awayM == null }?.let { TrailFacts.compute(trip, it.at, sunset) }
    // Centre on the hiker the first time a fix arrives on or near the trail.
    LaunchedEffect(fix != null, awayM == null) { if (fix != null && awayM == null && !followed) { view.centreOn(fix!!.at); followed = true } }

    // Off route: more than 50 m from the line for more than 20 s gives a banner and one buzz.
    var offSince by remember { mutableLongStateOf(0L) }
    var offBanner by remember { mutableStateOf(false) }
    LaunchedEffect(facts?.offRoute) {
        if (facts?.offRoute == true) {
            if (offSince == 0L) offSince = System.currentTimeMillis()
            delay(20_000)
            if (container.location.fix.value?.let { TrailFacts.awayM(trip, it.at) == null && TrailFacts.compute(trip, it.at, sunset).offRoute } == true && !offBanner) {
                offBanner = true
                runCatching {
                    ctx.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 180, 120, 180), -1))
                }
            }
        } else { offSince = 0L; offBanner = false }
    }
    // Sunset countdown, refreshed each minute.
    val now by produceState(Instant.now()) { while (true) { delay(30_000); value = Instant.now() } }
    val toSunset = sunset?.let { Duration.between(now, it) }

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // First zoom: the route fills about half the screen's height, whatever the screen.
        val h = maxHeight.value
        LaunchedEffect(h) {
            val ys = trip.trail.map { view.my(it) }
            view.mpp = ((ys.max() - ys.min()) / (h * 0.5f)).coerceIn(1.5f, 10f)
            if (container.location.fix.value == null) view.cy = (ys.min() + ys.max()) / 2 + h * 0.12f * view.mpp
        }
        TopoMap(trip, topo, view, fix, facts?.walkedM, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.background(p.paper.copy(alpha = 0.96f))) {
                ZbTopBar(trip.pack.name, online, subtitle = "Offline map")
                Box(Modifier.fillMaxWidth().height(1.5.dp).background(p.ink))
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                toSunset?.let { d ->
                    val words = if (d.isNegative) "After sunset" else "Sunset in ${d.toHours()} h ${d.toMinutesPart()} min"
                    Chip(R.drawable.ic_wb_twilight, words, tint = if (!d.isNegative && d.toMinutes() < 60) p.modInk else p.ink2)
                }
                when {
                    facts == null -> Unit
                    facts.offRoute -> Chip(R.drawable.ic_warning_fill, "Off the trail", tint = p.high)
                    else -> Chip(R.drawable.ic_check_circle_fill, "On the trail", tint = p.moss)
                }
            }
            AnimatedVisibility(offBanner, enter = slideInVertically() + fadeIn(), exit = slideOutVertically() + fadeOut()) {
                Row(
                    Modifier.padding(horizontal = 12.dp).fillMaxWidth().background(p.high, RoundedCornerShape(12.dp)).padding(14.dp)
                        .semantics { liveRegion = LiveRegionMode.Assertive },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Sym(R.drawable.ic_warning_fill, tint = androidx.compose.ui.graphics.Color.White)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "You're ${facts?.offRouteM?.toInt() ?: 0} m off the trail. Head back to the green line before going on.",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(700)), color = androidx.compose.ui.graphics.Color.White,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    ScaleBar(view.mpp)
                    Text(
                        "© OpenStreetMap contributors", Modifier.padding(top = 4.dp).background(p.paper.copy(alpha = 0.86f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight(400)), color = p.ink2,
                    )
                }
                if (fix != null) {
                    Surface(onClick = { view.centreOn(fix!!.at) }, shape = CircleShape, color = p.paper, shadowElevation = 3.dp,
                        modifier = Modifier.size(56.dp).semantics { contentDescription = "Centre on me" }) {
                        Box(contentAlignment = Alignment.Center) { Sym(R.drawable.ic_my_location, tint = p.ink) }
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Surface(onClick = openSos, shape = RoundedCornerShape(16.dp), color = p.high, shadowElevation = 4.dp, modifier = Modifier.heightIn(min = 56.dp)) {
                    Row(Modifier.padding(start = 16.dp, end = 20.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        Sym(R.drawable.ic_sms_fill, tint = androidx.compose.ui.graphics.Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("SOS", style = MaterialTheme.typography.labelLarge, color = androidx.compose.ui.graphics.Color.White)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Sheet(trip, facts, fix != null, container, awayM)
        }
    }
}

@Composable
private fun Chip(icon: Int, text: String, tint: androidx.compose.ui.graphics.Color) {
    val p = LocalZb.current
    Surface(shape = RoundedCornerShape(8.dp), color = p.paper, border = BorderStroke(1.dp, p.rule), shadowElevation = 2.dp) {
        Row(Modifier.height(36.dp).padding(start = 8.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Sym(icon, size = 20.dp, tint = tint)
            Spacer(Modifier.width(6.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = p.ink)
        }
    }
}

@Composable
private fun ScaleBar(mpp: Float) {
    val p = LocalZb.current
    site.hammerlimbo.zerobars.core.geo.LocalImperial.current
    val steps = site.hammerlimbo.zerobars.core.geo.Measure.scaleSteps()
    val (metresD, label) = steps.firstOrNull { (it.first / mpp).toFloat() in 40f..140f } ?: steps[2]
    val metres = metresD.toFloat()
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight(700)), color = p.ink)
        Box(Modifier.width((metres / mpp).dp).height(6.dp)) {
            Box(Modifier.fillMaxSize().padding(top = 0.dp).background(androidx.compose.ui.graphics.Color.Transparent))
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(1.5.dp).background(p.ink))
            Box(Modifier.align(Alignment.BottomStart).width(1.5.dp).fillMaxHeight().background(p.ink))
            Box(Modifier.align(Alignment.BottomEnd).width(1.5.dp).fillMaxHeight().background(p.ink))
        }
    }
}

@Composable
private fun Sheet(trip: site.hammerlimbo.zerobars.core.trip.SavedTrip, facts: TrailFacts?, hasFix: Boolean, container: AppContainer, awayM: Double? = null) {
    val p = LocalZb.current
    Column(
        Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(p.paper, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)).padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).background(p.rule, RoundedCornerShape(2.dp)))
        Spacer(Modifier.height(10.dp))
        if (facts == null) {
            Text(
                when {
                    awayM != null -> "You're ${site.hammerlimbo.zerobars.core.geo.Measure.dist(awayM)} from the trailhead. This map, triage and SOS work with no signal once you're there."
                    hasFix -> "Finding where you are on the trail…"
                    else -> "Turn on location to see where you are on the trail. GPS works with no signal."
                },
                style = MaterialTheme.typography.bodyMedium, color = p.ink2,
            )
            if (!container.location.granted()) { Spacer(Modifier.height(10.dp)); LocationPermissionButton(container.location) }
            Spacer(Modifier.height(6.dp))
            Text("${site.hammerlimbo.zerobars.core.geo.Measure.dist(trip.pack.distanceKm * 1000)} return · ${trip.pack.summit?.name ?: ""}", style = MaterialTheme.typography.bodySmall, color = p.ink3)
            return
        }
        val here = (trip.pois.map { it.name to it.at } + trip.pack.bailoutPoints.map { it.name to LatLon(it.lat, it.lon) })
            .map { it.first to Geo.metres(container.location.fix.value!!.at, it.second) }.minByOrNull { it.second }
        Text(
            buildAnnotatedString {
                if (here != null && here.second < 300) { append("You're at "); withStyle(SpanStyle(fontWeight = FontWeight(700), color = p.ink)) { append(here.first) } }
                else append("You're ${km(facts.walkedM)} along the trail")
            },
            style = MaterialTheme.typography.bodyMedium, color = p.ink2,
        )
        Spacer(Modifier.height(8.dp))
        Hairline()
        Row(Modifier.height(IntrinsicSize.Min)) {
            Big(km(facts.aheadM), "ahead to the ${trip.pack.summit?.name?.let { "summit" } ?: "end"}", Modifier.weight(1f))
            Box(Modifier.width(1.dp).fillMaxHeight().background(p.rule))
            Big(km(facts.backM), "back to the car park", Modifier.weight(1f).padding(start = 16.dp))
        }
        Hairline()
        val hazardStart = trip.hazardStretch.firstOrNull()?.let { Geo.snap(it, trip.trail).alongM }
        val toHazard = hazardStart?.minus(facts.walkedM)
        trip.pack.hazards.firstOrNull { it.type == "exposure" }?.let { h ->
            Row(Modifier.padding(top = 10.dp, bottom = 4.dp)) {
                Sym(R.drawable.ic_warning_fill, tint = p.modInk, size = 22.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    h.note.trimEnd('.') + if (toHazard != null && toHazard > 0) ", ${km(toHazard)} ahead." else ".",
                    style = MaterialTheme.typography.bodyMedium, color = p.ink,
                )
            }
        }
    }
}

@Composable
private fun Big(value: String, label: String, modifier: Modifier) {
    val p = LocalZb.current
    Column(modifier.padding(vertical = 10.dp)) {
        val (n, u) = value.split(" ").let { it[0] to it.getOrElse(1) { "" } }
        Text(buildAnnotatedString {
            append(n); withStyle(SpanStyle(fontSize = 18.sp)) { append(u) }
        }, style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp, letterSpacing = (-0.03).sp), color = p.ink)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = p.ink2)
    }
}

private fun km(m: Double) = site.hammerlimbo.zerobars.core.geo.Measure.dist(m)
