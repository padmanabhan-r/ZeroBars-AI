package site.hammerlimbo.zerobars.core.sos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SosTest {
    private val f = SosFacts(49.381412, -122.942104, "16:07", "Mount Seymour Trail", "Brockton Point", "ankle", listOf("can't walk", "awake"), 2, 1)

    @Test fun templateKeepsCoordinatesToFiveDecimalsAndFits() {
        val t = SosText.template(f)
        assertTrue(t, t.length <= 160)
        assertTrue(t.startsWith("SOS"))
        assertTrue(t.contains("49.38141,-122.94210"))
        assertTrue(t.contains("16:07"))
        assertEquals("SOS Mount Seymour Trail, Brockton Point. 1 hurt: ankle, can't walk, awake. 2 of us. 49.38141,-122.94210 at 16:07", t)
    }

    @Test fun longPartsDropBeforeCoordinates() {
        val long = f.copy(trail = "A".repeat(80), place = "B".repeat(60), conditions = listOf("x".repeat(40)))
        val t = SosText.template(long)
        assertTrue(t.length <= 160)
        assertTrue(t.contains("49.38141,-122.94210 at 16:07"))
    }

    @Test fun modelDraftsMustKeepTheExactNumbers() {
        assertTrue(SosText.acceptable("SOS Brockton Point, Mount Seymour. Ankle injury, can't walk. 2 people. 49.38141,-122.94210 at 16:07", f))
        assertFalse(SosText.acceptable("SOS Brockton Point. Ankle injury. 49.3814,-122.9421 at 16:07", f))
        assertFalse(SosText.acceptable("SOS help is on the way. 49.38141,-122.94210 at 16:07", f))
        assertFalse(SosText.acceptable("SOS " + "x".repeat(170) + " 49.38141,-122.94210 at 16:07", f))
    }

    @Test fun noFixStillSaysSo() {
        val t = SosText.template(f.copy(lat = null, lon = null))
        assertTrue(t.contains("location unknown"))
    }
}
