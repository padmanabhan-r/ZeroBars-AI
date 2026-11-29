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
    /** The cloud's map of the manual: which pages cover which topics, with search words. Boosts retrieval offline. */
    val sections: List<Section> = emptyList(),
    /** 2 = heading-aware passages. */
    val indexVersion: Int = 1,
)

/** One stretch of pages and what it is about, in the words a technician might use. */
@Serializable
data class Section(val title: String, val from: Int, val to: Int, val words: String = "")

/** A passage keeps its page number and the manual heading it sits under ("4-10. HOSE ASSYS, REPAIR"). */
@Serializable
data class Passage(val page: Int, val text: String, val heading: String = "")

/**
 * Equipment manuals for Field work mode, imported once and searched on the phone with no signal. Text comes out of
 * the PDF on the phone; passages are found by BM25 keyword search, so answers can cite the page they came from.
 */
class ManualStore(private val context: Context, folder: String = "manuals") {
    /** [folder] is "manuals" in the app; the held-out test set keeps its own copy of the sample apart from the person's. */
    private val dir = File(context.filesDir, folder).apply { mkdirs() }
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
            // The sample from before heading-aware search: drop it so "Get the sample" fetches it again.
            .filter { m ->
                val old = m.indexVersion < 2 && m.title == site.hammerlimbo.zerobars.feature.assistant.SAMPLE_TITLE
                if (old) { File(dir, m.id).deleteRecursively(); passages.remove(m.id) }
                !old
            }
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
        val m = Manual(UUID.randomUUID().toString(), title, pages.size, indexVersion = 2)
        val ps = Search.passages(pages)
        val d = File(dir, m.id).apply { mkdirs() }
        File(d, "passages.json").writeText(json.encodeToString(ps))
        File(d, "manual.json").writeText(json.encodeToString(m))
        passages[m.id] = ps
        _manuals.value = listOf(m) + _manuals.value
        m
    }

    suspend fun setDigest(id: String, digest: String, sections: List<Section> = emptyList()) = withContext(Dispatchers.IO) {
        val m = _manuals.value.firstOrNull { it.id == id } ?: return@withContext
        val n = m.copy(digest = digest.take(700), sections = sections.take(40))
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

    /** Every heading with the page it starts on: the outline the cloud turns into a section map. */
    fun outline(id: String, max: Int = 160): String = passages[id].orEmpty()
        .filter { it.heading.isNotBlank() }.distinctBy { it.heading }.take(max)
        .joinToString("\n") { "p. ${it.page}: ${it.heading}" }

    /**
     * The best passages for a question across every manual. [also] are other phrasings the model added (synonyms a
     * manual might use); they count a little less than the question's own words. Passages under a section whose
     * words match the question rank higher.
     */
    fun search(query: String, also: List<String> = emptyList(), k: Int = 3): List<Triple<Manual, Passage, Double>> {
        val all = _manuals.value.flatMap { m -> passages[m.id].orEmpty().map { m to it } }
        if (all.isEmpty()) return emptyList()
        val docs = all.map { (_, p) -> (p.heading + " " + p.heading + " " + p.text) }
        val base = Search.rank(query, docs).toMap()
        val extra = if (also.isEmpty()) emptyMap() else Search.rank(also.joinToString(" "), docs).toMap()
        val qWords = Search.tokens(query + " " + also.joinToString(" ")).toSet()
        return all.indices.map { i ->
            val (m, p) = all[i]
            val sectionBoost = m.sections.filter { p.page in it.from..it.to }
                .sumOf { sec -> Search.tokens(sec.title + " " + sec.words).count { it in qWords }.toDouble() } * 0.6
            i to (base[i] ?: 0.0) + 0.6 * (extra[i] ?: 0.0) + sectionBoost
        }.sortedByDescending { it.second }.take(k).filter { it.second > 0 }.map { (i, sc) -> Triple(all[i].first, all[i].second, sc) }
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

    /** Headings as manuals print them: "4-10. HOSE ASSYS, REPAIR", "CHAPTER 2", "Section III. ...", or an all-caps line. */
    private val HEADING = Regex("""^\s*(?!TM\s?\d)(\d{1,2}-\d{1,3}\.\s+[A-Z][A-Z0-9 ,/'()&.\-]{3,80}|CHAPTER\s+\d+.*|Section\s+[IVX]+\..*|[A-Z][A-Z0-9 ,/'()&\-]{6,60})\s*$""")

    private val PAGE_HEADER = Regex("""^\s*(TM\s?\d[\w/-]*\s*)+$""")
    private val DOT_LEADER = Regex("""(\.\s){4,}|\.{5,}""")

    /**
     * About 700-character passages that never cross a page (so each has one page number) and start fresh at each
     * heading; every passage remembers the last heading above it.
     */
    fun passages(pages: List<String>): List<Passage> {
        var heading = ""
        return pages.flatMapIndexed { i, page ->
            val clean = page.replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{2,}"), "\n").trim()
            if (clean.isBlank()) emptyList() else {
                val out = mutableListOf<Passage>()
                var cur = StringBuilder()
                // Running page headers ("TM 5-4610-228-13 TM 08846A-13/1") are noise; contents lines (". . . .") are not passages.
                val lines = clean.split("\n").filterNot { PAGE_HEADER.containsMatchIn(it) || DOT_LEADER.containsMatchIn(it) }
                for (para in lines) {
                    val h = HEADING.find(para.trim())?.groupValues?.get(1)?.trim()?.removeSuffix(".")
                    if ((h != null || cur.length + para.length > 700) && cur.isNotBlank()) {
                        out += Passage(i + 1, cur.toString().trim(), heading); cur = StringBuilder()
                    }
                    if (h != null) heading = h.take(90)
                    cur.append(para).append('\n')
                }
                if (cur.isNotBlank()) out += Passage(i + 1, cur.toString().trim(), heading)
                out
            }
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
