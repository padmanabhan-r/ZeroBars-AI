package site.hammerlimbo.zerobars.core.ai

import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import site.hammerlimbo.zerobars.core.ai.prompts.AskPrompt

enum class Confidence(val words: String, val steps: Int) { HIGH("high", 3), MEDIUM("medium", 2), LOW("low", 1) }

data class Answer(
    val text: String,
    val confidence: Confidence,
    val safetyFlag: Boolean,
    val served: Served,
    val latencyMs: Long,
    /** Numbers in the answer that appear nowhere in what the model was given. */
    val unchecked: List<String> = emptyList(),
) {
    /** The spec's rule: an on-device answer that is unsure or touches safety goes to the re-check queue. */
    val needsRecheck: Boolean get() = served == Served.ON_DEVICE && (confidence == Confidence.LOW || safetyFlag)
}

/** Reading and checking a model's answer: all in code, all testable without a model. */
object AnswerCheck {
    private val EDIBLE = Regex("""\b(eat|edible|eating|berr(y|ies)|mushroom|fungus|fungi|forage|plant)\b""", RegexOption.IGNORE_CASE)
    private val INJURY = Regex("""\b(hurt|injur|bleed|broken|sprain|fell|fall|bite|sting|dizzy|faint|hypotherm|chest)\w*""", RegexOption.IGNORE_CASE)
    private val NUMBER = Regex("""\d{1,2}:\d{2}|\d[\d,]*(\.\d+)?""")

    /** Parses {"a","c","s"}; null when the answer does not fit (cut off at the output cap, or not JSON). */
    fun parse(text: String): Triple<String, Confidence, Boolean>? {
        val o = ModelJson.objectOrNull(text) ?: return null
        val a = o["a"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val c = when (o["c"]?.jsonPrimitive?.contentOrNull?.lowercase()?.firstOrNull()) { 'h' -> Confidence.HIGH; 'm' -> Confidence.MEDIUM; else -> Confidence.LOW }
        val s = o["s"]?.jsonPrimitive?.let { it.intOrNull == 1 || it.contentOrNull == "true" } ?: false
        // An answer that says it can't tell is never "high confidence".
        val unsure = Regex("""(?i)\b(can'?t|cannot|can not) (tell|say|know)|not in the (pack|brief)|no forecast""").containsMatchIn(a)
        return Triple(a, if (unsure) Confidence.LOW else c, s)
    }

    /** Numbers (times, distances, heights) the answer states that the prompt never contained. */
    fun inventedNumbers(answer: String, given: String): List<String> {
        val known = NUMBER.findAll(given).map { norm(it.value) }.toSet()
        return NUMBER.findAll(answer).map { it.value }.filter { v ->
            val n = norm(v)
            n !in known && n.length > 1 // single digits ("3 short sentences", "1 person") are not facts worth refusing
        }.distinct().toList()
    }

    private fun norm(v: String) = v.replace(",", "").trimEnd('.')

    /** Questions about food from the wild or injuries are always safety questions, whatever the model said. */
    fun forcedSafety(question: String) = EDIBLE.containsMatchIn(question) || INJURY.containsMatchIn(question)

    /** Drops any sentence that promises outside help; the app never alerts anyone by itself. */
    fun stripFalsePromises(answer: String): String {
        // Line by line, so lists, paragraphs and code keep their line breaks; code inside ``` fences is left alone.
        var inCode = false
        return answer.lines().mapNotNull { line ->
            if (line.trimStart().startsWith("```")) { inCode = !inCode; return@mapNotNull line }
            if (inCode) return@mapNotNull line
            val kept = line.split(SENTENCE_END).filterNot { PROMISE.containsMatchIn(it) }.joinToString(" ")
            if (line.isNotBlank() && kept.isBlank()) null else kept
        }.joinToString("\n").trim()
    }
    private val SENTENCE_END = Regex("""(?<=[.!?])[ \t]+""")
    private val PROMISE = Regex("""help is (on the way|coming)|i('ve| have) (alerted|contacted|called|notified)|rescue is coming""", RegexOption.IGNORE_CASE)

    fun finish(question: String, prompt: String, raw: Triple<String, Confidence, Boolean>, served: Served, ms: Long): Answer {
        val text = stripFalsePromises(raw.first)
        val invented = inventedNumbers(text, prompt)
        val conf = if (invented.isNotEmpty()) Confidence.LOW else raw.second
        return Answer(text, conf, raw.third || forcedSafety(question), served, ms, invented)
    }
}

/** Ask's answer shape for the SDK's structured output: {"a": answer, "c": high|medium|low, "s": safety}. */
val SCHEMA: com.google.firebase.ai.type.JsonSchema<kotlinx.serialization.json.JsonObject> by lazy {
    com.google.firebase.ai.type.JsonSchema.obj(mapOf(
        "a" to com.google.firebase.ai.type.JsonSchema.string(),
        "c" to com.google.firebase.ai.type.JsonSchema.enumeration(listOf("high", "medium", "low")),
        "s" to com.google.firebase.ai.type.JsonSchema.boolean(),
    ))
}

/** Ask: one question at a time over the trip brief, on the phone first. */
class AskEngine(private val ai: AiRouter) {
    suspend fun ask(question: String, prompt: String, online: Boolean): Answer {
        val r = ai.generateJson(AiUse.Ask, prompt, SCHEMA)
        AnswerCheck.parse(r.text)?.let { return AnswerCheck.finish(question, prompt, it, r.served, r.latencyMs) }
        // An on-device answer that did not fit (often cut off at the output cap) goes online once, when there is signal.
        if (r.served == Served.ON_DEVICE && online) {
            val c = ai.generate(AiUse.Recheck, prompt)
            AnswerCheck.parse(c.text)?.let { return AnswerCheck.finish(question, prompt, it, c.served, r.latencyMs + c.latencyMs) }
        }
        // Last resort: show the plain text, marked low so it is re-checked.
        val plain = r.text.replace(Regex("""[{}"]|\b[acs]":"""), "").trim().take(400)
        if (plain.isBlank()) throw AiException(AiFailure.OTHER)
        return Answer(AnswerCheck.stripFalsePromises(plain), Confidence.LOW, AnswerCheck.forcedSafety(question), r.served, r.latencyMs)
    }
}
