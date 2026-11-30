package site.hammerlimbo.zerobars.core.triage

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import site.hammerlimbo.zerobars.core.design.Urgency

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TriageTreeTest {
    private val tree = TriageTreeLoader.load(ApplicationProvider.getApplicationContext())

    /** Every complete walk from every situation's start. */
    private fun allPaths(): List<TriagePath> {
        val done = mutableListOf<TriagePath>()
        fun walk(p: TriagePath) {
            val n = p.current(tree)
            if (n.kind == "outcome") { done += p; return }
            assertTrue("question ${n.id} has no options", n.options.isNotEmpty())
            n.options.forEach { o ->
                assertFalse("cycle at ${o.next}", o.next in p.visited)
                walk(p.choose(tree, o))
            }
        }
        tree.situations.forEach { walk(TriagePath.start(tree, it)) }
        return done
    }

    @Test fun everyPathEndsAtAnOutcomeWithinSixQuestions() {
        val paths = allPaths()
        assertTrue(paths.size > 30)
        paths.forEach { p -> assertTrue("${p.visited} too long", p.visited.size - 1 <= 6) }
    }

    @Test fun urgencyNeverDropsAlongAPath() {
        allPaths().forEach { p ->
            var last = Urgency.Low
            p.visited.forEach { id ->
                val u = p.visited.take(p.visited.indexOf(id) + 1).map { tree.node(it).level }.maxBy { it.steps }
                assertTrue(u.steps >= last.steps); last = u
            }
            assertEquals(p.visited.map { tree.node(it).level }.maxBy { it.steps }, p.urgency)
        }
    }

    @Test fun everyOutcomeSaysWhatToDoAndWhenToGetHelp() {
        tree.nodes.filter { it.kind == "outcome" }.forEach { n ->
            assertTrue("${n.id} doNow", n.doNow.isNotEmpty())
            assertTrue("${n.id} getHelpIf", n.getHelpIf.isNotEmpty())
            if (n.level == Urgency.High) assertTrue("${n.id} is High but does not say call now", n.callNow)
            assertTrue("${n.id} sos words", n.sosCondition.isNotBlank())
        }
    }

    @Test fun notSureNeverLeadsSomewhereSaferThanNo() {
        fun worst(id: String): Int {
            val n = tree.node(id)
            return if (n.kind == "outcome") n.level.steps else maxOf(n.level.steps, n.options.maxOf { worst(it.next) })
        }
        tree.nodes.filter { it.kind == "question" }.forEach { n ->
            val notSure = n.options.firstOrNull { it.label == "Not sure" } ?: return@forEach
            val no = n.options.firstOrNull { it.label.startsWith("No") } ?: return@forEach
            assertTrue("${n.id}: Not sure is safer than No", worst(notSure.next) >= worst(no.next))
        }
    }

    @Test fun everyPathFirstChecksAwakeAndBreathing() {
        tree.situations.filter { it.id != "unresponsive" }.forEach { s ->
            val first = tree.node(s.start)
            assertTrue(first.question.contains("breathing"))
            assertTrue(first.options.any { it.next == "unresponsive-q1" })
        }
    }

    @Test fun theFourDemoCasesFinishOnTheRightPath() {
        fun run(words: String, vararg picks: String): Node {
            val s = KeywordMatcher.match(tree, words)!!
            var p = TriagePath.start(tree, s)
            picks.forEach { label -> p = p.choose(tree, p.current(tree).options.first { it.label.startsWith(label) }) }
            return p.current(tree)
        }
        // Sprained ankle: awake, no bone through skin, not deformed, not a lot of pain.
        assertEquals("sprain-out-care", run("she twisted her ankle on a rock", "Yes", "No", "No", "No").id)
        // Heat exhaustion: awake, not confused, still sweating, not vomiting.
        assertEquals("heat-out-exhaustion", run("he feels too hot and dizzy", "Yes", "No", "No", "No").id)
        // A fall with a head knock and a brief blackout.
        val head = run("he fell and hit his head", "Yes", "Yes")
        assertEquals("head-injury-out-ems", head.id); assertTrue(head.callNow)
        // Snake bite on the leg: always emergency services.
        val snake = run("bitten by a snake on the ankle", "Yes", "Yes")
        assertEquals("snakebite-out-leg", snake.id); assertEquals(Urgency.High, snake.level)
    }

    @Test fun keywordMatcherAndRestatement() {
        assertEquals("hypothermia", KeywordMatcher.match(tree, "we're soaked and he's shivering")?.id)
        assertEquals("unresponsive", KeywordMatcher.match(tree, "she won't wake up")?.id)
        assertEquals("twisted ankle", TriageRouter.cleanRestatement("twisted ankle", "x"))
        assertEquals("my words", TriageRouter.cleanRestatement("You should apply ice now", "my words"))
    }

    /**
     * The keyword fallback (phones with no on-device model) sent three test-set openings to the wrong first question on
     * the Galaxy S25 run of 28 Nov 2026; they are fixed here, with new phrasings of the same collisions.
     */
    @Test fun keywordFallbackAvoidsWordCollisions() {
        fun id(w: String) = KeywordMatcher.match(tree, w)?.id
        // The three misses: "headache" is not a head injury, a nosebleed after a fall is, and a creek fall is cold.
        assertEquals("heat", id("too much sun, she feels sick and has a headache"))
        assertEquals("head-injury", id("tripped, face first into the ground, nose bleeding and dazed"))
        assertEquals("hypothermia", id("fell in the creek, it's getting dark and we're so cold"))
        // New phrasings, not in the test set.
        assertEquals("heat", id("he has a bad headache after hours in the sun"))
        assertEquals("hypothermia", id("slipped into the river and can't stop shaking, so cold"))
        assertEquals("head-injury", id("she fell and hit her face on a rock, now confused"))
        // Short keywords match whole words only: "warm" is not "arm", "photo" is not "hot".
        assertEquals(null, id("we are warm and took a photo"))
        // Prefixes still match: "dehydrated" finds "dehydrat".
        assertEquals("heat", id("I think he's dehydrated"))
    }

    /**
     * The keyword fallback on held-out set 2 (OnePlus 11R, 29 Nov 2026) opened a sprain guide for a spurting gash beside
     * a twisted ankle and for a bite with two holes, and found nothing for a forehead knock or for heat without the word
     * "hot". Fixed here with new phrasings of the same patterns, not the test-set sentences.
     */
    @Test fun keywordFallbackOpensTheMostUrgentGuide() {
        fun id(w: String) = KeywordMatcher.match(tree, w)?.id
        // Heavy bleeding opens the bleeding guide whatever else happened (its first question still checks breathing).
        assertEquals("severe-bleeding", id("twisted his ankle and fell, now there's blood spurting from his knee"))
        assertEquals("severe-bleeding", id("rolled my ankle and cut my leg, the bleeding won't stop"))
        // A tie goes to the more urgent guide: a cut on an arm is bleeding first.
        assertEquals("severe-bleeding", id("a cut on her arm"))
        // A bite that leaves two holes is a snake bite, even when nobody saw the snake.
        assertEquals("snakebite", id("something bit his ankle in the long grass, two holes and it really hurts"))
        assertEquals("head-injury", id("smacked my forehead on a branch and feel woozy"))
        assertEquals("heat", id("he's flushed and not sweating any more after the long climb"))
        // Rain is not blood.
        assertEquals("hypothermia", id("it's pouring with rain, we're soaked and she's shivering"))
    }

    /**
     * Chest pain, burns, seizures, strokes, choking, allergic reactions, shocks and poisoning go straight to the
     * emergency call; the person can still pick a guide after. Held-out set 2 opened the sprain guide for a scald and
     * for chest pain down the left arm, because both mentioned an arm.
     */
    @Test fun keywordFallbackSendsOtherEmergenciesStraightToTheCall() {
        fun call(w: String) = KeywordMatcher.callNow(tree, w)
        assertTrue(call("crushing chest pain, he's sweaty and pale"))
        assertTrue(call("burned her hand on the camp stove"))
        assertTrue(call("he's having a seizure"))
        assertTrue(call("her lips are swelling after a bee sting, she's allergic"))
        assertTrue(call("he's choking on food"))
        assertTrue(call("got an electric shock from the pump"))
        assertTrue(call("she can’t breathe properly"))
        assertTrue(call("I think she's having a stroke, her face is drooping"))
        assertEquals(null, KeywordMatcher.match(tree, "scalded his arm with boiling water"))
        // These keep their own guides: heat stroke and sunburn are heat, "not breathing" is the unresponsive guide.
        assertFalse(call("I think it's heat stroke"))
        assertFalse(call("bad sunburn on her shoulders"))
        assertFalse(call("my brother is burning up after a day in the sun"))
        assertFalse(call("collapsed clutching his chest, not breathing"))
        assertEquals("unresponsive", KeywordMatcher.match(tree, "collapsed clutching his chest, not breathing")?.id)
        assertEquals("heat", KeywordMatcher.match(tree, "I think it's heat stroke")?.id)
    }

    @Test fun sourceIsNamed() {
        assertTrue(tree.source.short.startsWith("IFRC International First Aid"))
    }
}
