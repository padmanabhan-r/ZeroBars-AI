package site.hammerlimbo.zerobars

import site.hammerlimbo.zerobars.feature.assistant.ChatMessage
import site.hammerlimbo.zerobars.feature.assistant.ToolUse

/** The camp-cooking chat used in screen renders. */
object DemoChat {
    suspend fun seed(c: AppContainer) {
        val store = c.assistant.store
        if (store.chat("camp") != null) return
        val now = System.currentTimeMillis()
        fun m(role: String, text: String, ago: Long, served: String = "", tools: List<ToolUse> = emptyList(), remembered: String = "") =
            ChatMessage(role = role, text = text, atMillis = now - ago, served = served, latencyMs = 1500, tools = tools, remembered = remembered)
        listOf(
            m("user", "How do I cook rice on a camp stove?", 240_000),
            m("assistant", "For 1 cup of rice:\n- Bring 2 cups of water to a boil in your pot.\n- Add the rice and a pinch of salt, stir once, then cover.\n" +
                "- Turn the stove to its lowest flame and simmer for about **15 minutes**.\n- Take it off the heat and leave it covered for 5 minutes.\n\n" +
                "A windscreen around the stove saves fuel.", 230_000, "ON_DEVICE"),
            m("user", "Set a timer for the rice", 120_000),
            m("assistant", "Done. A 15 minute timer is running for the rice.", 115_000, "ON_DEVICE", listOf(ToolUse("set_timer", "15 min timer · rice"))),
            m("user", "Remember that I'm vegetarian", 60_000, remembered = "I'm vegetarian"),
            m("assistant", "Got it. I'll keep that in mind for meal ideas.", 55_000, "ON_DEVICE"),
        ).forEach { store.append("camp", it) }
        store.remember("I'm vegetarian")
        store.remember("We're camping near Mount Seymour")
    }
}
