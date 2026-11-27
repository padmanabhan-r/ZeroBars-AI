package site.hammerlimbo.zerobars.feature.assistant

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import site.hammerlimbo.zerobars.core.ai.ModelJson
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * The assistant's tools. On-device function calling (new in firebase-ai-ondevice 16.0.0-beta08) depends on the phone's
 * model and the hybrid mode falls back to the cloud, so the app runs its own loop to keep tools offline: the model answers with
 * one line, `CALL name {"arg": value}`, the app runs that tool on the phone, and the model is asked again with the
 * result. The same loop is used online, so the assistant behaves the same with or without signal.
 */
enum class Tool(val id: String, val usage: String, val label: String, val online: Boolean = false) {
    Calculate("calculate", """calculate {"expr":"(3*250)/4"} - exact arithmetic""", "Calculator"),
    Convert("convert", """convert {"value":70,"from":"F","to":"C"} - units: C F K, km mi m ft, kg lb g oz, l ml cup tbsp tsp floz gal""", "Unit converter"),
    Time("time", """time {} - the date and time here""", "Clock"),
    Sun("sun", """sun {} - sunrise and sunset today where the user is""", "Sun times"),
    Location("location", """location {} - where the user is""", "Location"),
    Battery("battery", """battery {} - the phone's battery level""", "Battery"),
    Trip("trip", """trip {} - the saved trail: distance left, water, bail-out points, turn-back time, weather""", "Trip pack"),
    Timer("set_timer", """set_timer {"minutes":10,"label":"rice"} - start a countdown timer""", "Timer"),
    Flashlight("flashlight", """flashlight {"on":true} - turn the torch on or off""", "Flashlight"),
    Remember("remember", """remember {"fact":"..."} - save something the user wants remembered""", "Memory"),
    Triage("open_triage", """open_triage {} - someone is hurt: offer first-aid triage""", "Triage"),
    Sos("open_sos", """open_sos {} - the user needs to send for help""", "SOS"),
    Weather("weather", """weather {} - live forecast where the user is (online only)""", "Live weather", online = true),
    Wiki("wiki", """wiki {"query":"Tide"} - look up a topic on Wikipedia (online only)""", "Wikipedia", online = true),
    Search("search", """search {"query":"..."} - search the web for news, prices, opening hours, anything current (online only)""", "Web search", online = true),
    ZoneTime("zone_time", """zone_time {"place":"London"} - the local time now in a city or time zone, and the difference from here""", "World clock"),
    QueueTask("queue_task", """queue_task {"kind":"email|message|search|reminder","to":"who","text":"..."} - save a task for when there is signal again (after landing)""", "Landing queue"),
    OpenGuide("open_guide", """open_guide {"hazard":"flood"} - show the official Ready.gov guide for a hazard (earthquake, flood, wildfire, hurricane, power outage, heat, winter weather, tornado)""", "Safety guide"),
    StatusText("status_text", """status_text {} - open the "I'm safe" text with the user's location, to send to family""", "Status text"),
    Manual("manual", """manual {"query":"engine won't start","also":["fails to start","starting procedure","no ignition"]} - search the user's equipment manuals; put other words a manual might use in "also"; returns passages with page numbers to cite""", "Manual search");

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id == id }

        /** Web search exists only in builds made with a search key. */
        val searchEnabled: Boolean get() = site.hammerlimbo.zerobars.BuildConfig.TAVILY_KEY.isNotBlank()

        fun available(online: Boolean, mode: ChatMode = ChatMode.Assistant) =
            entries.filter { it in mode.tools && (online || !it.online) && (it != Search || searchEnabled) }

        /**
         * The tools as SDK function declarations, built from each tool's own example call, so the two ways of calling
         * a tool (the SDK's function calling and the app's CALL line) can never drift apart. Every argument is optional:
         * the tool runner already copes with missing ones.
         */
        fun declarations(tools: List<Tool>): List<com.google.firebase.ai.type.FunctionDeclaration> = tools.map { t ->
            val example = Regex("""\{.*\}""").find(t.usage.substringBefore(" - "))?.value
            val args = example?.let { ModelJson.objectOrNull(it) } ?: JsonObject(emptyMap())
            val params = args.mapValues { (_, v) ->
                val S = com.google.firebase.ai.type.Schema
                when {
                    v is kotlinx.serialization.json.JsonArray -> S.array(S.string())
                    v is kotlinx.serialization.json.JsonPrimitive && v.isString -> S.string()
                    v is kotlinx.serialization.json.JsonPrimitive && v.booleanOrNull != null -> S.boolean()
                    else -> S.double()
                }
            }
            com.google.firebase.ai.type.FunctionDeclaration(t.id, t.usage.substringAfter(" - ", t.label), params, params.keys.toList())
        }
    }
}

data class ToolCall(val tool: Tool, val args: JsonObject)

object ToolCalls {
    private val LINE = Regex("""^\s*(?:`{3}\w*\s*)?CALL\s+([a-z_]+)\s*(\{.*\})?""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    /** The small on-device model sometimes drops the word CALL: `status_text {...}`, or just `status_text`. */
    private val BARE = Regex("""^\s*(?:`{3}\w*\s*)?`?([a-z_]+)`?\s*(\{.*\})?\s*`*\s*$""", RegexOption.DOT_MATCHES_ALL)

    /** The tool call in a model's reply, if the reply is one. Unknown tools are ignored. */
    fun parse(reply: String): ToolCall? {
        val m = LINE.find(reply) ?: BARE.find(reply)?.takeIf { Tool.byId(it.groupValues[1]) != null } ?: return null
        val tool = Tool.byId(m.groupValues[1].lowercase()) ?: return null
        val args = m.groupValues[2].takeIf { it.isNotBlank() }?.let { ModelJson.objectOrNull(it) } ?: JsonObject(emptyMap())
        return ToolCall(tool, args)
    }

    /** True while a streamed reply could still turn out to be a tool call, so it is not shown as an answer. */
    fun mightBeCall(partial: String): Boolean {
        val raw = partial.trimStart().removePrefix("```").trimStart().removePrefix("`")
        val t = raw.uppercase()
        if (t.isEmpty() || "CALL".startsWith(t.take(4)) && (t.length < 4 || t.startsWith("CALL"))) return true
        // A tool name without CALL, still being written or followed by its arguments.
        val word = raw.takeWhile { it.isLowerCase() || it == '_' }
        if (word.isEmpty()) return false
        val rest = raw.substring(word.length)
        return if (rest.isEmpty()) Tool.entries.any { it.id.startsWith(word) }
        else Tool.byId(word) != null && rest.trimStart().let { it.isEmpty() || it.startsWith("{") || it.startsWith("`") }
    }

    fun str(a: JsonObject, k: String) = a[k]?.jsonPrimitive?.contentOrNull
    fun num(a: JsonObject, k: String) = a[k]?.jsonPrimitive?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }
    fun bool(a: JsonObject, k: String) = a[k]?.jsonPrimitive?.let { it.booleanOrNull ?: it.contentOrNull?.lowercase()?.let { s -> s == "on" || s == "true" } }
}

/** A small, safe arithmetic evaluator: + - * / ^ %, brackets, sqrt. No variables, nothing executed. */
object Calc {
    fun eval(expr: String): Double? = try {
        val p = Parser(expr.replace("×", "*").replace("÷", "/").replace(",", "").lowercase())
        val v = p.sum()
        if (p.i != p.s.length) null else v.takeIf { it.isFinite() }
    } catch (_: Exception) { null }

    fun format(v: Double): String =
        if (abs(v - Math.rint(v)) < 1e-9 && abs(v) < 1e15) String.format(Locale.UK, "%.0f", v)
        else String.format(Locale.UK, "%.6f", v).trimEnd('0').trimEnd('.')

    private class Parser(val s: String) {
        var i = 0
        private fun ws() { while (i < s.length && s[i] == ' ') i++ }
        private fun eat(c: Char): Boolean { ws(); return if (i < s.length && s[i] == c) { i++; true } else false }
        fun sum(): Double { var v = product(); while (true) { v = when { eat('+') -> v + product(); eat('-') -> v - product(); else -> return v } } }
        fun product(): Double {
            var v = power()
            while (true) {
                v = when {
                    eat('*') -> v * power()
                    eat('/') -> power().let { d -> if (d == 0.0) throw ArithmeticException() else v / d }
                    else -> return v
                }
            }
        }
        fun power(): Double { val b = unary(); return if (eat('^')) b.pow(power()) else b }
        fun unary(): Double = when { eat('-') -> -unary(); eat('+') -> unary(); else -> postfix() }
        fun postfix(): Double { var v = atom(); while (eat('%')) v /= 100.0; return v }
        fun atom(): Double {
            ws()
            if (s.startsWith("sqrt", i)) { i += 4; if (!eat('(')) throw IllegalArgumentException(); val v = sum(); if (!eat(')')) throw IllegalArgumentException(); return sqrt(v) }
            if (eat('(')) { val v = sum(); if (!eat(')')) throw IllegalArgumentException(); return v }
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            if (start == i) throw IllegalArgumentException()
            return s.substring(start, i).toDouble()
        }
    }
}

object Units {
    private val LINEAR = mapOf(
        // length, in metres
        "m" to ("len" to 1.0), "km" to ("len" to 1000.0), "cm" to ("len" to 0.01), "mm" to ("len" to 0.001),
        "mi" to ("len" to 1609.344), "ft" to ("len" to 0.3048), "in" to ("len" to 0.0254), "yd" to ("len" to 0.9144),
        // mass, in grams
        "g" to ("mass" to 1.0), "kg" to ("mass" to 1000.0), "lb" to ("mass" to 453.59237), "oz" to ("mass" to 28.349523125),
        // volume, in millilitres
        "ml" to ("vol" to 1.0), "l" to ("vol" to 1000.0), "cup" to ("vol" to 240.0), "tbsp" to ("vol" to 15.0),
        "tsp" to ("vol" to 5.0), "floz" to ("vol" to 29.5735), "gal" to ("vol" to 3785.41), "pint" to ("vol" to 473.176),
    )
    private val ALIASES = mapOf(
        "meter" to "m", "meters" to "m", "metre" to "m", "metres" to "m", "kilometers" to "km", "kilometres" to "km",
        "mile" to "mi", "miles" to "mi", "feet" to "ft", "foot" to "ft", "inch" to "in", "inches" to "in", "yard" to "yd", "yards" to "yd",
        "gram" to "g", "grams" to "g", "kilogram" to "kg", "kilograms" to "kg", "kgs" to "kg", "pound" to "lb", "pounds" to "lb", "lbs" to "lb",
        "ounce" to "oz", "ounces" to "oz", "liter" to "l", "liters" to "l", "litre" to "l", "litres" to "l", "milliliters" to "ml", "millilitres" to "ml",
        "cups" to "cup", "tablespoon" to "tbsp", "tablespoons" to "tbsp", "teaspoon" to "tsp", "teaspoons" to "tsp", "fl oz" to "floz",
        "gallon" to "gal", "gallons" to "gal", "pints" to "pint",
        "c" to "C", "celsius" to "C", "°c" to "C", "f" to "F", "fahrenheit" to "F", "°f" to "F", "k" to "K", "kelvin" to "K",
    )

    private fun norm(u: String): String { val t = u.trim(); return ALIASES[t.lowercase()] ?: ALIASES[t] ?: t.lowercase().let { if (it in LINEAR) it else t.uppercase() } }

    fun convert(value: Double, from: String, to: String): Double? {
        val f = norm(from); val t = norm(to)
        if (f in setOf("C", "F", "K") && t in setOf("C", "F", "K")) {
            val c = when (f) { "C" -> value; "F" -> (value - 32) * 5 / 9; else -> value - 273.15 }
            return when (t) { "C" -> c; "F" -> c * 9 / 5 + 32; else -> c + 273.15 }
        }
        val a = LINEAR[f] ?: return null
        val b = LINEAR[t] ?: return null
        if (a.first != b.first) return null
        return value * a.second / b.second
    }

    fun label(u: String) = norm(u).let { if (it in setOf("C", "F", "K")) "°$it".replace("°K", "K") else it }
}
