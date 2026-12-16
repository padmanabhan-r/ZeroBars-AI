package site.hammerlimbo.zerobars.feature.trail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.TriageHandoff
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.HeavyRule
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Stamp
import site.hammerlimbo.zerobars.core.design.Sym
import site.hammerlimbo.zerobars.core.design.UrgencyScale
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.design.ZbButtonStyle
import site.hammerlimbo.zerobars.core.design.ZbTopBar
import site.hammerlimbo.zerobars.core.journal.Entry
import site.hammerlimbo.zerobars.core.triage.CallNow
import site.hammerlimbo.zerobars.core.triage.Node
import site.hammerlimbo.zerobars.core.triage.Route
import site.hammerlimbo.zerobars.core.triage.TriagePath
import site.hammerlimbo.zerobars.core.triage.TriageTree
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

const val DISCLAIMER = "Guidance only — not a diagnosis. Call emergency services if in doubt."

/** Triage: what happened → one question per screen → what to do now. Never leaves the phone. */
@Composable
fun TriageScreen(container: AppContainer, online: Boolean, openSos: () -> Unit, dialEmergency: () -> Unit) =
    site.hammerlimbo.zerobars.core.design.LargeType { TriageFlow(container, online, openSos, dialEmergency) }

/** Triage keeps the larger type: it is read in an emergency, maybe in sun or with gloves. */
@Composable
private fun TriageFlow(container: AppContainer, online: Boolean, openSos: () -> Unit, dialEmergency: () -> Unit) {
    val tree = container.triageTree
    var situationId by rememberSaveable { mutableStateOf<String?>(null) }
    var visited by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var answers by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var said by rememberSaveable { mutableStateOf("") }
    var routedOnPhone by rememberSaveable { mutableStateOf(false) }
    val path = situationId?.let { tree.situation(it) }?.let { s ->
        if (visited.isEmpty()) TriagePath.start(tree, s)
        else TriagePath(s, visited, answers, visited.map { tree.node(it).level }.maxBy { it.steps })
    }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { container.ai.warmUp() }

    fun restart() { situationId = null; visited = emptyList(); answers = emptyList(); said = "" }

    androidx.activity.compose.BackHandler(enabled = path != null) {
        val b = path?.back(tree)
        if (b == null) restart() else { visited = b.visited; answers = b.answers }
    }

    AnimatedContent(
        targetState = path?.visited?.lastOrNull() ?: "start",
        transitionSpec = { (slideInHorizontally(tween(220)) { it / 6 } + fadeIn(tween(220))) togetherWith fadeOut(tween(120)) },
        label = "triage",
    ) { key ->
        if (key == "start" || path == null) {
            TriageStart(container, online, dialEmergency) { s, words, byModel ->
                situationId = s; said = words; routedOnPhone = byModel
                visited = listOf(tree.situation(s)!!.start); answers = emptyList()
            }
        } else {
            val node = tree.node(key)
            val p2 = path.let { if (it.visited.last() == key) it else it }
            if (node.kind == "outcome") {
                TriageResult(container, online, tree, p2, node, said, openSos, dialEmergency, onRestart = { restart() })
            } else {
                TriageQuestion(container, online, tree, p2, node, said, routedOnPhone, openSos) { option ->
                    val next = p2.choose(tree, option)
                    visited = next.visited; answers = next.answers
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TriageStart(container: AppContainer, online: Boolean, dialEmergency: () -> Unit, start: (String, String, Boolean) -> Unit) {
    val p = LocalZb.current
    val tree = container.triageTree
    var words by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var miss by remember { mutableStateOf(false) }
    var callNow by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun go() {
        if (words.isBlank() || busy) return
        busy = true; miss = false; callNow = false
        scope.launch {
            val r = container.triageRouter.route(words)
            busy = false
            when (r) {
                is Route -> start(r.situation.id, r.restated, r.byModel)
                CallNow -> callNow = true
                null -> miss = true
            }
        }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        ZbTopBar("Triage", online)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            HeavyRule()
            Text("What happened?", Modifier.padding(top = 16.dp).semantics { heading() }, style = MaterialTheme.typography.headlineSmall, color = p.ink)
            Text("Say it in your own words, or pick one below.", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge, color = p.ink2)
            Spacer(Modifier.size(14.dp))
            OutlinedTextField(
                words, { words = it.take(300) }, Modifier.fillMaxWidth().heightIn(min = 56.dp),
                placeholder = { Text("e.g. she slipped and her ankle is swelling", style = MaterialTheme.typography.bodyLarge) },
                textStyle = MaterialTheme.typography.bodyLarge, shape = RoundedCornerShape(12.dp), minLines = 2,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { go() }),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.moss, unfocusedBorderColor = p.ink3, cursorColor = p.moss),
            )
            Spacer(Modifier.size(10.dp))
            ZbButton(if (busy) "Reading on this phone…" else "Continue", { go() }, enabled = words.isNotBlank() && !busy)
            if (miss) Text("Pick the one closest to what happened.", Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium, color = p.modInk)
            if (callNow) Column(Modifier.padding(top = 16.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive }) {
                Text("Call ${container.emergencyNumber} now.", style = MaterialTheme.typography.headlineSmall, color = p.high)
                Spacer(Modifier.size(10.dp))
                ZbButton("Call ${container.emergencyNumber}", dialEmergency, style = ZbButtonStyle.Alarm, icon = R.drawable.ic_call)
                Text("Then pick a guide below if one fits.", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = p.ink2)
            }
            Spacer(Modifier.size(18.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tree.situations.forEach { s ->
                    Surface(
                        onClick = { start(s.id, s.title, false) }, shape = RoundedCornerShape(10.dp), color = p.paper,
                        border = BorderStroke(1.5.dp, if (s.id == "unresponsive") p.high else p.ink), modifier = Modifier.heightIn(min = 56.dp),
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(s.title, style = MaterialTheme.typography.labelMedium.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                                color = if (s.id == "unresponsive") p.high else p.ink)
                        }
                    }
                }
            }
            Spacer(Modifier.size(18.dp))
            ZbButton("Call ${container.emergencyNumber}", dialEmergency, style = ZbButtonStyle.LineAlarm, icon = R.drawable.ic_call)
            Spacer(Modifier.size(16.dp))
        }
        Foot(tree)
    }
}

@Composable
internal fun TriageQuestion(
    container: AppContainer, online: Boolean, tree: TriageTree, path: TriagePath, node: Node, said: String,
    routedOnPhone: Boolean, openSos: () -> Unit, choose: (site.hammerlimbo.zerobars.core.triage.Option) -> Unit,
) = site.hammerlimbo.zerobars.core.design.LargeType { TriageQuestionBody(container, online, tree, path, node, said, routedOnPhone, openSos, choose) }

@Composable
private fun TriageQuestionBody(
    container: AppContainer, online: Boolean, tree: TriageTree, path: TriagePath, node: Node, said: String,
    routedOnPhone: Boolean, openSos: () -> Unit, choose: (site.hammerlimbo.zerobars.core.triage.Option) -> Unit,
) {
    val p = LocalZb.current
    Column(Modifier.fillMaxSize()) {
        ZbTopBar("Triage", online, trailing = {
            Surface(onClick = openSos, color = androidx.compose.ui.graphics.Color.Transparent, shape = RoundedCornerShape(8.dp), modifier = Modifier.heightIn(min = 56.dp)) {
                Row(Modifier.padding(horizontal = 10.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Sym(R.drawable.ic_sms, size = 20.dp, tint = p.high); Spacer(Modifier.width(6.dp))
                    Text("Draft SOS", style = MaterialTheme.typography.labelMedium, color = p.high)
                }
            }
        })
        HeavyRule()
        UrgencyScale(path.urgency, "Step ${path.visited.size}", Modifier.padding(horizontal = 20.dp, vertical = 14.dp))
        Hairline()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (said.isNotBlank()) {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                    Text(buildAnnotatedString {
                        append("You said: "); withStyle(SpanStyle(fontWeight = FontWeight(700), color = p.ink)) { append("“$said”") }
                    }, style = MaterialTheme.typography.bodyMedium, color = p.ink2)
                    if (routedOnPhone) Stamp("Read on this phone", Modifier.padding(top = 4.dp))
                }
            }
            Text(node.question, Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).semantics { heading() }, style = MaterialTheme.typography.headlineSmall, color = p.ink)
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                node.options.forEach { o ->
                    Surface(onClick = { choose(o) }, shape = RoundedCornerShape(14.dp), color = p.paper, border = BorderStroke(1.5.dp, p.ink),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp)) {
                        Row(Modifier.padding(start = 18.dp, end = 14.dp).heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(o.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize * 1.12f), color = p.ink)
                            Sym(R.drawable.ic_chevron_right, tint = p.ink2)
                        }
                    }
                }
            }
            if (node.callIf.isNotBlank()) Escalation(container, node.callIf, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp))
            Spacer(Modifier.size(16.dp))
        }
        Foot(tree)
    }
}

@Composable
internal fun TriageResult(
    container: AppContainer, online: Boolean, tree: TriageTree, path: TriagePath, node: Node, said: String,
    openSos: () -> Unit, dialEmergency: () -> Unit, onRestart: () -> Unit,
) = site.hammerlimbo.zerobars.core.design.LargeType { TriageResultBody(container, online, tree, path, node, said, openSos, dialEmergency, onRestart) }

@Composable
private fun TriageResultBody(
    container: AppContainer, online: Boolean, tree: TriageTree, path: TriagePath, node: Node, said: String,
    openSos: () -> Unit, dialEmergency: () -> Unit, onRestart: () -> Unit,
) {
    val p = LocalZb.current
    val active = container.activeTrip.value
    val zone = ZoneId.systemDefault() // the phone's own clock, wherever the trip is
    val decidedAt = remember(node.id) { Instant.now() }
    // Hand what was found to the SOS draft, and log the session (on this phone only; never re-checked online).
    LaunchedEffect(node.id) {
        container.triageHandoff.value = TriageHandoff(node.sosCondition, node.conditions, System.currentTimeMillis())
        container.journal.add(Entry(
            id = UUID.randomUUID().toString(), kind = "triage", tripId = active?.pack?.tripId.orEmpty(),
            atMillis = decidedAt.toEpochMilli(), question = path.situation.title, answer = node.verdict,
            confidence = path.urgency.name, safety = true, served = "ON_DEVICE",
        ))
    }
    Column(Modifier.fillMaxSize()) {
        ZbTopBar("Triage result", online, onBack = onRestart)
        HeavyRule()
        UrgencyScale(path.urgency, "Result", Modifier.padding(horizontal = 20.dp, vertical = 14.dp))
        Hairline()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text(node.verdict, Modifier.padding(top = 18.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium, color = p.ink)
            if (said.isNotBlank()) Text("You said: “$said”", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, color = p.ink2)
            Stamp("Decided on this phone · ${DateTimeFormatter.ofPattern("HH:mm", Locale.UK).format(decidedAt.atZone(zone))}", Modifier.padding(top = 6.dp))
            Spacer(Modifier.size(14.dp))
            HeavyRule()
            Section("Do this now", node.doNow, numbered = true)
            if (node.doNot.isNotEmpty()) Section("Do not", node.doNot, numbered = false)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.fillMaxWidth().background(p.highTint, RoundedCornerShape(12.dp)).padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Sym(R.drawable.ic_emergency_fill, tint = p.high, size = 22.dp); Spacer(Modifier.width(8.dp))
                    Text(if (node.callNow) "Get help now" else "Get help if…", style = MaterialTheme.typography.titleSmall, color = p.ink)
                }
                node.getHelpIf.forEach { Text(it, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, color = p.ink) }
            }
            Spacer(Modifier.size(14.dp))
            if (!node.callNow) {
                ZbButton("Draft SOS", openSos, style = ZbButtonStyle.Line, icon = R.drawable.ic_sms_fill)
                Spacer(Modifier.size(10.dp))
                ZbButton("Call ${container.emergencyNumber}", dialEmergency, style = ZbButtonStyle.LineAlarm, icon = R.drawable.ic_call)
                Spacer(Modifier.size(10.dp))
            }
            ZbButton("Start again", onRestart, style = ZbButtonStyle.Line)
            Spacer(Modifier.size(16.dp))
        }
        if (node.callNow) {
            // When the answer is "get help now", the two ways to get it never scroll out of reach.
            Hairline()
            Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ZbButton("Draft SOS", openSos, Modifier.weight(1f), ZbButtonStyle.Alarm, R.drawable.ic_sms_fill, height = 64.dp)
                ZbButton("Call ${container.emergencyNumber}", dialEmergency, Modifier.weight(1f), ZbButtonStyle.LineAlarm, R.drawable.ic_call, height = 64.dp)
            }
        }
        Foot(tree)
    }
}

@Composable
private fun Section(title: String, lines: List<String>, numbered: Boolean) {
    val p = LocalZb.current
    Text(title, Modifier.padding(top = 10.dp, bottom = 2.dp), style = MaterialTheme.typography.titleSmall, color = p.ink)
    lines.forEachIndexed { i, l ->
        Row(Modifier.padding(vertical = 7.dp)) {
            Text(if (numbered) "${i + 1}" else "–", Modifier.width(28.dp), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(700)), color = p.moss)
            Text(l, style = MaterialTheme.typography.bodyLarge, color = p.ink)
        }
        Hairline()
    }
}

@Composable
private fun Escalation(container: AppContainer, line: String, modifier: Modifier) {
    val p = LocalZb.current
    Row(modifier.fillMaxWidth().background(p.highTint, RoundedCornerShape(12.dp)).padding(14.dp)) {
        Sym(R.drawable.ic_emergency_fill, tint = p.high, size = 22.dp)
        Spacer(Modifier.width(8.dp))
        Text(buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight(800))) { append("Call ${container.emergencyNumber}. ") }
            append(line)
        }, style = MaterialTheme.typography.bodyMedium, color = p.ink)
    }
}

@Composable
private fun Foot(tree: TriageTree) {
    val p = LocalZb.current
    Column {
        Hairline()
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text(buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight(700), color = p.ink)) { append("Guidance only — not a diagnosis.") }
                append(" Call emergency services if in doubt.")
            }, style = MaterialTheme.typography.bodySmall, color = p.ink2)
            Text("Steps quoted from the ${tree.source.short}.", style = MaterialTheme.typography.bodySmall, color = p.ink3)
        }
    }
}
