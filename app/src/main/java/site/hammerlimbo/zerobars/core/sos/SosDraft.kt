package site.hammerlimbo.zerobars.core.sos

import site.hammerlimbo.zerobars.core.ai.AiException
import site.hammerlimbo.zerobars.core.ai.AiRouter
import site.hammerlimbo.zerobars.core.ai.AiUse
import site.hammerlimbo.zerobars.core.ai.Served
import java.util.Locale

/** The facts an SOS carries. All come from code: GPS, the pack, the triage tree and what the person ticked. */
data class SosFacts(
    val lat: Double?,
    val lon: Double?,
    val time: String,
    val trail: String?,
    val place: String?,
    val what: String?,
    val conditions: List<String>,
    val people: Int,
    val hurt: Int,
)

data class SosResult(val text: String, val drafted: Served?)

object SosText {
    const val MAX = 160

    /** Five decimals: about a metre. The one place exact coordinates appear, inside a text the person sends. */
    fun coords(lat: Double, lon: Double) = String.format(Locale.UK, "%.5f,%.5f", lat, lon)

    /**
     * The template, built in code. When too long, parts drop in this order: trail name, conditions, place; the
     * SOS word, coordinates and time are never dropped.
     */
    fun template(f: SosFacts): String {
        val where = if (f.lat != null && f.lon != null) coords(f.lat, f.lon) else "location unknown"
        val tail = " $where at ${f.time}"
        val hurt = if (f.what.isNullOrBlank()) "" else " ${f.hurt} hurt: ${f.what}${if (f.conditions.isEmpty()) "" else ", " + f.conditions.joinToString(", ")}."
        val people = " ${f.people} of us."
        val head = "SOS" + listOfNotNull(f.trail, f.place).joinToString(", ").let { if (it.isEmpty()) "" else " $it." }
        val candidates = listOf(
            head + hurt + people + tail,
            "SOS" + (f.place?.let { " $it." } ?: "") + hurt + people + tail,
            "SOS" + (f.place?.let { " $it." } ?: "") + (if (f.what.isNullOrBlank()) "" else " ${f.hurt} hurt: ${f.what}.") + people + tail,
            "SOS" + (if (f.what.isNullOrBlank()) "" else " ${f.hurt} hurt: ${f.what}.") + people + tail,
            "SOS$people$tail",
        )
        return candidates.firstOrNull { it.length <= MAX } ?: cut("SOS$tail")
    }

    /** Cut to 160 at a word boundary. */
    fun cut(s: String): String = if (s.length <= MAX) s else s.take(MAX).substringBeforeLast(' ').trimEnd(',', ' ')

    /** A model draft is used only if it keeps the exact coordinates and the time, and fits. */
    fun acceptable(draft: String, f: SosFacts): Boolean {
        val d = draft.trim()
        if (d.length !in 20..MAX || !d.startsWith("SOS")) return false
        if (f.lat != null && f.lon != null && !d.contains(coords(f.lat, f.lon))) return false
        if (!d.contains(f.time)) return false
        return !Regex("""help is (on the way|coming)|i('ve| have) (alerted|called)""", RegexOption.IGNORE_CASE).containsMatchIn(d)
    }
}

/** Drafts on the phone only; with no on-device model, the template is the draft. */
class SosDrafter(private val ai: AiRouter) {
    suspend fun draft(f: SosFacts): SosResult {
        val template = SosText.template(f)
        val prompt = """Rewrite this emergency text message so it is clear and calm for a rescuer. Keep every number exactly as written, start with "SOS", at most 160 characters, no advice, no promises. Reply with the message only.
MESSAGE
$template"""
        return try {
            val r = ai.generate(AiUse.Sos, prompt)
            val d = r.text.trim().trim('"')
            if (SosText.acceptable(d, f)) SosResult(d, r.served) else SosResult(template, null)
        } catch (_: AiException) {
            SosResult(template, null)
        }
    }
}
