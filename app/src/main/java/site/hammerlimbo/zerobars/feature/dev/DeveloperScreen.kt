@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package site.hammerlimbo.zerobars.feature.dev

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.ai.InferenceMode
import kotlinx.coroutines.launch
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.BuildConfig
import site.hammerlimbo.zerobars.core.ai.AiException
import site.hammerlimbo.zerobars.core.ai.AiUse
import site.hammerlimbo.zerobars.core.ai.statusWords
import site.hammerlimbo.zerobars.core.design.Hairline
import site.hammerlimbo.zerobars.core.design.HeavyRule
import site.hammerlimbo.zerobars.core.design.LocalZb
import site.hammerlimbo.zerobars.core.design.Stamp
import site.hammerlimbo.zerobars.core.design.ZbButton
import site.hammerlimbo.zerobars.core.design.ZbTopBar

/**
 * Settings > Developer details: the plumbing the main UI keeps out of sight (model names, modes, latency), for anyone
 * checking what served an answer. The prompt playground exists in debug builds only.
 */
@Composable
fun DeveloperScreen(container: AppContainer, online: Boolean, onBack: () -> Unit) {
    val p = LocalZb.current
    val ai = container.ai
    val status by ai.status.collectAsStateWithLifecycle()
    val bytes by ai.downloadedBytes.collectAsStateWithLifecycle()
    val log by ai.log.collectAsStateWithLifecycle()
    var modelName by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf(container.prefs.previewModel) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(preview) { ai.refreshStatus(); modelName = ai.deviceModelName() }

    Column(Modifier.fillMaxSize()) {
        ZbTopBar("Developer details", online, onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            HeavyRule()
            Fact("On-device model", statusWords(status, bytes))
            Fact("On-device model name", modelName ?: "not reported")
            Fact("Cloud model", ai.cloudModelName)
            val fc by ai.functionCallingOnDevice.collectAsStateWithLifecycle()
            val fcCalls by ai.functionCalls.collectAsStateWithLifecycle()
            val structured by ai.structuredCalls.collectAsStateWithLifecycle()
            LaunchedEffect(status) { if (fc == null) ai.probeFunctionCalling() }
            Fact("On-device function calling (SDK)", when (fc) {
                true -> "Served by this phone's model · used for the assistant's tools ($fcCalls calls this session)"
                false -> "Not served by this phone's model · the app's own tool loop runs the tools"
                null -> "Not tested yet (needs the on-device model)"
            })
            val structuredHere by ai.structuredOnDevice.collectAsStateWithLifecycle()
            Fact(
                "Structured output (SDK generateObject)",
                "Online: Ask · $structured answers this session · On this phone: " + when (structuredHere) {
                    true -> "served by this phone's model"
                    false -> "not served by this phone's model; it answers in JSON text that code checks"
                    null -> "not tested yet"
                },
            )
            val appCheck by site.hammerlimbo.zerobars.AppCheckStatus.state.collectAsStateWithLifecycle()
            Fact("App Check", appCheck)
            val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as site.hammerlimbo.zerobars.ZeroBarsApp
            androidx.compose.material3.TextButton(onClick = { app.refreshAppCheck() }) { Text("Check App Check again") }
            Fact("Privacy policy", "zerobars-ai.web.app/privacy")
            Fact("Online answers used today", "Trail ${container.budget.usedToday()} of 40 · Assistant ${container.assistant.budget.usedToday()} of 60")
            Fact("Version", "${site.hammerlimbo.zerobars.BuildConfig.VERSION_NAME} (${site.hammerlimbo.zerobars.BuildConfig.VERSION_CODE})")
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Use the preview on-device model", style = MaterialTheme.typography.bodyLarge, color = p.ink)
                    Text("PREVIEW is the newer Nano; STABLE is the default.", style = MaterialTheme.typography.bodySmall, color = p.ink2)
                }
                Switch(checked = preview, onCheckedChange = {
                    preview = it; container.prefs.previewModel = it; ai.preview = it
                })
            }
            Hairline()
            if (BuildConfig.DEBUG) Playground(container)
            TestSet(container)
            Spacer(Modifier.height(16.dp))
            Text("Calls this session", style = MaterialTheme.typography.titleSmall, color = p.ink)
            val done = log.filter { it.served != null }
            val avg = if (done.isEmpty()) 0 else done.map { it.latencyMs }.average().toInt()
            Text(
                "${done.count { it.served?.name == "ON_DEVICE" }} on this phone · ${done.count { it.served?.name == "CLOUD" }} online · " +
                    "${log.count { it.failure != null }} failed · average ${avg} ms",
                style = MaterialTheme.typography.bodyMedium, color = p.ink2,
            )
            log.takeLast(20).reversed().forEach {
                Text(
                    "${it.use.key}: ${it.served?.words ?: it.failure?.name} · ${it.latencyMs} ms",
                    style = MaterialTheme.typography.bodySmall, color = p.ink2,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    val p = LocalZb.current
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = p.ink2)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = p.ink)
    }
    Hairline()
}

/** Debug only: send one prompt down a chosen path and see the answer, where it was made and how long it took. */
@Composable
private fun Playground(container: AppContainer) {
    val p = LocalZb.current
    var prompt by remember { mutableStateOf("In one sentence: what should a hiker do if fog rolls in near a summit?") }
    var mode by remember { mutableStateOf(InferenceMode.PREFER_ON_DEVICE) }
    var answer by remember { mutableStateOf<String?>(null) }
    var stamp by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Spacer(Modifier.height(16.dp))
    Text("Prompt playground", style = MaterialTheme.typography.titleSmall, color = p.ink)
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth(), minLines = 3, shape = RoundedCornerShape(12.dp))
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            InferenceMode.PREFER_ON_DEVICE to "Prefer phone",
            InferenceMode.ONLY_ON_DEVICE to "Phone only",
            InferenceMode.ONLY_IN_CLOUD to "Online only",
        ).forEach { (m, label) ->
            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
    Spacer(Modifier.height(8.dp))
    ZbButton(if (busy) "Asking…" else "Ask", enabled = !busy, onClick = {
        busy = true; answer = null; stamp = null
        scope.launch {
            try {
                val r = container.ai.generate(AiUse.Ask, prompt, mode = mode)
                answer = r.text; stamp = "${r.served.words} · ${r.latencyMs} ms"
            } catch (e: AiException) {
                answer = e.failure.words; stamp = e.failure.name
            } finally { busy = false }
        }
    })
    if (answer != null) {
        Spacer(Modifier.height(12.dp))
        Text(answer!!, style = MaterialTheme.typography.bodyLarge, color = p.ink)
        if (stamp != null) Stamp(stamp!!, Modifier.padding(top = 6.dp))
    }
    Spacer(Modifier.height(16.dp))
    Hairline()
}

/**
 * The measured test set (eval/cases.json), on the phone and online, with a CSV to share. Every build has it. Held-out
 * set 2 (eval/heldout2.json) runs from its own button and exports as heldout2-….csv.
 */
@Composable
private fun TestSet(container: AppContainer) {
    val p = LocalZb.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    var status by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf<String?>(null) }
    var file by remember { mutableStateOf<java.io.File?>(null) }
    val scope = rememberCoroutineScope()
    val heldoutCount = remember {
        runCatching {
            kotlinx.serialization.json.Json.parseToJsonElement(ctx.assets.open(site.hammerlimbo.zerobars.core.eval.HeldoutContext.FILE).bufferedReader().readText())
                .let { (it as kotlinx.serialization.json.JsonObject)["cases"]?.let { c -> (c as kotlinx.serialization.json.JsonArray).size } ?: 0 }
        }.getOrDefault(0)
    }
    fun start(which: String) {
        status = "Starting…"; running = which; summary = null; file = null
        view.keepScreenOn = true // on-device answers need the app in the foreground for the whole run
        scope.launch {
            val runner = site.hammerlimbo.zerobars.core.eval.EvalRunner(ctx, container)
            val rows = mutableListOf<site.hammerlimbo.zerobars.core.eval.EvalRow>()
            val prefix = if (which == "heldout2") "heldout2-" else ""
            try {
                if (which == "heldout2") runner.runHeldout(rows) { status = it } else rows += runner.run { status = it }
                summary = if (rows.isEmpty()) "No cases in ${site.hammerlimbo.zerobars.core.eval.HeldoutContext.FILE}." else runner.summary(rows)
                if (rows.isNotEmpty()) file = runner.export(rows, prefix)
            } catch (e: kotlinx.coroutines.CancellationException) {
                if (rows.isNotEmpty()) runner.export(rows, prefix + "partial-")
                throw e
            } catch (e: Exception) {
                summary = "Stopped: ${e.message}"
                if (rows.isNotEmpty()) file = runner.export(rows, prefix + "partial-")
            } finally { status = null; running = ""; view.keepScreenOn = false }
        }
    }
    Spacer(Modifier.height(16.dp))
    Text("Measured test set", style = MaterialTheme.typography.titleSmall, color = p.ink)
    Text("Run it yourself: 20 trail questions on the phone and online, 20 triage openings on the phone and by keywords. Keep the app open and the screen on; about 6 minutes. Online answers here do not count against the day's allowance.",
        style = MaterialTheme.typography.bodySmall, color = p.ink2)
    Spacer(Modifier.height(8.dp))
    ZbButton(if (running == "main") status ?: "Run the test set" else "Run the test set", enabled = status == null, onClick = { start("main") })
    Spacer(Modifier.height(8.dp))
    Text("Held-out set 2: $heldoutCount cases written separately, across Assistant, Trail, Flight, Disaster, Field work and triage, on the phone and online. Keep the app open and the screen on.",
        style = MaterialTheme.typography.bodySmall, color = p.ink2)
    Spacer(Modifier.height(8.dp))
    ZbButton(if (running == "heldout2") status ?: "Run held-out set 2" else "Run held-out set 2", enabled = status == null,
        style = site.hammerlimbo.zerobars.core.design.ZbButtonStyle.Line, onClick = { start("heldout2") })
    summary?.let { Text(it, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium, color = p.ink) }
    file?.let { f ->
        Spacer(Modifier.height(8.dp))
        ZbButton("Share results (CSV)", style = site.hammerlimbo.zerobars.core.design.ZbButtonStyle.Line, onClick = {
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, f.readText())
            ctx.startActivity(android.content.Intent.createChooser(send, "Share test results"))
        })
        Text(f.name, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = p.ink2)
    }
    Spacer(Modifier.height(16.dp))
    Hairline()
}
