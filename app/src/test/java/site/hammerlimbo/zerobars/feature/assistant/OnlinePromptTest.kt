package site.hammerlimbo.zerobars.feature.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The online prompt says it is online and lists the weather tool; the on-device prompt does neither (S25 test, 28 Nov). */
class OnlinePromptTest {
    @Test fun onlinePromptOffersLiveTools() {
        val cloud = AssistantPrompt.build(emptyList(), "Will it rain here tomorrow?", emptyList(), emptyList(), onDevice = false)
        assertTrue(cloud.contains(AssistantPrompt.ONLINE_NOW))
        assertTrue(cloud.contains("weather {}"))
        val device = AssistantPrompt.build(emptyList(), "Will it rain here tomorrow?", emptyList(), emptyList(), onDevice = true)
        assertFalse(device.contains(AssistantPrompt.ONLINE_NOW))
        assertFalse(device.contains("weather {}"))
    }

    /** Both paths are told today's date (28 Nov 2026: online, a 19 Nov 2026 release was called "in the future"). */
    @Test fun everyPromptSaysTodaysDate() {
        val now = java.time.ZonedDateTime.of(2026, 11, 28, 20, 46, 0, 0, java.time.ZoneId.of("Asia/Kolkata"))
        for (onDevice in listOf(true, false)) {
            val p = AssistantPrompt.build(emptyList(), "Is GTA 6 out yet?", emptyList(), emptyList(), onDevice = onDevice, now = now)
            assertTrue(p.contains("Today is Saturday 28 November 2026, 20:46 (Asia/Kolkata)"))
        }
    }
}
