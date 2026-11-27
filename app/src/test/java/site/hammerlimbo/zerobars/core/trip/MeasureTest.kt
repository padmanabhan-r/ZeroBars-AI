package site.hammerlimbo.zerobars.core.trip

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.hammerlimbo.zerobars.core.geo.Measure

class MeasureTest {
    @After fun reset() { Measure.imperial = false }

    @Test fun metricAndImperialReadTheSame() {
        Measure.imperial = false
        assertEquals("8.0 km", Measure.dist(8000.0))
        assertEquals("1,449 m", Measure.height(1449))
        assertEquals("300 m", Measure.near(300.0))
        assertEquals("21.0 °C", Measure.temp(21.0))
        Measure.imperial = true
        assertEquals("5.0 mi", Measure.dist(8046.72))
        assertEquals("4,754 ft", Measure.height(1449))
        assertEquals("984 ft", Measure.near(300.0))
        assertEquals("70 °F", Measure.temp(21.0))
        assertEquals("2 mph", Measure.speed(3.0))
    }

    @Test fun milesByDefaultOnlyWhereTheyAreUsed() {
        assertTrue(Measure.defaultImperial("US"))
        assertTrue(Measure.defaultImperial("gb"))
        assertTrue(!Measure.defaultImperial("IN"))
        assertTrue(!Measure.defaultImperial("CA"))
    }
}
