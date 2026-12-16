package site.hammerlimbo.zerobars.feature.assistant

/**
 * One single-turn prompt per model call (the on-device model has no multi-turn chat): instructions, the tool list,
 * memory, a short summary of older turns, tool results, then the recent conversation. Sized for each path.
 */
object AssistantPrompt {
    const val DEVICE_MAX_CHARS = 6_400 // about 1,600 tokens, well under the on-device 4,000-token limit
    const val CLOUD_MAX_CHARS = 24_000
    const val MESSAGE_MAX = 2_000
    private const val SUMMARY_MAX = 500
    private const val MEMORY_DEVICE_MAX = 1_200
    private const val PACK_DEVICE_MAX = 1_400

    /** Asked of the cloud only: a memo the on-device model can pick the chat up from if the signal drops. */
    const val MEMO_RULE = "When you answer in words, end with one line <memo>...</memo>: at most 400 characters summarising this whole conversation so far (facts, numbers, decisions, what is still open), written for a small offline model that may continue it if the signal drops. The user never sees it."

    /** Today's date and time, so "is it out yet?" and "how long until…" are answered against the real calendar. */
    fun today(now: java.time.ZonedDateTime): String =
        "Today is " + now.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM yyyy, HH:mm", java.util.Locale.UK)) +
            " (" + now.zone.id + "). Dates before today are in the past."

    /** Online answers: the cloud model otherwise reads "often with no internet" as "offline now" and skips the weather tool. */
    const val ONLINE_NOW = "You are online now: the tools marked (online only) work. For weather, news, prices, opening hours or anything current, call the tool first instead of saying you can't check."

    private val MEMO = Regex("""<memo>(.*?)(</memo>|$)""", RegexOption.DOT_MATCHES_ALL)

    /** The memo inside a cloud answer, if any. */
    fun memo(text: String): String = MEMO.find(text)?.groupValues?.get(1)?.trim()?.take(600).orEmpty()

    /** The answer without its memo (also while it is still streaming in). */
    fun withoutMemo(text: String): String = text.substringBefore("<memo").substringBefore("<mem\n").let { t ->
        // Hide a half-arrived tag at the very end of a stream ("<", "<m", "<me", "<mem").
        val i = t.lastIndexOf('<'); if (i >= 0 && "<memo".startsWith(t.substring(i))) t.substring(0, i) else t
    }

    val INSTRUCTIONS = """
        You are ZeroBars AI, a helpful assistant that runs on the user's phone, often with no internet.
        Answer the latest user message in plain English, clearly and briefly. Use short paragraphs or "- " bullet lists with each item on its own line. No tables, no headings. Code goes in one ``` block, never in bullets.
        You have tools that run on the phone. To use one, reply with ONLY one line: CALL tool_name {"arg": value}. You will then get the result and can answer.
        Use a tool whenever it gives an exact answer: arithmetic, unit conversion, the time, sun times, location, battery, the user's trail, timers, the flashlight. Never guess a number a tool can give.
        Rules: if no search or weather tool is listed, you cannot see the web or live news, prices, scores or weather: say so plainly and answer what you can. Never say you contacted anyone or that help is coming. You are not a doctor: if someone is hurt, use open_triage and say to call emergency services if in doubt; never diagnose. Never say a wild plant, mushroom, berry, fish or shellfish is safe to eat.
    """.trimIndent()

    fun toolList(online: Boolean): String = toolList(Tool.available(online))

    fun toolList(tools: List<Tool>): String = "TOOLS:\n" + tools.joinToString("\n") { "- " + it.usage }

    fun build(
        history: List<ChatMessage>,
        userText: String,
        memory: List<String>,
        toolResults: List<String>,
        onDevice: Boolean,
        finalRound: Boolean = false,
        withOnlineTools: Boolean = true,
        mode: ChatMode = ChatMode.Assistant,
        /** Prepared online for this mode (a destination pack, a manual digest), used offline. */
        pack: String = "",
        /** The cloud's handoff memo of this chat, so the phone can carry on after the signal drops. */
        memo: String = "",
        /** Now, on the phone's clock: models don't know today's date, and called a past release date "the future". */
        now: java.time.ZonedDateTime = java.time.ZonedDateTime.now(),
    ): String {
        val max = if (onDevice) DEVICE_MAX_CHARS else CLOUD_MAX_CHARS
        val head = buildString {
            append(INSTRUCTIONS)
            append("\n").append(today(now))
            if (mode.instructions.isNotBlank()) append("\n").append(mode.instructions)
            if (!onDevice) append("\n").append(MEMO_RULE)
            if (!onDevice && withOnlineTools) append("\n").append(ONLINE_NOW)
            append("\n\n").append(toolList(Tool.available(online = !onDevice && withOnlineTools, mode)))
            if (pack.isNotBlank()) append("\n\nPREPARED ONLINE FOR THIS MODE:\n").append(pack.take(if (onDevice) PACK_DEVICE_MAX else PACK_DEVICE_MAX * 4))
            if (memory.isNotEmpty()) {
                append("\n\nMEMORY (the user asked you to remember these; the app has saved them):\n")
                var mem = memory.joinToString("\n") { "- $it" }
                if (onDevice && mem.length > MEMORY_DEVICE_MAX) mem = mem.take(MEMORY_DEVICE_MAX).substringBeforeLast('\n')
                append(mem)
            }
        }
        val tail = buildString {
            if (toolResults.isNotEmpty()) {
                append("\n\nTOOL RESULTS (exact, from the phone):\n").append(toolResults.joinToString("\n"))
                append(if (finalRound) "\nNow answer the user in words, saying plainly what was just done (e.g. \"Timer set: 12 minutes for the rice.\"). Do not call another tool." else "\nUse these to answer, or call one more tool if you must.")
            }
            append("\n\nUser: ").append(userText.take(MESSAGE_MAX)).append("\nAssistant:")
        }
        // Newest turns first, until the budget is spent; older ones go into a one-line summary.
        val room = max - head.length - tail.length - SUMMARY_MAX - 80 // the summary line's own heading and spacing
        val kept = ArrayDeque<String>()
        var used = 0
        var cut = history.size
        for (i in history.indices.reversed()) {
            val m = history[i]
            val line = (if (m.role == "user") "User: " else "Assistant: ") + m.text.take(MESSAGE_MAX)
            if (used + line.length + 1 > room) break
            kept.addFirst(line); used += line.length + 1; cut = i
        }
        val older = history.take(cut).filter { it.role == "user" }
        return buildString {
            append(head)
            if (onDevice && memo.isNotBlank() && older.isNotEmpty()) {
                append("\n\nTHE CONVERSATION SO FAR (summarised online before the signal dropped): ").append(memo.take(SUMMARY_MAX * 2))
            } else if (older.isNotEmpty()) {
                val s = older.joinToString("; ") { it.text.replace(Regex("\\s+"), " ").take(70) }
                append("\n\nEARLIER IN THIS CHAT, the user asked about: ").append(s.take(SUMMARY_MAX))
            }
            if (kept.isNotEmpty()) append("\n\nCONVERSATION:\n").append(kept.joinToString("\n"))
            append(tail)
        }
    }

    /** Model text cleaned for display: no stray role labels, no promise of outside help, never empty. */
    fun clean(text: String): String {
        var t = withoutMemo(text).trim().removePrefix("Assistant:").trim()
        t = t.substringBefore("\nUser:").trim()
        t = site.hammerlimbo.zerobars.core.ai.AnswerCheck.stripFalsePromises(t).trim()
        return t.ifEmpty { "I couldn't answer that. Try asking another way." }
    }

    fun estimateTokens(prompt: String) = prompt.length / 4
}
