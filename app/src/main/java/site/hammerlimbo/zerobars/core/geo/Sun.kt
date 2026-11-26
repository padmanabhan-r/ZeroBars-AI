package site.hammerlimbo.zerobars.core.geo

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * Sunset computed in code from the coordinates and the date (NOAA's solar equations), never by a model. Returns an
 * instant: format it with the trip's time zone, never with a fixed offset (BC stopped falling back on 1 Nov 2026).
 */
object Sun {
    fun sunset(lat: Double, lon: Double, date: LocalDate): Instant? = event(lat, lon, date, rising = false)
    fun sunrise(lat: Double, lon: Double, date: LocalDate): Instant? = event(lat, lon, date, rising = true)

    private fun event(lat: Double, lon: Double, date: LocalDate, rising: Boolean): Instant? {
        // Iterate twice: solve at noon, then at the first estimate, for the right declination and equation of time.
        var utcMinutes = 720.0 - 4 * lon
        repeat(2) {
            val jd = date.toEpochDay() + 2440587.5 + utcMinutes / 1440.0
            val t = (jd - 2451545.0) / 36525.0
            val l0 = norm(280.46646 + t * (36000.76983 + 0.0003032 * t))
            val m = 357.52911 + t * (35999.05029 - 0.0001537 * t)
            val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
            val c = sin(rad(m)) * (1.914602 - t * (0.004817 + 0.000014 * t)) + sin(rad(2 * m)) * (0.019993 - 0.000101 * t) + sin(rad(3 * m)) * 0.000289
            val lambda = l0 + c - 0.00569 - 0.00478 * sin(rad(125.04 - 1934.136 * t))
            val eps0 = 23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60) / 60
            val eps = eps0 + 0.00256 * cos(rad(125.04 - 1934.136 * t))
            val decl = asin(sin(rad(eps)) * sin(rad(lambda)))
            val y = tan(rad(eps / 2)).let { it * it }
            val eqTime = 4 * deg(
                y * sin(2 * rad(l0)) - 2 * e * sin(rad(m)) + 4 * e * y * sin(rad(m)) * cos(2 * rad(l0)) -
                    0.5 * y * y * sin(4 * rad(l0)) - 1.25 * e * e * sin(2 * rad(m)),
            )
            val cosH = (cos(rad(90.833)) / (cos(rad(lat)) * cos(decl))) - tan(rad(lat)) * tan(decl)
            if (cosH < -1 || cosH > 1) return null // polar day or night
            val h = deg(acos(cosH)) * if (rising) 1 else -1
            utcMinutes = 720 - 4 * (lon + h) - eqTime
        }
        val seconds = floor(utcMinutes * 60).toLong()
        return date.atStartOfDay().toInstant(ZoneOffset.UTC).plusSeconds(seconds)
    }

    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)
    private fun norm(d: Double) = ((d % 360) + 360) % 360
}
