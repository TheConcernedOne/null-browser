/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.zen.browser.ui.theme.ZenSpacing

/**
 * The few Markdown forms NOTICE.md and PRIVACY.md use: headings, paragraphs, bullet and numbered lists, pipe tables,
 * and inline bold, code, links. Anything else shows as plain text. No dependency. Not a general Markdown parser.
 */
internal sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    /** [marker] is "•" or "1." */
    data class Item(val marker: String, val text: String) : MdBlock
    /** One table body row; [header] holds the column names. */
    data class Row(val header: List<String>, val cells: List<String>) : MdBlock
}

private val HEADING = Regex("""^(#{1,6})\s+(.+)$""")
private val ITEM = Regex("""^\s*(?:[-*]|(\d+)\.)\s+(.+)$""")
private val INLINE = Regex("""\*\*(.+?)\*\*|`([^`]+)`|\[([^\]]+)]\(([^)]+)\)|<(https?://[^>]+)>""")

internal fun parseMarkdown(source: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val paragraph = StringBuilder()
    var header: List<String>? = null
    fun flush() {
        if (paragraph.isNotEmpty()) blocks += MdBlock.Paragraph(paragraph.toString().trim())
        paragraph.clear()
    }
    for (raw in source.replace("\r\n", "\n").split('\n')) {
        val line = raw.trimEnd()
        if (!line.trimStart().startsWith("|")) header = null
        when {
            line.isBlank() -> flush()
            HEADING.matches(line) -> {
                flush()
                HEADING.find(line)!!.destructured.let { (hashes, text) -> blocks += MdBlock.Heading(hashes.length, text) }
            }
            line.trimStart().startsWith("|") -> {
                flush()
                val cells = line.trim().trim('|').split('|').map { it.trim() }
                when {
                    header == null -> header = cells
                    cells.all { c -> c.isNotEmpty() && c.all { it == '-' || it == ':' } } -> Unit
                    else -> blocks += MdBlock.Row(header!!, cells)
                }
            }
            ITEM.matches(line) -> {
                flush()
                ITEM.find(line)!!.destructured.let { (number, text) ->
                    blocks += MdBlock.Item(if (number.isEmpty()) "•" else "$number.", text)
                }
            }
            else -> paragraph.append(if (paragraph.isEmpty()) "" else " ").append(line.trim())
        }
    }
    flush()
    return blocks
}

/** Bold, code (kept as plain text), `[label](https://…)` and `<https://…>` links. Relative and anchor links show their label only. */
internal fun renderInline(text: String, linkColor: androidx.compose.ui.graphics.Color, onLink: (String) -> Unit): AnnotatedString =
    buildAnnotatedString {
        fun link(label: String, url: String) = withLink(
            LinkAnnotation.Clickable(
                tag = url,
                styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                linkInteractionListener = { onLink(url) },
            ),
        ) { append(label) }
        var last = 0
        for (m in INLINE.findAll(text)) {
            append(text.substring(last, m.range.first))
            last = m.range.last + 1
            val (bold, code, label, target, auto) = m.destructured
            when {
                bold.isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(bold) }
                code.isNotEmpty() -> append(code)
                auto.isNotEmpty() -> link(auto, auto)
                target.startsWith("https://") || target.startsWith("http://") -> link(label, target)
                else -> append(label)
            }
        }
        append(text.substring(last))
    }

@Composable
internal fun MarkdownBlocks(blocks: List<MdBlock>, onLink: (String) -> Unit) {
    val linkColor = MaterialTheme.colorScheme.primary
    val stacked = LocalDensity.current.fontScale >= 1.15f // a licence id drops under its name so nothing collides
    val pad = Modifier.padding(horizontal = ZenSpacing.l)
    blocks.forEach { block ->
        when (block) {
            is MdBlock.Heading -> Text(
                renderInline(block.text, linkColor, onLink),
                style = if (block.level <= 2) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                modifier = pad.padding(top = ZenSpacing.l, bottom = ZenSpacing.xs).semantics { heading() },
            )
            is MdBlock.Paragraph -> Text(
                renderInline(block.text, linkColor, onLink),
                style = MaterialTheme.typography.bodyMedium,
                modifier = pad.padding(vertical = ZenSpacing.xs),
            )
            is MdBlock.Item -> Row(pad.padding(vertical = ZenSpacing.xxs)) {
                Text(block.marker, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(24.dp))
                Text(renderInline(block.text, linkColor, onLink), style = MaterialTheme.typography.bodyMedium)
            }
            is MdBlock.Row -> {
                // One row is one TalkBack stop; the first column is the title, the rest follow.
                val rest = block.cells.drop(1)
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}
                        .padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s),
                ) {
                    if (block.cells.size == 2 && !stacked) Row(horizontalArrangement = Arrangement.spacedBy(ZenSpacing.m)) {
                        Text(renderInline(block.cells[0], linkColor, onLink), style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f))
                        Text(renderInline(rest[0], linkColor, onLink), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(renderInline(block.cells[0], linkColor, onLink), style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold)
                        rest.forEachIndexed { i, cell ->
                            if (cell.isBlank()) return@forEachIndexed
                            val name = block.header.getOrNull(i + 1).orEmpty()
                            Text(
                                renderInline(if (block.cells.size == 2 || name.isEmpty()) cell else "**$name:** $cell", linkColor, onLink),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                HorizontalDivider(pad, color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
