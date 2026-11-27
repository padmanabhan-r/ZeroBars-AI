package site.hammerlimbo.zerobars.feature.field

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import site.hammerlimbo.zerobars.core.geo.Measure
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Field work's sea pack, saved before leaving harbour: three days of waves and wind for where the person is, from
 * Open-Meteo (marine and forecast APIs, no key). Every number comes from the forecast and every flag (gale, rough sea)
 * is worked out here in code, never by a model. The phone's model reads the text offline, at sea.
 * The position is sent rounded to 2 decimals (about 1 km).
 */
object SeaPack {
    /** Gusts from Beaufort force 8 (gale) and force 10 (storm), in km/h; wave heights for "rough" and "very rough". */
    const val GALE_KMH = 62.0
    const val STORM_KMH = 89.0
    const val ROUGH_M = 2.5
    const val VERY_ROUGH_M = 4.0

    data class Day(val date: LocalDate, val waveMax: Double?, val waveFrom: Double?, val wavePeriod: Double?, val windMax: Double?, val gustMax: Double?, val windFrom: Double?)

    class NoSea(message: String) : Exception(message)

    suspend fun fetch(lat: Double, lon: Double): List<Day> = withContext(Dispatchers.IO) {
        val at = "latitude=%.2f&longitude=%.2f&timezone=auto&forecast_days=3".format(Locale.UK, lat, lon)
        val sea = Json.parseToJsonElement(get("https://marine-api.open-meteo.com/v1/marine?$at&daily=wave_height_max,wave_direction_dominant,wave_period_max")).jsonObject
        val air = Json.parseToJsonElement(get("https://api.open-meteo.com/v1/forecast?$at&wind_speed_unit=kmh&daily=wind_speed_10m_max,wind_gusts_10m_max,wind_direction_10m_dominant")).jsonObject
        parse(sea, air)
    }

    fun parse(sea: JsonObject, air: JsonObject): List<Day> {
        val s = sea["daily"]?.jsonObject ?: throw NoSea("No sea forecast for this spot.")
        val a = air["daily"]?.jsonObject
        fun d(o: JsonObject?, k: String, i: Int) = o?.get(k)?.jsonArray?.getOrNull(i)?.jsonPrimitive?.doubleOrNull
        val dates = s["time"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull?.let(LocalDate::parse) }.orEmpty()
        val days = dates.mapIndexed { i, date ->
            Day(date, d(s, "wave_height_max", i), d(s, "wave_direction_dominant", i), d(s, "wave_period_max", i),
                d(a, "wind_speed_10m_max", i), d(a, "wind_gusts_10m_max", i), d(a, "wind_direction_10m_dominant", i))
        }
        if (days.isEmpty() || days.all { it.waveMax == null }) throw NoSea("No sea forecast here: this spot looks like land. Save it at the harbour or on the coast.")
        return days
    }

    /** The flags for one day, strongest first. Empty when the forecast shows nothing to watch. */
    fun flags(day: Day): List<String> = buildList {
        val g = day.gustMax ?: 0.0
        val w = day.waveMax ?: 0.0
        when {
            g >= STORM_KMH -> add("storm-force gusts")
            g >= GALE_KMH -> add("gale-force gusts")
        }
        when {
            w >= VERY_ROUGH_M -> add("very rough sea")
            w >= ROUGH_M -> add("rough sea")
        }
    }

    /** The pack text: one line per day, then the flags. Plain words, units as the phone is set. */
    fun text(days: List<Day>, savedAt: String): String = buildString {
        val fmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
        append("Saved $savedAt from Open-Meteo, for where you were then.\n")
        days.forEach { d ->
            append(d.date.format(fmt)).append(": ")
            append("waves up to ").append(d.waveMax?.let(::wave) ?: "?")
            d.waveFrom?.let { append(" from ").append(compass(it)) }
            d.wavePeriod?.let { append(", every ").append(it.roundToInt()).append(" s") }
            append("; wind up to ").append(d.windMax?.let { Measure.speed(it) } ?: "?")
            d.windFrom?.let { append(" from ").append(compass(it)) }
            d.gustMax?.let { append(", gusts ").append(Measure.speed(it)) }
            append(".\n")
        }
        val flagged = days.mapNotNull { d -> flags(d).takeIf { it.isNotEmpty() }?.let { d.date.format(fmt) + ": " + it.joinToString(" and ") } }
        if (flagged.isEmpty()) append("Watch: nothing flagged in these 3 days.")
        else append("Watch: ").append(flagged.joinToString("; ")).append(".")
        append(" Worked out from the forecast, not an official warning: follow your coastguard's warnings.")
    }

    fun wave(m: Double): String = if (Measure.imperial) "${(m * 3.28084).roundToInt()} ft" else "%.1f m".format(Locale.UK, m)

    fun compass(deg: Double): String = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[(((deg % 360) + 360) % 360 / 45.0).roundToInt() % 8]

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "ZeroBarsAI/1.0 (Android)")
        return try {
            if (c.responseCode !in 200..299) throw NoSea("The forecast service didn't answer (${c.responseCode}). Try again in a minute.")
            c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }
}
