package site.hammerlimbo.zerobars.core.plan

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import site.hammerlimbo.zerobars.ZeroBarsApp
import site.hammerlimbo.zerobars.core.trip.LatLon
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = ZeroBarsApp::class)
class PlannerTest {
    @Test fun contoursOfAConeAreClosedRings() {
        val n = 21
        val g = Array(n) { i -> DoubleArray(n) { j -> 1000.0 - Math.hypot(i - 10.0, j - 10.0) * 20 } }
        val lines = Contours.lines(g, 50)
        assertTrue(lines.isNotEmpty())
        lines.forEach { (_, l) -> assertTrue(l.size >= 4) }
        assertTrue(lines.map { it.first }.toSet().containsAll(listOf(850, 900, 950)))
    }

    @Test fun chainJoinsPiecesInEitherDirection() {
        val p = Planner(ApplicationProvider.getApplicationContext<ZeroBarsApp>().container.ai, File("build/tmp"))
        val a = listOf(LatLon(49.0, -123.0), LatLon(49.001, -123.0))
        val b = listOf(LatLon(49.002, -123.0), LatLon(49.001, -123.0)) // reversed piece
        val line = p.chain(listOf(a, b))
        assertEquals(4, line.size)
        assertEquals(49.002, line.maxOf { it.lat }, 1e-9)
    }

    @Test fun inventedNamesAreCaught() {
        val known = setOf("Mount Seymour Trail", "Brockton Point", "Pump Peak")
        assertEquals(listOf("Grouse"), Planner.unknownNames("Walk past Brockton Point. Then head to Grouse lookout.", known))
        assertTrue(Planner.unknownNames("Turn back at Pump Peak if late.", known).isEmpty())
    }

    /** Live: plans Mount Seymour Trail end to end from OSM and Open-Meteo, with no model. LIVE_PLAN=1 only. */
    @Test fun liveEndToEnd() = runBlocking {
        assumeTrue(System.getenv("LIVE_PLAN") == "1")
        val c = ApplicationProvider.getApplicationContext<ZeroBarsApp>().container
        val dir = File("build/live-plan").apply { deleteRecursively(); mkdirs() }
        val p = Planner(c.ai, dir)
        val area = p.search("Mount Seymour Provincial Park").first()
        val data = p.loadArea(area)
        println("area ${area.name} ${area.countryIso}; trails ${data.trails.take(6).map { it.name to it.lengthM.toInt() }}")
        val trail = data.trails.first { it.name == "Mount Seymour Trail" }
        val id = p.build(data, trail, LocalDate.of(2026, 11, 28)) { s, f -> if (f == 1f) println("done $s") }
        val packDir = File(dir, id)
        println(File(packDir, "pack.json").readText().take(1500))
        listOf("pack.json", "trail.geojson", "pois.geojson", "topo.json").forEach { assertTrue(it, File(packDir, it).length() > 100) }
    }
}
