/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import java.net.URI
import java.net.URLDecoder

// Essentials: up to 8 sites with a fixed place on every surface. Each one is a tab that left the tab list, with the
// page it stands for in [Tab.homeUrl]. Pure helpers, so the rules are unit-tested.

const val MAX_ESSENTIALS = 8

/** The normal (not private) open tabs, split once so no surface can show a tab in both places. */
data class OpenTabs(
    val normal: List<Tab> = emptyList(),
    val essentials: List<Tab> = emptyList(),
    /** False until the database answers, so a start doesn't flash the "no Essentials yet" page. */
    val loaded: Boolean = true,
) {
    val all: List<Tab> get() = essentials + normal

    /** Built with the lists, off the UI's composition. */
    val tiles: List<EssentialTile> = essentialTiles(essentials)
}

/** [tabs] in stored order. Normal tabs come out in tab manager order (pinned first). */
internal fun splitEssentials(tabs: List<Tab>): OpenTabs {
    val (essentials, normal) = tabs.partition { it.isEssential }
    // Addresses saved before the sanitiser existed may still hold one-time codes.
    return OpenTabs(pinnedFirst(normal), essentials.map { t -> t.homeUrl?.let { t.copy(homeUrl = withoutOneTimeParams(it)) } ?: t })
}

/** Only http and https pages can be Essentials. Prefix check, because real page addresses often fail URI parsing. */
internal fun isWebPage(url: String): Boolean =
    (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) &&
        displayHost(url).isNotEmpty()

internal fun canBeEssential(tab: Tab): Boolean = !tab.isIncognito && !tab.isEssential && isWebPage(tab.url)

/** Open tabs the Add list offers, most recently used first. */
internal fun essentialCandidates(normalTabs: List<Tab>): List<Tab> =
    normalTabs.filter(::canBeEssential).sortedByDescending { it.lastAccessed }

/**
 * [tabId] becomes the last Essential, leaving its pin and group. [liveUrl] is what its page shows now, which the
 * stored address can lag behind. Null when it can't be added or all places are taken.
 */
internal fun withEssential(open: OpenTabs, tabId: String, liveUrl: String? = null): OpenTabs? {
    if (open.essentials.size >= MAX_ESSENTIALS) return null
    val tab = open.normal.firstOrNull { it.id == tabId } ?: return null
    val home = withoutOneTimeParams(pastGoogleSignIn(listOfNotNull(liveUrl, tab.url).firstOrNull(::isWebPage) ?: return null))
    return OpenTabs(
        normal = open.normal.filter { it.id != tabId },
        essentials = open.essentials + tab.copy(isEssential = true, homeUrl = home, isPinned = false, parentId = null),
    )
}

/**
 * Gmail and the like, opened while signed out, are a sign-in page that names the site it leads to: that site is meant.
 * Only Google's own sites are followed.
 */
internal fun pastGoogleSignIn(url: String): String {
    if (!url.startsWith("https://accounts.google.com/", ignoreCase = true)) return url
    val next = url.substringBefore('#').substringAfter('?', "").split('&')
        .firstOrNull { it.startsWith("continue=") }?.substringAfter('=') ?: return url
    val target = runCatching { URLDecoder.decode(next, "UTF-8") }.getOrNull() ?: return url
    // Strict: anything odd in the address (a user name, a backslash) is refused, not guessed at.
    val uri = runCatching { URI(target) }.getOrNull() ?: return url
    val host = uri.host?.lowercase() ?: return url
    val google = (GOOGLE_SITES + "youtube.com").any { host == it || host.endsWith(".$it") }
    return if (google && uri.scheme == "https" && uri.rawAuthority.equals(host, ignoreCase = true) && host != "accounts.google.com") target else url
}

/** Always one-time or tracking. */
private val ONE_TIME_PARAMS = setOf(
    "fbclid", "gclid", "dclid", "msclkid", "yclid", "igshid", "mc_eid", "_ga", "_gl",
    "session_state", "token", "access_token", "id_token", "refresh_token", "oauth_token", "oauth_verifier", "ticket", "otp",
)
/** Reddit's bot check sends the browser through `?solution=…&js_challenge=1&jsc_token=…&jsc_orig_r=…`, then `?captcha=1`. Names too generic for other sites. */
private val REDDIT_CHALLENGE_PARAMS = setOf("solution", "js_challenge", "jsc_token", "jsc_orig_r", "captcha")
private fun isRedditHost(url: String): Boolean {
    val host = runCatching { URI(url.substringBefore('#')).host }.getOrNull()?.lowercase() ?: return false
    return host == "reddit.com" || host.endsWith(".reddit.com") || host == "redd.it"
}
/** Ordinary page filters too (`?state=CA`): dropped only next to a sign-in callback marker. */
private val AMBIGUOUS_PARAMS = setOf("code", "state", "nonce")
private val CALLBACK_MARKERS = setOf("session_state", "id_token", "access_token", "oauth_verifier") + "code"

private fun paramName(field: String): String =
    runCatching { URLDecoder.decode(field.substringBefore('='), "UTF-8") }.getOrDefault(field.substringBefore('=')).lowercase()

/**
 * An Essential's saved address must not carry one-time sign-in codes, tokens or click trackers: they would be replayed
 * on every open. Only those well-known parameters (and a fragment holding a token) go; the rest stay so the page opens.
 * Names are matched percent-decoded; kept fields stay as written.
 */
internal fun withoutOneTimeParams(url: String): String {
    val noFragment = url.substringBefore('#')
    val fragment = url.substringAfter('#', "")
    // shortcut: the fragment is dropped whole when it holds a token (implicit OAuth), otherwise kept.
    val keepFragment = fragment.isNotEmpty() && fragment.split('&').none { paramName(it) in ONE_TIME_PARAMS }
    val base = noFragment.substringBefore('?')
    val fields = noFragment.substringAfter('?', "").split('&').filter { it.isNotEmpty() }
    val names = fields.map(::paramName)
    // "code" and "state" together are an OAuth callback; either alone is a page's own filter.
    val reddit = isRedditHost(url)
    val callback = names.any { it in CALLBACK_MARKERS && it != "code" } || ("code" in names && "state" in names)
    val kept = fields.filterIndexed { i, _ ->
        val k = names[i]
        k !in ONE_TIME_PARAMS && !(reddit && k in REDDIT_CHALLENGE_PARAMS) && !k.startsWith("utm_") && !(callback && k in AMBIGUOUS_PARAMS)
    }
    return base + (if (kept.isEmpty()) "" else "?" + kept.joinToString("&")) + (if (keepFragment) "#$fragment" else "")
}

/** [tabId] becomes the first unpinned tab. */
internal fun withoutEssential(open: OpenTabs, tabId: String): OpenTabs? {
    val tab = open.essentials.firstOrNull { it.id == tabId } ?: return null
    val (pinned, others) = open.normal.partition { it.isPinned }
    return OpenTabs(
        normal = pinned + tab.copy(isEssential = false, homeUrl = null, isPinned = false, parentId = null) + others,
        essentials = open.essentials.filter { it.id != tabId },
    )
}

/**
 * Puts the tab back where [before] had it: as an Essential, pinned, in its group (if that still exists) or plain.
 * [order] is every id before the change; tabs opened since then go last.
 */
internal fun withEssentialUndone(open: OpenTabs, before: Tab, order: List<String>, groupIds: Set<String>): OpenTabs? {
    val tab = open.all.firstOrNull { it.id == before.id } ?: return null
    if (tab.isEssential == before.isEssential) return null
    if (before.isEssential && open.essentials.size >= MAX_ESSENTIALS) return null
    val restored = tab.copy(
        isEssential = before.isEssential, homeUrl = before.homeUrl, isPinned = before.isPinned,
        parentId = before.parentId?.takeIf { it in groupIds },
    )
    val essentials = open.essentials.filter { it.id != tab.id }
    val (pinned, others) = open.normal.filter { it.id != tab.id }.partition { it.isPinned }
    // Behind the nearest tab that used to come before it, so moves made since then stay.
    val earlier = order.takeWhile { it != tab.id }
    fun List<Tab>.withRestored(): List<Tab> {
        val previous = earlier.lastOrNull { id -> any { it.id == id } }
        return toMutableList().apply { add(indexOfFirst { it.id == previous } + 1, restored) }
    }
    return when {
        restored.isEssential -> OpenTabs(pinned + others, essentials.withRestored())
        restored.isPinned -> OpenTabs(pinned.withRestored() + others, essentials)
        else -> OpenTabs(pinned + others.withRestored(), essentials)
    }
}

/** Moves [tabId] one place earlier (-1) or later (1). Null at either end. */
internal fun movedEssential(open: OpenTabs, tabId: String, step: Int): OpenTabs? {
    val from = open.essentials.indexOfFirst { it.id == tabId }
    val to = from + step
    if (from < 0 || to !in open.essentials.indices) return null
    return open.copy(essentials = open.essentials.toMutableList().apply { add(to, removeAt(from)) })
}

/** What a tile shows. All of it comes from the home page except [title] and [url], which follow the live tab. */
data class EssentialTile(
    val id: String,
    val label: String,
    val title: String,
    val host: String,
    val address: String,
    val url: String,
    val avatar: SiteAvatar,
    val logo: SiteLogo? = null,
)

internal fun essentialTiles(tabs: List<Tab>): List<EssentialTile> {
    val labels = essentialLabels(tabs.map { displayHost(it.homeUrl ?: it.url) })
    return tabs.mapIndexed { i, tab -> essentialTile(tab, labels[i]) }
}

private fun essentialTile(tab: Tab, label: String): EssentialTile {
    val home = tab.homeUrl ?: tab.url
    val host = displayHost(home)
    return EssentialTile(
        id = tab.id,
        label = label,
        title = tab.title.ifBlank { host },
        host = host,
        address = suggestionDisplayUrl(home),
        url = tab.url,
        avatar = siteAvatar(home, tab.title).let { avatar ->
            label.firstOrNull { it.isLetterOrDigit() }?.let { avatar.copy(letter = it.uppercase()) } ?: avatar
        },
        logo = siteLogo(host),
    )
}

/** The tray's search over the tiles: like a tab, by title or address, plus its name and home page. */
internal fun filterEssentials(tiles: List<EssentialTile>, query: String): List<EssentialTile> {
    val term = query.trim()
    return if (term.isEmpty()) tiles else tiles.filter { tile ->
        listOf(tile.label, tile.title, tile.address, tile.url).any { it.contains(term, ignoreCase = true) }
    }
}

private val hostPrefixes = setOf("www", "m", "mobile")
private val secondLevelEndings = setOf("co", "com", "org", "net", "gov", "ac", "edu")

/**
 * Short names for [hosts], so they fit a tile: "news.bbc.co.uk" is "bbc", and a well-known site has its own spelling.
 * Sites that share a name use the part that tells them apart ("docs.example.com" is "docs"), or else the whole host.
 */
internal fun essentialLabels(hosts: List<String>): List<String> {
    val names = hosts.map { siteLogo(it)?.name ?: siteParts(it).last() }
    val parts = names.unlessShared(hosts.map { siteParts(it).first() })
    return parts.unlessShared(hosts)
}

/** Each name that appears once stays; the others come from [fallback]. */
private fun List<String>.unlessShared(fallback: List<String>): List<String> {
    val counts = groupingBy { it }.eachCount()
    return mapIndexed { i, name -> if (counts.getValue(name) > 1) fallback[i] else name }
}

/** A [displayHost] without www. and the ending: the subdomains, then the site's own name. */
private fun siteParts(host: String): List<String> {
    val name = host.lowercase()
    var labels = name.split('.').filter { it.isNotEmpty() }
    // An IP address has no ending to drop.
    if (labels.size < 2 || name.startsWith('[') || labels.all { part -> part.all { it.isDigit() } }) return listOf(name)
    while (labels.size > 2 && labels.first() in hostPrefixes) labels = labels.drop(1)
    val country = labels.last().length == 2
    labels = labels.dropLast(1)
    if (country && labels.size > 1 && labels.last() in secondLevelEndings) labels = labels.dropLast(1)
    return labels
}

/** The most tiles in a row: fewer at large text, so names keep their room. */
internal fun essentialColumns(fontScale: Float): Int = when {
    fontScale >= 2f -> 2
    fontScale >= 1.3f -> 3
    else -> 4
}

/**
 * Tiles in each row, so every row is full: one tile is one wide button, two share the row, five are three and two.
 * The shorter row comes last, because its bigger tiles are then the ones nearest the thumb.
 */
internal fun essentialRows(count: Int, columns: Int): List<Int> {
    if (count == 0) return emptyList()
    val rows = (count + columns - 1) / columns
    return List(rows) { row -> count / rows + if (row < count % rows) 1 else 0 }
}
