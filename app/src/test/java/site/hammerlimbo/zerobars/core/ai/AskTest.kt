package site.hammerlimbo.zerobars.core.ai

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import site.hammerlimbo.zerobars.core.ai.prompts.AskPrompt
import site.hammerlimbo.zerobars.core.trip.LatLon
import site.hammerlimbo.zerobars.core.trip.TrailFacts
import site.hammerlimbo.zerobars.core.trip.TripStore
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AskTest {
    @Test fun worstCasePromptStaysUnderTheOnDeviceBudget() {
        val p = AskPrompt.build(
            brief = "b".repeat(5000), summary = "s".repeat(5000), position = "GPS fix ±8 m", now = "16:07",
            sunset = "17:17", extra = "e".repeat(700), question = "q".repeat(5000),
        )
        assertTrue("tokens ${AskPrompt.estimateTokens(p)}", AskPrompt.estimateTokens(p) < 2500)
        assertTrue(p.indexOf("\n\nTRIP BRIEF\n") < p.indexOf("\n\nCONTEXT\n"))
        assertTrue(p.indexOf("\n\nCONTEXT\n") < p.indexOf("\n\nQUESTION\n"))
    }

    @Test fun parsesShortKeysAndRejectsCutOffAnswers() {
        val (a, c, s) = AnswerCheck.parse("""{"a":"Turn back by 16:23.","c":"h","s":0}""")!!
        assertEquals("Turn back by 16:23.", a); assertEquals(Confidence.HIGH, c); assertFalse(s)
        assertNull(AnswerCheck.parse("""{"a":"Turn back by 16:2"""))
    }

    @Test fun numbersNotInThePromptMakeTheAnswerLow() {
        val prompt = "Sunset: 17:17. Back to the car park: 1.8 km."
        val raw = Triple("Turn back now: 1.8 km to go and sunset is at 17:17, about 50 kg of daylight.", Confidence.HIGH, false)
        val a = AnswerCheck.finish("Time to turn back?", prompt, raw, Served.ON_DEVICE, 900)
        assertEquals(listOf("50"), a.unchecked)
        assertEquals(Confidence.LOW, a.confidence)
        assertTrue(a.needsRecheck)
    }

    @Test fun safetyQuestionsAreAlwaysFlaggedAndPromisesDropped() {
        assertTrue(AnswerCheck.forcedSafety("Can I eat these berries?"))
        assertTrue(AnswerCheck.forcedSafety("She sprained her ankle"))
        assertFalse(AnswerCheck.forcedSafety("Water nearby?"))
        assertEquals("Stay warm.", AnswerCheck.stripFalsePromises("Help is on the way. Stay warm."))
    }

    @Test fun cloudAnswersAreNeverQueued() {
        val a = Answer("x", Confidence.LOW, true, Served.CLOUD, 1)
        assertFalse(a.needsRecheck)
    }

    @Test fun trailFactsAtBrocktonPoint() = runBlocking {
        val store = TripStore(ApplicationProvider.getApplicationContext()); store.load()
        val t = store.get("mount-seymour")!!
        val sunset = Instant.parse("2026-11-29T00:17:00Z")
        val f = TrailFacts.compute(t, LatLon(49.38141, -122.94210), sunset)
        assertEquals(1.84, f.backM / 1000, 0.05)
        assertEquals(2.17, f.aheadM / 1000, 0.05)
        assertFalse(f.offRoute)
        // 1.84 km at 3 km/h is 37 min, plus 15: turn back by 16:25 local (UTC-7).
        assertEquals("16:25", f.turnBackBy!!.atOffset(ZoneOffset.ofHours(-7)).toLocalTime().toString())
        assertTrue(f.contextLines(ZoneOffset.ofHours(-7), "Mount Seymour").contains("turn back by 16:25"))
    }
}
