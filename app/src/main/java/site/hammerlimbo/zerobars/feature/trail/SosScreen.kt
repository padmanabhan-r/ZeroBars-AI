package site.hammerlimbo.zerobars.feature.trail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.design.CoordStyle
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Stamp
import site.hammerlimbo.zerobars.core.design.Sym
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.design.ZbButtonStyle
import site.hammerlimbo.zerobars.core.design.ZbTopBar
import site.hammerlimbo.zerobars.core.geo.Geo
import site.hammerlimbo.zerobars.core.sos.SosFacts
import site.hammerlimbo.zerobars.core.sos.SosText
import site.hammerlimbo.zerobars.core.trip.LatLon
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

private val CONDITIONS = listOf("Can't walk", "Awake", "Bleeding", "Very cold")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SosScreen(container: AppContainer, online: Boolean, onBack: () -> Unit, dialEmergency: () -> Unit) =
    site.hammerlimbo.zerobars.core.design.LargeType { SosBody(container, online, onBack, dialEmergency) }

/** The SOS draft keeps the larger type: it is read in an emergency. */
@Composable
private fun SosBody(container: AppContainer, online: Boolean, onBack: () -> Unit, dialEmergency: () -> Unit) {
    val p = LocalZb.current
    val ctx = LocalContext.current
    val trips by container.trips.trips.collectAsStateWithLifecycle()
    val trip = container.activeTrip.collectAsStateWithLifecycle().value
    val fix by container.location.fix.collectAsStateWithLifecycle()
    val handoff by container.triageHandoff.collectAsStateWithLifecycle()
    var people by rememberSaveable { mutableIntStateOf(2) }
    var conds by rememberSaveable { mutableStateOf(handoff?.conditions?.filter { it in CONDITIONS }?.toSet() ?: setOf("Awake")) }
    var text by rememberSaveable { mutableStateOf("") }
    var edited by rememberSaveable { mutableStateOf(false) }
    var drafted by remember { mutableStateOf<String?>(null) }
    var number by rememberSaveable { mutableStateOf(container.prefs.sosNumber) }
    var contactName by rememberSaveable { mutableStateOf("") }
    val pickContact = site.hammerlimbo.zerobars.core.sos.rememberPhonePicker { name, n ->
        number = site.hammerlimbo.zerobars.core.sos.cleanNumber(n).take(20); contactName = name; container.prefs.sosNumber = number
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    DisposableEffect(Unit) { container.location.start(); onDispose { container.location.stop() } }

    // The phone's own clock: the person reading the text is near the sender, not near wherever the trip was planned.
    val time = DateTimeFormatter.ofPattern("HH:mm", Locale.UK).format((fix?.atMillis?.let(Instant::ofEpochMilli) ?: Instant.now()).atZone(java.time.ZoneId.systemDefault()))
    // Name the trail only when the GPS fix is near it (or there is no fix yet), never a trail the person is far from.
    val here = fix
    val nearTrip = trip?.takeIf { t -> here == null || Geo.metres(here.at, LatLon(t.pack.trailhead.lat, t.pack.trailhead.lon)) < 50_000 }
    val place = fix?.let { f ->
        val named = nearTrip?.let { t -> t.pois.map { it.name to it.at } + t.pack.bailoutPoints.map { it.name to LatLon(it.lat, it.lon) } }.orEmpty()
        named.map { it.first to Geo.metres(f.at, it.second) }.filter { it.second < 400 }.minByOrNull { it.second }?.first
    }
    val facts = SosFacts(
        lat = fix?.at?.lat, lon = fix?.at?.lon, time = time, trail = nearTrip?.pack?.name, place = place,
        what = handoff?.what, conditions = CONDITIONS.filter { it in conds && it != "Awake" }.map { it.lowercase(Locale.UK) } +
            (if ("Awake" in conds) listOf("awake") else emptyList()),
        people = people, hurt = 1,
    )

    // Re-draft whenever the facts change, unless the person has edited the text themselves.
    LaunchedEffect(facts.lat?.let { "%.5f".format(it) }, facts.lon?.let { "%.5f".format(it) }, people, conds, place, handoff) {
        if (!edited) {
            text = SosText.template(facts)
            val r = container.sos.draft(facts)
            if (!edited) { text = r.text; drafted = r.drafted?.words?.let { "Drafted $it".replace("Drafted On", "Drafted on") } }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ZbTopBar("SOS message", online, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(
                "Check it, open it in Messages and press send. If it says Not sent, move higher and try again.",
                Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodyMedium, color = p.ink2,
            )
            Column(Modifier.padding(horizontal = 20.dp).border(2.dp, p.ink, RoundedCornerShape(14.dp)).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp)) {
                BasicTextField(
                    value = text, onValueChange = { text = it; edited = true },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, color = p.ink),
                    cursorBrush = SolidColor(p.moss), modifier = Modifier.fillMaxWidth().semantics { contentDescription = "SOS message" },
                )
                Spacer(Modifier.size(10.dp))
                Hairline()
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Stamp(drafted ?: "Written by the app on this phone", Modifier.weight(1f))
                    val n = text.length
                    Text("$n / ${SosText.MAX}", style = MaterialTheme.typography.bodyMedium, color = if (n > SosText.MAX) p.high else p.ink)
                    Spacer(Modifier.width(4.dp))
                    Sym(if (n <= SosText.MAX) R.drawable.ic_check_circle_fill else R.drawable.ic_warning_fill, size = 18.dp, tint = if (n <= SosText.MAX) p.moss else p.high)
                }
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Hairline()
                Field("Where") {
                    Column {
                        if (fix != null) {
                            Text(String.format(Locale.UK, "%.5f, %.5f", fix!!.at.lat, fix!!.at.lon), style = CoordStyle, color = p.ink)
                            Text("GPS ±${fix!!.accuracyM.toInt()} m at $time" + (place?.let { " · near $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = p.ink3)
                        } else {
                            if (container.location.granted()) {
                                Text("Finding your position…", style = MaterialTheme.typography.bodyMedium, color = p.ink2)
                            } else {
                                site.hammerlimbo.zerobars.core.geo.LocationPermissionButton(container.location, "Add my location")
                            }
                        }
                    }
                }
                Hairline()
                Field("People") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        StepBtn(R.drawable.ic_remove, "One fewer person", enabled = people > 1) { people--; edited = false }
                        Text("$people", style = MaterialTheme.typography.titleLarge, color = p.ink)
                        StepBtn(R.drawable.ic_add, "One more person", enabled = people < 20) { people++; edited = false }
                    }
                }
                Hairline()
                Field("Condition") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CONDITIONS.forEach { c ->
                            val on = c in conds
                            Surface(
                                onClick = { conds = if (on) conds - c else conds + c; edited = false },
                                shape = RoundedCornerShape(8.dp), color = if (on) p.ink else p.paper,
                                border = BorderStroke(1.5.dp, if (on) p.ink else p.ink3), modifier = Modifier.heightIn(min = 56.dp),
                            ) {
                                Row(Modifier.padding(horizontal = 12.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (on) { Sym(R.drawable.ic_check_circle, size = 16.dp, tint = p.paper); Spacer(Modifier.width(4.dp)) }
                                    Text(c, style = MaterialTheme.typography.labelMedium, color = if (on) p.paper else p.ink2)
                                }
                            }
                        }
                    }
                }
                Hairline()
                Field("To") {
                    BasicTextField(
                        value = number, onValueChange = { number = it.filter { ch -> ch.isDigit() || ch in "+ " }.take(20); container.prefs.sosNumber = number },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = p.ink),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), cursorBrush = SolidColor(p.moss),
                        decorationBox = { inner ->
                            Column {
                                Box { if (number.isEmpty()) Text("Emergency contact's number", style = MaterialTheme.typography.bodyLarge, color = p.ink3); inner() }
                                Text(if (contactName.isNotBlank()) "$contactName · saved on this phone only" else "Saved on this phone only", style = MaterialTheme.typography.bodySmall, color = p.ink3)
                            }
                        },
                    )
                }
                androidx.compose.material3.TextButton(onClick = pickContact, modifier = Modifier.padding(start = 8.dp).heightIn(min = 48.dp)) {
                    Sym(R.drawable.ic_contacts, size = 20.dp, tint = p.moss)
                    Spacer(Modifier.width(8.dp))
                    Text("Pick from contacts", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(700)), color = p.moss)
                }
                Hairline()
            }
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ZbButton("Open in Messages", {
                    openMessages(ctx, number, text)
                    scope.launch { container.journal.add(site.hammerlimbo.zerobars.core.journal.Entry(java.util.UUID.randomUUID().toString(), "sos", trip?.pack?.tripId.orEmpty(), System.currentTimeMillis(), question = "SOS opened in Messages", answer = text, served = "ON_DEVICE")) }
                }, style = ZbButtonStyle.Primary, icon = R.drawable.ic_sms_fill, height = 64.dp, enabled = text.isNotBlank() && text.length <= SosText.MAX)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ZbButton("Copy", { copy(ctx, text) }, Modifier.weight(1f), ZbButtonStyle.Line, R.drawable.ic_content_copy)
                    ZbButton("Call ${container.emergencyNumber}", dialEmergency, Modifier.weight(1f), ZbButtonStyle.LineAlarm, R.drawable.ic_call)
                }
            }
            val here = container.emergency
            Text(
                "${here.number} is the emergency number for ${here.countryName.ifBlank { "this country" }}, going by ${here.from}.",
                Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp), style = MaterialTheme.typography.bodySmall, color = p.ink2,
            )
            if (here.countryIso == "CA") {
                Text(
                    "In Canada, texting 911 works only if you've registered for Text with 9-1-1. Calling works without it.",
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp),
                    style = MaterialTheme.typography.bodySmall, color = p.ink3,
                )
            }
            Spacer(Modifier.size(24.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun Field(label: String, content: @Composable () -> Unit) {
    val p = LocalZb.current
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(88.dp), style = MaterialTheme.typography.bodyMedium, color = p.ink2)
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun StepBtn(icon: Int, label: String, enabled: Boolean, onClick: () -> Unit) {
    val p = LocalZb.current
    Surface(
        onClick = onClick, enabled = enabled, shape = RoundedCornerShape(12.dp), color = p.paper,
        border = BorderStroke(1.5.dp, if (enabled) p.ink3 else p.rule), modifier = Modifier.size(56.dp).semantics { contentDescription = label },
    ) { Box(contentAlignment = Alignment.Center) { Sym(icon, tint = if (enabled) p.ink else p.ink3) } }
}

/** Hands the text to the phone's own Messages app. No SMS permission: the person presses send. */
private fun openMessages(ctx: Context, number: String, body: String) {
    val i = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number.trim()))).putExtra("sms_body", body)
    try { ctx.startActivity(i) } catch (_: Exception) { Toast.makeText(ctx, "No messaging app found. Copy the text instead.", Toast.LENGTH_LONG).show() }
}

private fun copy(ctx: Context, text: String) {
    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("SOS", text))
    Toast.makeText(ctx, "SOS text copied", Toast.LENGTH_SHORT).show()
}
