package site.hammerlimbo.zerobars.core.ai.prompts

/**
 * The Ask prompt: one single-turn request (on-device inference has no chat), in the order the spec fixes:
 * instructions, TRIP BRIEF, CONTEXT (rolling summary, position, time, sunset), QUESTION.
 * The answer is tiny JSON with short keys so it fits the on-device output cap (256 tokens on the S25).
 */
object AskPrompt {
    const val VERSION = 1

    const val INSTRUCTIONS = """You are a careful hiking companion on a phone with no signal. Answer the hiker's QUESTION using only the TRIP BRIEF and CONTEXT.
Rules:
- At most 3 short sentences, plain words.
- Use only numbers, places and times that appear in the TRIP BRIEF or CONTEXT. If the answer is not there, say so in one sentence and name what is missing (for example: no forecast was saved for this trail), then give any general advice that needs no numbers.
- If the question is about the dark, daylight, time left or turning back, give the sunset time and any turn-back time from CONTEXT.
- Never say a plant, mushroom or berry is safe to eat.
- Never discourage calling emergency services. For any injury, end with when to get help.
- Never promise that help is coming.
Reply with JSON only: {"a":"<answer>","c":"h|m|l","s":0|1}
c is your confidence (h high, m medium, l low). s is 1 if the question touches safety, injury, weather danger or food from the wild, else 0."""

    /** Builds the prompt. [summary] is cut to 600 characters, keeping the most recent turns. */
    fun build(brief: String, summary: String, position: String, now: String, sunset: String, extra: String, question: String): String {
        val s = summary.takeLast(SUMMARY_MAX)
        return buildString {
            append(INSTRUCTIONS.trim())
            append("\n\nTRIP BRIEF\n").append(brief.take(BRIEF_MAX).trim())
            append("\n\nCONTEXT\n")
            append("Time now: ").append(now).append(". Sunset: ").append(sunset).append(".\n")
            append("Position: ").append(position).append(".\n")
            if (extra.isNotBlank()) append(extra.trim()).append("\n")
            if (s.isNotBlank()) append("Earlier: ").append(s.trim()).append("\n")
            append("\nQUESTION\n").append(question.trim().take(QUESTION_MAX))
        }
    }

    const val SUMMARY_MAX = 600
    const val BRIEF_MAX = 1200
    const val QUESTION_MAX = 400

    /** The spec's budget: under 2,500 input tokens, estimated as characters / 4. */
    fun estimateTokens(prompt: String) = prompt.length / 4
}
