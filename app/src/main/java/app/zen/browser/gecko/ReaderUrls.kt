/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

private const val READER_PREFIX = "about:reader?"

fun isHttpPage(url: String): Boolean = runCatching {
    val uri = URI(url)
    (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) && !uri.rawAuthority.isNullOrBlank()
}.getOrDefault(false)

/** Decode only web articles. Malformed or nested reader URLs must not disguise an internal page. */
fun readerArticleUrl(url: String): String? {
    if (!url.startsWith(READER_PREFIX)) return null
    val encoded = url.substringAfter('?').substringBefore('#').split('&')
        .firstOrNull { it.substringBefore('=') == "url" }?.substringAfter('=', "") ?: return null
    val article = runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrNull()
        ?.takeIf(::isHttpPage) ?: return null
    // ReaderMode.getOriginalUrl also resolves an outer fragment against the article URL.
    return if ('#' in url) article.substringBefore('#') + "#" + url.substringAfter('#') else article
}

fun readerUrl(url: String): String? {
    val article = readerArticleUrl(url) ?: url
    if (!isHttpPage(article)) return null
    return READER_PREFIX + "url=" + URLEncoder.encode(article, "UTF-8").replace("+", "%20")
}

/** The article is used in the address editor, sharing, bookmarks and persisted tab metadata. */
fun articleUrl(url: String): String = readerArticleUrl(url) ?: url
