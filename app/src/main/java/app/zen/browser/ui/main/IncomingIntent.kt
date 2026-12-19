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

/** Shared text is cut here before parsing: a search URL with more is useless, and it bounds the work. */
internal const val INCOMING_TEXT_LIMIT = 2_000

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
    val text = raw?.toString()?.take(INCOMING_TEXT_LIMIT)?.trim().orEmpty()
    if (text.isEmpty()) return IncomingTarget.Ignore
    // The engine does not matter here: it only matters when the input is a search.
    fun openable(candidate: String): String? =
        (classifyAddressInput(candidate, SearchEngine.DUCKDUCKGO, null) as? AddressIntent.Navigate)
            ?.url?.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
    httpUrl.find(text)?.value?.let(::stripTrailingPunctuation)?.let(::openable)?.let { return IncomingTarget.Open(it) }
    openable(text)?.let { return IncomingTarget.Open(it) } // a single bare address such as example.com
    return IncomingTarget.Search(text)
}

/** "See https://example.com." and "(https://example.com)" should open the address, not the punctuation. */
private fun stripTrailingPunctuation(url: String): String {
    var end = url.trimEnd('.', ',', ';', ':', '!', '?', '"', '\'', '>', ']', '}')
    if (end.endsWith(")") && '(' !in end) end = end.dropLast(1).trimEnd('.', ',', ';', ':', '!', '?')
    return end
}
