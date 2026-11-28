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

    @Test fun sourceIsNamed() {
        assertTrue(tree.source.short.startsWith("IFRC International First Aid"))
    }
}
