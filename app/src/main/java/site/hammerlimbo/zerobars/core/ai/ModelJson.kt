package site.hammerlimbo.zerobars.core.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** Lenient JSON for model answers: fences stripped, unknown keys ignored, and null for anything that does not fit. */
object ModelJson {
    val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    fun objectOrNull(text: String): JsonObject? {
        val body = text.trim()
            .removePrefix("```json").removePrefix("```JSON").removePrefix("```")
            .removeSuffix("```").trim()
        val start = body.indexOf('{')
        val end = body.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return try { json.parseToJsonElement(body.substring(start, end + 1)).jsonObject } catch (_: Exception) { null }
    }
}
