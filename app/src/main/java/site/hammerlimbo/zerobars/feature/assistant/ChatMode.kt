package site.hammerlimbo.zerobars.feature.assistant

import site.hammerlimbo.zerobars.R

private val BASE = setOf(
    Tool.Calculate, Tool.Convert, Tool.Time, Tool.Sun, Tool.Location, Tool.Battery, Tool.Timer, Tool.Flashlight,
    Tool.Remember, Tool.Triage, Tool.Sos, Tool.Weather, Tool.Wiki, Tool.Search,
)

/**
 * The chat-based modes. Each is the same assistant engine with its own instructions, starters and tools; Trail mode
 * is separate (its own screens), but its tools (Triage, SOS, the trip) are reachable from every chat.
 */
enum class ChatMode(
    val key: String,
    val title: String,
    val icon: Int,
    val iconOn: Int,
    val headline: String,
    val intro: String,
    val starters: List<String>,
    val instructions: String,
    val tools: Set<Tool>,
) {
    Assistant(
        "assistant", "Assistant", R.drawable.ic_chat, R.drawable.ic_chat_fill,
        "Ask anything, even at zero bars.",
        "A chat assistant that remembers what you tell it, does the sums, sets timers and knows your trail. With signal it answers online; with none, on this phone.",
        listOf("How do I cook rice on a camp stove?", "Set a 12 minute timer for the rice", "When is sunset here?", "Convert 350 °F to °C"),
        "",
        BASE + Tool.Trip,
    ),
    Flight(
        "flight", "Flight", R.drawable.ic_flight, R.drawable.ic_flight_fill,
        "Your assistant at 35,000 feet.",
        "Plan, write and work things out mid-air on this phone. Anything that needs the internet waits in the landing queue and is ready the moment you're back online.",
        listOf("What time will it be in London when I land at 7 pm here?", "Draft an email to my team saying I land at 9 and will join late", "Help me beat jet lag on a 10 hour flight east", "Teach me 10 useful phrases in Japanese"),
        "The user is on a flight, usually with no internet. Help with travel and work. For anything that needs the internet (sending an email or message, a web search, a booking), draft it and save it with queue_task so it is ready after landing. Use zone_time for times in other places.",
        BASE - Tool.Sun + Tool.ZoneTime + Tool.QueueTask,
    ),
    Disaster(
        "disaster", "Disaster", R.drawable.ic_flood, R.drawable.ic_flood_fill,
        "When the network is down.",
        "Official Ready.gov guidance on this phone, an \"I'm safe\" text with your location, and an assistant that works when the towers don't.",
        listOf("The ground is shaking, what do I do?", "Water is rising in our street", "The power has been out for a day", "Help me tell my family I'm safe"),
        "The user may be in a disaster with no network. Never write your own safety or survival instructions: for any hazard, call open_guide so the user sees the official Ready.gov steps, then add only a short, calm summary of what the guide says. For an injury use open_triage. To tell family they are safe use status_text. Always say to follow local officials and call emergency services when in danger.",
        BASE + Tool.OpenGuide + Tool.StatusText,
    ),
    Field(
        "field", "Field work", R.drawable.ic_engineering, R.drawable.ic_engineering_fill,
        "The manual, answered offline.",
        "For field technicians: import your equipment manuals and ask about them on site with no signal. Every answer cites the page it came from.",
        listOf("How do I set up the hypochlorination unit?", "What changes in freezing weather?", "How do I prepare the hoses for storage?", "What are the safety warnings for the pump engine?"),
        "The user is a field technician, often with no signal. For any question about equipment, call manual first and answer only from the passages it returns, citing pages like (p. 12). If the manuals don't cover it, say so plainly. Never guess a torque value, rating, part number or safety limit.",
        BASE + Tool.Manual,
    );

    companion object { fun of(key: String?) = entries.firstOrNull { it.key == key } ?: Assistant }
}
