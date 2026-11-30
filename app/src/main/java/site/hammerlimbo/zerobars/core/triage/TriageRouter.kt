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

/** Where a person's own words lead: a guide in the tree, or straight to the emergency call. */
sealed interface Routed

/** Where a person's own words start the tree, and how it was decided. */
data class Route(val situation: Situation, val restated: String, val byModel: Boolean, val served: Served?) : Routed

/** Chest pain, a burn, a seizure, choking and the like: the screen puts the emergency call first. Decided in code. */
data object CallNow : Routed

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

    suspend fun route(words: String): Routed? {
        // Code decides escalation before any model reads the words: the emergency call, or the bleeding guide.
        if (KeywordMatcher.callNow(tree, words)) return CallNow
        KeywordMatcher.heavyBleeding(tree, words)?.let { return Route(it, words.trim().take(90), byModel = false, served = null) }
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
    /** Most urgent first: when two guides match as many words, the more urgent one opens. */
    private val URGENCY_ORDER = listOf("unresponsive", "severe-bleeding", "snakebite", "head-injury", "heat", "hypothermia", "sprain")

    /** Bleeding this heavy opens the bleeding guide whatever else happened; its first question still checks breathing. */
    private val HEAVY_BLEEDING = listOf(
        """\bspurt""", """\bgush""", """\bblood (is |was )?(pouring|pumping|gushing)""", """\b(pouring|pumping) (out )?blood""",
        """\bbleed\w*\b.{0,30}\b(won't|will not|doesn't|does not|not) stop""", """\bwon't stop bleeding""",
        """\b(lots of|so much|a lot of) blood""", """\bblood everywhere""", """\bdeep (gash|cut|wound)""",
    ).map(::Regex)

    /**
     * Emergencies that need the emergency services first: chest pain, strokes, seizures, allergic reactions, choking,
     * trouble breathing, burns and scalds, poisoning, electric shocks, lightning and drowning. Heat stroke and sunburn
     * keep the heat guide.
     */
    private val CALL_NOW = listOf(
        """\bchest\b""", """\bheart attack""", """\bcardiac\b""", """(?<!heat )(?<!sun )\bstrokes?\b""",
        """\bseizure""", """\bconvuls""", """\bepilep""", """\bhaving a fit\b""",
        """\ballerg""", """\banaphyla""", """\bepi-?pen""", """\b(throat|lips?|tongue)\b.{0,20}\b(clos|swell|swoll|tight)""",
        """\bchok(e|es|ed|ing)\b""", """\b(can't|cannot|can not|struggling to|hard to|trouble|difficulty) breath""",
        """\bshort of breath""", """\bbreathless""",
        """\bburn(s|t|ed)?\b""", """\bscald""", """\bboiling\b""", """\b(on|caught) fire\b""", """\bacid\b""",
        """\bpoison""", """\boverdose""", """\btoxic\b""",
        """\belectric(al|ity)?\s+shock""", """\belectrocut""", """\bstruck by lightning""", """\blightning (strike|struck|hit)""",
        """\bdrown""", """\bsuicid""",
    ).map(::Regex)

    /** Lower case, with curly apostrophes made straight ("can’t" is "can't"). */
    private fun norm(words: String) = words.lowercase().replace('’', '\'')

    /** Words for an emergency that goes straight to the call. "Not breathing" and heavy bleeding open their guides. */
    fun callNow(tree: TriageTree, words: String): Boolean {
        val w = norm(words)
        if (CALL_NOW.none { it.containsMatchIn(w) }) return false
        val unresponsive = tree.situation("unresponsive")?.keywords.orEmpty().any { hits(w, it.lowercase()) }
        return !unresponsive && HEAVY_BLEEDING.none { it.containsMatchIn(w) }
    }

    /** The bleeding guide, when the words say the bleeding is heavy. */
    fun heavyBleeding(tree: TriageTree, words: String): Situation? =
        if (HEAVY_BLEEDING.any { it.containsMatchIn(norm(words)) }) tree.situation("severe-bleeding") else null

    /**
     * The situation whose keywords appear most often; a tie goes to the more urgent one. A keyword matches at the start
     * of a word ("dehydrat" finds "dehydrated"); one of four letters or fewer must be the whole word, so "head" never
     * matches "headache", "arm" never matches "warm" and "hot" never matches "photo". Words for an emergency that goes
     * straight to the call ([callNow]) match no guide.
     */
    fun match(tree: TriageTree, words: String): Situation? {
        if (callNow(tree, words)) return null
        heavyBleeding(tree, words)?.let { return it }
        val w = norm(words)
        return tree.situations
            .map { s -> s to s.keywords.count { k -> hits(w, k.lowercase()) } }
            .filter { it.second > 0 }
            .maxWithOrNull(compareBy<Pair<Situation, Int>> { it.second }.thenByDescending { rank(it.first.id) })?.first
    }

    private fun rank(id: String) = URGENCY_ORDER.indexOf(id).let { if (it < 0) URGENCY_ORDER.size else it }

    private fun hits(text: String, k: String): Boolean =
        Regex("\\b" + Regex.escape(k) + if (k.length <= 4) "\\b" else "").containsMatchIn(text)
}
