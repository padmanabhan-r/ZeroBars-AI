package site.hammerlimbo.zerobars.feature.assistant

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.design.CoordStyle
import site.hammerlimbo.zerobars.core.design.HeavyRule
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Stamp
import site.hammerlimbo.zerobars.core.design.Sym
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.design.ZbButtonStyle
import site.hammerlimbo.zerobars.core.design.ZbTopBar
import site.hammerlimbo.zerobars.feature.disaster.Guide
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------------------------------------------------------- Flight

/** Flight mode's panel: the destination pack (written online before boarding) and the landing queue. */
@Composable
fun FlightPanel(container: AppContainer) {
    val p = LocalZb.current
    val engine = container.assistant
    val packs by engine.store.packs.collectAsStateWithLifecycle()
    val tasks by engine.store.tasks.collectAsStateWithLifecycle()
    val online by container.connectivity.online.collectAsStateWithLifecycle()
    val pack = packs[ChatMode.Flight.key]
    var dest by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current

    Column(Modifier.fillMaxWidth().background(p.paper2, RoundedCornerShape(12.dp)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sym(R.drawable.ic_cloud, size = 18.dp, tint = p.moss)
            Spacer(Modifier.width(6.dp))
            Text("BEFORE YOU BOARD", style = MaterialTheme.typography.labelSmall, color = p.ink2)
        }
        Spacer(Modifier.height(4.dp))
        if (pack != null) {
            Text(pack.title, style = MaterialTheme.typography.titleMedium, color = p.ink)
            Text(pack.text.lines().take(3).joinToString("\n"), style = MaterialTheme.typography.bodySmall, color = p.ink2, maxLines = 3)
            Spacer(Modifier.height(4.dp))
            Stamp("Written online · used on this phone in the air")
        } else {
            Text("Prepare a destination pack while you have signal. Gemini in the cloud writes it; the phone's model uses it mid-air.", style = MaterialTheme.typography.bodyMedium, color = p.ink)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = dest, onValueChange = { dest = it.take(60) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                placeholder = { Text("Flying to…") }, singleLine = true, shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.moss, unfocusedBorderColor = p.ink3, cursorColor = p.moss),
            )
            Spacer(Modifier.width(8.dp))
            ZbButton(if (busy) "…" else if (pack == null) "Prepare" else "Update", {
                if (dest.isBlank() || busy) return@ZbButton
                busy = true; problem = null
                scope.launch {
                    try { engine.prepareFlightPack(dest) } catch (e: Unanswerable) { problem = e.words } finally { busy = false }
                }
            }, Modifier.width(118.dp), ZbButtonStyle.Line, enabled = online && dest.isNotBlank() && !busy)
        }
        if (!online && pack == null) Text("Needs signal: do it before you board.", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = p.modInk)
        problem?.let { Text(it, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = p.modInk) }
    }
    Spacer(Modifier.height(14.dp))
    Text("Landing queue", style = MaterialTheme.typography.titleMedium, color = p.ink)
    Text(
        if (tasks.isEmpty()) "Ask for an email, a message or a search mid-flight and it waits here until there is signal. You send each one yourself."
        else "${tasks.count { it.state == "waiting" }} waiting for signal · ${tasks.count { it.state == "ready" }} ready",
        style = MaterialTheme.typography.bodySmall, color = p.ink2,
    )
    Spacer(Modifier.height(6.dp))
    tasks.forEach { t ->
        Hairline()
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.kind.uppercase() + if (t.to.isNotBlank()) " · TO ${t.to.uppercase()}" else "", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = p.ink2)
                Stamp(if (t.state == "waiting") "Waiting for signal" else "Ready", color = if (t.state == "waiting") p.ink2 else p.moss)
                Surface(
                    onClick = { scope.launch { engine.store.removeTask(t.id) } }, shape = CircleShape, color = Color.Transparent,
                    modifier = Modifier.size(48.dp).semantics { contentDescription = "Remove" },
                ) { Box(contentAlignment = Alignment.Center) { Sym(R.drawable.ic_delete, size = 20.dp, tint = p.ink3) } }
            }
            Text(t.text, style = MaterialTheme.typography.bodyMedium, color = p.ink, maxLines = 4)
            if (t.result.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Column(Modifier.fillMaxWidth().background(p.greenTint, RoundedCornerShape(10.dp)).padding(10.dp)) {
                    Stamp("Answered online after landing")
                    RichTextView(t.result, p.ink)
                }
            }
            if (t.state == "ready" && t.kind in setOf("email", "message")) {
                Spacer(Modifier.height(8.dp))
                ZbButton(if (t.kind == "email") "Open in email" else "Open in Messages", {
                    val i = if (t.kind == "email") Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(t.to.takeIf { "@" in it }.orEmpty())))
                        .putExtra(Intent.EXTRA_TEXT, t.text)
                    else Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(t.to.filter { it.isDigit() || it == '+' }))).putExtra("sms_body", t.text)
                    runCatching { ctx.startActivity(i) }
                    scope.launch { engine.store.updateTask(t.id) { it.copy(state = "done") } }
                }, style = ZbButtonStyle.Primary, icon = R.drawable.ic_send_fill)
            }
        }
    }
}

// ---------------------------------------------------------------- Disaster

/** Disaster mode's panel: the "I'm safe" text first, then every safety guide (from Ready.gov, public domain). */
@Composable
fun DisasterPanel(container: AppContainer, openGuide: (String) -> Unit, openStatus: () -> Unit) {
    val p = LocalZb.current
    ZbButton("Send an \"I'm safe\" text", openStatus, style = ZbButtonStyle.Primary, icon = R.drawable.ic_sms_fill, height = 64.dp)
    Spacer(Modifier.height(14.dp))
    Text("Safety guides", style = MaterialTheme.typography.titleMedium, color = p.ink)
    Text("Official steps from Ready.gov, the US government's preparedness site, quoted word for word. They hold anywhere; always follow your local authorities first. No signal needed.", style = MaterialTheme.typography.bodySmall, color = p.ink2)
    Spacer(Modifier.height(8.dp))
    container.guides.guides.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { g ->
                Surface(
                    onClick = { openGuide(g.id) }, shape = RoundedCornerShape(12.dp), color = p.paper, border = BorderStroke(1.5.dp, p.ink3),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(g.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = p.ink)
                        Sym(R.drawable.ic_chevron_right, size = 18.dp, tint = p.ink2)
                    }
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** One Ready.gov guide, every step verbatim, with its source. */
@Composable
fun GuideScreen(container: AppContainer, id: String, onBack: () -> Unit, dialEmergency: () -> Unit) {
    val p = LocalZb.current
    val online by container.connectivity.online.collectAsStateWithLifecycle()
    val g: Guide? = container.guides.guides.firstOrNull { it.id == id }
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().background(p.paper).statusBarsPadding()) {
        ZbTopBar(g?.title ?: "Guide", online, onBack = onBack, subtitle = "Safety guide · Disaster mode")
        Hairline()
        if (g == null) { Text("This guide isn't on this phone.", Modifier.padding(20.dp)); return@Column }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(14.dp))
            ZbButton("Call ${container.emergencyNumber} if you are in danger", dialEmergency, style = ZbButtonStyle.LineAlarm, icon = R.drawable.ic_call)
            // The guides are American and say 9-1-1; outside the US, say what that means here.
            if (container.emergencyNumber != "911") Text(
                "Where a step says 9-1-1 (the US number), call ${container.emergencyNumber} here.",
                Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = p.ink2,
            )
            g.phases.forEach { ph ->
                Spacer(Modifier.height(18.dp))
                HeavyRule()
                Spacer(Modifier.height(10.dp))
                Text(ph.title, style = MaterialTheme.typography.titleLarge, color = p.ink)
                ph.steps.forEachIndexed { i, s ->
                    Row(Modifier.padding(top = 10.dp)) {
                        Text("${i + 1}", Modifier.width(26.dp), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(700)), color = p.moss)
                        Text(s, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = p.ink)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Hairline()
            Text(
                "Quoted word for word from ${container.guides.source} Retrieved ${container.guides.retrieved}. Always follow instructions from local officials.",
                Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = p.ink2,
            )
            TextButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(g.url))) } }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Open the Ready.gov page (needs signal)", color = p.moss, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** The "I'm safe" text: built in code, at most 160 characters, sent from the person's own Messages app. */
object StatusText {
    val NEEDS = listOf("Nothing", "Water", "Food", "Medicine", "Shelter", "A ride", "Help now")

    fun build(people: Int, need: String, note: String, lat: Double?, lon: Double?, accuracyM: Int?, time: LocalTime): String {
        val parts = mutableListOf("I'm safe.")
        if (people > 1) parts += "$people of us."
        if (need != "Nothing") parts += "Need: ${need.lowercase()}."
        if (note.isNotBlank()) parts += note.trim().trimEnd('.') + "."
        if (lat != null && lon != null) parts += "At " + String.format(Locale.UK, "%.5f,%.5f", lat, lon) + (accuracyM?.let { " (±$it m)" } ?: "")
        parts += time.format(DateTimeFormatter.ofPattern("HH:mm", Locale.UK)) + "."
        var t = parts.joinToString(" ")
        if (t.length > 160 && note.isNotBlank()) return build(people, need, note.take((note.length - (t.length - 160)).coerceAtLeast(0)), lat, lon, accuracyM, time)
        if (t.length > 160) t = t.take(160)
        return t
    }
}

@Composable
fun StatusScreen(container: AppContainer, onBack: () -> Unit) {
    val p = LocalZb.current
    val online by container.connectivity.online.collectAsStateWithLifecycle()
    val fix by container.location.fix.collectAsStateWithLifecycle()
    var people by rememberSaveable { mutableIntStateOf(1) }
    var need by rememberSaveable { mutableStateOf("Nothing") }
    var note by rememberSaveable { mutableStateOf("") }
    var numbers by rememberSaveable { mutableStateOf(container.prefs.statusNumbers) }
    val pickContact = site.hammerlimbo.zerobars.core.sos.rememberPhonePicker { _, n ->
        val add = site.hammerlimbo.zerobars.core.sos.cleanNumber(n)
        if (add.isNotBlank() && add !in numbers) {
            numbers = (if (numbers.isBlank()) add else "$numbers, $add").take(60); container.prefs.statusNumbers = numbers
        }
    }
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    DisposableEffect(Unit) { container.location.start(); onDispose { container.location.stop() } }
    val text = StatusText.build(people, need, note, fix?.at?.lat, fix?.at?.lon, fix?.accuracyM?.toInt(), LocalTime.now())

    Column(Modifier.fillMaxSize().background(p.paper).statusBarsPadding().imePadding()) {
        ZbTopBar("I'm safe", online, onBack = onBack, subtitle = "Disaster mode")
        Hairline()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(14.dp))
            Column(Modifier.fillMaxWidth().background(p.paper2, RoundedCornerShape(12.dp)).padding(14.dp)) {
                Text(text, style = MaterialTheme.typography.bodyLarge.merge(CoordStyle.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize)), color = p.ink)
                Spacer(Modifier.height(6.dp))
                Text("${text.length} / 160 characters · built on this phone", style = MaterialTheme.typography.labelSmall, color = p.ink2)
            }
            if (fix == null) {
                Spacer(Modifier.height(10.dp))
                site.hammerlimbo.zerobars.core.geo.LocationPermissionButton(container.location, "Add my location")
            }
            Spacer(Modifier.height(16.dp))
            Text("How many of you?", style = MaterialTheme.typography.titleSmall, color = p.ink)
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ZbButton("−", { if (people > 1) people-- }, Modifier.width(64.dp), ZbButtonStyle.Line)
                Text("$people", Modifier.width(48.dp), style = MaterialTheme.typography.headlineSmall, color = p.ink)
                ZbButton("+", { if (people < 20) people++ }, Modifier.width(64.dp), ZbButtonStyle.Line)
            }
            Spacer(Modifier.height(16.dp))
            Text("Do you need anything?", style = MaterialTheme.typography.titleSmall, color = p.ink)
            StatusText.NEEDS.chunked(4).forEach { row ->
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { n ->
                        val on = n == need
                        Surface(
                            onClick = { need = n }, shape = RoundedCornerShape(10.dp), color = if (on) p.greenTint else p.paper,
                            border = BorderStroke(if (on) 1.5.dp else 1.dp, if (on) p.moss else p.rule), modifier = Modifier.heightIn(min = 48.dp),
                        ) { Box(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) { Text(n, style = MaterialTheme.typography.bodyMedium, color = p.ink) } }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = note, onValueChange = { note = it.take(60) }, modifier = Modifier.fillMaxWidth(), label = { Text("Anything to add (optional)") },
                singleLine = true, shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.moss, unfocusedBorderColor = p.ink3, cursorColor = p.moss),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = numbers, onValueChange = { numbers = it.take(60); container.prefs.statusNumbers = numbers }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Send to (phone numbers, comma between)") }, singleLine = true, shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.moss, unfocusedBorderColor = p.ink3, cursorColor = p.moss),
            )
            TextButton(onClick = pickContact, modifier = Modifier.heightIn(min = 48.dp)) {
                Sym(R.drawable.ic_contacts, size = 20.dp, tint = p.moss)
                Spacer(Modifier.width(8.dp))
                Text("Add from contacts", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight(700)), color = p.moss)
            }
            Spacer(Modifier.height(16.dp))
        }
        Hairline()
        Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp).navigationBarsPadding(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ZbButton("Copy", { clip.setText(AnnotatedString(text)) }, Modifier.weight(1f), ZbButtonStyle.Line, R.drawable.ic_content_copy)
            ZbButton("Open in Messages", {
                val to = numbers.split(',', ';').map { n -> n.filter { it.isDigit() || it == '+' } }.filter { it.isNotBlank() }.joinToString(";")
                runCatching { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(to))).putExtra("sms_body", text)) }
            }, Modifier.weight(1.4f), ZbButtonStyle.Primary, R.drawable.ic_send_fill)
        }
    }
}

// ---------------------------------------------------------------- Field work

/** Field work mode's panel: the manuals on this phone, importing one, and the sample manual. */
@Composable
fun FieldPanel(container: AppContainer) {
    val p = LocalZb.current
    val manuals by container.manuals.manuals.collectAsStateWithLifecycle()
    val online by container.connectivity.online.collectAsStateWithLifecycle()
    var busy by remember { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = runCatching {
            ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull() ?: "Manual.pdf"
        busy = "Reading $name on this phone…"; problem = null
        scope.launch {
            try { val m = container.manuals.import(uri, name); container.assistant.digestManual(m.id) }
            catch (e: Exception) { problem = "Couldn't read that file: ${e.message ?: e.javaClass.simpleName}" }
            finally { busy = null }
        }
    }
    SeaPanel(container)
    Spacer(Modifier.height(14.dp))
    Text("Your manuals (optional)", style = MaterialTheme.typography.titleMedium, color = p.ink)
    Text("Add a manual for a machine you work with and answers about it cite the page. Read on the phone; with signal, the cloud also writes a short digest the phone uses offline.", style = MaterialTheme.typography.bodySmall, color = p.ink2)
    Spacer(Modifier.height(6.dp))
    manuals.forEach { m ->
        Hairline()
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Sym(R.drawable.ic_engineering, size = 20.dp, tint = p.moss)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(m.title, style = MaterialTheme.typography.bodyLarge, color = p.ink, maxLines = 2)
                Text("${m.pages} pages" + if (m.digest.isNotBlank()) " · digest written online" else " · no digest yet", style = MaterialTheme.typography.bodySmall, color = p.ink2)
            }
            Surface(
                onClick = { scope.launch { container.manuals.delete(m.id) } }, shape = CircleShape, color = Color.Transparent,
                modifier = Modifier.size(48.dp).semantics { contentDescription = "Remove ${m.title}" },
            ) { Box(contentAlignment = Alignment.Center) { Sym(R.drawable.ic_delete, size = 20.dp, tint = p.ink3) } }
        }
    }
    Hairline()
    Spacer(Modifier.height(10.dp))
    busy?.let { Stamp(it, color = p.ink2); Spacer(Modifier.height(8.dp)) }
    problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.modInk); Spacer(Modifier.height(8.dp)) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ZbButton("Import a manual", { picker.launch(arrayOf("application/pdf", "text/plain", "text/markdown")) }, Modifier.weight(1f), ZbButtonStyle.Line, R.drawable.ic_add, enabled = busy == null)
        if (manuals.none { it.title == SAMPLE_TITLE }) ZbButton("Get the sample", {
            busy = "Downloading the sample manual…"; problem = null
            scope.launch {
                try { val m = container.manuals.importUrl(SAMPLE_URL, SAMPLE_TITLE); container.assistant.digestManual(m.id) }
                catch (e: Exception) { problem = "Couldn't get the sample: ${e.message ?: e.javaClass.simpleName}" }
                finally { busy = null }
            }
        }, Modifier.weight(1f), ZbButtonStyle.Line, R.drawable.ic_cloud, enabled = online && busy == null)
    }
}

/**
 * At sea: a sea pack saved before leaving harbour (waves and wind for three days, from Open-Meteo, flags worked out in
 * code). The field work chat reads it offline, like Flight's destination pack.
 */
@Composable
private fun SeaPanel(container: AppContainer) {
    val p = LocalZb.current
    val store = container.assistant.store
    val packs by store.packs.collectAsStateWithLifecycle()
    val online by container.connectivity.online.collectAsStateWithLifecycle()
    val pack = packs[ChatMode.Field.key]
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().background(p.paper2, RoundedCornerShape(12.dp)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sym(R.drawable.ic_cloud, size = 18.dp, tint = p.moss)
            Spacer(Modifier.width(6.dp))
            Text("AT SEA · BEFORE YOU LEAVE HARBOUR", style = MaterialTheme.typography.labelSmall, color = p.ink2)
        }
        Spacer(Modifier.height(4.dp))
        if (pack != null) {
            Text(pack.title, style = MaterialTheme.typography.titleMedium, color = p.ink)
            Text(pack.text.lines().drop(1).joinToString("\n"), style = MaterialTheme.typography.bodySmall, color = p.ink2)
            Spacer(Modifier.height(4.dp))
            Stamp("Saved online · used on this phone at sea")
        } else {
            Text("Save three days of waves and wind for where you are, with gale and rough-sea days marked. Then ask about it at sea with no signal.", style = MaterialTheme.typography.bodyMedium, color = p.ink)
        }
        Spacer(Modifier.height(10.dp))
        if (!container.location.granted()) {
            site.hammerlimbo.zerobars.core.geo.LocationPermissionButton(container.location, "Allow location for the sea forecast", grantedText = "Location on: you can save the forecast")
            Spacer(Modifier.height(8.dp))
        }
        ZbButton(if (busy) "Saving…" else if (pack == null) "Save sea forecast" else "Update sea forecast", {
            if (busy) return@ZbButton
            busy = true; problem = null
            scope.launch {
                try {
                    // No recent fix yet: start GPS and wait up to 20 s for one, instead of asking the person to tap again.
                    val fix = container.location.recent(60 * 60_000L) ?: run {
                        container.location.start()
                        kotlinx.coroutines.withTimeoutOrNull(20_000) {
                            var f = container.location.recent(60 * 60_000L)
                            while (f == null) { kotlinx.coroutines.delay(500); f = container.location.recent(60 * 60_000L) }
                            f
                        }
                    } ?: run { problem = "Couldn't find your position. Step outside or near a window and try again."; return@launch }
                    val days = site.hammerlimbo.zerobars.feature.field.SeaPack.fetch(fix.at.lat, fix.at.lon)
                    val saved = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("d MMM HH:mm", java.util.Locale.UK))
                    store.setPack(ChatMode.Field.key, ModePack("Sea forecast", site.hammerlimbo.zerobars.feature.field.SeaPack.text(days, saved)))
                } catch (e: site.hammerlimbo.zerobars.feature.field.SeaPack.NoSea) { problem = e.message }
                catch (e: Exception) { problem = "Couldn't get the forecast. Check the signal and try again." }
                finally { busy = false }
            }
        }, Modifier.fillMaxWidth(), ZbButtonStyle.Line, R.drawable.ic_cloud, enabled = online && !busy && container.location.granted())
        if (!online && pack == null) Text("Needs signal: save it before you leave harbour.", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = p.modInk)
        problem?.let { Text(it, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = p.modInk) }
    }
}

const val SAMPLE_TITLE = "Water Distribution System (TM 5-4610-228-13)"
const val SAMPLE_URL = "https://zerobars-ai.web.app/manuals/tm-5-4610-228-13-water-distribution-system.pdf"
