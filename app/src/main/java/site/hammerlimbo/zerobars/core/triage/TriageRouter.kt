package site.hammerlimbo.zerobars.core.triage

import com.google.firebase.ai.type.JsonSchema
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import site.hammerlimbo.zerobars.core.ai.AiException
import site.hammerlimbo.zerobars.core.ai.AiRouter
import site.hammerlimbo.zerobars.core.ai.AiUse
import site.hammerlimbo.zerobars.core.ai.ModelJson
import site.hammerlimbo.zerobars.core.ai.Served

/** Where a person's own words start the tree, and how it was decided. */
data class Route(val situation: Situation, val restated: String, val byModel: Boolean, val served: Served?)

/**
 * The model's only job in triage: read the person's words and pick the situation, plus a short non-medical restatement
 * ("twisted ankle, can't put weight on it"). It runs only on the phone; with no on-device model, keywords decide.
 */
class TriageRouter(private val ai: AiRouter, private val tree: TriageTree) {

    fun prompt(words: String): String = buildString {
        append("Pick which situation the hiker's words describe. Reply with JSON only: {\"id\":\"<id>\",\"said\":\"<their words, restated in at most 12 words, no advice>\"}.\n")
        append("Use \"unknown\" as the id if none fits.\nSITUATIONS\n")
        tree.situations.forEach { append(it.id).append(": ").append(it.title).append('\n') }
        append("WORDS\n").append(words.trim().take(300))
    }

    /** The answer's shape, for the SDK's structured output: the id can only be one of the tree's situations. */
    val schema: JsonSchema<JsonObject> by lazy {
        JsonSchema.obj(mapOf(
            "id" to JsonSchema.enumeration(tree.situations.map { it.id } + "unknown"),
            "said" to JsonSchema.string(),
        ))
    }

    suspend fun route(words: String): Route? {
        try {
            val r = ai.generateJson(AiUse.Triage, prompt(words), schema)
            val o = ModelJson.objectOrNull(r.text)
            val id = o?.get("id")?.jsonPrimitive?.contentOrNull
            val s = id?.let(tree::situation)
            if (s != null) {
                val said = o["said"]?.jsonPrimitive?.contentOrNull.orEmpty()
                return Route(s, cleanRestatement(said, words), byModel = true, served = r.served)
            }
        } catch (_: AiException) { /* no on-device model, busy, or timed out: keywords decide */ }
        return KeywordMatcher.match(tree, words)?.let { Route(it, words.trim().take(90), byModel = false, served = null) }
    }

    companion object {
        private val ADVICE = Regex("""\b(should|must|apply|take|give|call|go to|elevate|ice|bandage|press)\b""", RegexOption.IGNORE_CASE)

        /** The restatement is shown as "You said: …". Anything that reads like advice is replaced by their own words. */
        fun cleanRestatement(said: String, words: String): String {
            val s = said.trim().trim('"').take(90)
            return if (s.isBlank() || ADVICE.containsMatchIn(s)) words.trim().take(90) else s
        }
    }
}

/** The fallback router: plain keyword overlap, deterministic and testable. */
object KeywordMatcher {
    /**
     * The situation whose keywords appear most often. A keyword matches at the start of a word ("dehydrat" finds
     * "dehydrated"); one of four letters or fewer must be the whole word, so "head" never matches "headache", "arm"
     * never matches "warm" and "hot" never matches "photo".
     */
    fun match(tree: TriageTree, words: String): Situation? {
        val w = words.lowercase()
        return tree.situations
            .map { s -> s to s.keywords.count { k -> hits(w, k.lowercase()) } }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }?.first
    }

    private fun hits(text: String, k: String): Boolean =
        Regex("\\b" + Regex.escape(k) + if (k.length <= 4) "\\b" else "").containsMatchIn(text)
}
