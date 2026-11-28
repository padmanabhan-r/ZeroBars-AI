package site.hammerlimbo.zerobars.core.journal

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** One thing that happened on the trail: a question, a triage session, an SOS draft, or a re-check. Stays on the phone. */
@Serializable
data class Entry(
    val id: String,
    val kind: String, // ask | triage | sos | recheck
    val tripId: String,
    val atMillis: Long,
    val question: String = "",
    val answer: String = "",
    val confidence: String = "",
    val safety: Boolean = false,
    val served: String = "", // ON_DEVICE | CLOUD
    val latencyMs: Long = 0,
    /** The exact prompt, kept only for queued re-checks (never for triage or SOS, which never leave the phone). */
    val prompt: String = "",
    val recheckState: String = "", // queued | done | ""
    val recheckAnswer: String = "",
    val recheckAtMillis: Long = 0,
    /** A photo for "What's this?", in app storage; kept for its re-check. */
    val imagePath: String = "",
)

/** An append-mostly log in one JSON file. Small by design: a trip is a few dozen entries. */
class Journal(context: Context) {
    private val file = File(context.filesDir, "journal.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries

    suspend fun load() = withContext(Dispatchers.IO) {
        _entries.value = try { json.decodeFromString<List<Entry>>(file.readText()) } catch (_: Exception) { emptyList() }
    }

    suspend fun add(e: Entry) = save(_entries.value + e)

    suspend fun update(id: String, change: (Entry) -> Entry) = save(_entries.value.map { if (it.id == id) change(it) else it })

    /** Removes every entry [drop] matches (clearing Ask's questions for one trip). */
    suspend fun removeAll(drop: (Entry) -> Boolean) = save(_entries.value.filterNot(drop))

    private suspend fun save(list: List<Entry>) = withContext(Dispatchers.IO) {
        _entries.value = list
        val tmp = File(file.parentFile, "journal.json.tmp")
        tmp.writeText(json.encodeToString(list))
        tmp.renameTo(file)
    }
}
