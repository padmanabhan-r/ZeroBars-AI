package site.hammerlimbo.zerobars.feature.field

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeaPackTest {
    private val sea = Json.parseToJsonElement("""{"daily":{"time":["2026-11-28","2026-11-29","2026-11-30"],
        "wave_height_max":[1.2,2.8,4.3],"wave_direction_dominant":[270,225,200],"wave_period_max":[7.4,9.0,11.2]}}""").jsonObject
    private val air = Json.parseToJsonElement("""{"daily":{"time":["2026-11-28","2026-11-29","2026-11-30"],
        "wind_speed_10m_max":[18.0,40.0,70.0],"wind_gusts_10m_max":[30.0,65.0,95.0],"wind_direction_10m_dominant":[260,230,210]}}""").jsonObject

    @Test fun flagsComeFromTheNumbers() {
        val days = SeaPack.parse(sea, air)
        assertEquals(emptyList<String>(), SeaPack.flags(days[0]))
        assertEquals(listOf("gale-force gusts", "rough sea"), SeaPack.flags(days[1]))
        assertEquals(listOf("storm-force gusts", "very rough sea"), SeaPack.flags(days[2]))
    }

    @Test fun textQuotesTheForecastAndPointsToOfficialWarnings() {
        val t = SeaPack.text(SeaPack.parse(sea, air), "27 Nov 18:00")
        assertTrue(t, "waves up to 1.2 m from W, every 7 s" in t)
        assertTrue(t, "Watch: Sun 29 Nov: gale-force gusts and rough sea; Mon 30 Nov: storm-force gusts and very rough sea." in t)
        assertTrue(t, "not an official warning" in t)
        assertTrue(t.length < 900)
    }

    @Test(expected = SeaPack.NoSea::class) fun landHasNoSeaForecast() {
        val land = Json.parseToJsonElement("""{"daily":{"time":["2026-11-28"],"wave_height_max":[null]}}""").jsonObject
        SeaPack.parse(land, air)
    }

    @Test fun compassPoints() {
        assertEquals("N", SeaPack.compass(350.0)); assertEquals("SW", SeaPack.compass(225.0)); assertEquals("W", SeaPack.compass(270.0))
    }
}
