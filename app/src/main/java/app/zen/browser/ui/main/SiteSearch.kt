/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zen.browser.ui.theme.ZenRadius
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.zenRaised
import app.zen.browser.ui.theme.zenWell
import java.net.URLEncoder

/** A site the address bar can search directly. [template] is https and holds one %s for the encoded query. */
data class SearchSite(val name: String, val aliases: List<String>, val host: String, val template: String)

/** Built in, nothing fetched: no query leaves the phone until the user submits one. */
val SEARCH_SITES: List<SearchSite> = listOf(
    SearchSite("Wikipedia", listOf("wiki"), "wikipedia.org", "https://en.wikipedia.org/w/index.php?search=%s"),
    SearchSite("YouTube", listOf("yt"), "youtube.com", "https://www.youtube.com/results?search_query=%s"),
    SearchSite("GitHub", listOf("gh"), "github.com", "https://github.com/search?q=%s"),
    SearchSite("Amazon", emptyList(), "amazon.com", "https://www.amazon.com/s?k=%s"),
    SearchSite("Reddit", emptyList(), "reddit.com", "https://www.reddit.com/search/?q=%s"),
    SearchSite("Google", emptyList(), "google.com", "https://www.google.com/search?q=%s"),
    SearchSite("Google Maps", listOf("maps"), "maps.google.com", "https://www.google.com/maps/search/%s"),
    SearchSite("Bing", emptyList(), "bing.com", "https://www.bing.com/search?q=%s"),
    SearchSite("DuckDuckGo", listOf("ddg"), "duckduckgo.com", "https://duckduckgo.com/?q=%s"),
    SearchSite("X", listOf("twitter"), "x.com", "https://x.com/search?q=%s"),
    SearchSite("eBay", emptyList(), "ebay.com", "https://www.ebay.com/sch/i.html?_nkw=%s"),
    SearchSite("IMDb", emptyList(), "imdb.com", "https://www.imdb.com/find/?q=%s"),
    SearchSite("Stack Overflow", listOf("stackoverflow"), "stackoverflow.com", "https://stackoverflow.com/search?q=%s"),
    SearchSite("Spotify", emptyList(), "open.spotify.com", "https://open.spotify.com/search/%s"),
    SearchSite("Twitch", emptyList(), "twitch.tv", "https://www.twitch.tv/search?term=%s"),
    SearchSite("Pinterest", emptyList(), "pinterest.com", "https://www.pinterest.com/search/pins/?q=%s"),
    SearchSite("LinkedIn", emptyList(), "linkedin.com", "https://www.linkedin.com/search/results/all/?keywords=%s"),
    SearchSite("Netflix", emptyList(), "netflix.com", "https://www.netflix.com/search?q=%s"),
    SearchSite("MDN", listOf("mdn web docs"), "developer.mozilla.org", "https://developer.mozilla.org/en-US/search?q=%s"),
    SearchSite("npm", emptyList(), "npmjs.com", "https://www.npmjs.com/search?q=%s"),
    SearchSite("Google Play", listOf("play store"), "play.google.com", "https://play.google.com/store/search?q=%s&c=apps"),
    SearchSite("F-Droid", listOf("fdroid"), "f-droid.org", "https://search.f-droid.org/?q=%s"),
    SearchSite("Hacker News", listOf("hn"), "news.ycombinator.com", "https://hn.algolia.com/?q=%s"),
    SearchSite("Etsy", emptyList(), "etsy.com", "https://www.etsy.com/search?q=%s"),
    SearchSite("AliExpress", emptyList(), "aliexpress.com", "https://www.aliexpress.com/wholesale?SearchText=%s"),
    SearchSite("Yelp", emptyList(), "yelp.com", "https://www.yelp.com/search?find_desc=%s"),
    SearchSite("Firefox Add-ons", listOf("addons"), "addons.mozilla.org", "https://addons.mozilla.org/search/?q=%s"),
)

/** Letters needed before a site is offered, so two letters of an ordinary word never show a row. */
const val SITE_SEARCH_MIN_LETTERS = 3

/**
 * The site whose alias [typed] is ("yt"), else the first one whose name or alias it starts (case ignored), or null: at least
 * 3 letters unless it is a whole alias, and no space, so a real address or a sentence is left alone.
 */
fun matchSearchSite(typed: String, sites: List<SearchSite> = SEARCH_SITES): SearchSite? {
    val key = typed.lowercase()
    sites.firstOrNull { key in it.aliases }?.let { return it }
    if (key.length < SITE_SEARCH_MIN_LETTERS || key.any(Char::isWhitespace)) return null
    return sites.firstOrNull { s -> s.name.lowercase().startsWith(key) || s.aliases.any { it.startsWith(key) } }
}

/** The row to offer first: only outside site search. It never changes what Enter does. */
fun offeredSiteRow(typed: String, inSiteSearch: Boolean): SearchSite? =
    if (inSiteSearch) null else matchSearchSite(typed)

/** Whether a suggestion URL belongs to [site]: its host, or a subdomain of it. Site search shows only these, from local history and bookmarks. */
fun belongsToSite(url: String, site: SearchSite): Boolean {
    val host = displayHost(url).lowercase()
    val own = site.host.removePrefix("www.")
    return host == own || host.endsWith(".$own")
}

/** The page that searches [site] for [query]; the site's own front page when the query is blank. Spaces become %20 so path templates work too. */
fun siteSearchUrl(site: SearchSite, query: String): String {
    val q = query.trim()
    if (q.isEmpty()) return "https://${site.host}/"
    return site.template.replace("%s", URLEncoder.encode(q, "UTF-8").replace("+", "%20"))
}

/** The app's own mark for [site], never a fetched or brand-coloured one. */
@Composable
private fun SiteMark(site: SearchSite, size: Dp) {
    val logo = siteLogo(site.host)
    if (logo != null) Icon(painterResource(logo.icon), contentDescription = null, Modifier.size(size))
    else Icon(Icons.Default.Search, contentDescription = null, Modifier.size(size))
}

/** The chip at the start of the field while it searches one site; the 48dp target removes it and returns the name as text. */
@Composable
fun SiteSearchChip(site: SearchSite, onExit: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Searching ${site.name}. Double tap to remove" }
            .clickable(role = Role.Button, onClick = onExit),
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(ZenRadius.pill)
        Row(Modifier.heightIn(min = 32.dp).zenRaised(shape).clip(shape).padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ZenSpacing.xs)) {
            SiteMark(site, 16.dp)
            Text(site.name, Modifier.widthIn(max = 120.dp), style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Default.Close, contentDescription = null, Modifier.size(16.dp))
        }
    }
}

/** The first suggestion row while the typed text starts a site's name; picking it puts the chip in the field. */
@Composable
fun SiteSearchRow(site: SearchSite, onPick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = ZenSpacing.s, vertical = ZenSpacing.xs).height(56.dp)
            .zenWell(shape).clip(shape).clickable(role = Role.Button, onClick = onPick).padding(horizontal = ZenSpacing.m)
            .semantics(mergeDescendants = true) { contentDescription = "Search ${site.name}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ZenSpacing.m),
    ) {
        SiteMark(site, 24.dp)
        Text(buildAnnotatedString {
            append("Search ")
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(site.name) }
        }, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
    }
}
