package site.hammerlimbo.zerobars.core.emergency

import android.content.Context
import android.telephony.TelephonyManager
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import site.hammerlimbo.zerobars.core.geo.Geo
import site.hammerlimbo.zerobars.core.geo.LocationSource
import site.hammerlimbo.zerobars.core.trip.LatLon
import site.hammerlimbo.zerobars.core.trip.SavedTrip

@Serializable
data class CountryNumbers(val name: String = "", val call: String, val police: String? = null, val fire: String? = null, val also112: Boolean = false)

@Serializable
private data class NumbersFile(val source: String = "", val countries: Map<String, CountryNumbers> = emptyMap())

/**
 * Emergency numbers from a table, never from a model: every country, from `assets/emergency/numbers.json` (sourced
 * and cross-checked), with a short built-in list as a fallback. 112 works on GSM phones in most countries and is the
 * last resort.
 */
object EmergencyNumbers {
    /** Only numbers that are certain, for a build without the table; anything else falls back to 112. */
    private val builtIn = mapOf("CA" to "911", "US" to "911", "MX" to "911", "GB" to "999", "AU" to "000", "NZ" to "111", "IN" to "112")
    @Volatile private var table: Map<String, CountryNumbers> = emptyMap()

    fun load(context: Context) {
        table = runCatching {
            Json { ignoreUnknownKeys = true }.decodeFromString<NumbersFile>(
                context.assets.open("emergency/numbers.json").bufferedReader().readText(),
            ).countries.mapKeys { it.key.uppercase() }
        }.getOrDefault(emptyMap())
    }

    fun forCountry(iso: String?): String {
        val k = iso?.uppercase()?.takeIf { it.length == 2 } ?: return "112"
        return table[k]?.call?.takeIf { it.isNotBlank() } ?: builtIn[k] ?: "112"
    }

    fun country(iso: String?): CountryNumbers? = iso?.uppercase()?.let { table[it] }
}

/** Where the number came from, in plain words, so the screen can say why it shows that number. */
data class LocalEmergency(val number: String, val countryIso: String, val countryName: String, val from: String)

/**
 * Works out which country the person is in now, so the number matches where they are, not where their SIM was
 * bought. In order: a GPS fix inside a saved trip's area (the trip knows its country); the network the phone is on
 * (when roaming, that is the visited country); the last network seen (signal lost); the SIM; the phone's region.
 */
class EmergencyLocator(
    private val context: Context,
    private val location: LocationSource,
    private val trip: () -> SavedTrip?,
) {
    private val sp = context.getSharedPreferences("zerobars", Context.MODE_PRIVATE)

    fun current(): LocalEmergency {
        val tm = context.getSystemService(TelephonyManager::class.java)
        val network = tm?.networkCountryIso?.uppercase()?.takeIf { it.length == 2 }
        if (network != null) sp.edit().putString("last_network_country", network).apply()

        val t = trip()
        val fix = location.recent(maxAgeMs = 60 * 60_000L)
        val tripCountry = t?.pack?.countryIso?.uppercase()?.takeIf { it.length == 2 }
        if (tripCountry != null && fix != null &&
            Geo.metres(fix.at, LatLon(t.pack.trailhead.lat, t.pack.trailhead.lon)) < TRIP_AREA_M
        ) return make(tripCountry, "your location, in the ${t.pack.name} area")

        if (network != null) return make(network, "the mobile network you're on")
        sp.getString("last_network_country", null)?.let { return make(it, "the last mobile network this phone saw") }
        tm?.simCountryIso?.uppercase()?.takeIf { it.length == 2 }?.let { return make(it, "your SIM card") }
        val region = context.resources.configuration.locales[0].country.uppercase()
        return make(region.ifBlank { "" }, "your phone's region setting")
    }

    private fun make(iso: String, from: String): LocalEmergency =
        LocalEmergency(EmergencyNumbers.forCountry(iso), iso, EmergencyNumbers.country(iso)?.name ?: iso, from)

    companion object { const val TRIP_AREA_M = 50_000.0 }
}
