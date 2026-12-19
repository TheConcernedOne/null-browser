/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.content.Intent

/** What Zen does with text another app sent it (Share sheet or the text-selection menu). */
sealed interface IncomingTarget {
    data class Open(val url: String) : IncomingTarget
    data class Search(val text: String) : IncomingTarget
    data object Ignore : IncomingTarget
}

/** Shared text is cut to this for searching and bare addresses: a search with more is useless. */
internal const val INCOMING_TEXT_LIMIT = 2_000

/** Only this much shared text is scanned for a link, and a link longer than [INCOMING_URL_LIMIT] is searched, never opened cut. */
internal const val INCOMING_SCAN_LIMIT = 100_000
internal const val INCOMING_URL_LIMIT = 8_192

// \S alone would swallow a non-breaking space, common in copied web text.
private val httpUrl = Regex("https?://[^\\s\\u00A0\\u2007\\u202F]+", RegexOption.IGNORE_CASE)

/**
 * Decides what to do with an incoming `ACTION_SEND` ([sendText] = `EXTRA_TEXT`) or `ACTION_PROCESS_TEXT`
 * ([processText] = `EXTRA_PROCESS_TEXT`). Only http(s) URLs are ever opened, using the address-bar rules
 * ([classifyAddressInput]); everything else, including `javascript:`, `file:` and `moz-extension:` text, is searched.
 * `ACTION_VIEW` and any other action are not handled here ([Ignore]).
 */
fun incomingIntentTarget(action: String?, sendText: CharSequence?, processText: CharSequence?): IncomingTarget {
    val raw = when (action) {
        Intent.ACTION_SEND -> sendText
        Intent.ACTION_PROCESS_TEXT -> processText
        else -> return IncomingTarget.Ignore
    }
    val trimmed = raw?.toString()?.trim().orEmpty()
    if (trimmed.isEmpty()) return IncomingTarget.Ignore
    val text = trimmed.take(INCOMING_TEXT_LIMIT).trimEnd()
    // The engine does not matter here: it only matters when the input is a search.
    fun openable(candidate: String): String? =
        (classifyAddressInput(candidate, SearchEngine.DUCKDUCKGO, null) as? AddressIntent.Navigate)
            ?.url?.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
    // Look for the link in the uncut text (S7): cutting first opened a long URL truncated.
    val scanned = trimmed.take(INCOMING_SCAN_LIMIT)
    val match = httpUrl.find(scanned)
    if (match != null) {
        val cutByTheScanLimit = match.range.last + 1 == scanned.length && scanned.length < trimmed.length
        if (cutByTheScanLimit || match.value.length > INCOMING_URL_LIMIT) return IncomingTarget.Search(text)
        stripTrailingPunctuation(match.value).let(::openable)?.let { return IncomingTarget.Open(it) }
    }
    // A single bare address such as example.com; never from text that was cut.
    if (trimmed.length <= INCOMING_TEXT_LIMIT) openable(text)?.let { return IncomingTarget.Open(it) }
    return IncomingTarget.Search(text)
}

/** "See https://example.com." and "(https://example.com)" should open the address, not the punctuation. */
private fun stripTrailingPunctuation(url: String): String {
    var end = url.trimEnd('.', ',', ';', ':', '!', '?', '"', '\'', '>', ']', '}')
    if (end.endsWith(")") && '(' !in end) end = end.dropLast(1).trimEnd('.', ',', ';', ':', '!', '?')
    return end
}
