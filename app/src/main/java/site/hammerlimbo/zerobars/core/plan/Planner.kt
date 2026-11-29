package site.hammerlimbo.zerobars.core.plan

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import site.hammerlimbo.zerobars.core.ai.AiException
import site.hammerlimbo.zerobars.core.ai.AiRouter
import site.hammerlimbo.zerobars.core.ai.AiUse
import site.hammerlimbo.zerobars.core.ai.AnswerCheck
import site.hammerlimbo.zerobars.core.ai.ModelJson
import site.hammerlimbo.zerobars.core.emergency.EmergencyNumbers
import site.hammerlimbo.zerobars.core.geo.Geo
import site.hammerlimbo.zerobars.core.geo.Sun
import site.hammerlimbo.zerobars.core.trip.Emergency
import site.hammerlimbo.zerobars.core.trip.Hazard
import site.hammerlimbo.zerobars.core.trip.LatLon
import site.hammerlimbo.zerobars.core.trip.Place
import site.hammerlimbo.zerobars.core.trip.Point
import site.hammerlimbo.zerobars.core.trip.TripPack
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ceil

/** A place found by name. */
data class Area(val name: String, val detail: String, val at: LatLon, val countryIso: String, val kind: String = "")

/** A named trail in the area, joined from OSM ways. */
data class TrailChoice(val name: String, val line: List<LatLon>, val lengthM: Double, val rough: Boolean)

/** What the area holds: every trail, peak, water and parking OSM knows within the box. */
data class AreaData(
    val area: Area,
    val trails: List<TrailChoice>,
    val ways: List<Triple<String, Boolean, List<LatLon>>>, // (name, rough, line) for drawing
    val water: List<Pair<String, List<LatLon>>>,
    val pois: List<Triple<String, String, LatLon>>, // (name, kind, at)
    val ele: Map<String, String>,
)

enum class PlanStep(val words: String) { TRAIL("Trail data"), MAP("Map"), WEATHER("Weather and sunset"), BRIEF("AI brief"), SAVE("Saving") }

/**
 * Plan trip, online only: OpenStreetMap (Nominatim to find the place, Overpass for trails and points), Open-Meteo for
 * elevation and the forecast. Facts come from these and from code; the cloud model only writes hazards, a gear list
 * and the brief, and code checks every number and place it names. Coordinates sent anywhere are an area's box,
 * rounded to about 1 km; the model gets names and distances, never coordinates.
 */
/** Named footways in towns are often streets, subways and bridges, not trails. */
private val STREETLIKE = Regex(
    """\b(street|road|salai|lane|avenue|subway|overbridge|over bridge|underpass|bridge|station|platform|quarters|plaza|square|mall|metro|flyover|crossing)\b""",
    RegexOption.IGNORE_CASE,
)

class Planner(private val ai: AiRouter, private val packsDir: File) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private suspend fun get(url: String, timeoutMs: Int = 30_000): String = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", "ZeroBarsAI/0.1 (+https://zerobars-ai.web.app)")
        c.connectTimeout = timeoutMs; c.readTimeout = timeoutMs
        try {
            if (c.responseCode == 429) throw PlanException("The map service is busy. Try again in a minute.")
            if (c.responseCode !in 200..299) throw PlanException("A map service answered ${c.responseCode}. Try again.")
            c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    /**
     * Sends [body] to every host at once; returns the first reply that is JSON, or null if none is. The requests run
     * in their own scope: a blocking read can't be cancelled, so the slow hosts are left to time out on their own
     * instead of holding up the answer.
     */
    private suspend fun firstAnswer(hosts: List<String>, body: String): String? {
        val result = kotlinx.coroutines.CompletableDeferred<String?>()
        val side = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
        val left = java.util.concurrent.atomic.AtomicInteger(hosts.size)
        hosts.forEach { h ->
            side.launch {
                val r = runCatching { post(h, body, readTimeoutMs = 40_000) }.getOrNull()?.takeIf { it.trimStart().startsWith("{") }
                if (r != null) result.complete(r)
                if (left.decrementAndGet() == 0) result.complete(null)
            }
        }
        return try { result.await() } finally { side.coroutineContext[kotlinx.coroutines.Job]?.cancel() }
    }

    private suspend fun post(url: String, body: String, readTimeoutMs: Int = 60_000): String = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("User-Agent", "ZeroBarsAI/0.1 (+https://zerobars-ai.web.app)")
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        c.connectTimeout = 10_000; c.readTimeout = readTimeoutMs
        try {
            c.outputStream.use { it.write(("data=" + URLEncoder.encode(body, "UTF-8")).toByteArray()) }
            if (c.responseCode !in 200..299) throw PlanException("The trail service is busy (${c.responseCode}). Try again in a minute.")
            c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    /** Finds places by name (OpenStreetMap's Nominatim, one request per search). */
    suspend fun search(query: String): List<Area> {
        val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=8&q=" + URLEncoder.encode(query, "UTF-8")
        return json.parseToJsonElement(get(url)).jsonArray.mapNotNull { e ->
            val o = e.jsonObject
            val lat = o["lat"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return@mapNotNull null
            val lon = o["lon"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return@mapNotNull null
            val display = o["display_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val cat = o["category"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val type = o["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (type.startsWith("historic")) return@mapNotNull null // old boundaries, not places to go
            Area(
                name = o["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: display.substringBefore(","),
                detail = display.substringAfter(", ", "").take(90),
                at = LatLon(lat, lon),
                countryIso = o["address"]?.jsonObject?.get("country_code")?.jsonPrimitive?.contentOrNull?.uppercase().orEmpty(),
                kind = kindWords(cat, type),
            )
        }.let(::mergeSameName)
    }

    /** One result per place: the same name within 2 km is one place; keep the kind most useful for a hike. */
    private fun mergeSameName(list: List<Area>): List<Area> {
        val rank = listOf("Trail", "Peak", "Park", "Nature reserve", "Forest", "Lake", "Waterfall")
        val out = mutableListOf<Area>()
        for (a in list.sortedBy { rank.indexOf(it.kind).let { i -> if (i < 0) 99 else i } }) {
            if (out.none { it.name.equals(a.name, true) && Geo.metres(it.at, a.at) < 2_000 }) out += a
        }
        return out.sortedBy { list.indexOf(list.first { o -> o.name.equals(it.name, true) }) }
    }

    private fun kindWords(cat: String, type: String): String = when {
        type == "peak" || type == "volcano" -> "Peak"
        type in setOf("path", "footway", "track", "hiking") || cat == "route" -> "Trail"
        type in setOf("park", "national_park", "protected_area") -> "Park"
        type == "nature_reserve" -> "Nature reserve"
        type in setOf("wood", "forest") -> "Forest"
        type in setOf("water", "lake") -> "Lake"
        type == "waterfall" -> "Waterfall"
        cat == "place" || cat == "boundary" -> "Area"
        else -> type.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

    /** The place at a point (OpenStreetMap's Nominatim reverse lookup), for "Trails near me". */
    suspend fun reverse(at: LatLon): Area {
        val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&addressdetails=1&zoom=12&lat=%.2f&lon=%.2f".format(Locale.UK, at.lat, at.lon)
        val o = runCatching { json.parseToJsonElement(get(url)).jsonObject }.getOrNull()
        val addr = o?.get("address")?.jsonObject
        fun a(k: String) = addr?.get(k)?.jsonPrimitive?.contentOrNull
        val name = a("village") ?: a("town") ?: a("city") ?: a("county") ?: a("state") ?: "Near you"
        return Area(name, listOfNotNull(a("state"), a("country")).joinToString(", "), at, a("country_code")?.uppercase().orEmpty())
    }

    /**
     * A trail from a GPX file (most apps and watches export one): the track or route points and its name. The rest of
     * the pack (peaks, water, the map, weather, the brief) is built around it online, as for any planned trail.
     */
    fun parseGpx(text: String, fallbackName: String): TrailChoice? = Gpx.parse(text, fallbackName)

    /** The area's box: about 3 km each way, rounded outward to 0.01° (about 1 km). */
    fun box(at: LatLon): DoubleArray {
        val dLat = 3000 / 110_574.0; val dLon = 3000 / (111_320.0 * cos(Math.toRadians(at.lat)))
        return doubleArrayOf(floor((at.lat - dLat) * 100) / 100, floor((at.lon - dLon) * 100) / 100, ceil((at.lat + dLat) * 100) / 100, ceil((at.lon + dLon) * 100) / 100)
    }

    /** Trails, peaks, water, shelters and parking in the area, from Overpass. */
    suspend fun loadArea(area: Area): AreaData {
        val b = box(area.at).joinToString(",")
        val q = """[out:json][timeout:60];(way["highway"~"path|footway|track|bridleway"]["name"]($b);way["natural"="water"]($b);
            node["natural"~"peak|spring"]($b);node["amenity"~"drinking_water|shelter|parking"]($b);node["tourism"~"alpine_hut|camp_site|wilderness_hut"]($b);
            node["highway"="trailhead"]($b););out geom;""".trimIndent()
        // The public Overpass servers are often at capacity or hang: ask all four at once and take the first real
        // answer (seen 27 Nov: two hung for 45 s, one said 502, one answered in 8 s). One more round if none did.
        val hosts = listOf(
            "https://maps.mail.ru/osm/tools/overpass/api/interpreter", "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter", "https://overpass.private.coffee/api/interpreter",
        )
        var text: String? = null
        for (round in 0 until 2) {
            text = withTimeoutOrNull(45_000) { firstAnswer(hosts, q) }
            if (text != null) break
            delay(5_000)
        }
        val els = json.parseToJsonElement(text ?: throw PlanException("The map servers are busy right now. Try again in a minute, or search a trail by name.")).jsonObject["elements"]?.jsonArray ?: JsonArray(emptyList())
        val ways = mutableListOf<Triple<String, Boolean, List<LatLon>>>()
        val water = mutableListOf<Pair<String, List<LatLon>>>()
        val pois = mutableListOf<Triple<String, String, LatLon>>()
        val ele = mutableMapOf<String, String>()
        els.forEach { e ->
            val o = e.jsonObject
            val tags = o["tags"]?.jsonObject ?: JsonObject(emptyMap())
            fun tag(k: String) = tags[k]?.jsonPrimitive?.contentOrNull
            when (o["type"]?.jsonPrimitive?.contentOrNull) {
                "way" -> {
                    val geom = o["geometry"]?.jsonArray?.map { LatLon(it.jsonObject["lat"]!!.jsonPrimitive.double, it.jsonObject["lon"]!!.jsonPrimitive.double) }.orEmpty()
                    if (geom.size < 2) return@forEach
                    if (tag("natural") == "water") water += (tag("name") ?: "") to geom
                    else ways += Triple(tag("name") ?: "", tag("sac_scale")?.startsWith("demanding") == true, geom)
                }
                "node" -> {
                    val at = LatLon(o["lat"]!!.jsonPrimitive.double, o["lon"]!!.jsonPrimitive.double)
                    val kind = when {
                        tag("natural") == "peak" -> "peak"; tag("natural") == "spring" -> "water"; tag("amenity") == "drinking_water" -> "water"
                        tag("amenity") == "parking" || tag("highway") == "trailhead" -> "trailhead"; else -> "shelter"
                    }
                    val name = tag("name") ?: when (kind) { "water" -> "Spring"; "trailhead" -> "Parking"; "shelter" -> "Shelter"; else -> return@forEach }
                    pois += Triple(name, kind, at)
                    tag("ele")?.let { ele[name] = it }
                }
            }
        }
        // OSM splits a trail into many ways, some named with a suffix ("… (Winter Route)"): group by the base name.
        val trails = ways.filter { it.first.isNotBlank() && !STREETLIKE.containsMatchIn(it.first) }.groupBy { it.first.substringBefore(" (").trim() }.map { (name, parts) ->
            val line = chain(parts.map { it.third })
            TrailChoice(name, line, Geo.length(line), parts.any { it.second })
        }.filter { it.lengthM > 300 }.sortedByDescending { it.lengthM }
        return AreaData(area, trails, ways, water, pois, ele)
    }

    /** Joins way pieces into one line, greedily from the longest, flipping pieces as needed. */
    fun chain(parts: List<List<LatLon>>): List<LatLon> {
        val left = parts.sortedByDescending { Geo.length(it) }.toMutableList()
        val line = ArrayDeque(left.removeAt(0))
        while (left.isNotEmpty()) {
            var best = -1; var bestD = 300.0; var atEnd = true; var flip = false // bridge mapping gaps up to 300 m
            left.forEachIndexed { i, p ->
                listOf(
                    Triple(Geo.metres(line.last(), p.first()), true, false), Triple(Geo.metres(line.last(), p.last()), true, true),
                    Triple(Geo.metres(line.first(), p.last()), false, false), Triple(Geo.metres(line.first(), p.first()), false, true),
                ).forEach { (d, end, f) -> if (d < bestD) { bestD = d; best = i; atEnd = end; flip = f } }
            }
            if (best < 0) break
            val p = left.removeAt(best).let { if (flip) it.reversed() else it }
            if (atEnd) line.addAll(p) else p.reversed().forEach { line.addFirst(it) }
        }
        return line.toList()
    }

    /** Elevation for an n x n grid over the box (Open-Meteo), in batches of 100 with pauses for its rate limit. */
    suspend fun elevation(b: DoubleArray, n: Int, progress: (Float) -> Unit): Array<DoubleArray> {
        val pts = (0 until n).flatMap { i -> (0 until n).map { j -> (b[0] + (b[2] - b[0]) * i / (n - 1)) to (b[1] + (b[3] - b[1]) * j / (n - 1)) } }
        val out = ArrayList<Double>(pts.size)
        pts.chunked(100).forEachIndexed { k, chunk ->
            val url = "https://api.open-meteo.com/v1/elevation?latitude=" + chunk.joinToString(",") { "%.4f".format(Locale.UK, it.first) } +
                "&longitude=" + chunk.joinToString(",") { "%.4f".format(Locale.UK, it.second) }
            // Open-Meteo first; Open Topo Data (SRTM 30 m) when it is rate-limited or down.
            val alt = "https://api.opentopodata.org/v1/srtm30m?locations=" + chunk.joinToString("|") { "%.4f,%.4f".format(Locale.UK, it.first, it.second) }
            var got: List<Double>? = null
            for (attempt in 0 until 4) {
                got = runCatching { json.parseToJsonElement(get(url)).jsonObject["elevation"]!!.jsonArray.map { it.jsonPrimitive.double } }.getOrNull()
                    ?: runCatching {
                        json.parseToJsonElement(get(alt)).jsonObject["results"]!!.jsonArray.map { it.jsonObject["elevation"]!!.jsonPrimitive.doubleOrNull ?: 0.0 }
                    }.getOrNull()?.takeIf { it.size == chunk.size }
                if (got != null) break
                delay(2000L * (attempt + 1))
            }
            out += got ?: throw PlanException("Couldn't get elevation for the map. Try again in a minute.")
            progress((k + 1f) / ceil(pts.size / 100f))
            delay(1200)
        }
        return Array(n) { i -> DoubleArray(n) { j -> out[i * n + j] } }
    }

    data class Weather(val summary: String, val utcOffsetMinutes: Int?, val timeZone: String)

    suspend fun weather(at: LatLon, date: LocalDate, elevation: Int): Weather {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&elevation=%d&timezone=auto&start_date=%s&end_date=%s".format(Locale.UK, at.lat, at.lon, elevation, date, date) +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max"
        val o = json.parseToJsonElement(get(url)).jsonObject
        val d = o["daily"]?.jsonObject
        fun v(k: String) = d?.get(k)?.jsonArray?.firstOrNull()?.jsonPrimitive?.doubleOrNull
        val code = d?.get("weather_code")?.jsonArray?.firstOrNull()?.jsonPrimitive?.intOrNull
        val sky = when (code) { null -> "unknown sky"; 0 -> "clear"; 1, 2 -> "partly cloudy"; 3 -> "overcast"; 45, 48 -> "fog"; in 51..67 -> "rain or drizzle"; in 71..77 -> "snow"; in 80..82 -> "showers"; in 85..86 -> "snow showers"; in 95..99 -> "thunderstorms"; else -> "mixed" }
        val saved = DateTimeFormatter.ofPattern("d MMM", Locale.UK).format(LocalDate.now())
        val summary = "Forecast saved $saved for ${DateTimeFormatter.ofPattern("d MMM", Locale.UK).format(date)}: $sky, " +
            "${v("temperature_2m_min")?.let { "%.0f".format(Locale.UK, it) } ?: "?"} to ${v("temperature_2m_max")?.let { "%.0f".format(Locale.UK, it) } ?: "?"} °C at $elevation m, " +
            "rain or snow chance ${v("precipitation_probability_max")?.toInt() ?: 0}%, wind up to ${v("wind_speed_10m_max")?.toInt() ?: 0} km/h."
        return Weather(summary, o["utc_offset_seconds"]?.jsonPrimitive?.intOrNull?.div(60), o["timezone"]?.jsonPrimitive?.contentOrNull.orEmpty())
    }

    /** Builds and saves the whole pack. Returns the trip id. */
    suspend fun build(data: AreaData, trail: TrailChoice, date: LocalDate, step: (PlanStep, Float) -> Unit): String {
        step(PlanStep.TRAIL, 0f)
        val b = box(data.area.at)
        // Start the route at the end nearest parking, if any.
        val parking = data.pois.filter { it.second == "trailhead" }
        val route = if (parking.isNotEmpty() && parking.minOf { Geo.metres(it.third, trail.line.last()) } < parking.minOf { Geo.metres(it.third, trail.line.first()) }) trail.line.reversed() else trail.line
        val start = route.first(); val end = route.last()
        step(PlanStep.TRAIL, 1f)

        step(PlanStep.MAP, 0f)
        val n = 32
        val grid = elevation(b, n) { step(PlanStep.MAP, it * 0.9f) }
        fun eleAt(p: LatLon): Double {
            val fi = ((p.lat - b[0]) / (b[2] - b[0]) * (n - 1)).coerceIn(0.0, n - 1.0); val fj = ((p.lon - b[1]) / (b[3] - b[1]) * (n - 1)).coerceIn(0.0, n - 1.0)
            val i = fi.toInt().coerceAtMost(n - 2); val j = fj.toInt().coerceAtMost(n - 2); val ti = fi - i; val tj = fj - j
            return grid[i][j] * (1 - ti) * (1 - tj) + grid[i + 1][j] * ti * (1 - tj) + grid[i][j + 1] * (1 - ti) * tj + grid[i + 1][j + 1] * ti * tj
        }
        val samples = mutableListOf(eleAt(start)); var acc = 0.0
        route.zipWithNext().forEach { (a, c) -> acc += Geo.metres(a, c); if (acc >= 150) { samples += eleAt(c); acc = 0.0 } }
        samples += eleAt(end)
        val gain = samples.zipWithNext().sumOf { (a, c) -> maxOf(0.0, c - a) + maxOf(0.0, a - c) }
        val contours = Contours.lines(grid, 20).map { (lvl, line) ->
            buildJsonObject {
                put("ele", lvl); put("index", lvl % 100 == 0)
                putJsonArray("line") { line.forEach { (i, j) -> add(buildJsonArray { add(round5(b[0] + (b[2] - b[0]) * i / (n - 1))); add(round5(b[1] + (b[3] - b[1]) * j / (n - 1))) }) } }
            }
        }
        step(PlanStep.MAP, 1f)

        step(PlanStep.WEATHER, 0f)
        val trailheadEle = eleAt(start).toInt()
        val wx = runCatching { weather(start, date, trailheadEle) }.getOrNull()
        val sunset = Sun.sunset(start.lat, start.lon, date)
        // The destination's offset from the forecast; if that failed, the phone's own zone on that date.
        val offset = wx?.utcOffsetMinutes ?: (java.time.ZoneId.systemDefault().rules.getOffset(date.atStartOfDay()).totalSeconds / 60)
        val sunsetText = sunset?.let { s -> DateTimeFormatter.ofPattern("HH:mm", Locale.UK).format(s.atOffset(ZoneOffset.ofTotalSeconds((offset ?: 0) * 60))) }
        step(PlanStep.WEATHER, 1f)

        val oneWay = Geo.length(route)
        val summit = data.pois.filter { it.second == "peak" }.minByOrNull { Geo.metres(it.third, end) }?.takeIf { Geo.metres(it.third, end) < 400 }
        val water = data.pois.filter { it.second == "water" }.map { it to Geo.snap(it.third, route).offM }.filter { it.second < 700 }.map { (p, _) ->
            Point(p.first, round5(p.third.lat), round5(p.third.lon), reliability = "unknown") } +
            data.water.filter { it.first.isNotBlank() }.map { (nm, ring) -> nm to LatLon(ring.map { it.lat }.average(), ring.map { it.lon }.average()) }
                .filter { Geo.snap(it.second, route).offM < 700 }.map { Point(it.first, round5(it.second.lat), round5(it.second.lon), reliability = "unknown") }
        val bail = listOf(Point(parking.firstOrNull()?.first?.let { "$it (trailhead)" } ?: "Trailhead", round5(start.lat), round5(start.lon), note = "The way out.")) +
            data.pois.filter { it.second == "shelter" && Geo.snap(it.third, route).offM < 500 }.map { Point(it.first, round5(it.third.lat), round5(it.third.lon), note = "Shelter.") }
        val country = data.area.countryIso
        val emergencyNo = EmergencyNumbers.forCountry(country)
        val km = "%.1f".format(Locale.UK, oneWay * 2 / 1000)
        val facts = buildString {
            append("Trail: ${trail.name}, near ${data.area.name}. Out and back: $km km return, about ${(gain / 10).toInt() * 10} m of climbing")
            append(", from ${trailheadEle} m").append(summit?.let { " to ${it.first}${data.ele[it.first]?.let { e -> " ($e m)" } ?: ""}" } ?: "").append(". ")
            if (trail.rough) append("Some sections are demanding mountain hiking. ")
            append("Sunset ${sunsetText ?: "unknown"}. ")
            wx?.let { append(it.summary).append(' ') }
            append("Water near the route: ").append(if (water.isEmpty()) "none mapped" else water.joinToString { it.name }).append(". ")
            append("Bail-out: ").append(bail.joinToString { it.name }).append(". Emergency number $emergencyNo.")
        }

        step(PlanStep.BRIEF, 0f)
        val names = (listOf(trail.name, data.area.name) + data.pois.map { it.first } + water.map { it.name } + bail.map { it.name }).toSet()
        val written = runCatching { writeWithCloud(facts, names) }.getOrNull()
        val brief = written?.third?.takeIf { it.isNotBlank() && it.length <= 1200 } ?: facts.take(1200)
        step(PlanStep.BRIEF, 1f)

        step(PlanStep.SAVE, 0f)
        val id = (trail.name.lowercase(Locale.UK).replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40)).ifBlank { "trip" } + "-" + System.currentTimeMillis() / 1000
        val dir = File(packsDir, id).apply { mkdirs() }
        val pack = TripPack(
            tripId = id, name = trail.name, region = listOf(data.area.name, data.area.detail.substringBefore(",")).filter { it.isNotBlank() }.joinToString(", "),
            countryIso = country, timeZone = wx?.timeZone ?: java.time.ZoneId.systemDefault().id, utcOffsetMinutes = offset, date = date.toString(),
            distanceKm = Math.round(oneWay * 2 / 100) / 10.0, elevationGainM = (gain / 10).toInt() * 10, estHours = Math.round(oneWay * 2 / 1000 / 3.0 * 2) / 2.0 + 0.5,
            trailhead = Place(bail.first().name, start.lat, start.lon, trailheadEle),
            summit = summit?.let { Place(it.first, it.third.lat, it.third.lon, data.ele[it.first]?.toDoubleOrNull()?.toInt()) },
            weatherSummary = wx?.summary.orEmpty(), weatherSavedAt = java.time.OffsetDateTime.now().toString(),
            hazards = written?.first ?: emptyList(), waterSources = water, bailoutPoints = bail,
            emergency = Emergency(emergencyNo, "Nearest hospital: not in the pack. Call $emergencyNo."),
            gearChecklist = written?.second ?: listOf("Headlamp", "Warm layer", "Water", "Charged phone"), compactBrief = brief,
        )
        File(dir, "pack.json").writeText(json.encodeToString(TripPack.serializer(), pack))
        File(dir, "trail.geojson").writeText(buildJsonObject {
            put("type", "FeatureCollection")
            putJsonArray("features") { add(buildJsonObject {
                put("type", "Feature"); putJsonObject("properties") { put("name", trail.name); put("role", "route") }
                putJsonObject("geometry") { put("type", "LineString"); putJsonArray("coordinates") { route.forEach { add(buildJsonArray { add(round5(it.lon)); add(round5(it.lat)) }) } } }
            }) }
        }.toString())
        File(dir, "pois.geojson").writeText(buildJsonObject {
            put("type", "FeatureCollection")
            putJsonArray("features") {
                data.pois.forEach { (nm, kind, at) -> add(buildJsonObject {
                    put("type", "Feature"); putJsonObject("properties") { put("name", nm); put("kind", kind); data.ele[nm]?.let { put("ele", it) } }
                    putJsonObject("geometry") { put("type", "Point"); putJsonArray("coordinates") { add(round5(at.lon)); add(round5(at.lat)) } }
                }) }
            }
        }.toString())
        File(dir, "topo.json").writeText(buildJsonObject {
            putJsonArray("bbox") { add(b[0]); add(b[2]); add(b[1]); add(b[3]) }
            put("contourInterval", 20)
            put("contours", JsonArray(contours))
            putJsonArray("water") { data.water.forEach { (nm, ring) -> add(buildJsonObject { put("name", nm); putJsonArray("ring") { ring.forEach { add(buildJsonArray { add(round5(it.lat)); add(round5(it.lon)) }) } } }) } }
            putJsonArray("trails") { data.ways.filter { it.first.isNotBlank() }.forEach { (nm, rough, line) -> add(buildJsonObject { put("name", nm); put("rough", rough); putJsonArray("line") { line.forEach { add(buildJsonArray { add(round5(it.lat)); add(round5(it.lon)) }) } } }) } }
            put("attribution", "© OpenStreetMap contributors; elevation: Open-Meteo")
        }.toString())
        step(PlanStep.SAVE, 1f)
        return id
    }

    /**
     * The cloud model writes hazards, gear and a brief from the facts. Code keeps a hazard only if every number and
     * capitalised name in it appears in the facts, and refuses a brief that invents either.
     */
    private suspend fun writeWithCloud(facts: String, names: Set<String>): Triple<List<Hazard>, List<String>, String>? {
        val prompt = """You are preparing an offline trip brief for a hiker. Use only the FACTS. Do not invent places, numbers, phone numbers or hospitals.
Reply with JSON only: {"hazards":[{"type":"exposure|wildlife|water|weather|navigation","note":"<one sentence>"}],"gear":["<item>"],"brief":"<at most 1000 characters, plain sentences, ordered: route, hazards, water, bail-out, emergency number>"}
At most 5 hazards and 8 gear items.
FACTS
$facts"""
        val r = try { ai.generate(AiUse.TripPack, prompt) } catch (_: AiException) { return null }
        val o = ModelJson.objectOrNull(r.text) ?: return null
        fun ok(s: String) = AnswerCheck.inventedNumbers(s, facts).isEmpty() && unknownNames(s, names + facts.split(Regex("[.,:;()]")).map { it.trim() }.toSet()).isEmpty()
        val hazards = o["hazards"]?.jsonArray?.mapNotNull { h ->
            val t = h.jsonObject["type"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val n = h.jsonObject["note"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            Hazard(t, n).takeIf { ok(n) }
        }.orEmpty().take(5)
        val gear = o["gear"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull?.take(40) }.orEmpty().take(8)
        val brief = o["brief"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        return Triple(hazards, gear, if (brief.isNotBlank() && ok(brief)) brief else "")
    }

    companion object {
        fun round5(d: Double) = Math.round(d * 1e5) / 1e5

        /** Capitalised words (not at a sentence start) that are not part of any known name or fact. */
        fun unknownNames(text: String, known: Set<String>): List<String> {
            val knownWords = known.flatMap { it.split(Regex("\\W+")) }.map { it.lowercase(Locale.UK) }.toSet()
            val out = mutableListOf<String>()
            text.split(Regex("(?<=[.!?])\\s+")).forEach { sentence ->
                sentence.split(Regex("\\s+")).drop(1).forEach { raw ->
                    val w = raw.trim { !it.isLetter() }
                    if (w.length > 1 && w[0].isUpperCase() && w.drop(1).all { it.isLowerCase() } && w.lowercase(Locale.UK) !in knownWords) out += w
                }
            }
            return out.distinct()
        }
    }
}

class PlanException(message: String) : Exception(message)

/** GPX reading, kept apart from the network so it can be tested on its own. */
object Gpx {
    fun parse(text: String, fallbackName: String): TrailChoice? {
        val pt = Regex("""<(?:trkpt|rtept)\b[^>]*?\blat\s*=\s*["']([-0-9.]+)["'][^>]*?\blon\s*=\s*["']([-0-9.]+)["']""")
        val pt2 = Regex("""<(?:trkpt|rtept)\b[^>]*?\blon\s*=\s*["']([-0-9.]+)["'][^>]*?\blat\s*=\s*["']([-0-9.]+)["']""")
        var line = pt.findAll(text).mapNotNull { m -> m.groupValues[1].toDoubleOrNull()?.let { la -> m.groupValues[2].toDoubleOrNull()?.let { LatLon(la, it) } } }.toList()
        if (line.size < 2) line = pt2.findAll(text).mapNotNull { m -> m.groupValues[2].toDoubleOrNull()?.let { la -> m.groupValues[1].toDoubleOrNull()?.let { LatLon(la, it) } } }.toList()
        if (line.size < 2) return null
        // Keep it light: at most about 1,500 points, evenly spaced.
        if (line.size > 1_500) { val step = line.size / 1_500.0; line = (0 until 1_500).map { line[(it * step).toInt()] } + line.last() }
        val name = Regex("""<name>\s*(?:<!\[CDATA\[)?(.*?)(?:]]>)?\s*</name>""", RegexOption.DOT_MATCHES_ALL).find(text)?.groupValues?.get(1)
            ?.trim()?.take(60)?.takeIf { it.isNotBlank() } ?: fallbackName
        return TrailChoice(name, line, Geo.length(line), rough = false)
    }
}
