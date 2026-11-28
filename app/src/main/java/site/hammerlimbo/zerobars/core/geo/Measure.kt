package site.hammerlimbo.zerobars.core.geo

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Distances, heights and temperatures in the person's units: kilometres, metres and °C, or miles, feet and °F.
 * Set from Prefs at start and whenever it changes; screens read [LocalImperial] so they redraw on a change.
 */
object Measure {
    @Volatile var imperial: Boolean = false

    /** Miles where people use them for distances; everywhere else kilometres. */
    fun defaultImperial(countryIso: String?): Boolean = countryIso?.uppercase() in setOf("US", "LR", "MM", "GB")

    fun dist(m: Double): String {
        val v = if (imperial) m / 1609.344 else m / 1000
        val unit = if (imperial) "mi" else "km"
        // Whole numbers with separators from 100 up ("12,723 km"), one decimal below ("4.2 km").
        return if (v >= 100) String.format(Locale.UK, "%,d %s", v.roundToInt(), unit) else String.format(Locale.UK, "%.1f %s", v, unit)
    }

    /** For short distances: metres or feet below about a third of a mile / half a kilometre. */
    fun near(m: Double): String = when {
        imperial && m < 528 -> String.format(Locale.UK, "%,d ft", (m * 3.28084).roundToInt())
        !imperial && m < 500 -> String.format(Locale.UK, "%,d m", m.roundToInt())
        else -> dist(m)
    }

    fun height(m: Int): String = if (imperial) String.format(Locale.UK, "%,d ft", (m * 3.28084).roundToInt()) else String.format(Locale.UK, "%,d m", m)

    fun temp(c: Double): String = if (imperial) String.format(Locale.UK, "%.0f °F", c * 9 / 5 + 32) else String.format(Locale.UK, "%.1f °C", c)

    fun speed(kmh: Double): String = if (imperial) String.format(Locale.UK, "%.0f mph", kmh / 1.609344) else String.format(Locale.UK, "%.0f km/h", kmh)

    val distUnit: String get() = if (imperial) "mi" else "km"

    /** Map scale bar: a round length in metres and its label. */
    fun scaleSteps(): List<Pair<Double, String>> = if (imperial) listOf(
        30.48 to "100 ft", 152.4 to "500 ft", 304.8 to "1,000 ft", 402.336 to "¼ mi", 804.672 to "½ mi", 1609.344 to "1 mi", 3218.688 to "2 mi",
    ) else listOf(50.0 to "50 m", 100.0 to "100 m", 200.0 to "200 m", 500.0 to "500 m", 1000.0 to "1 km", 2000.0 to "2 km")
}

/** True when the person uses miles; read it in a composable so it redraws when the setting changes. */
val LocalImperial = staticCompositionLocalOf { false }
