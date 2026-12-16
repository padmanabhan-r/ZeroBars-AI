package site.hammerlimbo.zerobars.feature.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import site.hammerlimbo.zerobars.core.design.AtkinsonMono

/** The little formatting the model uses: paragraphs, "- " bullets, numbered steps, **bold**, `code` and ``` code blocks. */
object RichText {
    sealed interface Block {
        data class Para(val text: String) : Block
        data class Bullet(val marker: String, val text: String) : Block
        /** Code from a ``` fence, line breaks and indents kept. An unclosed fence (a stream still arriving) still counts. */
        data class Code(val text: String) : Block
    }

    private val BULLET = Regex("""^\s*([-*•])\s+(.*)$""")
    private val NUMBER = Regex("""^\s*(\d{1,2}[.)])\s+(.*)$""")

    fun blocks(text: String): List<Block> {
        val out = mutableListOf<Block>()
        val para = StringBuilder()
        fun flush() { if (para.isNotBlank()) out += Block.Para(para.toString().trim()); para.clear() }
        var code: StringBuilder? = null
        for (raw in text.lines()) {
            if (raw.trimStart().startsWith("```")) {
                if (code == null) { flush(); code = StringBuilder() }
                else { out += Block.Code(code.toString().trimEnd('\n')); code = null }
                continue
            }
            code?.let { it.append(raw.trimEnd()).append('\n'); continue }
            val line = raw.trimEnd().replace(Regex("^#{1,6}\\s+"), "")
            BULLET.find(line)?.let { m ->
                flush()
                // Some answers put several items on one line ("- a - b - c"): split them.
                m.groupValues[2].split(Regex("""\s+[-•*]\s+(?=\p{Lu})""")).forEach { out += Block.Bullet("•", it.trim()) }
                return@let
            } ?: NUMBER.find(line)?.let {
                flush(); out += Block.Bullet(it.groupValues[1], it.groupValues[2])
            } ?: if (line.isBlank()) flush() else { if (para.isNotEmpty()) para.append(' '); para.append(line.trim()) }
        }
        flush()
        code?.takeIf { it.isNotBlank() }?.let { out += Block.Code(it.toString().trimEnd('\n')) }
        return out
    }

    fun inline(s: String, mono: Color): AnnotatedString = buildAnnotatedString {
        var i = 0
        val re = Regex("""\*\*(.+?)\*\*|`([^`]+)`|\*(?!\s)([^*]+?)\*""")
        for (m in re.findAll(s)) {
            append(s.substring(i, m.range.first))
            when {
                m.groupValues[1].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight(700))) { append(m.groupValues[1]) }
                m.groupValues[2].isNotEmpty() -> withStyle(SpanStyle(fontFamily = AtkinsonMono, color = mono)) { append(m.groupValues[2]) }
                else -> append(m.groupValues[3])
            }
            i = m.range.last + 1
        }
        append(s.substring(i))
    }
}

@Composable
fun RichTextView(text: String, color: Color, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodyLarge
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RichText.blocks(text).forEach { b ->
            when (b) {
                is RichText.Block.Para -> Text(RichText.inline(b.text, color), style = style, color = color)
                is RichText.Block.Bullet -> Row {
                    Text(b.marker, Modifier.width(if (b.marker == "•") 16.dp else 26.dp), style = style.copy(fontWeight = FontWeight(700)), color = color)
                    Text(RichText.inline(b.text, color), Modifier.weight(1f), style = style, color = color)
                }
                // Code reads as code: monospace, its own lines and indents, scrolled sideways rather than wrapped.
                is RichText.Block.Code -> androidx.compose.material3.Surface(
                    color = site.hammerlimbo.zerobars.core.design.LocalZb.current.paper2,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            b.text,
                            Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 14.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AtkinsonMono),
                            color = color, softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
