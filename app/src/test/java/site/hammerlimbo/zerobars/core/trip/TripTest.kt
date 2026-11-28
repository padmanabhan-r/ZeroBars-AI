package site.hammerlimbo.zerobars.core.trip

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import site.hammerlimbo.zerobars.core.geo.Geo
import site.hammerlimbo.zerobars.core.geo.Sun
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35])
class TripTest {
    @Test fun sunsetOnMountSeymourMatchesTheForecastService() {
        // Open-Meteo gives 17:17 local (UTC-7, BC's year-round time from 1 Nov 2026) = 00:17Z on the 29th.
        val s = Sun.sunset(49.36751, -122.94921, LocalDate.of(2026, 11, 28))!!
        val expected = Instant.parse("2026-11-29T00:17:00Z")
        assertTrue("sunset was $s", Duration.between(expected, s).abs() <= Duration.ofMinutes(3))
    }

    @Test fun snapMeasuresAlongAndOffTheLine() {
        val line = listOf(LatLon(49.0, -123.0), LatLon(49.0, -122.99), LatLon(49.01, -122.99))
        val total = Geo.length(line)
        val end = Geo.snap(LatLon(49.01, -122.99), line)
        assertEquals(total, end.alongM, 1.0)
        val off = Geo.snap(LatLon(49.0009, -122.995), line) // about 100 m north of the first leg
        assertEquals(100.0, off.offM, 5.0)
    }

    @Test fun demoPackIsSeededAndOfflineReady() = runBlocking {
        val store = TripStore(ApplicationProvider.getApplicationContext())
        store.load()
        val t = store.get("mount-seymour") ?: error("not loaded: ${store.trips.value.map { it.pack.tripId }}")
        assertTrue(t.offlineReady)
        assertEquals("911", t.pack.emergency.localNumber)
        assertTrue(t.pack.compactBrief.length <= 1200)
        val routeKm = Geo.length(t.trail) / 1000
        assertEquals(4.0, routeKm, 0.1)
        // Brockton Point sits about 1.8 km along the route.
        val brockton = Geo.snap(LatLon(49.38138, -122.94211), t.trail)
        assertEquals(1.84, brockton.alongM / 1000, 0.05)
        assertTrue(t.hazardStretch.size > 1)
        // At the upper car park the app says you're on the trail, not off it (Paddy's phone test, 27 Nov).
        assertTrue(!TrailFacts.compute(t, LatLon(49.36751, -122.94921), null).offRoute)
        // 400 m west of Brockton Point is off the trail.
        assertTrue(TrailFacts.compute(t, LatLon(49.38100, -122.94800), null).offRoute)
        // On the trail, or a few km away in the car park: on the trip. From Chennai: not on it yet (28 Nov, 11R test).
        assertEquals(null, TrailFacts.awayM(t, LatLon(49.38138, -122.94211)))
        assertEquals(null, TrailFacts.awayM(t, LatLon(49.33, -122.95)))
        val fromChennai = TrailFacts.awayM(t, LatLon(12.93734, 80.25339)) ?: error("Chennai counted as on the trail")
        assertTrue(fromChennai > 12_000_000)
        assertTrue(TrailFacts.awayLine(t, fromChennai).startsWith("The person is not on the trail yet"))
    }
}
