package site.hammerlimbo.zerobars.core.trip

import site.hammerlimbo.zerobars.core.geo.Geo
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Everything the app says about where you are on the trail, computed in code from the pack and a GPS fix. The model
 * only words these facts; it never computes them.
 */
data class TrailFacts(
    val walkedM: Double,
    val backM: Double,
    val aheadM: Double,
    val offRouteM: Double,
    val nearestWater: Pair<Point, Double>?,
    val nearestBailout: Pair<Point, Double>?,
    val turnBackBy: Instant?,
) {
    val offRoute: Boolean get() = offRouteM > OFF_ROUTE_M

    companion object {
        const val OFF_ROUTE_M = 50.0
        const val NEAR_START_M = 150.0
        /** A walking pace for the way back, with a safety margin before sunset. Stated as an estimate. */
        const val PACE_KMH = 3.0
        const val MARGIN_MIN = 15L
        /** Further than this from the trailhead, the person is not on the trip yet (planning from home, say). */
        const val AWAY_M = 20_000.0

        /** How far the person is from the trailhead when they are not on the trip yet; null when on or near it. */
        fun awayM(trip: SavedTrip, at: LatLon): Double? =
            Geo.metres(at, LatLon(trip.pack.trailhead.lat, trip.pack.trailhead.lon)).takeIf { it > AWAY_M }

        /** "Not on the trip yet" line for prompts, so a model never treats the drive there as trail to walk. */
        fun awayLine(trip: SavedTrip, awayM: Double): String =
            "The person is not on the trail yet: ${site.hammerlimbo.zerobars.core.geo.Measure.dist(awayM)} from the trailhead of ${trip.pack.name}, " +
                "so there is no walked distance or turn-back time yet; answer for when they start the walk."

        fun compute(trip: SavedTrip, at: LatLon, sunset: Instant?): TrailFacts {
            val snap = Geo.snap(at, trip.trail)
            val total = Geo.length(trip.trail)
            val back = snap.alongM + snap.offM
            val water = trip.pack.waterSources.map { it to Geo.metres(at, LatLon(it.lat, it.lon)) }.minByOrNull { it.second }
            val bail = trip.pack.bailoutPoints.map { it to Geo.metres(at, LatLon(it.lat, it.lon)) }.minByOrNull { it.second }
            val backMinutes = (back / 1000 / PACE_KMH * 60).roundToInt().toLong()
            return TrailFacts(
                walkedM = snap.alongM,
                backM = back,
                aheadM = (total - snap.alongM).coerceAtLeast(0.0),
                // At the car park or the very start, the mapped line can begin 50+ m away: that is not "off the trail".
                offRouteM = if (Geo.metres(at, LatLon(trip.pack.trailhead.lat, trip.pack.trailhead.lon)) < NEAR_START_M ||
                    (trip.trail.isNotEmpty() && Geo.metres(at, trip.trail.first()) < NEAR_START_M)) 0.0 else snap.offM,
                nearestWater = water,
                nearestBailout = bail,
                turnBackBy = sunset?.minusSeconds((backMinutes + MARGIN_MIN) * 60),
            )
        }
    }

    /** The CONTEXT lines for the Ask prompt. */
    fun contextLines(zone: ZoneId, summitName: String?): String {
        val t = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)
        return buildString {
            append("Back to the car park: ").append(km(backM)).append(". ")
            append("Ahead to ").append(summitName ?: "the end").append(": ").append(km(aheadM)).append(". ")
            append(if (offRoute) "Off the trail by ${offRouteM.roundToInt()} m. " else "On the trail. ")
            nearestWater?.let { (p, d) -> append("Nearest water: ").append(p.name).append(", ").append(km(d)).append(" away (standing water, treat it). ") }
            nearestBailout?.let { (p, d) -> append("Nearest bail-out point: ").append(p.name).append(", ").append(km(d)).append(". ") }
            turnBackBy?.let { append("To reach the car park before sunset, turn back by ").append(t.format(it.atZone(zone))).append(" (estimate at ${site.hammerlimbo.zerobars.core.geo.Measure.speed(3.0)} with a 15 minute margin).") }
        }
    }

}

fun km(m: Double): String = site.hammerlimbo.zerobars.core.geo.Measure.dist(m)
