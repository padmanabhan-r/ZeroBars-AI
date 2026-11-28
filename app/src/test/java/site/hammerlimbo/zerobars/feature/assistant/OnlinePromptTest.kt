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
}
