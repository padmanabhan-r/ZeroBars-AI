package site.hammerlimbo.zerobars.feature.trail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.core.ai.Served
import site.hammerlimbo.zerobars.core.design.EmptyState
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.HeavyRule
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Stamp
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.design.ZbButtonStyle
import site.hammerlimbo.zerobars.core.design.ZbTopBar
import site.hammerlimbo.zerobars.core.journal.Entry
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Log & stats: what happened on this trip, where each answer was made, and how fast. */
@Composable
fun LogScreen(container: AppContainer, online: Boolean, openDeveloper: () -> Unit) {
    val p = LocalZb.current
    val entries by container.journal.entries.collectAsStateWithLifecycle()
    val trips by container.trips.trips.collectAsStateWithLifecycle()
    val zone = container.activeTrip.collectAsStateWithLifecycle().value?.zone() ?: ZoneId.systemDefault()
    val asks = entries.filter { it.kind == "ask" }
    val onPhone = asks.count { it.served == Served.ON_DEVICE.name }
    val onlineN = asks.count { it.served == Served.CLOUD.name }
    val avg = asks.filter { it.latencyMs > 0 }.map { it.latencyMs }.average().takeIf { !it.isNaN() }
    val rechecked = asks.filter { it.recheckState == "done" }
    Column(Modifier.fillMaxSize()) {
        ZbTopBar("Log", online)
        if (entries.isEmpty()) {
            EmptyState("Nothing logged yet", "Your questions, triage sessions and SOS drafts appear here, with where each answer was made.") {
                ZbButton("Developer details", openDeveloper, style = ZbButtonStyle.Line)
            }
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 0.dp)) {
            item {
                HeavyRule()
                Row(Modifier.height(IntrinsicSize.Min).padding(vertical = 4.dp)) {
                    Stat("$onPhone", "on this phone", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).fillMaxHeight().background(p.rule))
                    Stat("$onlineN", "checked online", Modifier.weight(1f).padding(start = 14.dp))
                    Box(Modifier.width(1.dp).fillMaxHeight().background(p.rule))
                    Stat(avg?.let { String.format(Locale.UK, "%.1f s", it / 1000) } ?: "—", "average answer", Modifier.weight(1f).padding(start = 14.dp))
                }
                Hairline()
                if (rechecked.isNotEmpty()) {
                    Text("Re-checked online", Modifier.padding(top = 16.dp, bottom = 6.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = p.ink)
                    rechecked.forEach { e ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).background(p.greenTint, RoundedCornerShape(10.dp)).padding(12.dp)) {
                            Text(e.question, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(700)), color = p.ink)
                            Text("On this phone: ${e.answer}", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = p.ink2)
                            Text("Online: ${e.recheckAnswer}", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = p.ink)
                        }
                    }
                }
                Text("Timeline", Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = p.ink)
            }
            items(entries.reversed(), key = { it.id }) { e -> Row1(e, zone) }
            item {
                Spacer(Modifier.size(16.dp))
                ZbButton("Developer details", openDeveloper, style = ZbButtonStyle.Line)
                Spacer(Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    val p = LocalZb.current
    Column(modifier.padding(vertical = 10.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = p.ink)
        Text(label, style = MaterialTheme.typography.bodySmall, color = p.ink2)
    }
}

@Composable
private fun Row1(e: Entry, zone: ZoneId) {
    val p = LocalZb.current
    val time = DateTimeFormatter.ofPattern("HH:mm", Locale.UK).format(Instant.ofEpochMilli(e.atMillis).atZone(zone))
    val kind = when (e.kind) { "ask" -> "Ask"; "triage" -> "Triage"; "sos" -> "SOS draft"; else -> e.kind }
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row {
            Text("$time  $kind", style = MaterialTheme.typography.bodySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(700)), color = p.ink2)
        }
        Text(e.question, style = MaterialTheme.typography.bodyLarge, color = p.ink)
        if (e.answer.isNotBlank()) Text(e.answer, style = MaterialTheme.typography.bodyMedium, color = p.ink2, maxLines = 2)
        val where = when {
            e.kind == "triage" || e.kind == "sos" -> "On this phone"
            e.served == Served.CLOUD.name -> "Checked online"
            else -> "On this phone"
        }
        Stamp(where + if (e.recheckState == "done") " · re-checked online" else if (e.recheckState == "queued") " · re-check waiting" else "", Modifier.padding(top = 4.dp))
    }
    Hairline()
}
