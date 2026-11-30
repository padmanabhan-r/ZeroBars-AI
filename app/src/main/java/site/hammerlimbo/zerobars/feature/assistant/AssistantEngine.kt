@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package site.hammerlimbo.zerobars.feature.assistant

import android.content.Context
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import com.google.firebase.ai.InferenceMode
import site.hammerlimbo.zerobars.AppContainer
import site.hammerlimbo.zerobars.core.ai.AiException
import site.hammerlimbo.zerobars.core.ai.AiFailure
import site.hammerlimbo.zerobars.core.ai.AiUse
import site.hammerlimbo.zerobars.core.ai.CloudBudget
import site.hammerlimbo.zerobars.core.ai.DeviceStatus
import site.hammerlimbo.zerobars.core.ai.Served
import site.hammerlimbo.zerobars.core.prefs.Prefs.ModelChoice
import site.hammerlimbo.zerobars.core.recheck.Recheck
import site.hammerlimbo.zerobars.core.recheck.notifyLanding

/** What the chat screen shows while an answer is being made. */
sealed interface Progress {
    data class Thinking(val onDevice: Boolean) : Progress
    data class UsingTool(val label: String) : Progress
    data class Text(val text: String) : Progress
}

/** A message could not be answered right now; [words] says why in plain English. */
class Unanswerable(val words: String) : Exception(words)

data class Answer(val text: String, val served: Served, val latencyMs: Long, val tools: List<ToolUse>, val memo: String = "")

class AssistantEngine(private val context: Context, private val c: AppContainer, val store: AssistantStore) {
    val budget = CloudBudget(context, CloudBudget.ASSISTANT_PER_DAY, name = "zerobars_budget_assistant")
    private val runner = ToolRunner(context, c, store)

    fun route(choice: ModelChoice = c.prefs.assistantModel.value): Route =
        Routing.pick(choice, c.connectivity.online.value, c.ai.status.value, budget.hasLeft())

    /**
     * Sends [text] in chat [chatId]: saves it, handles memory commands in code, then answers with the model and its
     * tools. Throws [Unanswerable] when no model can answer now; the person's message is kept either way.
     */
    suspend fun send(chatId: String, text: String, mode: ChatMode = ChatMode.Assistant, onProgress: (Progress) -> Unit) {
        val chat = store.chat(chatId)
        val history = chat?.messages.orEmpty()
        val k = mode.key
        when (val cmd = MemoryRules.command(text)) {
            is MemoryRules.Command.Forget -> {
                store.append(chatId, ChatMessage(role = "user", text = text), k)
                val n = store.forget(cmd.what)
                val reply = if (n > 0) "Done. I've forgotten ${if (n == 1) "that" else "$n things"} about \"${cmd.what}\"."
                else "Nothing in memory mentions \"${cmd.what}\". You can see everything I remember under Memory."
                store.append(chatId, ChatMessage(role = "assistant", text = reply, tools = listOf(ToolUse(Tool.Remember.id, "Memory updated"))))
                return
            }
            is MemoryRules.Command.Remember -> {
                store.remember(cmd.fact)
                store.append(chatId, ChatMessage(role = "user", text = text, remembered = cmd.fact), k)
            }
            null -> store.append(chatId, ChatMessage(role = "user", text = text), k)
        }
        val choice = c.prefs.assistantModel.value
        var route = route(choice)
        // Mid-flight with no signal and no on-device model: the question waits in the landing queue and is answered
        // online after landing, instead of asking the person to send it again.
        if (route is Route.Unavailable && mode == ChatMode.Flight && route.words == Routing.OFFLINE_NO_DEVICE) {
            queue(LandingTask(kind = "question", text = text.take(2_000)))
            store.append(chatId, ChatMessage(
                role = "assistant", text = "No signal, so this waits in your landing queue. It's answered online as soon as there is signal.",
                tools = listOf(ToolUse(Tool.QueueTask.id, "Queued for landing", link = "landing")),
            ))
            return
        }
        if (route is Route.Unavailable) throw Unanswerable(route.words)
        if (route == Route.Cloud && !budget.tryTake()) {
            route = if (choice == ModelChoice.Auto && c.ai.status.value == DeviceStatus.AVAILABLE) Route.Device else throw Unanswerable(Routing.QUOTA)
        }
        val memo = chat?.memo.orEmpty()
        val a = try {
            answer(history, text, onDevice = route == Route.Device, mode = mode, memo = memo, onProgress = onProgress)
        } catch (e: AiException) {
            // Auto falls back to the phone when the online answer fails (weak signal, a captive Wi-Fi page, a timeout).
            if (route == Route.Cloud && choice == ModelChoice.Auto && c.ai.status.value == DeviceStatus.AVAILABLE) {
                answer(history, text, onDevice = true, mode = mode, memo = memo, onProgress = onProgress)
            } else throw Unanswerable(e.failure.words)
        }
        store.append(chatId, ChatMessage(role = "assistant", text = a.text, served = a.served.name, latencyMs = a.latencyMs, tools = a.tools), k)
        // The cloud's handoff memo: if the signal drops, the phone's model picks the chat up from here.
        if (a.memo.isNotBlank()) store.setMemo(chatId, a.memo)
    }

    /**
     * A photo with a question ("What's this?") in any chat: one image plus the question, on the phone with no signal
     * or online with it, routed like a message. Plant and fish answers always carry their warning, and a wound photo
     * offers triage instead of an answer.
     */
    suspend fun sendPhoto(chatId: String, photo: java.io.File, question: String, mode: ChatMode = ChatMode.Assistant) {
        val q = question.trim().ifBlank { "What's this?" }
        store.append(chatId, ChatMessage(role = "user", text = q, imagePath = photo.path), mode.key)
        val bmp = site.hammerlimbo.zerobars.core.ai.PhotoCheck.load(photo) ?: throw Unanswerable("That photo couldn't be read. Try taking it again.")
        val choice = c.prefs.assistantModel.value
        var route = route(choice)
        if (route is Route.Unavailable) throw Unanswerable(route.words)
        if (route == Route.Cloud && !budget.tryTake()) {
            route = if (choice == ModelChoice.Auto && c.ai.status.value == DeviceStatus.AVAILABLE) Route.Device else throw Unanswerable(Routing.QUOTA)
        }
        val context = listOfNotNull(
            mode.title.takeIf { mode != ChatMode.Assistant }?.let { "$it mode" },
            c.activeTrip.value?.pack?.let { "${it.name}, ${it.region}" },
        ).joinToString("; ")
        val prompt = site.hammerlimbo.zerobars.core.ai.PhotoCheck.chatPrompt(q, context)
        suspend fun ask(onDevice: Boolean) = c.ai.generate(
            site.hammerlimbo.zerobars.core.ai.AiUse.Photo, prompt, bmp,
            mode = if (onDevice) InferenceMode.ONLY_ON_DEVICE else InferenceMode.ONLY_IN_CLOUD,
            countBudget = false,
        )
        val r = try { ask(route == Route.Device) } catch (e: AiException) {
            if (route == Route.Cloud && choice == ModelChoice.Auto && c.ai.status.value == DeviceStatus.AVAILABLE) {
                try { ask(true) } catch (e2: AiException) { throw Unanswerable(e2.failure.words) }
            } else throw Unanswerable(e.failure.words)
        }
        val res = site.hammerlimbo.zerobars.core.ai.PhotoCheck.parse(r.text, r.served, r.latencyMs)
            ?: site.hammerlimbo.zerobars.core.ai.PhotoCheck.finish("other", AssistantPrompt.clean(r.text).take(400), site.hammerlimbo.zerobars.core.ai.Confidence.LOW, r.served, r.latencyMs)
        val tools = if (res.kind == "wound") listOf(ToolUse(Tool.Triage.id, "Looks like an injury", link = "triage")) else emptyList()
        store.append(chatId, ChatMessage(role = "assistant", text = res.answer.text, served = r.served.name, latencyMs = r.latencyMs, tools = tools), mode.key)
    }

    /**
     * The tool loop: at most two tool calls, then an answer in words. The held-out test set passes its own fixed
     * [memory], [pack], clock ([now]) and [runTool], so every phone reads the same context; the app leaves them as they are.
     */
    suspend fun answer(
        history: List<ChatMessage>,
        text: String,
        onDevice: Boolean,
        mode: ChatMode = ChatMode.Assistant,
        memo: String = "",
        onProgress: (Progress) -> Unit = {},
        memory: List<String> = store.memory.value.map { it.text },
        pack: String = packFor(mode),
        now: java.time.ZonedDateTime? = null,
        runTool: suspend (ToolCall, Boolean, ChatMode) -> ToolOutcome = { call, device, m -> runner.run(call, device, m) },
    ): Answer {
        val inference = if (onDevice) InferenceMode.ONLY_ON_DEVICE else InferenceMode.ONLY_IN_CLOUD
        val results = mutableListOf<String>()
        val cards = mutableListOf<ToolUse>()
        val outcomes = mutableListOf<ToolOutcome>()
        var latency = 0L
        val seen = mutableSetOf<String>()
        var forceFinal = false
        for (round in 0..MAX_TOOL_CALLS) {
            val last = round == MAX_TOOL_CALLS || forceFinal
            val prompt = AssistantPrompt.build(history, text, memory, results, onDevice, finalRound = last, mode = mode, pack = pack, memo = memo, now = now ?: java.time.ZonedDateTime.now())
            onProgress(Progress.Thinking(onDevice))
            // On a phone whose on-device model serves the SDK's function calling, tool rounds use it; the CALL line
            // in the reply is still understood, and any failure falls back to the app's own loop for this round.
            val native = if (onDevice && !last && c.ai.functionCallingOnDevice.value == true) try {
                c.ai.generateWithTools(AiUse.Assistant, prompt, Tool.declarations(Tool.available(online = false, mode)), inference)
            } catch (e: AiException) { null } else null
            // The tool round is used only for its call: with the tools attached, Gemini Nano's plain answers come out
            // thin ("follow the package directions"), so with no call the answer is streamed from the normal prompt.
            val r = native?.first?.takeIf { native.second != null }
                ?: c.ai.stream(AiUse.Assistant, prompt, inference) { partial ->
                    if (!ToolCalls.mightBeCall(partial)) onProgress(Progress.Text(AssistantPrompt.clean(partial)))
                }
            latency += r.latencyMs
            val sdkCall = native?.second?.let { f -> Tool.byId(f.name)?.let { ToolCall(it, f.args) } }
            val call = if (last) null else sdkCall ?: ToolCalls.parse(r.text)
            if (call == null) {
                // Asked for yet another tool on the last round: the chat says in code what the tools already did.
                val words = if (ToolCalls.parse(r.text) != null) doneWords(outcomes) else AssistantPrompt.clean(r.text)
                return Answer(words, r.served, latency, cards, if (r.served == Served.CLOUD) AssistantPrompt.memo(r.text) else "")
            }
            // The same call twice (a model repeating itself) runs once; then it must answer in words.
            if (!seen.add(call.tool.id + call.args.toString())) { forceFinal = true; continue }
            // Tools that change something on the phone run once per message, even if the model asks again with
            // different words (Gemini Nano set a "rice" and a "rice timer" timer for one request).
            if (call.tool in ONCE_PER_MESSAGE && !seen.add(call.tool.id)) { forceFinal = true; continue }
            onProgress(Progress.UsingTool(call.tool.label))
            val o = runTool(call, onDevice, mode)
            results += "${call.tool.id}: ${o.result}"
            cards += o.card
            outcomes += o
        }
        error("unreachable")
    }

    /** Queues an on-phone answer to be asked again online once there is signal. */
    suspend fun askAgainOnline(chatId: String, msgId: String) {
        store.updateMessage(chatId, msgId) { it.copy(recheckState = "queued") }
        Recheck.schedule(context)
    }

    /** Runs queued "ask again online" requests. Called by the re-check worker, so cloud only. */
    suspend fun runQueued(): Boolean {
        if (store.chats.value.isEmpty()) store.load()
        for (chat in store.chats.value) {
            val msgs = chat.messages
            msgs.forEachIndexed { i, m ->
                if (m.role != "assistant" || m.recheckState != "queued") return@forEachIndexed
                val question = msgs.take(i).lastOrNull { it.role == "user" } ?: return@forEachIndexed
                val before = msgs.take(msgs.indexOf(question))
                if (!budget.tryTake()) return false
                try {
                    val a = answer(before, question.text, onDevice = false, mode = ChatMode.of(chat.mode))
                    store.updateMessage(chat.id, m.id) { it.copy(recheckState = "done", recheckAnswer = a.text) }
                    Recheck.notify(context, question.text.take(60))
                } catch (e: AiException) {
                    if (e.failure == AiFailure.QUOTA || e.failure == AiFailure.APP_CHECK) return false
                    throw e
                }
            }
        }
        return true
    }

    /** What was prepared online for this mode, for the phone to use offline. */
    fun packFor(mode: ChatMode): String {
        // The number for where the person is now (never a model's guess), so answers never say 911 in Chennai.
        val e = c.emergency
        return packText(
            site.hammerlimbo.zerobars.core.geo.Measure.imperial, e.number, e.countryName.ifBlank { e.countryIso },
            store.packs.value[mode.key], if (mode == ChatMode.Field) c.manuals.digests() else "",
        )
    }

    /**
     * Flight mode's offline pack, written by the cloud before take-off: the destination's time zone, money, plugs,
     * phrases and arrival notes. Gemini Nano reads it mid-air.
     */
    suspend fun prepareFlightPack(destination: String): ModePack {
        val place = destination.trim().take(80)
        if (!c.connectivity.online.value) throw Unanswerable("Preparing needs signal. Do it before you board.")
        if (!budget.tryTake()) throw Unanswerable(Routing.QUOTA)
        val prompt = """
            Write an offline travel pack for someone flying to $place, for a small offline assistant to use during the flight.
            Plain text, at most 1,300 characters, these labelled lines only:
            Time zone: (IANA id and UTC offset)
            Money: (currency, cash or card)
            Power: (plug types, voltage)
            Phrases: (10 short useful phrases with meaning, only if the local language is not English)
            Arrival: (3 practical arrival tips)
            Jet lag: (2 tips for this direction of travel)
            Facts only; if unsure about something, leave that line out.
        """.trimIndent()
        val r = try { c.ai.generate(AiUse.Assistant, prompt, mode = InferenceMode.ONLY_IN_CLOUD, countBudget = false) }
        catch (e: AiException) { throw Unanswerable(e.failure.words) }
        val pack = ModePack("Flight to $place", AssistantPrompt.clean(r.text).take(1_500))
        store.setPack(ChatMode.Flight.key, pack)
        return pack
    }

    /**
     * When a manual is imported with signal, the cloud reads its opening pages and writes a short digest (what it
     * covers, which pages hold what). The on-device model carries that digest offline. Without signal, nothing
     * happens: search still works, the digest is just missing.
     */
    suspend fun digestManual(id: String) {
        if (!c.connectivity.online.value || !budget.tryTake()) return
        val m = c.manuals.manuals.value.firstOrNull { it.id == id } ?: return
        val prompt = """
            Below are the opening pages and the outline (headings with their pages) of the equipment manual "${m.title}".
            Reply with JSON only: {"d":"<at most 400 characters: what the equipment is and which pages cover operation, maintenance, troubleshooting and safety>","s":[{"t":"<section>","a":<first page>,"b":<last page>,"w":"<search words a technician might use for this section, including synonyms>"}]}
            At most 30 sections. Use only what the pages say; page numbers are the [p. N] numbers.

            OUTLINE:
            ${c.manuals.outline(id)}

            OPENING PAGES:
            ${c.manuals.opening(id, 4_000)}
        """.trimIndent()
        val r = runCatching { c.ai.generate(AiUse.Assistant, prompt, mode = InferenceMode.ONLY_IN_CLOUD, countBudget = false) }.getOrNull() ?: return
        val o = site.hammerlimbo.zerobars.core.ai.ModelJson.objectOrNull(r.text)
        val digest = o?.get("d")?.let { runCatching { it.jsonPrimitive.content }.getOrNull() } ?: AssistantPrompt.clean(r.text).take(500)
        val sections = runCatching {
            o?.get("s")?.jsonArray?.mapNotNull { e ->
                val x = e.jsonObject
                val from = x["a"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val to = x["b"]?.jsonPrimitive?.intOrNull ?: from
                site.hammerlimbo.zerobars.feature.field.Section(
                    x["t"]?.jsonPrimitive?.content.orEmpty().take(80), from.coerceAtLeast(1), to.coerceIn(from, m.pages),
                    x["w"]?.jsonPrimitive?.content.orEmpty().take(200),
                )
            }
        }.getOrNull().orEmpty()
        c.manuals.setDigest(id, digest, sections)
    }

    /** Saves a landing-queue task and makes sure it runs as soon as there is a network. */
    suspend fun queue(task: LandingTask) {
        store.addTask(task)
        Recheck.schedule(context)
    }

    /**
     * After landing (any network): searches are answered online, messages and emails are marked ready to send. The
     * app never sends anything itself; the person opens each in their own app.
     */
    suspend fun runLanding(): Boolean {
        if (store.tasks.value.isEmpty()) store.load()
        val waiting = store.tasks.value.filter { it.state == "waiting" }
        if (waiting.isEmpty()) return true
        for (t in waiting) {
            if (t.kind == "search" || t.kind == "question") {
                if (!budget.tryTake()) return false
                try {
                    val a = answer(emptyList(), t.text, onDevice = false, mode = ChatMode.Flight)
                    store.updateTask(t.id) { it.copy(state = "ready", result = a.text) }
                } catch (e: AiException) {
                    if (e.failure == AiFailure.QUOTA || e.failure == AiFailure.APP_CHECK) return false
                    throw e
                }
            } else store.updateTask(t.id) { it.copy(state = "ready") }
        }
        Recheck.notifyLanding(context, waiting.size)
        return true
    }

    companion object {
        /** The text of [packFor], from its parts: also used by the held-out test set with fixed parts. */
        fun packText(imperial: Boolean, number: String, country: String, modePack: ModePack?, manualDigests: String): String = buildString {
            append(if (imperial) "Units: the user uses miles, feet and °F.\n" else "Units: the user uses kilometres, metres and °C.\n")
            append("Local emergency number: ").append(number).append(" (").append(country).append(").\n")
            modePack?.let { append(it.title).append(": ").append(it.text) }
            manualDigests.takeIf { it.isNotBlank() }?.let { if (isNotEmpty()) append("\n"); append(it) }
        }

        const val MAX_TOOL_CALLS = 2

        /** What the tools did, in words: each tool's own words, else its card. Gemini Nano sometimes asks again instead of answering. */
        fun doneWords(outcomes: List<ToolOutcome>): String =
            outcomes.map { it.said.ifBlank { it.card.summary } }.distinct().joinToString("\n").ifBlank { "Try asking that another way." }
        val ONCE_PER_MESSAGE = setOf(Tool.Timer, Tool.Flashlight, Tool.Remember, Tool.QueueTask, Tool.StatusText)
    }
}
