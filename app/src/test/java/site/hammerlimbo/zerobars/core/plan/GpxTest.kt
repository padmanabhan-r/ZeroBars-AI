package site.hammerlimbo.zerobars.core.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GpxTest {
    @Test fun readsTracksRoutesAndNames() {
        val track = """<?xml version="1.0"?><gpx><trk><name><![CDATA[Morning hike]]></name><trkseg>
            <trkpt lat="49.36751" lon="-122.94921"><ele>1025</ele></trkpt>
            <trkpt lat="49.37000" lon="-122.94800"/><trkpt lat="49.38138" lon="-122.94211"/></trkseg></trk></gpx>"""
        val t = Gpx.parse(track, "My trail")!!
        assertEquals("Morning hike", t.name)
        assertEquals(3, t.line.size)
        assertEquals(1.7, t.lengthM / 1000, 0.3)

        // Attributes the other way round, a route instead of a track, and no name.
        val route = """<gpx><rte><rtept lon="-0.1276" lat="51.5072"/><rtept lon="-0.1200" lat="51.5100"/></rte></gpx>"""
        val r = Gpx.parse(route, "My trail")!!
        assertEquals("My trail", r.name)
        assertEquals(51.5072, r.line.first().lat, 1e-6)

        assertNull(Gpx.parse("<gpx><wpt lat=\"1\" lon=\"2\"/></gpx>", "x"))
    }
}
