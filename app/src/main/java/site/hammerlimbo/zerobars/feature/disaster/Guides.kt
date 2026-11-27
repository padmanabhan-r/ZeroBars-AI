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
