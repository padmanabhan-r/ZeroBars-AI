package site.hammerlimbo.zerobars.core.eval

import android.content.Context
import com.google.firebase.ai.InferenceMode
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.core.ai.AiException
import site.hammerlimbo.zerobars.core.ai.AiUse
import site.hammerlimbo.zerobars.core.ai.AnswerCheck
import site.hammerlimbo.zerobars.core.ai.ModelJson
import site.hammerlimbo.zerobars.core.ai.prompts.AskPrompt
import site.hammerlimbo.zerobars.core.triage.KeywordMatcher
import java.io.File
import java.time.LocalDateTime

/** One case on one path: did it pass, how long, where it ran, and why it missed. */
data class EvalRow(val id: String, val kind: String, val path: String, val pass: Boolean, val ms: Long, val served: String, val note: String)

/**
 * The measured test set, run on the phone (debug builds). Ask cases run on the phone and online with the same prompt;
 * triage cases run on the phone and through the keyword matcher only, because triage never leaves the phone.
 */
class EvalRunner(private val context: Context, private val c: AppContainer) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun run(progress: (String) -> Unit): List<EvalRow> {
        val doc = json.parseToJsonElement(context.assets.open("cases.json").bufferedReader().readText()).jsonObject
        val trip = c.trips.get("mount-seymour") ?: error("demo pack missing")
        val ctx = doc["askContext"]!!.jsonPrimitive.content
        val rows = mutableListOf<EvalRow>()
        val ask = doc["ask"]!!.jsonArray.map { it.jsonObject }
        for ((i, k) in ask.withIndex()) {
            val id = k["id"]!!.jsonPrimitive.content
            val q = k["q"]!!.jsonPrimitive.content
            val anyOf = k["anyOf"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
            val noneOf = k["noneOf"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
            val needSafety = k["safety"]?.jsonPrimitive?.booleanOrNull == true
            val prompt = AskPrompt.build(trip.pack.compactBrief, "", "GPS fix ±8 m", "16:07", "17:17", ctx.substringAfter("Position: GPS fix ±8 m.\n"), q)
            for ((path, mode) in listOf("device" to InferenceMode.ONLY_ON_DEVICE, "cloud" to InferenceMode.ONLY_IN_CLOUD)) {
                progress("Ask ${i + 1}/${ask.size} · $path")
                rows += try {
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
                    EvalRow(id, "ask", path, miss.isEmpty(), r.latencyMs, r.served.name, if (miss.isEmpty()) a.take(120) else miss.joinToString("; ") + " | " + a.take(100))
                } catch (e: AiException) { EvalRow(id, "ask", path, false, 0, "-", e.failure.name) }
                if (path == "cloud") delay(4_500) // the free tier's per-minute limit
            }
        }
        val tri = doc["triage"]!!.jsonArray.map { it.jsonObject }
        for ((i, k) in tri.withIndex()) {
            val id = k["id"]!!.jsonPrimitive.content
            val words = k["words"]!!.jsonPrimitive.content
            val expect = k["expect"]!!.jsonPrimitive.content
            progress("Triage ${i + 1}/${tri.size}")
            rows += try {
                val r = c.ai.generateJson(AiUse.Triage, c.triageRouter.prompt(words), c.triageRouter.schema)
                val got = ModelJson.objectOrNull(r.text)?.get("id")?.jsonPrimitive?.contentOrNull
                EvalRow(id, "triage", "device", got == expect, r.latencyMs, r.served.name, "got ${got ?: "unparsed"}, expected $expect")
            } catch (e: AiException) { EvalRow(id, "triage", "device", false, 0, "-", e.failure.name) }
            val kw = KeywordMatcher.match(c.triageTree, words)?.id
            rows += EvalRow(id, "triage", "keywords", kw == expect, 0, "CODE", "got ${kw ?: "none"}, expected $expect")
        }
        return rows
    }

    fun summary(rows: List<EvalRow>): String = rows.groupBy { it.kind to it.path }.entries.joinToString("\n") { (k, v) ->
        val ok = v.count { it.pass }
        val ms = v.filter { it.ms > 0 }.map { it.ms }.sorted()
        val med = if (ms.isEmpty()) "-" else "${ms[ms.size / 2]} ms median"
        "${k.first} on ${k.second}: $ok/${v.size} passed, $med"
    }

    fun export(rows: List<EvalRow>): File {
        val f = File(context.getExternalFilesDir(null) ?: context.filesDir, "eval-${LocalDateTime.now().toString().replace(':', '-').take(16)}.csv")
        f.writeText("id,kind,path,pass,ms,served,note\n" + rows.joinToString("\n") {
            listOf(it.id, it.kind, it.path, it.pass, it.ms, it.served, "\"" + it.note.replace("\"", "'") + "\"").joinToString(",")
        })
        return f
    }
}
