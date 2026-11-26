package site.hammerlimbo.zerobars.core.trip

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File

/**
 * Trip packs live as plain files in app storage: `packs/<id>/pack.json`, `trail.geojson`, `pois.geojson` (and the
 * offline map data, topo.json: contours, water and nearby trails). The demo pack ships in the APK's assets and is copied in on first run, so it
 * works with no network.
 */
class TripStore(private val context: Context) {
    private val root = File(context.filesDir, "packs")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val _trips = MutableStateFlow<List<SavedTrip>>(emptyList())
    val trips: StateFlow<List<SavedTrip>> = _trips

    suspend fun load() = withContext(Dispatchers.IO) {
        seedFromAssets()
        _trips.value = root.listFiles().orEmpty().filter { it.isDirectory }.mapNotNull { read(it) }.sortedBy { it.pack.name }
    }

    fun get(id: String): SavedTrip? = _trips.value.firstOrNull { it.pack.tripId == id }

    /** Where planned packs are written. */
    val packsDir: File get() = root.apply { mkdirs() }

    /** Packs bundled in the APK are listed in assets/packs/index.txt (folder listing is unreliable across builds). */
    private fun seedFromAssets() {
        val am = context.assets
        val ids = try { am.open("packs/index.txt").bufferedReader().readLines().map { it.trim() }.filter { it.isNotEmpty() } } catch (_: Exception) { emptyList() }
        ids.forEach { id ->
            val dir = File(root, id)
            if (File(dir, "pack.json").exists()) return@forEach
            dir.mkdirs()
            PACK_FILES.forEach { name ->
                try {
                    am.open("packs/$id/$name").use { input -> File(dir, name).outputStream().use { input.copyTo(it) } }
                } catch (_: java.io.FileNotFoundException) { /* optional part, e.g. no map extract bundled */ }
            }
        }
    }

    companion object { val PACK_FILES = listOf("pack.json", "trail.geojson", "pois.geojson", "topo.json") }

    private fun read(dir: File): SavedTrip? = try {
        val pack = json.decodeFromString(TripPack.serializer(), File(dir, "pack.json").readText())
        val (trail, hazard) = parseTrail(File(dir, "trail.geojson"))
        SavedTrip(
            pack = pack,
            trail = trail,
            hazardStretch = hazard,
            pois = parsePois(File(dir, "pois.geojson")),
            hasMap = File(dir, "topo.json").exists(),
            bytesOnDisk = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() },
            dir = dir,
        )
    } catch (e: Exception) {
        android.util.Log.w("ZeroBarsTrips", "could not read ${dir.name}: ${e.message}")
        null
    }

    private fun parseTrail(f: File): Pair<List<LatLon>, List<LatLon>> {
        if (!f.exists()) return emptyList<LatLon>() to emptyList()
        var route = emptyList<LatLon>()
        var hazard = emptyList<LatLon>()
        json.parseToJsonElement(f.readText()).jsonObject["features"]?.jsonArray?.forEach { feat ->
            val o = feat.jsonObject
            val role = o["properties"]?.jsonObject?.get("role")?.jsonPrimitive?.contentOrNull
            val coords = o["geometry"]?.jsonObject?.get("coordinates")?.jsonArray?.map { it.toLatLon() }.orEmpty()
            when (role) { "hazard" -> hazard = coords; else -> if (route.isEmpty()) route = coords }
        }
        return route to hazard
    }

    private fun parsePois(f: File): List<Poi> {
        if (!f.exists()) return emptyList()
        return json.parseToJsonElement(f.readText()).jsonObject["features"]?.jsonArray?.mapNotNull { feat ->
            val o = feat.jsonObject
            val props = o["properties"]?.jsonObject ?: return@mapNotNull null
            val c = o["geometry"]?.jsonObject?.get("coordinates") ?: return@mapNotNull null
            Poi(
                name = props["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                kind = props["kind"]?.jsonPrimitive?.contentOrNull ?: "poi",
                at = c.toLatLon(),
                ele = props["ele"]?.jsonPrimitive?.contentOrNull,
            )
        }.orEmpty()
    }

    private fun kotlinx.serialization.json.JsonElement.toLatLon(): LatLon {
        val a = (this as JsonArray)
        return LatLon(lat = a[1].jsonPrimitive.double, lon = a[0].jsonPrimitive.double)
    }
}
