package site.hammerlimbo.zerobars.feature.trail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.design.EmptyState
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.HeavyRule
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Stamp
import site.hammerlimbo.zerobars.core.design.Sym
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.design.ZbButtonStyle
import site.hammerlimbo.zerobars.core.design.ZbTopBar
import site.hammerlimbo.zerobars.core.plan.Area
import site.hammerlimbo.zerobars.core.plan.AreaData
import site.hammerlimbo.zerobars.core.plan.PlanStep
import site.hammerlimbo.zerobars.core.plan.TrailChoice
import java.time.LocalDate
import java.util.Locale

/** Plan trip, online: find the place, pick the trail, then save everything the phone needs offline. */
@Composable
fun PlanTripScreen(container: AppContainer, online: Boolean, onBack: () -> Unit, onDone: () -> Unit, nearMe: Boolean = false) {
    val p = LocalZb.current
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Area>>(emptyList()) }
    var area by remember { mutableStateOf<AreaData?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val progress = remember { mutableStateMapOf<PlanStep, Float>() }
    var building by remember { mutableStateOf(false) }
    var tomorrow by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val fix by container.location.fix.collectAsStateWithLifecycle()
    var here by remember { mutableStateOf<site.hammerlimbo.zerobars.core.trip.LatLon?>(null) }
    androidx.compose.runtime.DisposableEffect(Unit) { container.location.start(); onDispose { container.location.stop() } }

    /** Trails around the person: their GPS position stands in for a search. */
    fun nearby() {
        val f = fix ?: run { error = "Waiting for your location. Step into the open, or search by name."; return }
        busy = "Finding trails near you…"; error = null; area = null; here = f.at
        scope.launch {
            try {
                val a = container.planner.reverse(f.at)
                val data = container.planner.loadArea(a)
                // Nearest first: distance from you to the closest point of each trail.
                area = data.copy(trails = data.trails.sortedBy { t -> t.line.minOf { site.hammerlimbo.zerobars.core.geo.Geo.metres(f.at, it) } })
                if (data.trails.isEmpty()) error = "No named trails mapped within about ${site.hammerlimbo.zerobars.core.geo.Measure.dist(3000.0)} of you. Search by name instead."
            } catch (e: Exception) { error = e.message ?: "Couldn't load trails near you. Try again." } finally { busy = null }
        }
    }
    androidx.compose.runtime.LaunchedEffect(nearMe, fix != null) { if (nearMe && online && fix != null && area == null && busy == null && here == null) nearby() }

    fun search() {
        if (query.isBlank() || busy != null) return
        busy = "Searching…"; error = null; area = null; here = null
        scope.launch {
            try { results = container.planner.search(query.trim()); if (results.isEmpty()) error = "Nothing found. Try the trail's or park's name." }
            catch (e: Exception) { error = e.message ?: "Couldn't search. Check your signal." } finally { busy = null }
        }
    }
    fun open(a: Area) {
        busy = "Finding trails near ${a.name}…"; error = null; here = null
        scope.launch {
            try { area = container.planner.loadArea(a); if (area!!.trails.isEmpty()) error = "No named trails mapped near ${a.name}." }
            catch (e: Exception) { error = e.message ?: "Couldn't load trails. Try again." } finally { busy = null }
        }
    }
    fun build(t: TrailChoice) {
        val data = area ?: return
        building = true; error = null; progress.clear()
        scope.launch {
            try {
                val id = container.planner.build(data, t, LocalDate.now().plusDays(if (tomorrow) 1 else 0)) { s, f -> progress[s] = f }
                container.trips.load(); container.prefs.setActiveTrip(id)
                onDone()
            } catch (e: Exception) { error = e.message ?: "Couldn't save the trip pack. Try again."; building = false }
        }
    }

    /** A trail from a GPX file: its own line; the map, water, weather and brief are built around it online. */
    val gpxPicker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = "Reading the GPX file…"; error = null
        scope.launch {
            try {
                val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() } }
                val t = container.planner.parseGpx(text, "My trail") ?: throw IllegalArgumentException("No track or route points in that file.")
                busy = "Finding what's around ${t.name}…"
                val a = container.planner.reverse(t.line.first())
                val data = container.planner.loadArea(a.copy(name = t.name))
                area = data; busy = null
                build(t)
            } catch (e: Exception) { error = e.message ?: "Couldn't read that file."; busy = null }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ZbTopBar("Plan a trip", online, onBack = onBack)
        HeavyRule()
        if (!online) {
            EmptyState("Plan a trip needs signal", "Trip packs are made online: the trail, the offline map, weather and a brief. Your saved trips still work with no signal.")
            return@Column
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            if (building) {
                Text("Making your trip pack", Modifier.padding(top = 18.dp), style = MaterialTheme.typography.headlineSmall, color = p.ink)
                Text("Keep the app open. It takes about a minute.", style = MaterialTheme.typography.bodyMedium, color = p.ink2)
                Spacer(Modifier.size(16.dp))
                PlanStep.entries.forEach { s -> StepRow(s, progress[s]) }
                if (error != null) Text(error!!, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium, color = p.high)
                return@Column
            }
            Text("Where are you going?", Modifier.padding(top = 18.dp), style = MaterialTheme.typography.headlineSmall, color = p.ink)
            Spacer(Modifier.size(12.dp))
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().heightIn(min = 56.dp),
                placeholder = { Text("A trail, peak or park", style = MaterialTheme.typography.bodyLarge) },
                textStyle = MaterialTheme.typography.bodyLarge, singleLine = true, shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search() }),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.moss, unfocusedBorderColor = p.ink3, cursorColor = p.moss),
            )
            Spacer(Modifier.size(10.dp))
            ZbButton(busy ?: "Search", { search() }, enabled = busy == null && query.isNotBlank())
            Spacer(Modifier.size(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZbButton("Trails near me", { nearby() }, Modifier.weight(1f), ZbButtonStyle.Line, R.drawable.ic_my_location, enabled = busy == null)
                ZbButton("Import GPX", { gpxPicker.launch(arrayOf("application/gpx+xml", "application/xml", "text/xml", "application/octet-stream")) },
                    Modifier.weight(1f), ZbButtonStyle.Line, R.drawable.ic_add, enabled = busy == null)
            }
            if (fix == null) {
                Spacer(Modifier.size(8.dp))
                site.hammerlimbo.zerobars.core.geo.LocationPermissionButton(container.location, "Use my location")
            }
            error?.let { Text(it, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium, color = p.modInk) }
            val a = area
            if (a == null) {
                results.forEach { r ->
                    Surface(onClick = { open(r) }, color = p.paper, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                        Column(Modifier.padding(vertical = 10.dp)) {
                            Text(r.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(700)), color = p.ink)
                            Text((if (r.kind.isNotBlank()) r.kind + " · " else "") + r.detail, style = MaterialTheme.typography.bodySmall, color = p.ink2, maxLines = 1)
                        }
                    }
                    Hairline()
                }
            } else {
                Text(if (here != null) "Trails near you, nearest first" else "Pick your trail near ${a.area.name}", Modifier.padding(top = 18.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = p.ink)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "Today", true to "Tomorrow").forEach { (v, label) ->
                        Surface(onClick = { tomorrow = v }, shape = RoundedCornerShape(8.dp), color = if (tomorrow == v) p.ink else p.paper,
                            border = BorderStroke(1.5.dp, if (tomorrow == v) p.ink else p.ink3), modifier = Modifier.heightIn(min = 48.dp)) {
                            Box(Modifier.padding(horizontal = 14.dp).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                                Text(label, style = MaterialTheme.typography.labelMedium, color = if (tomorrow == v) p.paper else p.ink)
                            }
                        }
                    }
                }
                Spacer(Modifier.size(8.dp))
                a.trails.take(12).forEach { t ->
                    Surface(onClick = { build(t) }, color = p.paper, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(700)), color = p.ink)
                                Text(site.hammerlimbo.zerobars.core.geo.Measure.dist(t.lengthM) + " one way" + (if (t.rough) " · demanding sections" else "") +
                                    (here?.let { h -> " · " + site.hammerlimbo.zerobars.core.geo.Measure.dist(t.line.minOf { site.hammerlimbo.zerobars.core.geo.Geo.metres(h, it) }) + " from you" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall, color = p.ink2)
                            }
                            Sym(R.drawable.ic_chevron_right, tint = p.moss)
                        }
                    }
                    Hairline()
                }
                Spacer(Modifier.size(12.dp))
                ZbButton("Search somewhere else", { area = null; here = null }, style = ZbButtonStyle.Line)
            }
            Spacer(Modifier.size(12.dp))
            Text("Works anywhere OpenStreetMap has trails. Or import a GPX file from another app or a watch. Map data © OpenStreetMap contributors. Elevation and weather: Open-Meteo.", style = MaterialTheme.typography.bodySmall, color = p.ink3)
            Spacer(Modifier.size(20.dp))
        }
    }
}

@Composable
private fun StepRow(step: PlanStep, value: Float?) {
    val p = LocalZb.current
    val v by animateFloatAsState(value ?: 0f, label = "plan-step")
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(28.dp)) {
                drawArc(p.rule, 0f, 360f, false, style = Stroke(3.dp.toPx()), topLeft = Offset.Zero, size = Size(size.width, size.height))
                drawArc(p.moss, -90f, 360f * v, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round), topLeft = Offset.Zero, size = Size(size.width, size.height))
            }
            if (value == 1f) Sym(R.drawable.ic_check_circle_fill, size = 18.dp, tint = p.moss)
        }
        Spacer(Modifier.width(12.dp))
        Text(step.words, style = MaterialTheme.typography.bodyLarge, color = if (value != null) p.ink else p.ink3)
    }
    Hairline()
}
