package site.hammerlimbo.zerobars.feature.disaster

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import site.hammerlimbo.zerobars.feature.assistant.AssistantEngine
import site.hammerlimbo.zerobars.feature.assistant.ToolOutcome
import site.hammerlimbo.zerobars.feature.assistant.ToolUse
import java.io.File

/**
 * When a chat opens a safety guide, the answer in words can come from the guide itself: its steps for right now,
 * quoted word for word, with the local number. On the Galaxy S25 with no signal (30 Nov 2026), Gemini Nano opened the
 * right guide and then asked for it again instead of answering; the chat now answers from the guide in code.
 */
class GuideAnswerTest {
    private val guides = GuideLoader.parse(File("src/main/assets/disaster/guides.json").readText())
    private fun guide(id: String) = guides.guides.first { it.id == id }

    @Test fun quotesTheStepsForRightNowWordForWord() {
        val g = guide("wildfire")
        val a = GuideLoader.nowAnswer(g, "112")
        val during = g.phases.first { it.title == "Stay Safe During" }
        during.steps.take(3).forEach { assertTrue(it, a.contains(it)) }
        assertTrue(a.contains("call 112 here"))
        assertTrue(a.contains("local authorities"))
        // A warning phase comes before the "during" phase when the guide has one.
        val flood = guide("flood")
        assertTrue(GuideLoader.nowAnswer(flood, "112").contains(flood.phases.first { it.title.contains("warning") }.steps.first()))
    }

    @Test fun theUsNumberNeedsNoNote() {
        assertFalse(GuideLoader.nowAnswer(guide("wildfire"), "911").contains("call 911 here"))
    }

    @Test fun everyGuideHasAnAnswerForRightNow() {
        guides.guides.forEach { g -> assertTrue(g.id, GuideLoader.nowAnswer(g, "112").lines().count { it.startsWith("- ") } >= 1) }
    }

    @Test fun whenTheModelKeepsCallingToolsTheChatSaysWhatWasDone() {
        val guideOutcome = ToolOutcome("The app is showing the guide.", ToolUse("open_guide", "Safety guide: Wildfire"), said = "From the guide…")
        val timer = ToolOutcome("Timer set.", ToolUse("set_timer", "Timer: 8 min, boil eggs"))
        assertEquals("From the guide…", AssistantEngine.doneWords(listOf(guideOutcome)))
        assertEquals("Timer: 8 min, boil eggs", AssistantEngine.doneWords(listOf(timer)))
        assertEquals("From the guide…\nTimer: 8 min, boil eggs", AssistantEngine.doneWords(listOf(guideOutcome, timer, timer)))
        assertEquals("Try asking that another way.", AssistantEngine.doneWords(emptyList()))
    }
}
