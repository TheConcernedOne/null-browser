package app.zen.browser.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.zen.browser.model.HistoryEntry
import app.zen.browser.model.Tab
import app.zen.browser.ui.theme.ZenSpacing

data class AddressSuggestion(val url: String, val title: String, val tabId: String? = null)
data class AddressSuggestionResult(val query: String = "", val rows: List<AddressSuggestion> = emptyList(), val completionHost: String? = null)

/** Local matching/ranking only. Never includes private tab metadata in a normal tab. */
fun addressSuggestions(query: String, tabs: List<Tab>, history: List<HistoryEntry>, isPrivate: Boolean, limit: Int = 6): AddressSuggestionResult {
    val text = query.trim()
    if (text.isEmpty()) return AddressSuggestionResult(query)
    val matchingTabs = tabs.filter { (!it.isIncognito || isPrivate) && it.url != NEW_TAB_URL &&
        (it.url.contains(text, true) || it.title.contains(text, true)) }
    val openUrls = matchingTabs.mapTo(HashSet()) { it.url }
    val ranked = history.filter { it.url.contains(text, true) || it.title.orEmpty().contains(text, true) }
        .sortedWith(compareByDescending<HistoryEntry> { displayHost(it.url).startsWith(text, true) }
            .thenByDescending { it.visitCount }.thenByDescending { it.lastVisitedAt }.thenBy { it.url })
    val rows = matchingTabs.map { AddressSuggestion(it.url, it.title, it.id) } +
        ranked.filterNot { it.url in openUrls }.map { AddressSuggestion(it.url, it.title.orEmpty().ifBlank { displayHost(it.url) }) }
    return AddressSuggestionResult(query, rows.take(limit), ranked.firstOrNull()?.url?.let(::displayHost))
}

fun inlineHostCompletion(text: String, host: String?, deleting: Boolean, cursor: Int): String? {
    if (deleting || cursor != text.length || text.isBlank() || text.any { it.isWhitespace() || it in "/:?#@" }) return null
    return host?.takeIf { it.length > text.length && it.startsWith(text, true) }?.let { text + it.drop(text.length) }
}

/** Replacing selected text with characters is typing; removing a selected completion is deletion. */
fun addressEditIsDeletion(previousLength: Int, selectionLength: Int, nextLength: Int): Boolean =
    nextLength <= previousLength - selectionLength

@Composable
fun AddressSuggestionRows(rows: List<AddressSuggestion>, onSelect: (AddressSuggestion) -> Unit) {
    Column(Modifier.fillMaxWidth().heightIn(max = 224.dp).verticalScroll(rememberScrollState())) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().height(56.dp).clickable { onSelect(row) }.padding(horizontal = ZenSpacing.m),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(if (row.tabId == null) Icons.Default.History else Icons.Outlined.Tab, contentDescription = null)
                Column(Modifier.weight(1f).padding(start = ZenSpacing.m)) {
                    Text(if (row.tabId != null) "Switch to tab · ${row.title}" else row.title,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    Text(suggestionDisplayUrl(row.url), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** "https://www.example.com/a/b/" -> "example.com/a/b", so rows for different pages of one site differ. */
internal fun suggestionDisplayUrl(url: String): String =
    url.substringAfter("://").removePrefix("www.").removeSuffix("/")
