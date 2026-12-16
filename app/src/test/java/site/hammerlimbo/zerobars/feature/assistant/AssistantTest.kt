package site.hammerlimbo.zerobars.feature.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.hammerlimbo.zerobars.core.ai.DeviceStatus
import site.hammerlimbo.zerobars.core.prefs.Prefs.ModelChoice

class AssistantTest {
    @Test fun autoUsesCloudWithSignalAndThePhoneWithout() {
        assertEquals(Route.Cloud, Routing.pick(ModelChoice.Auto, online = true, device = DeviceStatus.AVAILABLE, cloudLeft = true))
        assertEquals(Route.Device, Routing.pick(ModelChoice.Auto, online = false, device = DeviceStatus.AVAILABLE, cloudLeft = true))
        assertEquals(Route.Device, Routing.pick(ModelChoice.Auto, online = true, device = DeviceStatus.AVAILABLE, cloudLeft = false))
        assertTrue(Routing.pick(ModelChoice.Auto, online = false, device = DeviceStatus.UNAVAILABLE, cloudLeft = true) is Route.Unavailable)
    }

    @Test fun aManualChoiceIsKeptAndExplainedWhenItCantRun() {
        assertEquals(Route.Device, Routing.pick(ModelChoice.Device, online = true, device = DeviceStatus.AVAILABLE, cloudLeft = true))
        val r = Routing.pick(ModelChoice.Cloud, online = false, device = DeviceStatus.AVAILABLE, cloudLeft = true)
        assertEquals(Route.Unavailable(Routing.CLOUD_OFFLINE_SWITCH), r)
        assertTrue(Routing.pick(ModelChoice.Device, online = true, device = DeviceStatus.UNAVAILABLE, cloudLeft = true) is Route.Unavailable)
        assertNotNull(Routing.cloudBlocked(online = false, cloudLeft = true, device = DeviceStatus.AVAILABLE))
        assertNull(Routing.deviceBlocked(DeviceStatus.AVAILABLE))
    }

    @Test fun memoryCommandsAreFoundInCode() {
        assertEquals(MemoryRules.Command.Remember("I'm vegetarian"), MemoryRules.command("Remember that I'm vegetarian."))
        assertEquals(MemoryRules.Command.Remember("My name is Sam"), MemoryRules.command("hi, my name is Sam and I'm lost"))
        assertEquals(MemoryRules.Command.Forget("my diet"), MemoryRules.command("Forget about my diet"))
        assertNull(MemoryRules.command("I'm not sure what to cook"))
        assertNull(MemoryRules.command("do you remember the way back?"))
        assertTrue(MemoryRules.matchesForget("I'm vegetarian", "vegetarian"))
        assertTrue(MemoryRules.matchesForget("anything", "everything"))
        assertFalse(MemoryRules.matchesForget("My name is Sam", "vegetarian"))
    }

    @Test fun toolCallsParseAndUnknownToolsAreIgnored() {
        val c = ToolCalls.parse("""CALL set_timer {"minutes": 12, "label": "rice"}""")
        assertEquals(Tool.Timer, c?.tool)
        assertEquals(12.0, ToolCalls.num(c!!.args, "minutes")!!, 0.0)
        assertEquals(Tool.Time, ToolCalls.parse("CALL time")?.tool)
        assertNull(ToolCalls.parse("CALL launch_rockets {}"))
        assertNull(ToolCalls.parse("Bring the water to a boil, then CALL it done."))
        assertTrue(ToolCalls.mightBeCall("CA"))
        assertTrue(ToolCalls.mightBeCall("CALL tim"))
        assertFalse(ToolCalls.mightBeCall("Can you"))
        assertFalse(ToolCalls.mightBeCall("Rinse the rice"))
        // Gemini Nano on the S25 answered "Help me tell my family I'm safe" with the call but without CALL.
        assertEquals(Tool.StatusText, ToolCalls.parse("""status_text {"location": "Unknown", "message": "I am safe."}""")?.tool)
        assertEquals(Tool.StatusText, ToolCalls.parse("status_text")?.tool)
        assertEquals(Tool.Time, ToolCalls.parse("`time {}`")?.tool)
        assertNull(ToolCalls.parse("time to leave is 3 pm"))
        assertNull(ToolCalls.parse("sun is setting at 17:20, so head back by 16:30."))
        assertTrue(ToolCalls.mightBeCall("status_te"))
        assertTrue(ToolCalls.mightBeCall("status_text {\"loc"))
        assertFalse(ToolCalls.mightBeCall("sun is setting"))
        assertFalse(ToolCalls.mightBeCall("the rice"))
    }

    @Test fun calculatorAndUnitsAreExact() {
        assertEquals("187.5", Calc.format(Calc.eval("(3*250)/4")!!))
        assertEquals("8", Calc.format(Calc.eval("2^3")!!))
        assertEquals("15", Calc.format(Calc.eval("10% * 150")!!))
        assertNull(Calc.eval("2/0"))
        assertNull(Calc.eval("rm -rf"))
        assertEquals(176.67, Units.convert(350.0, "F", "C")!!, 0.01)
        assertEquals(6.21, Units.convert(10.0, "km", "miles")!!, 0.01)
        assertEquals(480.0, Units.convert(2.0, "cups", "ml")!!, 0.001)
        assertNull(Units.convert(1.0, "kg", "km"))
    }

    @Test fun theOnDevicePromptStaysSmallAndKeepsTheNewestTurns() {
        val history = (1..60).flatMap {
            listOf(ChatMessage(role = "user", text = "Question $it " + "x".repeat(150)), ChatMessage(role = "assistant", text = "Answer $it " + "y".repeat(300)))
        }
        val p = AssistantPrompt.build(history, "Latest question", listOf("I'm vegetarian"), emptyList(), onDevice = true)
        assertTrue(p.length <= AssistantPrompt.DEVICE_MAX_CHARS)
        assertTrue(AssistantPrompt.estimateTokens(p) < 2_500)
        assertTrue(p.contains("Answer 60"))
        assertTrue(p.contains("EARLIER IN THIS CHAT"))
        assertTrue(p.contains("I'm vegetarian"))
        assertTrue(p.trimEnd().endsWith("User: Latest question\nAssistant:"))
        assertFalse("online tools are never offered to the phone", p.contains("weather {}"))
    }

    @Test fun answersAreCleanedAndNeverPromiseHelp() {
        assertEquals("Boil the water first.", AssistantPrompt.clean("Assistant: Boil the water first.\nUser: thanks"))
        assertFalse(AssistantPrompt.clean("Stay put. Help is on the way.").contains("on the way"))
    }

    @Test fun hurtAndLiveWordsAreSpotted() {
        assertTrue(HurtWords.matches("I twisted my ankle and it's bleeding"))
        assertFalse(HurtWords.matches("How do I cook rice without burning it?"))
        assertTrue(LiveWords.matches("What's the latest news?"))
        assertFalse(LiveWords.matches("How do I pitch a tent?"))
    }

    @Test fun richTextSplitsBulletsAndParagraphs() {
        val b = RichText.blocks("Rinse the rice.\n\n- 1 cup rice\n- 2 cups water\n1. Boil\n2. Simmer")
        assertEquals(5, b.size)
        assertEquals(RichText.Block.Bullet("•", "1 cup rice"), b[1])
        assertEquals(RichText.Block.Bullet("2.", "Simmer"), b[4])
    }

    @Test fun codeBlocksKeepTheirLines() {
        val answer = "Here is a Rust program:\n\n```rust\nfn main() {\n    println!(\"hi\");\n}\n```\n\nIt prints hi."
        val b = RichText.blocks(AssistantPrompt.clean(answer))
        assertEquals(3, b.size)
        assertEquals(RichText.Block.Code("fn main() {\n    println!(\"hi\");\n}"), b[1])
        // A block still streaming in, its fence not closed yet, is already code.
        assertEquals(RichText.Block.Code("let x = 1;"), RichText.blocks("```\nlet x = 1;").single())
    }

    @Test fun lineBreaksSurviveThePromiseFilter() {
        assertEquals("Rinse the rice.\n- Boil it.\n- Cover it.", AnswerCheckAlias.strip("Rinse the rice.\n- Boil it.\n- Cover it."))
        assertEquals("Stay warm.\nDrink water.", AnswerCheckAlias.strip("Stay warm. Help is on the way.\nDrink water."))
        assertEquals("```\nhelp is coming\n```", AnswerCheckAlias.strip("```\nhelp is coming\n```"))
    }

    @Test fun chatTitlesAreShort() {
        assertEquals("How do I cook rice on a camp stove?", AssistantStore.titleFrom("How do I cook rice on a camp stove?"))
        assertTrue(AssistantStore.titleFrom("a ".repeat(60)).length <= 40)
    }

    @Test fun phoneTestFixes() {
        // Several items on one line, as the cloud model wrote the rice answer.
        val b = RichText.blocks("- Use one cup of rice. - Bring the water to a boil. - Cover and simmer.")
        assertEquals(3, b.size)
        // "Also remember…" is caught by code, not left to the model.
        assertEquals(MemoryRules.Command.Remember("I am a vegetarian"), MemoryRules.command("Also remember that I am a vegetarian"))
    }

    @Test fun everyToolBecomesAnSdkFunctionDeclaration() {
        // Built from each tool's own example call, so the SDK's function calling and the CALL line never drift apart.
        val decls = Tool.declarations(Tool.entries)
        assertEquals(Tool.entries.size, decls.size)
    }
}

private object AnswerCheckAlias { fun strip(s: String) = site.hammerlimbo.zerobars.core.ai.AnswerCheck.stripFalsePromises(s) }
