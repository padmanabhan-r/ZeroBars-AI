package site.hammerlimbo.zerobars.core.trip

import kotlinx.serialization.Serializable

/** The bridge between the cloud and the phone: made online, used offline. */
@Serializable
data class TripPack(
    val tripId: String,
    val name: String,
    val region: String,
    val countryIso: String = "",
    val timeZone: String = "",
    /** UTC offset at the trip date, from the forecast service at planning time; preferred over local zone data. */
    val utcOffsetMinutes: Int? = null,
    val date: String = "",
    val distanceKm: Double,
    val elevationGainM: Int,
    val estHours: Double,
    val trailhead: Place,
    val summit: Place? = null,
    val weatherSummary: String = "",
    val weatherSavedAt: String = "",
    val hazards: List<Hazard> = emptyList(),
    val waterSources: List<Point> = emptyList(),
    val bailoutPoints: List<Point> = emptyList(),
    val emergency: Emergency,
    val gearChecklist: List<String> = emptyList(),
    val compactBrief: String,
)

@Serializable data class Place(val name: String = "", val lat: Double, val lon: Double, val elevationM: Int? = null)
@Serializable data class Hazard(val type: String, val note: String)
@Serializable data class Point(val name: String, val lat: Double, val lon: Double, val reliability: String? = null, val note: String? = null)
@Serializable data class Emergency(val localNumber: String, val nearestRangerOrHospital: String)

/** A pack on disk, with what is saved alongside it. */
data class SavedTrip(
    val pack: TripPack,
    val trail: List<LatLon>,
    val hazardStretch: List<LatLon>,
    val pois: List<Poi>,
    val hasMap: Boolean,
    val bytesOnDisk: Long,
    val dir: java.io.File? = null,
) {
    /** Offline ready only when every part is saved (the map tiles count once the map exists). */
    val offlineReady: Boolean get() = trail.size > 1 && pois.isNotEmpty() && hasMap && pack.compactBrief.isNotBlank()
}

@Serializable data class LatLon(val lat: Double, val lon: Double)
data class Poi(val name: String, val kind: String, val at: LatLon, val ele: String? = null)
