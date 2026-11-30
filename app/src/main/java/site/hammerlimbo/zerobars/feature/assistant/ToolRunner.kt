package site.hammerlimbo.zerobars.feature.assistant

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.provider.AlarmClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.core.geo.Sun
import site.hammerlimbo.zerobars.core.trip.LatLon
import site.hammerlimbo.zerobars.core.trip.TrailFacts
import site.hammerlimbo.zerobars.feature.assistant.ToolCalls.bool
import site.hammerlimbo.zerobars.feature.assistant.ToolCalls.num
import site.hammerlimbo.zerobars.feature.assistant.ToolCalls.str
import site.hammerlimbo.zerobars.feature.trail.zone
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Finds a time zone from a city, country or zone id, offline (the zone database ships with Android). */
object Zones {
    private val ALIAS = mapOf(
        "new york" to "America/New_York", "nyc" to "America/New_York", "washington" to "America/New_York", "boston" to "America/New_York",
        "san francisco" to "America/Los_Angeles", "los angeles" to "America/Los_Angeles", "seattle" to "America/Los_Angeles", "la" to "America/Los_Angeles",
        "chicago" to "America/Chicago", "texas" to "America/Chicago", "dallas" to "America/Chicago", "denver" to "America/Denver",
        "delhi" to "Asia/Kolkata", "new delhi" to "Asia/Kolkata", "mumbai" to "Asia/Kolkata", "bangalore" to "Asia/Kolkata", "bengaluru" to "Asia/Kolkata",
        "chennai" to "Asia/Kolkata", "india" to "Asia/Kolkata", "beijing" to "Asia/Shanghai", "china" to "Asia/Shanghai", "japan" to "Asia/Tokyo",
        "uk" to "Europe/London", "england" to "Europe/London", "france" to "Europe/Paris", "germany" to "Europe/Berlin", "spain" to "Europe/Madrid",
        "italy" to "Europe/Rome", "uae" to "Asia/Dubai", "abu dhabi" to "Asia/Dubai", "australia" to "Australia/Sydney", "melbourne" to "Australia/Melbourne",
        "canada" to "America/Toronto", "bc" to "America/Vancouver", "british columbia" to "America/Vancouver", "hawaii" to "Pacific/Honolulu",
        "korea" to "Asia/Seoul", "thailand" to "Asia/Bangkok", "bali" to "Asia/Makassar", "nepal" to "Asia/Kathmandu", "sri lanka" to "Asia/Colombo",
        "utc" to "UTC", "gmt" to "UTC",
    )

    fun find(place: String): ZoneId? {
        val p = place.trim().lowercase().removeSuffix(" time")
        if (p.isEmpty()) return null
        ALIAS[p]?.let { return ZoneId.of(it) }
        runCatching { return ZoneId.of(place.trim()) }
        val ids = ZoneId.getAvailableZoneIds()
        ids.firstOrNull { it.substringAfterLast('/').replace('_', ' ').lowercase() == p }?.let { return ZoneId.of(it) }
        ids.firstOrNull { it.lowercase().replace('_', ' ').contains(p) && !it.startsWith("Etc") && !it.startsWith("SystemV") }?.let { return ZoneId.of(it) }
        return null
    }
}

/** What a tool returned: [result] goes back to the model, [card] is shown under the answer. */
/** What a tool did: [result] for the model, [card] for the chat, and [said]: words the chat shows when the model gives none. */
data class ToolOutcome(val result: String, val card: ToolUse, val said: String = "")

/** Runs one tool on the phone. Exact coordinates are given only to the on-device model; online they are rounded. */
class ToolRunner(
    private val context: Context,
    private val c: AppContainer,
    private val store: AssistantStore,
    /** The manuals the manual tool searches: the person's own in the app, a fixed copy of the sample in the test set. */
    private val manualStore: site.hammerlimbo.zerobars.feature.field.ManualStore? = null,
) {
    companion object { const val SEARCHES_PER_DAY = 20 }

    private val hhmm = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)

    suspend fun run(call: ToolCall, onDevice: Boolean, mode: ChatMode = ChatMode.Assistant): ToolOutcome {
        val a = call.args
        val t = call.tool
        return try {
            when (t) {
                Tool.Calculate -> {
                    val expr = str(a, "expr").orEmpty()
                    val v = Calc.eval(expr)
                    if (v == null) out(t, "Could not work out \"$expr\".", "Couldn't work that out")
                    else out(t, "$expr = ${Calc.format(v)}", "$expr = ${Calc.format(v)}")
                }
                Tool.Convert -> {
                    val v = num(a, "value"); val from = str(a, "from").orEmpty(); val to = str(a, "to").orEmpty()
                    val r = v?.let { Units.convert(it, from, to) }
                    if (v == null || r == null) out(t, "Can't convert $from to $to.", "Couldn't convert that")
                    else "${Calc.format(v)} ${Units.label(from)} = ${Calc.format(Math.round(r * 100) / 100.0)} ${Units.label(to)}".let { out(t, it, it) }
                }
                Tool.Time -> {
                    val now = ZonedDateTime.now()
                    val s = now.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy, HH:mm", Locale.UK)) + " (" + now.zone.id + ")"
                    out(t, s, now.format(hhmm))
                }
                Tool.Sun -> {
                    val (at, zone, where) = position() ?: return out(t, "Unknown: no location yet and no saved trip.", "No location yet")
                    val day = LocalDate.now(zone)
                    val rise = Sun.sunrise(at.lat, at.lon, day)?.atZone(zone)?.format(hhmm) ?: "none today"
                    val set = Sun.sunset(at.lat, at.lon, day)?.atZone(zone)?.format(hhmm) ?: "none today"
                    out(t, "Today $where: sunrise $rise, sunset $set (worked out on the phone).", "Sunrise $rise · sunset $set")
                }
                Tool.Location -> {
                    val fix = c.location.recent() ?: return out(t, "No GPS fix yet. Ask the user to step into the open and try again.", "No GPS fix yet")
                    val s = if (onDevice) "%.5f, %.5f (±%d m)".format(Locale.UK, fix.at.lat, fix.at.lon, fix.accuracyM.toInt())
                    else "about %.2f, %.2f (rounded to about 1 km)".format(Locale.UK, fix.at.lat, fix.at.lon)
                    val trip = c.activeTrip.value
                    val near = trip?.let { tr -> TrailFacts.compute(tr, fix.at, null).takeIf { it.offRouteM < 2_000 }?.let { " On or near ${tr.pack.name}." } }.orEmpty()
                    out(t, s + near, if (onDevice) s else "Location, rounded")
                }
                Tool.Battery -> {
                    val bm = context.getSystemService(BatteryManager::class.java)
                    val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    val s = "$pct%" + if (bm.isCharging) ", charging" else ""
                    out(t, "Battery: $s", "Battery $s")
                }
                Tool.Trip -> {
                    val trip = c.activeTrip.value ?: return out(t, "No saved trip on this phone.", "No saved trip")
                    val zone = trip.zone()
                    val sunset = Sun.sunset(trip.pack.trailhead.lat, trip.pack.trailhead.lon, LocalDate.now(zone))
                    val fix = c.location.recent()
                    val live = fix?.let { f -> TrailFacts.awayM(trip, f.at)?.let { TrailFacts.awayLine(trip, it) } ?: TrailFacts.compute(trip, f.at, sunset).contextLines(zone, trip.pack.summit?.name) }
                        ?: "No GPS fix yet, so distances from here are unknown."
                    val p = trip.pack
                    val s = "${p.name}, ${p.region}: ${site.hammerlimbo.zerobars.core.geo.Measure.dist(p.distanceKm * 1000)}, ${site.hammerlimbo.zerobars.core.geo.Measure.height(p.elevationGainM)} climb, about ${p.estHours} h. " +
                        "Sunset ${sunset?.atZone(zone)?.format(hhmm) ?: "unknown"}. $live Weather saved with the pack: ${p.weatherSummary}"
                    out(t, s, p.name)
                }
                Tool.Timer -> {
                    val min = (num(a, "minutes") ?: 0.0).coerceIn(0.0, 1440.0)
                    if (min < 0.1) return out(t, "No length given for the timer.", "No timer set")
                    val label = str(a, "label").orEmpty().take(40)
                    val i = Intent(AlarmClock.ACTION_SET_TIMER)
                        .putExtra(AlarmClock.EXTRA_LENGTH, (min * 60).toInt())
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (label.isNotBlank()) i.putExtra(AlarmClock.EXTRA_MESSAGE, label)
                    val ok = runCatching { context.startActivity(i) }.isSuccess
                    val m = Calc.format(min)
                    if (ok) out(t, "A $m minute timer is running in the Clock app.", "$m min timer" + if (label.isNotBlank()) " · $label" else "")
                    else out(t, "No clock app on this phone could set a timer.", "Couldn't set a timer")
                }
                Tool.Flashlight -> {
                    val on = bool(a, "on") ?: true
                    val cm = context.getSystemService(CameraManager::class.java)
                    val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
                        ?: return out(t, "This phone has no flashlight.", "No flashlight")
                    cm.setTorchMode(id, on)
                    out(t, "Flashlight is ${if (on) "on" else "off"}.", "Flashlight ${if (on) "on" else "off"}")
                }
                Tool.Remember -> {
                    val f = str(a, "fact").orEmpty().trim()
                    if (f.isEmpty()) out(t, "Nothing to remember.", "Nothing saved") else { store.remember(f); out(t, "Saved to memory: $f", "Saved: $f") }
                }
                Tool.Triage -> ToolOutcome("The app is showing a button that opens Triage.", ToolUse(t.id, "Open Triage", link = "triage"))
                Tool.Sos -> ToolOutcome("The app is showing a button that opens the SOS text.", ToolUse(t.id, "Draft an SOS text", link = "sos"))
                Tool.Weather -> weather()
                Tool.Wiki -> wiki(str(a, "query").orEmpty())
                Tool.Search -> search(str(a, "query").orEmpty())
                Tool.ZoneTime -> {
                    val place = str(a, "place").orEmpty()
                    val zone = Zones.find(place) ?: return out(t, "Unknown place or time zone: \"$place\".", "Couldn't find $place")
                    val there = ZonedDateTime.now(zone); val here = ZonedDateTime.now()
                    val diff = (there.offset.totalSeconds - here.offset.totalSeconds) / 60
                    val d = if (diff == 0) "the same time as here" else "${Math.abs(diff) / 60} h${if (diff % 60 != 0) " ${Math.abs(diff) % 60} min" else ""} ${if (diff > 0) "ahead of" else "behind"} here"
                    val s = "In ${place.ifBlank { zone.id }} it is ${there.format(DateTimeFormatter.ofPattern("EEEE HH:mm", Locale.UK))} (${zone.id}), $d."
                    out(t, s, "${place.ifBlank { zone.id }} ${there.format(hhmm)}")
                }
                Tool.QueueTask -> {
                    val kind = str(a, "kind").orEmpty().lowercase().takeIf { it in setOf("email", "message", "search", "reminder") } ?: "reminder"
                    val text = str(a, "text").orEmpty().trim()
                    if (text.isEmpty()) return out(t, "Nothing to queue.", "Nothing queued")
                    c.assistant.queue(LandingTask(kind = kind, to = str(a, "to").orEmpty().take(80), text = text.take(2_000)))
                    out(t, "Saved to the landing queue: it will be ready as soon as there is signal.", "Queued for landing: ${kind}" + str(a, "to")?.takeIf { it.isNotBlank() }?.let { " to $it" }.orEmpty())
                        .let { it.copy(card = it.card.copy(link = "landing")) }
                }
                Tool.OpenGuide -> {
                    val g = site.hammerlimbo.zerobars.feature.disaster.GuideLoader.match(c.guides, str(a, "hazard").orEmpty())
                        ?: return out(t, "No safety guide for that. Guides: ${c.guides.guides.joinToString { it.title }}.", "No guide for that")
                    val steps = g.phases.joinToString(" ") { ph -> ph.title + ": " + ph.steps.take(3).joinToString(" ") }
                    ToolOutcome("The app is showing the official Ready.gov guide \"${g.title}\". It begins: ${steps.take(700)}", ToolUse(t.id, "Safety guide: ${g.title}", link = "guide:${g.id}"),
                        said = site.hammerlimbo.zerobars.feature.disaster.GuideLoader.nowAnswer(g, c.emergencyNumber))
                }
                Tool.StatusText -> ToolOutcome("The app is showing the \"I'm safe\" text, ready to send.", ToolUse(t.id, "\"I'm safe\" text", link = "status"))
                Tool.Manual -> {
                    val q = str(a, "query").orEmpty()
                    val also = runCatching { a["also"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } }.getOrNull().orEmpty().take(6)
                    val ms = manualStore ?: c.manuals
                    val hits = ms.search(q, also)
                    if (hits.isEmpty()) out(t, if (ms.manuals.value.isEmpty()) "No manuals imported yet." else "Nothing in the manuals matches \"$q\".", "Nothing found for \"$q\"")
                    else ToolOutcome(
                        "Passages (cite pages):\n" + hits.joinToString("\n") { (m, p, _) ->
                            "[${m.title}, p. ${p.page}" + (if (p.heading.isNotBlank()) ", ${p.heading}" else "") + "] ${p.text.take(if (onDevice) 550 else 1_200)}"
                        },
                        ToolUse(t.id, "Pages " + hits.map { it.second.page }.distinct().joinToString(", ") + " · " +
                            hits.map { it.first.title.substringBefore(" (") }.distinct().joinToString(", "),
                            detail = hits.joinToString("\n\n") { (m, p, _) ->
                                "${m.title.substringBefore(" (")}, page ${p.page}" + (if (p.heading.isNotBlank()) " · ${p.heading}" else "") + "\n" + p.text
                            }),
                    )
                }
            }
        } catch (e: Exception) {
            out(t, "The ${t.label.lowercase()} tool failed: ${e.javaClass.simpleName}.", "${t.label} didn't work")
        }
    }

    private fun out(t: Tool, result: String, summary: String) = ToolOutcome(result, ToolUse(t.id, summary))

    /** Where the user is: a fresh GPS fix, else the saved trip's trailhead. */
    /** Where the person is: the phone's GPS (waited for briefly), else the saved trip's trailhead. */
    private suspend fun position(): Triple<LatLon, ZoneId, String>? {
        c.location.await()?.let { return Triple(it.at, ZoneId.systemDefault(), "here") }
        val trip = c.activeTrip.value ?: return null
        return Triple(LatLon(trip.pack.trailhead.lat, trip.pack.trailhead.lon), trip.zone(), "at ${trip.pack.trailhead.name.ifBlank { trip.pack.name }}")
    }

    private suspend fun weather(): ToolOutcome {
        val t = Tool.Weather
        val (at, _, where) = position() ?: return out(t, "Unknown: no location yet.", "No location yet")
        val url = "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&timezone=auto&forecast_days=2".format(Locale.UK, at.lat, at.lon) +
            "&current=temperature_2m,precipitation,wind_speed_10m,weather_code&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,wind_speed_10m_max"
        val j = Json.parseToJsonElement(get(url)).jsonObject
        val cur = j["current"]?.jsonObject
        val d = j["daily"]?.jsonObject
        fun raw(k: String, i: Int? = null) = (if (i == null) cur?.get(k) else d?.get(k)?.jsonArray?.getOrNull(i))?.jsonPrimitive?.doubleOrNull
        fun n(v: Double?) = v?.let { Calc.format(Math.round(it * 10) / 10.0) } ?: "?"
        fun tmp(v: Double?) = v?.let { site.hammerlimbo.zerobars.core.geo.Measure.temp(it) } ?: "?"
        fun spd(v: Double?) = v?.let { site.hammerlimbo.zerobars.core.geo.Measure.speed(it) } ?: "?"
        val s = "Live forecast $where (Open-Meteo): now ${tmp(raw("temperature_2m"))}, wind ${spd(raw("wind_speed_10m"))}, " +
            "precipitation ${n(raw("precipitation"))} mm. Today ${tmp(raw("temperature_2m_min", 0))} to ${tmp(raw("temperature_2m_max", 0))}, " +
            "rain chance ${n(raw("precipitation_probability_max", 0))}%, wind up to ${spd(raw("wind_speed_10m_max", 0))}. " +
            "Tomorrow ${tmp(raw("temperature_2m_min", 1))} to ${tmp(raw("temperature_2m_max", 1))}, rain chance ${n(raw("precipitation_probability_max", 1))}%."
        return out(t, s, "Now ${tmp(raw("temperature_2m"))} · rain chance today ${n(raw("precipitation_probability_max", 0))}%, tomorrow ${n(raw("precipitation_probability_max", 1))}%")
    }

    private suspend fun wiki(query: String): ToolOutcome {
        val t = Tool.Wiki
        if (query.isBlank()) return out(t, "No topic given.", "No topic")
        val q = URLEncoder.encode(query.take(100), "UTF-8")
        val search = Json.parseToJsonElement(get("https://en.wikipedia.org/w/rest.php/v1/search/title?q=$q&limit=1")).jsonObject
        val key = search["pages"]?.jsonArray?.firstOrNull()?.jsonObject?.get("key")?.jsonPrimitive?.contentOrNull
            ?: return out(t, "Wikipedia has no article for \"$query\".", "Nothing on Wikipedia")
        val sum = Json.parseToJsonElement(get("https://en.wikipedia.org/api/rest_v1/page/summary/" + URLEncoder.encode(key, "UTF-8"))).jsonObject
        val title = sum["title"]?.jsonPrimitive?.contentOrNull ?: key
        val extract = sum["extract"]?.jsonPrimitive?.contentOrNull.orEmpty().take(1500)
        return ToolOutcome("Wikipedia, \"$title\": $extract", ToolUse(t.id, "Wikipedia: $title", link = "https://en.wikipedia.org/wiki/" + URLEncoder.encode(key, "UTF-8")))
    }

    private val searchBudget = site.hammerlimbo.zerobars.core.ai.CloudBudget(context, SEARCHES_PER_DAY, name = "zerobars_budget_search")

    /** Web search through Tavily: the raw results only (its own AI summary is off), for Gemini to read and cite. */
    private suspend fun search(query: String): ToolOutcome {
        val t = Tool.Search
        if (query.isBlank()) return out(t, "No search terms given.", "No search terms")
        if (!Tool.searchEnabled) return out(t, "Web search isn't available in this build.", "No web search")
        if (!searchBudget.tryTake()) return out(t, "Today's web searches on this phone are used up.", "Searches used up today")
        val body = kotlinx.serialization.json.buildJsonObject {
            put("query", kotlinx.serialization.json.JsonPrimitive(query.take(200)))
            put("max_results", kotlinx.serialization.json.JsonPrimitive(5))
            put("search_depth", kotlinx.serialization.json.JsonPrimitive("basic"))
            put("include_answer", kotlinx.serialization.json.JsonPrimitive(false))
        }.toString()
        val text = withContext(Dispatchers.IO) {
            val conn = URL("https://api.tavily.com/search").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer " + site.hammerlimbo.zerobars.BuildConfig.TAVILY_KEY)
            conn.connectTimeout = 8_000; conn.readTimeout = 15_000
            try { conn.outputStream.use { it.write(body.toByteArray()) }; conn.inputStream.bufferedReader().readText() } finally { conn.disconnect() }
        }
        val results = Json.parseToJsonElement(text).jsonObject["results"]?.jsonArray.orEmpty().take(5).map { it.jsonObject }
        if (results.isEmpty()) return out(t, "The web search found nothing for \"$query\".", "Nothing found")
        val lines = results.mapIndexed { i, r ->
            val title = r["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val url = r["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val content = r["content"]?.jsonPrimitive?.contentOrNull.orEmpty().replace(Regex("\\s+"), " ").take(500)
            "[${i + 1}] $title ($url): $content"
        }
        val first = results.first()
        val host = runCatching { URL(first["url"]?.jsonPrimitive?.contentOrNull).host.removePrefix("www.") }.getOrDefault("")
        return ToolOutcome(
            "Web results for \"$query\" (cite the source names you use):\n" + lines.joinToString("\n"),
            ToolUse(t.id, "Searched: $query" + if (host.isNotBlank()) " · $host" else "", link = first["url"]?.jsonPrimitive?.contentOrNull.orEmpty()),
        )
    }

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.setRequestProperty("User-Agent", "ZeroBarsAI/0.1 (+https://zerobars-ai.web.app)")
        conn.connectTimeout = 8_000; conn.readTimeout = 10_000
        try { conn.inputStream.bufferedReader().readText() } finally { conn.disconnect() }
    }

}
