package site.hammerlimbo.zerobars.feature.trail

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.core.ai.AiException
import site.hammerlimbo.zerobars.core.ai.AiFailure
import site.hammerlimbo.zerobars.core.ai.Confidence
import site.hammerlimbo.zerobars.core.ai.Served
import site.hammerlimbo.zerobars.core.ai.prompts.AskPrompt
import site.hammerlimbo.zerobars.core.design.EmptyState
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Stamp
import site.hammerlimbo.zerobars.core.design.Sym
import site.hammerlimbo.zerobars.core.design.ZbTopBar
import site.hammerlimbo.zerobars.core.journal.Entry
import site.hammerlimbo.zerobars.core.trip.SavedTrip
import site.hammerlimbo.zerobars.core.trip.TrailFacts
import site.hammerlimbo.zerobars.core.geo.Sun
import java.time.Instant
import java.time.ZoneId
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private val QUICK = listOf(
    R.drawable.ic_water_drop to "Water nearby?",
    R.drawable.ic_schedule to "Time to turn back?",
    R.drawable.ic_thermostat to "Weather risk?",
)

private val HHMM = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)

/** Builds the Ask prompt from the pack and facts computed in code. */
fun askPrompt(container: AppContainer, trip: SavedTrip, history: List<Entry>, question: String, liveWeather: String = ""): String {
    val zone = trip.zone()
    val now = Instant.now()
    val sunset = Sun.sunset(trip.pack.trailhead.lat, trip.pack.trailhead.lon, LocalDate.now(zone))
    val fix = container.location.recent()
    val away = fix?.let { TrailFacts.awayM(trip, it.at) }
    val facts = fix?.takeIf { away == null }?.let { TrailFacts.compute(trip, it.at, sunset) }
    val position = when {
        fix == null -> "unknown (no GPS fix yet)"
        away != null -> TrailFacts.awayLine(trip, away)
        else -> "GPS fix ±${fix.accuracyM.toInt()} m"
    }
    val summary = history.takeLast(3).joinToString(" ") { "Q: ${it.question} A: ${it.answer}" }
    return AskPrompt.build(
        brief = trip.pack.compactBrief,
        summary = summary,
        position = position,
        now = HHMM.format(now.atZone(zone)),
        sunset = sunset?.let { HHMM.format(it.atZone(zone)) } ?: "unknown",
        extra = (facts?.contextLines(zone, trip.pack.summit?.name).orEmpty() + " " +
            "Weather in the pack: " + trip.pack.weatherSummary.ifBlank { "none (no forecast could be saved when this trip was planned)." } +
            (if (liveWeather.isNotBlank()) " Live forecast fetched just now: $liveWeather" else "")).trim(),
        question = question,
    )
}

@Composable
fun AskScreen(container: AppContainer, online: Boolean, openTriage: () -> Unit = {}) {
    val p = LocalZb.current
    val trips by container.trips.trips.collectAsStateWithLifecycle()
    val trip = container.activeTrip.collectAsStateWithLifecycle().value
    val all by container.journal.entries.collectAsStateWithLifecycle()
    val entries = all.filter { it.kind == "ask" && it.tripId == trip?.pack?.tripId }
    var pending by remember { mutableStateOf<String?>(null) }
    var failure by remember { mutableStateOf<AiFailure?>(null) }
    var draft by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var notifAsked by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val notifLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}

    DisposableEffect(Unit) { container.location.start(); onDispose { container.location.stop() } }
    LaunchedEffect(Unit) { container.ai.warmUp() }
    LaunchedEffect(entries.size, pending) { if (entries.isNotEmpty() || pending != null) list.animateScrollToItem(0) }

    var photoFile by remember { mutableStateOf<java.io.File?>(null) }
    var woundSeen by remember { mutableStateOf(false) }
    val camera = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { ok ->
        val f = photoFile
        if (!ok || f == null || trip == null) return@rememberLauncherForActivityResult
        pending = "What's this? (photo)"; failure = null; woundSeen = false
        scope.launch {
            try {
                val bmp = site.hammerlimbo.zerobars.core.ai.PhotoCheck.load(f) ?: throw AiException(AiFailure.OTHER)
                val prompt = site.hammerlimbo.zerobars.core.ai.PhotoCheck.PROMPT + "\nTRAIL: " + trip.pack.name + ", " + trip.pack.region
                val r = container.ai.generate(site.hammerlimbo.zerobars.core.ai.AiUse.Photo, prompt, bmp)
                val res = site.hammerlimbo.zerobars.core.ai.PhotoCheck.parse(r.text, r.served, r.latencyMs)
                    ?: site.hammerlimbo.zerobars.core.ai.PhotoCheck.finish("other", r.text.take(300), Confidence.LOW, r.served, r.latencyMs)
                val a = res.answer
                woundSeen = res.kind == "wound"
                container.journal.add(Entry(
                    id = UUID.randomUUID().toString(), kind = "ask", tripId = trip.pack.tripId, atMillis = System.currentTimeMillis(),
                    question = "What's this? (photo)", answer = a.text, confidence = a.confidence.name, safety = a.safetyFlag,
                    served = a.served.name, latencyMs = a.latencyMs, imagePath = f.path,
                    prompt = if (a.needsRecheck) prompt else "", recheckState = if (a.needsRecheck) "queued" else "",
                ))
                if (a.needsRecheck) site.hammerlimbo.zerobars.core.recheck.Recheck.schedule(ctx)
            } catch (e: AiException) { failure = e.failure } finally { pending = null }
        }
    }
    fun takePhoto() {
        val dir = java.io.File(ctx.filesDir, "photos").apply { mkdirs() }
        val f = java.io.File(dir, "photo-${System.currentTimeMillis()}.jpg")
        photoFile = f
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        runCatching { camera.launch(uri) }
    }

    fun send(q: String) {
        val question = q.trim()
        if (trip == null || question.isEmpty() || pending != null) return
        pending = question; failure = null; draft = ""
        scope.launch {
            try {
                // With signal, today's forecast is fetched fresh (a few seconds at most), so weather questions don't
                // depend on what was saved at planning time.
                val live = if (online) kotlinx.coroutines.withTimeoutOrNull(6_000) {
                    runCatching {
                        container.planner.weather(
                            site.hammerlimbo.zerobars.core.trip.LatLon(trip.pack.trailhead.lat, trip.pack.trailhead.lon),
                            LocalDate.now(trip.zone()), trip.pack.trailhead.elevationM ?: 0,
                        ).summary
                    }.getOrNull()
                }.orEmpty() else ""
                val prompt = askPrompt(container, trip, entries, question, live)
                val a = container.asker.ask(question, prompt, online)
                container.journal.add(Entry(
                    id = UUID.randomUUID().toString(), kind = "ask", tripId = trip.pack.tripId,
                    atMillis = System.currentTimeMillis(), question = question, answer = a.text,
                    confidence = a.confidence.name, safety = a.safetyFlag, served = a.served.name, latencyMs = a.latencyMs,
                    prompt = if (a.needsRecheck) prompt else "", recheckState = if (a.needsRecheck) "queued" else "",
                ))
                if (a.needsRecheck) {
                    site.hammerlimbo.zerobars.core.recheck.Recheck.schedule(ctx)
                    if (android.os.Build.VERSION.SDK_INT >= 33 && !notifAsked) { notifAsked = true; notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
                }
            } catch (e: AiException) {
                failure = e.failure; draft = question
            } finally { pending = null }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        var confirmClear by remember { mutableStateOf(false) }
        ZbTopBar("Ask", online, subtitle = trip?.let { "About ${it.pack.name}" }, trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (entries.isNotEmpty() && pending == null) {
                    Surface(
                        onClick = { confirmClear = true }, shape = androidx.compose.foundation.shape.CircleShape, color = androidx.compose.ui.graphics.Color.Transparent,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "Clear questions" },
                    ) { Box(contentAlignment = Alignment.Center) { Sym(R.drawable.ic_delete, size = 22.dp, tint = LocalZb.current.ink2) } }
                }
                site.hammerlimbo.zerobars.core.design.SignalChip(online)
            }
        })
        if (confirmClear) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { confirmClear = false },
                title = { Text("Clear these questions?") },
                text = { Text("Every question and answer about ${trip?.pack?.name ?: "this trail"} is removed from this phone. Triage and SOS history stay.") },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        val id = trip?.pack?.tripId
                        scope.launch { container.journal.removeAll { it.kind == "ask" && it.tripId == id } }
                        confirmClear = false
                    }) { Text("Clear") }
                },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmClear = false }) { Text("Keep") } },
            )
        }
        Hairline()
        if (trip == null) {
            EmptyState("Ask about your trail", "Answers come from your trip pack, on this phone. Save a trip pack first.")
            return@Column
        }
        Box(Modifier.weight(1f)) {
            if (entries.isEmpty() && pending == null) {
                EmptyState(
                    "Ask about ${trip.pack.name}",
                    "Water, turn-back time, weather, the route. Answers are made on this phone from your trip pack, " +
                        "and anything unsure is re-checked online when you have signal.",
                )
            }
            LazyColumn(
                state = list, reverseLayout = true, modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.Bottom),
            ) {
                if (failure != null) item("fail") { FailureNote(failure!!) }
                if (woundSeen) item("wound") {
                    Column(Modifier.fillMaxWidth().background(p.highTint, RoundedCornerShape(12.dp)).padding(14.dp)) {
                        Text("That looks like a bite or wound. Triage will walk you through it.", style = MaterialTheme.typography.bodyLarge, color = p.ink)
                        Spacer(Modifier.size(10.dp))
                        site.hammerlimbo.zerobars.core.design.ZbButton("Start triage", { openTriage() }, style = site.hammerlimbo.zerobars.core.design.ZbButtonStyle.Alarm, icon = R.drawable.ic_medical_services_fill)
                    }
                }
                if (pending != null) item("pending") { Column { Question(pending!!); Spacer(Modifier.size(12.dp)); Thinking(container.ai.status.value == site.hammerlimbo.zerobars.core.ai.DeviceStatus.AVAILABLE) } }
                items(entries.reversed(), key = { it.id }) { e -> Turn(e, trip) }
            }
        }
        Hairline()
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (QUICK + (R.drawable.ic_photo_camera to "What's this?")).forEach { (icon, label) ->
                Surface(
                    onClick = { if (label == "What's this?") takePhoto() else send(label) }, enabled = pending == null, shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, p.ink3), color = p.paper, modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        Sym(icon, size = 20.dp, tint = p.ink)
                        Spacer(Modifier.width(6.dp))
                        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize), color = p.ink)
                    }
                }
            }
        }
        Row(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = it.take(AskPrompt.QUESTION_MAX) },
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                placeholder = { Text("Ask about this trail", style = MaterialTheme.typography.bodyLarge) },
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = RoundedCornerShape(12.dp), singleLine = false, maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send(draft) }),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.moss, unfocusedBorderColor = p.ink3, cursorColor = p.moss),
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = { send(draft) }, enabled = draft.isNotBlank() && pending == null,
                shape = RoundedCornerShape(16.dp), color = if (draft.isNotBlank()) p.moss else p.paper2,
                modifier = Modifier.size(56.dp).semantics { contentDescription = "Send" },
            ) { Box(contentAlignment = Alignment.Center) { Sym(R.drawable.ic_send_fill, tint = if (draft.isNotBlank()) p.onPrimary else p.ink3) } }
        }
    }
}

@Composable
private fun Question(text: String) {
    val p = LocalZb.current
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(
            text,
            Modifier.widthIn(max = 300.dp).background(p.paper2, RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(700)), color = p.ink,
        )
    }
}

@Composable
private fun Turn(e: Entry, trip: SavedTrip) {
    val p = LocalZb.current
    val conf = runCatching { Confidence.valueOf(e.confidence) }.getOrDefault(Confidence.LOW)
    val served = runCatching { Served.valueOf(e.served) }.getOrDefault(Served.ON_DEVICE)
    val time = HHMM.format(Instant.ofEpochMilli(e.atMillis).atZone(ZoneId.systemDefault()))
    Column(Modifier.animateContentSize()) {
        Question(e.question)
        if (e.imagePath.isNotBlank()) {
            val thumb = remember(e.imagePath) { site.hammerlimbo.zerobars.core.ai.PhotoCheck.load(java.io.File(e.imagePath), 480)?.asImageBitmap() }
            if (thumb != null) Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.CenterEnd) {
                androidx.compose.foundation.Image(thumb, "Your photo", Modifier.size(160.dp).background(p.paper2, RoundedCornerShape(12.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            }
        }
        Spacer(Modifier.size(12.dp))
        Text(e.answer, style = MaterialTheme.typography.bodyLarge, color = p.ink)
        Spacer(Modifier.size(8.dp))
        Hairline()
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Stamp("${served.words} · $time", Modifier.weight(1f))
            Text("Confidence", style = MaterialTheme.typography.bodySmall, color = p.ink2)
            Spacer(Modifier.width(6.dp))
            MiniScale(conf.steps)
            Spacer(Modifier.width(6.dp))
            Text(conf.words, style = MaterialTheme.typography.bodySmall, color = p.ink2)
        }
        ReportLink(e)
        when (e.recheckState) {
            "queued" -> DashedNote(R.drawable.ic_history, "Will re-check online", " when you have signal. You'll get a notification with the updated answer.")
            "done" -> RecheckedCard(e, trip)
        }
    }
}

@Composable
fun MiniScale(steps: Int) {
    val p = LocalZb.current
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.semantics { contentDescription = "$steps of 3" }) {
        repeat(3) { i ->
            Box(Modifier.size(10.dp).background(if (i < steps) p.ink else p.paper, RoundedCornerShape(2.dp)).border(1.5.dp, if (i < steps) p.ink else p.ink3, RoundedCornerShape(2.dp)))
        }
    }
}

@Composable
private fun DashedNote(icon: Int, bold: String, rest: String) {
    val p = LocalZb.current
    Row(
        Modifier.padding(top = 10.dp).fillMaxWidth()
            .drawBehind {
                drawRoundRect(p.ink3, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))), cornerRadius = CornerRadius(10.dp.toPx()))
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Sym(icon, size = 20.dp, tint = p.ink2)
        Spacer(Modifier.width(8.dp))
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight(800), color = p.ink)); append(bold); pop(); append(rest)
            },
            style = MaterialTheme.typography.bodyMedium, color = p.ink2,
        )
    }
}

@Composable
private fun RecheckedCard(e: Entry, trip: SavedTrip) {
    val p = LocalZb.current
    Column(Modifier.padding(top = 10.dp).fillMaxWidth().background(p.greenTint, RoundedCornerShape(10.dp)).padding(12.dp)) {
        Stamp("Re-checked online · ${HHMM.format(Instant.ofEpochMilli(e.recheckAtMillis).atZone(ZoneId.systemDefault()))}", color = if (p.dark) p.moss else p.forest)
        Spacer(Modifier.size(6.dp))
        Text(e.recheckAnswer, style = MaterialTheme.typography.bodyLarge, color = p.ink)
    }
}

@Composable
private fun Thinking(onPhone: Boolean) {
    val p = LocalZb.current
    Stamp(if (onPhone) "Thinking on this phone…" else "Asking online…", color = p.ink2)
}

@Composable
private fun FailureNote(f: AiFailure) {
    val p = LocalZb.current
    Text(f.words, Modifier.fillMaxWidth().background(p.modTint, RoundedCornerShape(10.dp)).padding(12.dp), style = MaterialTheme.typography.bodyMedium, color = p.ink)
}

/** Report an AI answer: opens an email to the team with the question and answer filled in. Nothing is sent by itself. */
@Composable
private fun ReportLink(e: Entry) {
    val p = LocalZb.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        androidx.compose.material3.TextButton(
            onClick = {
                val body = "Question: ${e.question}\nAnswer: ${e.answer}\nWhere it was made: ${e.served}\nWhat was wrong:\n"
                val i = android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:hello@hammerlimbo.site"))
                    .putExtra(android.content.Intent.EXTRA_SUBJECT, "ZeroBars AI: reporting an answer").putExtra(android.content.Intent.EXTRA_TEXT, body)
                runCatching { ctx.startActivity(i) }
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Report this answer", style = MaterialTheme.typography.bodySmall, color = p.ink2) }
    }
}
