package site.hammerlimbo.zerobars.feature.assistant

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // user | assistant
    val text: String,
    val atMillis: Long = System.currentTimeMillis(),
    val served: String = "", // ON_DEVICE | CLOUD, assistant turns only
    val latencyMs: Long = 0,
    /** What this message added to memory, shown as "Saved to memory". */
    val remembered: String = "",
    /** Tools the assistant used for this answer, shown as small cards. */
    val tools: List<ToolUse> = emptyList(),
    /** "Ask again online": queued | done | "". The prompt is kept only while queued. */
    val recheckState: String = "",
    val recheckPrompt: String = "",
    val recheckAnswer: String = "",
)

@Serializable
data class ToolUse(val tool: String, val summary: String, val link: String = "")

@Serializable
data class Chat(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New chat",
    val createdMillis: Long = System.currentTimeMillis(),
    val updatedMillis: Long = System.currentTimeMillis(),
    val messages: List<ChatMessage> = emptyList(),
)

@Serializable
data class MemoryItem(val id: String = UUID.randomUUID().toString(), val text: String, val atMillis: Long = System.currentTimeMillis())

@Serializable
private data class AssistantData(val chats: List<Chat> = emptyList(), val memory: List<MemoryItem> = emptyList())

/** Chats and memory, in one JSON file in the app's private storage. Nothing here is uploaded by the store. */
class AssistantStore(private val file: File) {
    constructor(context: Context) : this(File(context.filesDir, "assistant.json"))

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private val _chats = MutableStateFlow<List<Chat>>(emptyList())
    /** Newest first. */
    val chats: StateFlow<List<Chat>> = _chats
    private val _memory = MutableStateFlow<List<MemoryItem>>(emptyList())
    val memory: StateFlow<List<MemoryItem>> = _memory

    suspend fun load() = withContext(Dispatchers.IO) {
        val d = try { json.decodeFromString<AssistantData>(file.readText()) } catch (_: Exception) { AssistantData() }
        _chats.value = d.chats.sortedByDescending { it.updatedMillis }
        _memory.value = d.memory
    }

    fun chat(id: String?): Chat? = id?.let { i -> _chats.value.firstOrNull { it.id == i } }

    /** Adds a message to a chat, creating the chat (titled from its first message) when it is new. */
    suspend fun append(chatId: String, msg: ChatMessage) = edit { chats, mem ->
        val existing = chats.firstOrNull { it.id == chatId }
        val chat = (existing ?: Chat(id = chatId, title = titleFrom(msg.text)))
            .let { it.copy(messages = it.messages + msg, updatedMillis = msg.atMillis) }
        (listOf(chat) + chats.filter { it.id != chatId }) to mem
    }

    suspend fun updateMessage(chatId: String, msgId: String, change: (ChatMessage) -> ChatMessage) = edit { chats, mem ->
        chats.map { c -> if (c.id != chatId) c else c.copy(messages = c.messages.map { if (it.id == msgId) change(it) else it }) } to mem
    }

    suspend fun deleteChat(id: String) = edit { chats, mem -> chats.filter { it.id != id } to mem }

    suspend fun remember(text: String) = edit { chats, mem ->
        val t = text.trim().take(MemoryRules.ITEM_MAX)
        if (t.isEmpty() || mem.any { it.text.equals(t, ignoreCase = true) }) chats to mem
        else chats to (mem + MemoryItem(text = t)).takeLast(MemoryRules.MAX_ITEMS)
    }

    /** Removes every memory that mentions [what]. Returns how many went. */
    suspend fun forget(what: String): Int {
        var n = 0
        edit { chats, mem ->
            val keep = mem.filterNot { MemoryRules.matchesForget(it.text, what) }
            n = mem.size - keep.size
            chats to keep
        }
        return n
    }

    suspend fun deleteMemory(id: String) = edit { chats, mem -> chats to mem.filter { it.id != id } }

    suspend fun clearMemory() = edit { chats, _ -> chats to emptyList() }

    private suspend fun edit(change: (List<Chat>, List<MemoryItem>) -> Pair<List<Chat>, List<MemoryItem>>) = lock.withLock {
        val (c, m) = change(_chats.value, _memory.value)
        _chats.value = c.sortedByDescending { it.updatedMillis }
        _memory.value = m
        withContext(Dispatchers.IO) {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.encodeToString(AssistantData(c, m)))
            tmp.renameTo(file)
        }
    }

    companion object {
        fun titleFrom(text: String): String {
            val t = text.trim().replace(Regex("\\s+"), " ")
            return if (t.length <= 40) t.ifEmpty { "New chat" } else t.take(39).substringBeforeLast(' ').ifEmpty { t.take(39) } + "…"
        }
    }
}
