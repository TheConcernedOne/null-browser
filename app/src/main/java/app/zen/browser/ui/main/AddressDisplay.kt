/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.gecko.articleUrl

private val trailingPort = Regex(":[0-9]*$")

/** Keep the host's original case and any brackets around an IPv6 address. */
fun displayHost(pageUrl: String): String {
    val url = articleUrl(pageUrl)
    if (url == "about:blank") return ""
    if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
        return url
    }

    val host = url.substringAfter("://")
        .takeWhile { it != '/' && it != '?' && it != '#' }
        .substringAfterLast('@')
        .replace(trailingPort, "")
    return if (host.startsWith("www.", ignoreCase = true)) host.drop(4) else host
}

fun isSecureUrl(url: String): Boolean = articleUrl(url).startsWith("https:", ignoreCase = true)
