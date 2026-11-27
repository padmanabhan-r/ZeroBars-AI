package site.hammerlimbo.zerobars.feature.field

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.util.UUID
import kotlin.math.ln

@Serializable
data class Manual(
    val id: String,
    val title: String,
    val pages: Int,
    val importedMillis: Long = System.currentTimeMillis(),
    /** Written online by the cloud model when the manual was imported: what it covers and where. Used offline. */
    val digest: String = "",
)

@Serializable
data class Passage(val page: Int, val text: String)

/**
 * Equipment manuals for Field work mode, imported once and searched on the phone with no signal. Text comes out of
 * the PDF on the phone; passages are found by BM25 keyword search, so answers can cite the page they came from.
 */
class ManualStore(private val context: Context) {
    private val dir = File(context.filesDir, "manuals").apply { mkdirs() }
    private val json = Json { ignoreUnknownKeys = true }
    private val _manuals = MutableStateFlow<List<Manual>>(emptyList())
    val manuals: StateFlow<List<Manual>> = _manuals
    private val passages = mutableMapOf<String, List<Passage>>()

    suspend fun load() = withContext(Dispatchers.IO) {
        val list = dir.listFiles().orEmpty().filter { it.isDirectory }.mapNotNull { d ->
            runCatching {
                val m = json.decodeFromString<Manual>(File(d, "manual.json").readText())
                passages[m.id] = json.decodeFromString(File(d, "passages.json").readText())
                m
            }.getOrNull()
        }.sortedByDescending { it.importedMillis }
        _manuals.value = list
        if (list.isEmpty()) importBundled()
    }

    /** The demo manual that ships with the app, imported on first run. */
    private suspend fun importBundled() {
        val name = runCatching { context.assets.list("manuals")?.firstOrNull { it.endsWith(".pdf") } }.getOrNull() ?: return
        val title = runCatching { context.assets.open("manuals/title.txt").bufferedReader().readText().trim() }.getOrNull()
            ?: name.removeSuffix(".pdf").replace('-', ' ')
        runCatching { context.assets.open("manuals/$name").use { save(title, extractPdf(it)) } }
    }

    /** Imports a PDF or text file picked by the person. Returns the new manual. */
    suspend fun import(uri: Uri, fallbackTitle: String): Manual = withContext(Dispatchers.IO) {
        val cr = context.contentResolver
        val type = cr.getType(uri).orEmpty()
        val pages = cr.openInputStream(uri)!!.use { input ->
            if (type == "application/pdf" || fallbackTitle.endsWith(".pdf", ignoreCase = true)) extractPdf(input)
            else splitText(input.bufferedReader().readText())
        }
        require(pages.any { it.isNotBlank() }) { "No text found in this file." }
        save(fallbackTitle.substringBeforeLast('.').replace('_', ' ').take(80), pages)
    }

    /** Downloads a manual (the sample one) and reads it on the phone. */
    suspend fun importUrl(url: String, title: String): Manual = withContext(Dispatchers.IO) {
        val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        conn.setRequestProperty("User-Agent", "ZeroBarsAI/0.2 (+https://zerobars-ai.web.app)")
        conn.connectTimeout = 10_000; conn.readTimeout = 60_000
        val pages = try { conn.inputStream.use { extractPdf(it) } } finally { conn.disconnect() }
        save(title, pages)
    }

    private fun extractPdf(input: InputStream): List<String> {
        PDFBoxResourceLoader.init(context)
        PDDocument.load(input).use { doc ->
            val s = PDFTextStripper()
            return (1..doc.numberOfPages).map { p -> s.startPage = p; s.endPage = p; s.getText(doc) }
        }
    }

    private fun splitText(t: String): List<String> = t.chunked(3_000)

    private suspend fun save(title: String, pages: List<String>): Manual = withContext(Dispatchers.IO) {
        val m = Manual(UUID.randomUUID().toString(), title, pages.size)
        val ps = Search.passages(pages)
        val d = File(dir, m.id).apply { mkdirs() }
        File(d, "passages.json").writeText(json.encodeToString(ps))
        File(d, "manual.json").writeText(json.encodeToString(m))
        passages[m.id] = ps
        _manuals.value = listOf(m) + _manuals.value
        m
    }

    suspend fun setDigest(id: String, digest: String) = withContext(Dispatchers.IO) {
        val m = _manuals.value.firstOrNull { it.id == id } ?: return@withContext
        val n = m.copy(digest = digest.take(700))
        File(File(dir, id), "manual.json").writeText(json.encodeToString(n))
        _manuals.value = _manuals.value.map { if (it.id == id) n else it }
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        File(dir, id).deleteRecursively()
        passages.remove(id)
        _manuals.value = _manuals.value.filter { it.id != id }
    }

    /** The first pages of a manual, for writing its digest online. */
    fun opening(id: String, chars: Int = 6_000): String =
        passages[id].orEmpty().joinToString("\n") { "[p. ${it.page}] ${it.text}" }.take(chars)

    /** The best passages for a question across every manual, with titles and pages. */
    fun search(query: String, k: Int = 3): List<Triple<Manual, Passage, Double>> {
        val all = _manuals.value.flatMap { m -> passages[m.id].orEmpty().map { m to it } }
        return Search.rank(query, all.map { it.second.text }).take(k).filter { it.second > 0 }.map { (i, score) -> Triple(all[i].first, all[i].second, score) }
    }

    /** What every manual covers, as written online at import: the "pack" Field work mode carries offline. */
    fun digests(): String = _manuals.value.joinToString("\n") { m ->
        "Manual \"${m.title}\" (${m.pages} pages)" + if (m.digest.isNotBlank()) ": ${m.digest}" else "."
    }
}

/** Passage splitting and BM25 ranking: plain code, so search works with no model at all. */
object Search {
    private val WORD = Regex("[\\p{L}\\p{N}]+")
    private val STOP = setOf("the", "a", "an", "and", "or", "of", "to", "in", "on", "for", "is", "are", "be", "it", "this", "that", "with", "as", "at", "by", "do", "does", "how", "what", "when", "i", "my", "you", "your", "can", "should")

    fun tokens(s: String) = WORD.findAll(s.lowercase()).map { it.value }.filter { it !in STOP && it.length > 1 }.toList()

    /** About 700-character passages that never cross a page, so every passage has one page number. */
    fun passages(pages: List<String>): List<Passage> = pages.flatMapIndexed { i, page ->
        val clean = page.replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{2,}"), "\n").trim()
        if (clean.isBlank()) emptyList() else {
            val out = mutableListOf<Passage>()
            var cur = StringBuilder()
            for (para in clean.split("\n")) {
                if (cur.length + para.length > 700 && cur.isNotEmpty()) { out += Passage(i + 1, cur.toString().trim()); cur = StringBuilder() }
                cur.append(para).append('\n')
            }
            if (cur.isNotBlank()) out += Passage(i + 1, cur.toString().trim())
            out
        }
    }

    fun rank(query: String, docs: List<String>): List<Pair<Int, Double>> {
        val q = tokens(query).distinct()
        if (q.isEmpty() || docs.isEmpty()) return emptyList()
        val toks = docs.map { tokens(it) }
        val avg = toks.sumOf { it.size }.toDouble() / toks.size
        val df = q.associateWith { t -> toks.count { t in it } }
        val k1 = 1.4; val b = 0.75
        return toks.mapIndexed { i, d ->
            val tf = d.groupingBy { it }.eachCount()
            i to q.sumOf { t ->
                val f = tf[t] ?: 0
                if (f == 0) 0.0 else {
                    val idf = ln(1 + (toks.size - df.getValue(t) + 0.5) / (df.getValue(t) + 0.5))
                    idf * f * (k1 + 1) / (f + k1 * (1 - b + b * d.size / avg))
                }
            }
        }.sortedByDescending { it.second }
    }
}
