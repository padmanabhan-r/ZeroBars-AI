package site.hammerlimbo.zerobars.feature.field

import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Retrieval on the real sample manual , the same PDF the website serves. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ManualSearchTest {
    private fun pages(): List<String>? {
        val f = listOf("../web/public/manuals/tm-5-4610-228-13-water-distribution-system.pdf", "web/public/manuals/tm-5-4610-228-13-water-distribution-system.pdf")
            .map { File(it) }.firstOrNull { it.exists() } ?: return null
        PDFBoxResourceLoader.init(ApplicationProvider.getApplicationContext())
        PDDocument.load(f).use { d -> val s = PDFTextStripper(); return (1..d.numberOfPages).map { p -> s.startPage = p; s.endPage = p; s.getText(d) } }
    }

    @Test fun passagesKeepHeadingsAndSearchFindsTheRightSections() {
        val pages = pages()
        assumeTrue(pages != null)
        val ps = Search.passages(pages!!)
        val headed = ps.count { it.heading.isNotBlank() }
        println("passages=${ps.size} withHeading=$headed headings=${ps.map { it.heading }.distinct().size}")
        println(ps.map { it.heading }.distinct().take(25).joinToString("\n"))
        assertTrue(headed > ps.size / 2)
        assertTrue(ps.none { it.heading.startsWith("TM ") })

        fun top(q: String, also: List<String> = emptyList()): List<Passage> {
            val docs = ps.map { it.heading + " " + it.heading + " " + it.text }
            val base = Search.rank(q, docs).toMap()
            val extra = if (also.isEmpty()) emptyMap() else Search.rank(also.joinToString(" "), docs).toMap()
            return ps.indices.sortedByDescending { (base[it] ?: 0.0) + 0.6 * (extra[it] ?: 0.0) }.take(3).map { ps[it] }
        }
        for ((q, also) in listOf(
            "How do I prepare the hoses for storage?" to listOf("preparation for storage", "shipment", "packing"),
            "What changes in freezing weather?" to listOf("cold weather", "unusual conditions", "freezing temperatures", "ice"),
            "How do I set up the hypochlorination unit?" to listOf("hypochlorinator installation", "assembly", "connect"),
            "engine won't start" to listOf("fails to start", "starting", "troubleshooting", "malfunction"),
        )) {
            val t = top(q, also)
            println("\nQ: $q\n" + t.joinToString("\n") { "  p.${it.page} [${it.heading}] ${it.text.take(90).replace("\n", " ")}" })
        }
        assertTrue(top("How do I prepare the hoses for storage?", listOf("preparation for storage")).first().heading.contains("STORAGE"))
        assertTrue(top("What changes in freezing weather?", listOf("cold weather", "unusual conditions")).first().heading.contains("UNUSUAL CONDITIONS"))
        assertTrue(top("How do I set up the hypochlorination unit?").first().heading.contains("HYPOCHLORINATION"))
    }
}
