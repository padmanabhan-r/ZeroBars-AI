package site.hammerlimbo.zerobars.feature.assistant

import site.hammerlimbo.zerobars.core.ai.DeviceStatus
import site.hammerlimbo.zerobars.core.prefs.Prefs.ModelChoice

/** Where the next answer will be made, or why it can't be made right now. */
sealed interface Route {
    data object Cloud : Route
    data object Device : Route
    data class Unavailable(val words: String) : Route
}

object Routing {
    fun pick(choice: ModelChoice, online: Boolean, device: DeviceStatus, cloudLeft: Boolean): Route {
        val deviceReady = device == DeviceStatus.AVAILABLE
        val cloudReady = online && cloudLeft && device != DeviceStatus.NO_FIREBASE
        return when (choice) {
            ModelChoice.Auto -> when {
                cloudReady -> Route.Cloud
                deviceReady -> Route.Device
                device == DeviceStatus.NO_FIREBASE -> Route.Unavailable(NO_AI)
                online -> Route.Unavailable(QUOTA)
                else -> Route.Unavailable(OFFLINE_NO_DEVICE)
            }
            ModelChoice.Cloud -> when {
                cloudReady -> Route.Cloud
                device == DeviceStatus.NO_FIREBASE -> Route.Unavailable(NO_AI)
                !online -> Route.Unavailable(if (deviceReady) CLOUD_OFFLINE_SWITCH else OFFLINE_NO_DEVICE)
                else -> Route.Unavailable(QUOTA)
            }
            ModelChoice.Device -> when {
                deviceReady -> Route.Device
                else -> Route.Unavailable(deviceWords(device))
            }
        }
    }

    /** Why "On this phone" can't be picked right now, or null when it can. */
    fun deviceBlocked(device: DeviceStatus): String? = if (device == DeviceStatus.AVAILABLE) null else deviceWords(device)

    /** Why "Online" can't be picked right now, or null when it can. */
    fun cloudBlocked(online: Boolean, cloudLeft: Boolean, device: DeviceStatus): String? = when {
        device == DeviceStatus.NO_FIREBASE -> NO_AI
        !online -> "No signal right now"
        !cloudLeft -> "Today's online answers are used up"
        else -> null
    }

    private fun deviceWords(s: DeviceStatus) = when (s) {
        DeviceStatus.DOWNLOADING, DeviceStatus.DOWNLOADABLE -> "The on-device AI is still downloading. Use Online for now, or try again soon."
        DeviceStatus.CHECKING -> "Still checking the AI on this phone. Try again in a moment."
        DeviceStatus.NO_FIREBASE -> NO_AI
        DeviceStatus.NOT_READY -> "On-device AI is still setting up on this phone. Use Online for now: it switches over by itself once it's ready."
        DeviceStatus.AICORE_OFF -> "Turn on Android AICore in the phone's settings to answer on this phone. Use Online for now."
        else -> "This phone has no on-device AI. Use Online when you have signal."
    }

    const val OFFLINE_NO_DEVICE = "No signal, and on-device AI isn't available on this phone right now. Your message is kept: send it again when you have signal."
    const val CLOUD_OFFLINE_SWITCH = "No signal for online answers. Switch to Auto or On this phone to get an answer now."
    const val QUOTA = "Today's online answers are used up. Switch to On this phone, or try again tomorrow."
    const val NO_AI = "AI isn't set up in this build."
}

/** "Remember…", "My name is…", "Forget…": handled in code, so memory never depends on the model. */
object MemoryRules {
    const val MAX_ITEMS = 30
    const val ITEM_MAX = 160

    sealed interface Command {
        data class Remember(val fact: String) : Command
        data class Forget(val what: String) : Command
    }

    private val REMEMBER = Regex("""^\s*(?:(?:also|and|ok|okay|oh|hey|please|so)[,\s]+)*(?:can you\s+|could you\s+)?remember(?:\s+that)?\s*[:,]?\s+(.+?)\s*[.!]?\s*$""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val NAME = Regex("""\b(my name is|i am called|i'm called|call me)\s+([\p{L}][\p{L}' -]{0,38}[\p{L}])""", RegexOption.IGNORE_CASE)
    private val FORGET = Regex("""^\s*(?:please\s+)?forget(?:\s+(?:that|about))?\s+(.+?)\s*[.!]?\s*$""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val STOP = setOf("about", "that", "what", "this", "from", "with", "have", "your", "everything")

    fun command(text: String): Command? {
        FORGET.find(text)?.let { return Command.Forget(it.groupValues[1].trim()) }
        REMEMBER.find(text)?.let { m ->
            val fact = m.groupValues[1].trim().removeSuffix("?").trim()
            if (fact.length >= 2) return Command.Remember(fact.replaceFirstChar { it.uppercase() }.take(ITEM_MAX))
        }
        NAME.find(text)?.let { m ->
            val name = m.groupValues[2].trim().split(Regex("\\s+")).take(3).joinToString(" ")
                .split(Regex("\\b(and|but|so)\\b", RegexOption.IGNORE_CASE)).first().trim()
            if (name.isNotEmpty() && name.lowercase() !in setOf("not", "sorry", "lost", "hurt", "tired", "here")) {
                val lead = m.groupValues[1].lowercase()
                return Command.Remember(if (lead == "call me") "Call me $name" else "My name is $name")
            }
        }
        return null
    }

    fun matchesForget(item: String, what: String): Boolean {
        val w = what.lowercase().trim()
        if (w in setOf("everything", "all", "it all", "all of it", "everything you know", "everything about me")) return true
        val i = item.lowercase()
        if (i.contains(w)) return true
        val words = Regex("[\\p{L}\\p{N}]+").findAll(w).map { it.value }.filter { it.length > 3 && it !in STOP }.toList()
        return words.isNotEmpty() && words.all { i.contains(it) }
    }
}

/** A message that sounds like someone is hurt: the chat offers Triage, which has first-aid steps from a cited source. */
object HurtWords {
    private val WORDS = Regex(
        """\b(hurt|injur\w*|bleed\w*|blood|broke(n)? (my|his|her|their)|fractur\w*|sprain\w*|twist\w* (my|his|her) (ankle|knee|wrist)|""" +
            """bitten|snake ?bite|stung|sting|allergic reaction|anaphyla\w*|unconscious|passed out|faint\w*|can'?t breathe|""" +
            """not breathing|chest pain|hypotherm\w*|frostbite|heat ?stroke|burned (my|his|her)|burnt (my|his|her)|seizure|choking)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun matches(text: String) = WORDS.containsMatchIn(text)
}

/** Questions that need live information (news, prices, scores, searches) the phone can't have offline. */
object LiveWords {
    private val WORDS = Regex(
        """\b(news|headlines?|latest|breaking|today'?s (price|weather|news|score)|right now|this week|stock|share price|exchange rate|""" +
            """bitcoin|crypto|score|who won|election|search (for|the web|online)|look (it )?up online|google|live|current(ly)? (price|weather|situation)|""" +
            """forecast|open now|opening hours)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun matches(text: String) = WORDS.containsMatchIn(text)
}
