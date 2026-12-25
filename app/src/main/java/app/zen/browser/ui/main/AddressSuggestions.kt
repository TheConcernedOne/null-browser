/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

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
import androidx.compose.material.icons.filled.Star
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
import app.zen.browser.model.Bookmark
import app.zen.browser.model.Tab
import app.zen.browser.ui.theme.ZenSpacing

data class AddressSuggestion(val url: String, val title: String, val tabId: String? = null, val isBookmark: Boolean = false)
data class AddressSuggestionResult(val query: String = "", val rows: List<AddressSuggestion> = emptyList(), val completionHosts: List<String> = emptyList())

/**
 * Local matching/ranking only. Never includes private tab metadata in a normal tab, or Essentials in a private one.
 * With [site], only that site's pages from history and bookmarks.
 */
fun addressSuggestions(
    query: String,
    tabs: List<Tab>,
    history: List<HistoryEntry>,
    isPrivate: Boolean,
    limit: Int = 6,
    bookmarks: List<Bookmark> = emptyList(),
    site: SearchSite? = null,
): AddressSuggestionResult {
    val text = query.trim()
    if (text.isEmpty()) return AddressSuggestionResult(query)
    // The site first: a row that will not show must not use up the limit, or hide another one with its address.
    fun fits(url: String) = site == null || belongsToSite(url, site)
    val matchingTabs = tabs.filter { site == null && (if (isPrivate) !it.isEssential else !it.isIncognito) && it.url != NEW_TAB_URL &&
        (it.url.contains(text, true) || it.title.contains(text, true)) }
    // The host-prefix key is computed once per row, not once per comparison (displayHost allocates).
    val matchingBookmarks = bookmarks.filter { fits(it.url) && (it.url.contains(text, true) || it.title.contains(text, true)) }
        .map { it to displayHost(it.url).startsWith(text, true) }
        .sortedWith(compareByDescending<Pair<Bookmark, Boolean>> { it.second }
            .thenByDescending { it.first.createdAt }.thenBy { it.first.url })
        .map { it.first }
    val ranked = history.filter { fits(it.url) && (it.url.contains(text, true) || it.title.orEmpty().contains(text, true)) }
        .map { it to displayHost(it.url).startsWith(text, true) }
        .sortedWith(compareByDescending<Pair<HistoryEntry, Boolean>> { it.second }
            .thenByDescending { it.first.visitCount }.thenByDescending { it.first.lastVisitedAt }.thenBy { it.first.url })
        .map { it.first }
    val rows = matchingTabs.map { AddressSuggestion(it.url, it.title, it.id) } +
        matchingBookmarks.map { AddressSuggestion(it.url, it.title.ifBlank { displayHost(it.url) }, isBookmark = true) } +
        ranked.map { AddressSuggestion(it.url, it.title.orEmpty().ifBlank { displayHost(it.url) }) }
    // Best first; the field keeps these in memory so inline completion needs no wait for the next result.
    val hosts = (matchingBookmarks.map { it.url } + ranked.map { it.url }).map(::displayHost).distinct().take(COMPLETION_HOSTS)
    return AddressSuggestionResult(query, rows.distinctBy { it.url }.take(limit), hosts)
}

private const val COMPLETION_HOSTS = 30

/**
 * [text] plus the rest of the first of [hosts] that [text] starts (a typed "www." is ignored), or null.
 * Nothing for blank text, whitespace, or anything that is no longer a bare host (a scheme, path, port, query or login).
 */
fun inlineHostCompletion(text: String, hosts: List<String>): String? {
    if (text.isBlank() || text.any { it.isWhitespace() || it in "/:?#@" }) return null
    val typed = if (text.startsWith("www.", true)) text.drop(4) else text
    if (typed.isEmpty()) return null
    val host = hosts.firstOrNull { it.length > typed.length && it.startsWith(typed, true) } ?: return null
    return text + host.drop(typed.length)
}

/**
 * What [next] added, when it is [previous] with the selection (or the caret) at [selStart]..[selEnd] replaced by new text that
 * ends the field with the caret after it; null for a deletion, an edit in the middle, or a caret elsewhere.
 */
fun insertedAtEnd(previous: String, selStart: Int, selEnd: Int, next: String, caret: Int): String? {
    val start = minOf(selStart, selEnd)
    if (maxOf(selStart, selEnd) != previous.length || caret != next.length || next.length <= start) return null
    return next.substring(start).takeIf { next.startsWith(previous.substring(0, start)) }
}

/** Whether the edit was one typed character (no paste, deletion or autocorrect) that ends the field: only that is completed. */
fun typedKeyAtEnd(previous: String, selStart: Int, selEnd: Int, next: String, caret: Int): Boolean {
    val key = insertedAtEnd(previous, selStart, selEnd, next, caret) ?: return false
    return key.codePointCount(0, key.length) == 1 && key.none(Char::isWhitespace)
}

@Composable
fun AddressSuggestionRows(rows: List<AddressSuggestion>, onSelect: (AddressSuggestion) -> Unit) {
    Column(Modifier.fillMaxWidth().heightIn(max = 224.dp).verticalScroll(rememberScrollState())) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().height(56.dp).clickable { onSelect(row) }.padding(horizontal = ZenSpacing.m),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(when {
                    row.tabId != null -> Icons.Outlined.Tab
                    row.isBookmark -> Icons.Default.Star
                    else -> Icons.Default.History
                }, contentDescription = null)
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
