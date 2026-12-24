/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import java.net.IDN
import java.net.URI
import java.util.Locale

/** Sites remembered for the desktop layout; the oldest is dropped past this many. */
const val MAX_DESKTOP_SITES = 500

/** The key a site is remembered under: lowercase host without `www.` and port, punycode for IDN. Null for non-http(s) or no host. */
fun siteKey(url: String?): String? {
    if (url == null) return null
    val uri = try { URI(url.trim()) } catch (_: Exception) { return null }
    if (uri.scheme?.lowercase(Locale.ROOT) !in setOf("http", "https")) return null
    val host = (uri.host ?: return null).lowercase(Locale.ROOT).removePrefix("www.").trimEnd('.')
    if (host.isEmpty()) return null
    return try { IDN.toASCII(host) } catch (_: Exception) { null }
}

/**
 * Desktop or mobile for a page on [host]. [override] is a choice made in a private tab for this page's host:
 * it wins for that tab, and is never saved.
 */
fun desiredDesktop(sites: List<String>, host: String?, override: Boolean?): Boolean =
    override ?: (host != null && host in sites)

/** Private tabs read the list but never write to it. */
fun shouldSaveDesktopChoice(isPrivate: Boolean, host: String?): Boolean = !isPrivate && host != null

fun parseDesktopSites(stored: String): List<String> = stored.split('\n').map(String::trim).filter(String::isNotEmpty).distinct()

/** The list with [host] on (moved to the end, the newest) or off; capped at [MAX_DESKTOP_SITES], oldest dropped. */
fun desktopSitesWith(sites: List<String>, host: String, enabled: Boolean): List<String> {
    val rest = sites.filterNot { it == host }
    return if (enabled) (rest + host).takeLast(MAX_DESKTOP_SITES) else rest
}
