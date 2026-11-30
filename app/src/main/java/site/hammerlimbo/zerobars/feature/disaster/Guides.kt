package site.hammerlimbo.zerobars.feature.disaster

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Disaster guidance, quoted word for word from Ready.gov (FEMA, public domain). The model never writes these steps. */
@Serializable
data class Guides(val source: String, val retrieved: String = "", val guides: List<Guide>)

@Serializable
data class Guide(val id: String, val title: String, val url: String, val keywords: List<String> = emptyList(), val phases: List<Phase>)

@Serializable
data class Phase(val title: String, val steps: List<String>)

object GuideLoader {
    private val json = Json { ignoreUnknownKeys = true }

    fun load(context: Context): Guides = runCatching {
        json.decodeFromString<Guides>(context.assets.open("disaster/guides.json").bufferedReader().readText())
    }.getOrElse { Guides("Ready.gov", guides = emptyList()) }

    fun parse(text: String): Guides = json.decodeFromString(text)

    /**
     * The guide's steps for right now, quoted word for word: the warning phase when it has one, else the "during"
     * phase, else the first. Where a step says 9-1-1 and the phone is elsewhere, the local number is named.
     */
    fun nowAnswer(g: Guide, localNumber: String): String {
        val phase = g.phases.firstOrNull { it.title.contains("warning", ignoreCase = true) }
            ?: g.phases.firstOrNull { it.title.contains("during", ignoreCase = true) }
            ?: g.phases.first()
        val steps = phase.steps.take(3)
        return buildString {
            append("From the official Ready.gov guide \"").append(g.title).append("\", ").append(phase.title).append(":\n")
            steps.forEach { append("- ").append(it).append('\n') }
            if (localNumber != "911" && steps.any { "9-1-1" in it }) append("Where a step says 9-1-1 (the US number), call ").append(localNumber).append(" here.\n")
            append("Always follow your local authorities first. Tap the guide for every step.")
        }
    }

    /** The guide a person's words or a model's hazard name point to: id, title, then keywords. */
    fun match(g: Guides, words: String): Guide? {
        val w = words.lowercase()
        g.guides.firstOrNull { it.id == w || it.title.lowercase() == w }?.let { return it }
        return g.guides
            .map { gd -> gd to (gd.keywords + gd.id.replace('-', ' ') + gd.title.lowercase()).count { k -> w.contains(k.lowercase()) } }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }?.first
    }
}
