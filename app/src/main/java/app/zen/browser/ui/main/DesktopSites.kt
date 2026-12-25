/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import java.net.IDN
import java.util.Locale

/** Sites remembered for the desktop layout; the oldest is dropped past this many. */
const val MAX_DESKTOP_SITES = 500

/** The key a site is remembered under: lowercase host without `www.` and port, punycode for IDN. Null for non-http(s) or no host. */
fun siteKey(url: String?): String? {
    // java.net.URI rejects non-ASCII hosts, so the authority is cut out by hand.
    val match = SCHEME_AND_AUTHORITY.find(url?.trim() ?: return null) ?: return null
    val authority = match.groupValues[2].substringAfterLast('@')
    val host = (if (authority.startsWith("[")) authority.substringBefore(']', "").let { if (it.isEmpty()) "" else "$it]" }
        else authority.substringBefore(':')).lowercase(Locale.ROOT).removePrefix("www.").trimEnd('.')
    if (host.isEmpty() || host.any { it.isWhitespace() }) return null
    return try { IDN.toASCII(host) } catch (_: Exception) { null }
}

private val SCHEME_AND_AUTHORITY = Regex("^(https?)://([^/?#]*)", RegexOption.IGNORE_CASE)

/**
 * Desktop or mobile for a page on [host]. [override] is a choice made in a private or locked tab for this page's host:
 * it wins for that tab, and is never saved.
 */
fun desiredDesktop(sites: List<String>, host: String?, override: Boolean?): Boolean =
    override ?: (host != null && host in sites)

/**
 * The mode to switch to when a page's location is reported, or null for no change. A page back from the back/forward
 * cache passes no load request, so this is where its site's layout is applied. No reload: the page keeps the layout it
 * was cached with (a reload would lose its scroll and form input), and the next load or reload uses the new mode.
 */
fun desktopAfterLocation(desired: Boolean, current: Boolean): Boolean? = desired.takeIf { it != current }

/** Private and locked tabs ([isSecret]) read the list but never write to it: Settings and backups show it. */
fun shouldSaveDesktopChoice(isSecret: Boolean, host: String?): Boolean = !isSecret && host != null

fun parseDesktopSites(stored: String): List<String> = stored.split('\n').map(String::trim).filter(String::isNotEmpty).distinct()

/** The list with [host] on (moved to the end, the newest) or off; capped at [MAX_DESKTOP_SITES], oldest dropped. */
fun desktopSitesWith(sites: List<String>, host: String, enabled: Boolean): List<String> {
    val rest = sites.filterNot { it == host }
    return if (enabled) (rest + host).takeLast(MAX_DESKTOP_SITES) else rest
}
