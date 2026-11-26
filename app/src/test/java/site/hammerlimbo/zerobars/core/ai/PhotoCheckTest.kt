package site.hammerlimbo.zerobars.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoCheckTest {
    @Test fun plantAnswersAlwaysWarnAndAreNeverHighConfidence() {
        val r = PhotoCheck.parse("""{"k":"plant","a":"Looks like salal; the berries are edible.","c":"h"}""", Served.ON_DEVICE, 900)!!
        assertTrue(r.answer.text.endsWith(PhotoCheck.PLANT_LINE))
        assertEquals(Confidence.MEDIUM, r.answer.confidence)
        assertTrue(r.answer.safetyFlag)
        assertTrue(r.answer.needsRecheck) // a plant photo answered on the phone is always re-checked online
    }

    @Test fun woundsAreFlaggedSoTheyRouteToTriage() {
        val r = PhotoCheck.parse("""{"k":"wound","a":"A red swollen bite mark.","c":"m"}""", Served.ON_DEVICE, 900)!!
        assertEquals("wound", r.kind)
        assertTrue(r.answer.safetyFlag)
    }

    @Test fun terrainIsNotASafetyAnswer() {
        val r = PhotoCheck.parse("""{"k":"terrain","a":"A boulder field; the trail continues to the right.","c":"m"}""", Served.ON_DEVICE, 900)!!
        assertEquals(false, r.answer.safetyFlag)
    }
}
