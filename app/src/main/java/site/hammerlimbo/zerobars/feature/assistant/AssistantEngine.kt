@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package site.hammerlimbo.zerobars.feature.assistant

import android.content.Context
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

/** What the chat screen shows while an answer is being made. */
sealed interface Progress {
    data class Thinking(val onDevice: Boolean) : Progress
    data class UsingTool(val label: String) : Progress
    data class Text(val text: String) : Progress
}

/** A message could not be answered right now; [words] says why in plain English. */
class Unanswerable(val words: String) : Exception(words)

data class Answer(val text: String, val served: Served, val latencyMs: Long, val tools: List<ToolUse>)

class AssistantEngine(private val context: Context, private val c: AppContainer, val store: AssistantStore) {
    val budget = CloudBudget(context, CloudBudget.ASSISTANT_PER_DAY, name = "zerobars_budget_assistant")
    private val runner = ToolRunner(context, c, store)

    fun route(choice: ModelChoice = c.prefs.assistantModel.value): Route =
        Routing.pick(choice, c.connectivity.online.value, c.ai.status.value, budget.hasLeft())

    /**
     * Sends [text] in chat [chatId]: saves it, handles memory commands in code, then answers with the model and its
     * tools. Throws [Unanswerable] when no model can answer now; the person's message is kept either way.
     */
    suspend fun send(chatId: String, text: String, onProgress: (Progress) -> Unit) {
        val history = store.chat(chatId)?.messages.orEmpty()
        when (val cmd = MemoryRules.command(text)) {
            is MemoryRules.Command.Forget -> {
                store.append(chatId, ChatMessage(role = "user", text = text))
                val n = store.forget(cmd.what)
                val reply = if (n > 0) "Done. I've forgotten ${if (n == 1) "that" else "$n things"} about \"${cmd.what}\"."
                else "Nothing in memory mentions \"${cmd.what}\". You can see everything I remember under Memory."
                store.append(chatId, ChatMessage(role = "assistant", text = reply, tools = listOf(ToolUse(Tool.Remember.id, "Memory updated"))))
                return
            }
            is MemoryRules.Command.Remember -> {
                store.remember(cmd.fact)
                store.append(chatId, ChatMessage(role = "user", text = text, remembered = cmd.fact))
            }
            null -> store.append(chatId, ChatMessage(role = "user", text = text))
        }
        val choice = c.prefs.assistantModel.value
        var route = route(choice)
        if (route is Route.Unavailable) throw Unanswerable(route.words)
        if (route == Route.Cloud && !budget.tryTake()) {
            route = if (choice == ModelChoice.Auto && c.ai.status.value == DeviceStatus.AVAILABLE) Route.Device else throw Unanswerable(Routing.QUOTA)
        }
        val a = try {
            answer(history, text, onDevice = route == Route.Device, onProgress = onProgress)
        } catch (e: AiException) {
            // Auto falls back to the phone when the online answer fails (weak signal, a captive Wi-Fi page, a timeout).
            if (route == Route.Cloud && choice == ModelChoice.Auto && c.ai.status.value == DeviceStatus.AVAILABLE) {
                answer(history, text, onDevice = true, onProgress = onProgress)
            } else throw Unanswerable(e.failure.words)
        }
        store.append(chatId, ChatMessage(role = "assistant", text = a.text, served = a.served.name, latencyMs = a.latencyMs, tools = a.tools))
    }

    /** The tool loop: at most two tool calls, then an answer in words. */
    suspend fun answer(history: List<ChatMessage>, text: String, onDevice: Boolean, onProgress: (Progress) -> Unit = {}): Answer {
        val mode = if (onDevice) InferenceMode.ONLY_ON_DEVICE else InferenceMode.ONLY_IN_CLOUD
        val memory = store.memory.value.map { it.text }
        val results = mutableListOf<String>()
        val cards = mutableListOf<ToolUse>()
        var latency = 0L
        for (round in 0..MAX_TOOL_CALLS) {
            val last = round == MAX_TOOL_CALLS
            val prompt = AssistantPrompt.build(history, text, memory, results, onDevice, finalRound = last)
            onProgress(Progress.Thinking(onDevice))
            val r = c.ai.stream(AiUse.Assistant, prompt, mode) { partial ->
                if (!ToolCalls.mightBeCall(partial)) onProgress(Progress.Text(AssistantPrompt.clean(partial)))
            }
            latency += r.latencyMs
            val call = if (last) null else ToolCalls.parse(r.text)
            if (call == null) {
                val words = if (ToolCalls.parse(r.text) != null) "I couldn't finish that. Try asking another way." else AssistantPrompt.clean(r.text)
                return Answer(words, r.served, latency, cards)
            }
            onProgress(Progress.UsingTool(call.tool.label))
            val o = runner.run(call, onDevice)
            results += "${call.tool.id}: ${o.result}"
            cards += o.card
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
                    val a = answer(before, question.text, onDevice = false)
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

    companion object { const val MAX_TOOL_CALLS = 2 }
}
