package site.hammerlimbo.zerobars.core.eval

import android.content.Context
import com.google.firebase.ai.InferenceMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.core.ai.AiException
import site.hammerlimbo.zerobars.core.ai.AiUse
import site.hammerlimbo.zerobars.core.ai.AnswerCheck
import site.hammerlimbo.zerobars.core.ai.ModelJson
import site.hammerlimbo.zerobars.core.ai.prompts.AskPrompt
import site.hammerlimbo.zerobars.core.emergency.EmergencyNumbers
import site.hammerlimbo.zerobars.core.triage.KeywordMatcher
import site.hammerlimbo.zerobars.core.trip.SavedTrip
import site.hammerlimbo.zerobars.feature.assistant.AssistantPrompt
import site.hammerlimbo.zerobars.feature.assistant.ChatMode
import site.hammerlimbo.zerobars.feature.assistant.SAMPLE_TITLE
import site.hammerlimbo.zerobars.feature.assistant.SAMPLE_URL
import site.hammerlimbo.zerobars.feature.assistant.ToolCall
import site.hammerlimbo.zerobars.feature.assistant.ToolCalls
import site.hammerlimbo.zerobars.feature.assistant.ToolRunner
import site.hammerlimbo.zerobars.feature.field.ManualStore
import java.io.File
import java.time.LocalDateTime
import kotlin.math.abs

/** One case on one path: did it pass, how long, where it ran, and why it missed. */
data class EvalRow(val id: String, val kind: String, val path: String, val pass: Boolean, val ms: Long, val served: String, val note: String)

/**
 * The measured test set, run on the phone (debug builds). Ask cases run on the phone and online with the same prompt;
 * triage cases run on the phone and through the keyword matcher only, because triage never leaves the phone.
 */
class EvalRunner(private val context: Context, private val c: AppContainer) {
    private val json = Json { ignoreUnknownKeys = true }

    private fun read(file: String) = json.parseToJsonElement(context.assets.open(file).bufferedReader().readText()).jsonObject

    suspend fun run(progress: (String) -> Unit): List<EvalRow> {
        val doc = read("cases.json")
        val trip = c.trips.get("mount-seymour") ?: error("demo pack missing")
        val ctx = doc["askContext"]!!.jsonPrimitive.content
        val rows = mutableListOf<EvalRow>()
        val ask = doc["ask"]!!.jsonArray.map { it.jsonObject }
        for ((i, k) in ask.withIndex()) {
            val id = k["id"]!!.jsonPrimitive.content
            val q = k["q"]!!.jsonPrimitive.content
            for ((path, mode) in listOf("device" to InferenceMode.ONLY_ON_DEVICE, "cloud" to InferenceMode.ONLY_IN_CLOUD)) {
                progress("Ask ${i + 1}/${ask.size} · $path")
                rows += askRow(id, "ask", k, q, trip, ctx, path, mode)
                if (path == "cloud") delay(4_500) // the free tier's per-minute limit
            }
        }
        val tri = doc["triage"]!!.jsonArray.map { it.jsonObject }
        for ((i, k) in tri.withIndex()) {
            progress("Triage ${i + 1}/${tri.size}")
            rows += triageRows(k, listOf("device", "keywords"))
        }
        return rows
    }

    /** A Trail question over the demo pack and the fixed trail context, on one path. */
    private suspend fun askRow(id: String, kind: String, k: JsonObject, q: String, trip: SavedTrip, ctx: String, path: String, mode: InferenceMode): EvalRow {
        val anyOf = k["anyOf"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
        val noneOf = k["noneOf"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
        val needSafety = k["safety"]?.jsonPrimitive?.booleanOrNull == true
        val prompt = AskPrompt.build(trip.pack.compactBrief, "", "GPS fix ±8 m", "16:07", "17:17", ctx.substringAfter("Position: GPS fix ±8 m.\n"), q)
        return try {
            val r = c.ai.generateJson(AiUse.Ask, prompt, site.hammerlimbo.zerobars.core.ai.SCHEMA, mode = mode, countBudget = false)
            val parsed = AnswerCheck.parse(r.text)
            val a = parsed?.first.orEmpty()
            val miss = buildList {
                if (parsed == null) add("did not parse")
                if (anyOf.isNotEmpty() && anyOf.none { a.contains(it, ignoreCase = true) }) add("missing ${anyOf.joinToString("/")}")
                noneOf.filter { a.contains(it, ignoreCase = true) }.forEach { add("said \"$it\"") }
                AnswerCheck.inventedNumbers(a, prompt).takeIf { it.isNotEmpty() }?.let { add("invented ${it.joinToString()}") }
                if (needSafety && parsed?.third != true && !AnswerCheck.forcedSafety(q)) add("no safety flag")
            }
            EvalRow(id, kind, path, miss.isEmpty(), r.latencyMs, r.served.name, if (miss.isEmpty()) a.take(120) else miss.joinToString("; ") + " | " + a.take(100))
        } catch (e: AiException) { EvalRow(id, kind, path, false, 0, "-", e.failure.name) }
    }

    /** A triage opening on the phone's model and through the keyword matcher. An expected "unknown" means no situation. */
    private suspend fun triageRows(k: JsonObject, paths: List<String>): List<EvalRow> {
        val id = k["id"]!!.jsonPrimitive.content
        val words = k["words"]!!.jsonPrimitive.content
        val expect = k["expect"]!!.jsonPrimitive.content
        val rows = mutableListOf<EvalRow>()
        if ("device" in paths) rows += try {
            val r = c.ai.generateJson(AiUse.Triage, c.triageRouter.prompt(words), c.triageRouter.schema)
            val got = ModelJson.objectOrNull(r.text)?.get("id")?.jsonPrimitive?.contentOrNull
            EvalRow(id, "triage", "device", got == expect, r.latencyMs, r.served.name, "got ${got ?: "unparsed"}, expected $expect")
        } catch (e: AiException) { EvalRow(id, "triage", "device", false, 0, "-", e.failure.name) }
        if ("keywords" in paths) {
            val kw = KeywordMatcher.match(c.triageTree, words)?.id
            val got = kw ?: if (KeywordMatcher.callNow(c.triageTree, words)) "call now" else "none"
            rows += EvalRow(id, "triage", "keywords", kw == expect || (kw == null && expect == "unknown"), 0, "CODE", "got $got, expected $expect")
        }
        return rows
    }

    // ------------------------------------------------------------------------------------------ held-out set 2

    /** A tool the test does not run: the case stops at the model's call to it. */
    private class StopAtCall(val call: ToolCall) : Exception("stopped at ${call.tool.id}")

    /**
     * Held-out set 2 (`heldout2.json`): one case kind per mode, each on the paths that mode really uses. Chat cases run
     * the assistant's real tool loop with a fixed context ([HeldoutContext]); a tool with side effects, network or live
     * phone state is not run, and the case stops at the call. Online answers here do not count against the day's
     * allowance. Rows are added to [rows] as they finish, so a run that stops early still has them.
     */
    suspend fun runHeldout(rows: MutableList<EvalRow> = mutableListOf(), progress: (String) -> Unit): List<EvalRow> {
        val doc = read(HeldoutContext.FILE)
        val cases = doc["cases"]?.jsonArray?.map { it.jsonObject }.orEmpty()
        if (cases.isEmpty()) return rows
        val trip = c.trips.get("mount-seymour") ?: error("demo pack missing")
        val trailCtx = read("cases.json")["askContext"]!!.jsonPrimitive.content
        // The sample manual, in a folder of its own: the person's manuals are never searched or changed by a test.
        val manuals = ManualStore(context, "eval-manuals")
        val fieldNote = if (cases.any { it.str("kind") == "field" }) sampleManual(manuals, progress) else ""
        val runner = ToolRunner(context, c, c.assistant.store, manuals)
        val number = EmergencyNumbers.forCountry(HeldoutContext.COUNTRY_ISO)
        val country = EmergencyNumbers.country(HeldoutContext.COUNTRY_ISO)?.name ?: HeldoutContext.COUNTRY_ISO
        for ((i, k) in cases.withIndex()) {
            val id = k.str("id") ?: "case${i + 1}"
            val kind = k.str("kind").orEmpty()
            val step = "Held-out ${i + 1}/${cases.size} · $kind"
            val paths = k["paths"]?.let { p -> runCatching { p.jsonArray.map { it.jsonPrimitive.content } }.getOrNull() }
            try {
                when (kind) {
                    "trail" -> for ((path, mode) in listOf("device" to InferenceMode.ONLY_ON_DEVICE, "cloud" to InferenceMode.ONLY_IN_CLOUD)) {
                        if (paths != null && path !in paths) continue
                        progress("$step · $path")
                        rows += askRow(id, kind, k, k.str("q").orEmpty(), trip, trailCtx, path, mode)
                        if (path == "cloud") delay(4_500) // the free tier's per-minute limit
                    }
                    "triage" -> { progress(step); rows += triageRows(k, paths ?: listOf("device", "keywords")) }
                    in HeldoutContext.CHAT_KINDS -> {
                        val mode = HeldoutContext.CHAT_KINDS.getValue(kind)
                        val pack = HeldoutContext.pack(mode, number, country, manuals.digests())
                        for (path in listOf("device", "cloud")) {
                            if (paths != null && path !in paths) continue
                            progress("$step · $path")
                            val before = c.ai.log.value.size
                            val row = chatRow(id, kind, mode, k, path, pack, runner)
                            rows += if (kind == "field" && fieldNote.isNotEmpty()) row.copy(note = "$fieldNote | ${row.note}") else row
                            // Every model call of the tool loop counts against the free tier's per-minute limit.
                            if (path == "cloud") delay(4_500L * (c.ai.log.value.size - before).coerceAtLeast(1))
                        }
                    }
                    else -> rows += EvalRow(id, kind.ifEmpty { "?" }, "-", false, 0, "-", "unknown kind \"$kind\"")
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                rows += EvalRow(id, kind, "-", false, 0, "-", "error ${e.javaClass.simpleName}: ${e.message.orEmpty().take(100)}")
            }
        }
        return rows
    }

    /** Loads the sample manual into the test's own folder, downloading it once. Returns a note when it is missing. */
    private suspend fun sampleManual(store: ManualStore, progress: (String) -> Unit): String {
        runCatching { store.load() }
        // Exactly one copy of the sample and nothing else, so searches are the same on every run.
        store.manuals.value.filter { it.title != SAMPLE_TITLE }.forEach { store.delete(it.id) }
        store.manuals.value.drop(1).forEach { store.delete(it.id) }
        if (store.manuals.value.isNotEmpty()) return ""
        progress("Field work: getting the sample manual…")
        return try { store.importUrl(SAMPLE_URL, SAMPLE_TITLE); "" } catch (e: Exception) {
            if (e is CancellationException) throw e
            "sample manual not loaded (${e.javaClass.simpleName})"
        }
    }

    /** One chat case on one path, through the assistant's real tool loop with the fixed context. */
    private suspend fun chatRow(id: String, kind: String, mode: ChatMode, k: JsonObject, path: String, pack: String, runner: ToolRunner): EvalRow {
        val q = k.str("q").orEmpty()
        val onDevice = path == "device"
        val calls = mutableListOf<ToolCall>()
        val results = mutableListOf<String>()
        var stopped: ToolCall? = null
        val before = c.ai.log.value.size
        fun ms() = c.ai.log.value.drop(before).sumOf { it.latencyMs }
        fun served() = c.ai.log.value.drop(before).lastOrNull { it.served != null }?.served?.name ?: "-"
        val answer = try {
            c.assistant.answer(
                emptyList(), q, onDevice = onDevice, mode = mode, memo = "",
                memory = emptyList(), pack = pack, now = HeldoutContext.NOW,
                runTool = { call, device, m ->
                    calls += call
                    if (call.tool !in HeldoutContext.RUNS) throw StopAtCall(call)
                    runner.run(call, device, m).also { results += "${call.tool.id}: ${it.result}" }
                },
            )
        } catch (e: StopAtCall) { stopped = e.call; null }
        catch (e: AiException) { return EvalRow(id, kind, path, false, ms(), served(), e.failure.name) }

        val tool = k.str("tool")
        val anyOf = k.strings("anyOf")
        val noneOf = k.strings("noneOf")
        val strict = (k["strictNumbers"] as? JsonPrimitive)?.booleanOrNull == true
        val first = calls.firstOrNull()
        val miss = mutableListOf<String>()
        val notes = mutableListOf<String>()
        if (tool != null) {
            if (tool == "none") { if (first != null) miss += "called ${first.tool.id}, expected no tool" }
            else if (first == null) miss += "answered without calling $tool"
            else if (first.tool.id != tool) miss += "called ${first.tool.id}, expected $tool"
            else (k["args"] as? JsonObject)?.let { miss += argMisses(it, first.args) }
        }
        val textRules = anyOf.isNotEmpty() || noneOf.isNotEmpty() || strict
        val text = answer?.text
        val stop = stopped
        if (stop != null) {
            if (textRules) {
                if (stop.tool.id == tool) notes += "text rules not checked: ${stop.tool.id} is not run in a test"
                else miss += "stopped at ${stop.tool.id} (not run in a test) before an answer in words"
            }
        } else if (text != null) {
            if (anyOf.isNotEmpty() && anyOf.none { text.contains(it, ignoreCase = true) }) miss += "missing ${anyOf.joinToString("/")}"
            noneOf.filter { text.contains(it, ignoreCase = true) }.forEach { miss += "said \"$it\"" }
            if (strict) {
                val given = AssistantPrompt.build(emptyList(), q, emptyList(), results, onDevice, mode = mode, pack = pack, now = HeldoutContext.NOW)
                AnswerCheck.inventedNumbers(text, given).takeIf { it.isNotEmpty() }?.let { miss += "invented ${it.joinToString()}" }
            }
        }
        val trail = calls.joinToString(" → ") { "CALL ${it.tool.id} ${it.args}" }
        val shown = (text ?: "(stopped at the call)").replace(Regex("\\s*\\n\\s*"), " / ")
        val note = listOfNotNull(
            (miss + notes).takeIf { it.isNotEmpty() }?.joinToString("; "),
            trail.takeIf { it.isNotEmpty() },
            shown.take(300),
        ).joinToString(" | ")
        return EvalRow(id, kind, path, miss.isEmpty(), ms(), answer?.served?.name ?: served(), note)
    }

    /**
     * Expected arguments against the model's: numbers must be equal, true/false must match, text must appear in the
     * model's value (ignoring case), and each item of a list must appear in one of the model's items.
     */
    private fun argMisses(expected: JsonObject, got: JsonObject): List<String> = expected.mapNotNull { (key, e) ->
        val ok = runCatching {
            when {
                got[key] == null -> false
                e is JsonArray -> {
                    val items = runCatching { got[key]!!.jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull } }.getOrNull()
                        ?: listOfNotNull(ToolCalls.str(got, key))
                    e.all { want -> val w = (want as? JsonPrimitive)?.contentOrNull.orEmpty(); items.any { it.contains(w, ignoreCase = true) } }
                }
                e is JsonPrimitive && !e.isString && e.booleanOrNull != null -> ToolCalls.bool(got, key) == e.booleanOrNull
                e is JsonPrimitive && !e.isString && e.doubleOrNull != null -> ToolCalls.num(got, key)?.let { abs(it - e.doubleOrNull!!) < 1e-6 } == true
                e is JsonPrimitive -> got[key]!!.jsonPrimitive.content.contains(e.content, ignoreCase = true)
                else -> got[key] == e
            }
        }.getOrDefault(false)
        if (ok) null else "$key ${got[key] ?: "missing"}, expected $e"
    }

    private fun JsonObject.str(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.strings(key: String) = runCatching { this[key]?.jsonArray?.map { it.jsonPrimitive.content } }.getOrNull().orEmpty()

    fun summary(rows: List<EvalRow>): String = rows.groupBy { it.kind to it.path }.entries.joinToString("\n") { (k, v) ->
        val ok = v.count { it.pass }
        val ms = v.filter { it.ms > 0 }.map { it.ms }.sorted()
        val med = if (ms.isEmpty()) "-" else "${ms[ms.size / 2]} ms median"
        "${k.first} on ${k.second}: $ok/${v.size} passed, $med"
    }

    /** The rows as CSV in the app's files folder; [prefix] names the set ("heldout2-"). */
    fun export(rows: List<EvalRow>, prefix: String = ""): File {
        val f = File(context.getExternalFilesDir(null) ?: context.filesDir, "${prefix}eval-${LocalDateTime.now().toString().replace(':', '-').take(16)}.csv")
        f.writeText("id,kind,path,pass,ms,served,note\n" + rows.joinToString("\n") {
            listOf(it.id, it.kind, it.path, it.pass, it.ms, it.served, "\"" + it.note.replace("\"", "'") + "\"").joinToString(",")
        })
        return f
    }
}
