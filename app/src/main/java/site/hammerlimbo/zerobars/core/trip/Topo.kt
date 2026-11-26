package site.hammerlimbo.zerobars.core.trip

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** The offline map's data: contour lines from an elevation grid, lakes and nearby trails from OpenStreetMap. */
@Serializable
data class Topo(
    val bbox: List<Double>,
    val contourInterval: Int = 20,
    val contours: List<Contour> = emptyList(),
    val water: List<Water> = emptyList(),
    val trails: List<OtherTrail> = emptyList(),
    val attribution: String = "© OpenStreetMap contributors",
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        suspend fun load(trip: SavedTrip): Topo? = withContext(Dispatchers.IO) {
            val f = trip.dir?.let { File(it, "topo.json") } ?: return@withContext null
            runCatching { json.decodeFromString(serializer(), f.readText()) }.getOrNull()
        }
    }
}

@Serializable data class Contour(val ele: Int, val index: Boolean, val line: List<List<Double>>)
@Serializable data class Water(val name: String = "", val ring: List<List<Double>>)
@Serializable data class OtherTrail(val name: String = "", val rough: Boolean = false, val line: List<List<Double>>)
