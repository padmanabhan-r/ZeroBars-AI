package site.hammerlimbo.zerobars.core.geo

import site.hammerlimbo.zerobars.core.trip.LatLon
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Distances on the trail, computed in code: never by the model. */
object Geo {
    fun metres(a: LatLon, b: LatLon): Double {
        val r = 6_371_000.0
        val p1 = Math.toRadians(a.lat); val p2 = Math.toRadians(b.lat)
        val dp = p2 - p1; val dl = Math.toRadians(b.lon - a.lon)
        val h = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return 2 * r * asin(sqrt(h))
    }

    fun length(line: List<LatLon>): Double = line.zipWithNext().sumOf { (a, b) -> metres(a, b) }

    /** Where a point sits on a line: how far along it (metres) and how far off it (metres). */
    data class Snap(val alongM: Double, val offM: Double, val at: LatLon)

    fun snap(p: LatLon, line: List<LatLon>): Snap {
        var best = Snap(0.0, Double.MAX_VALUE, line.first())
        var along = 0.0
        // Local flat projection is accurate to well under a metre over a few kilometres.
        val kx = 111_320.0 * cos(Math.toRadians(p.lat)); val ky = 110_574.0
        for ((a, b) in line.zipWithNext()) {
            val ax = (a.lon - p.lon) * kx; val ay = (a.lat - p.lat) * ky
            val bx = (b.lon - p.lon) * kx; val by = (b.lat - p.lat) * ky
            val dx = bx - ax; val dy = by - ay
            val len2 = dx * dx + dy * dy
            val t = if (len2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
            val cx = ax + t * dx; val cy = ay + t * dy
            val d = sqrt(cx * cx + cy * cy)
            val seg = metres(a, b) // true length, so 'along' agrees with length()
            if (d < best.offM) best = Snap(along + t * seg, d, LatLon(a.lat + t * (b.lat - a.lat), a.lon + t * (b.lon - a.lon)))
            along += seg
        }
        return best
    }
}
