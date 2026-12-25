/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Bookmark
import app.zen.browser.model.HistoryEntry
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.random.Random

/** Pins the ranking order against the pre-optimisation comparators and prints before/after timings. */
class AddressSuggestionsRankingTest {
    // Reference: the ranking exactly as it was before the host-prefix key was precomputed.
    private fun oldBookmarks(text: String, bookmarks: List<Bookmark>) =
        bookmarks.filter { it.url.contains(text, true) || it.title.contains(text, true) }
            .sortedWith(compareByDescending<Bookmark> { displayHost(it.url).startsWith(text, true) }
                .thenByDescending { it.createdAt }.thenBy { it.url })

    private fun oldHistory(text: String, history: List<HistoryEntry>) =
        history.filter { it.url.contains(text, true) || it.title.orEmpty().contains(text, true) }
            .sortedWith(compareByDescending<HistoryEntry> { displayHost(it.url).startsWith(text, true) }
                .thenByDescending { it.visitCount }.thenByDescending { it.lastVisitedAt }.thenBy { it.url })

    private val hosts = listOf("git", "github", "gitlab", "www.git", "example", "www.example", "a.test", "Gizmo", "localhost:8080")
    private fun url(r: Random) = "https://${hosts[r.nextInt(hosts.size)]}${r.nextInt(40)}.com/${r.nextInt(5)}"

    private fun data(seed: Int, n: Int): Pair<List<Bookmark>, List<HistoryEntry>> {
        val r = Random(seed)
        val bookmarks = List(n) { Bookmark(url(r), if (r.nextBoolean()) "Git note ${r.nextInt(9)}" else "", r.nextLong(0, 50)) }
            .distinctBy { it.url }
        val history = List(n) { HistoryEntry(url(r), if (r.nextBoolean()) "git page" else null, r.nextLong(0, 50), r.nextInt(1, 6)) }
            .distinctBy { it.url }
        return bookmarks to history
    }

    @Test fun rankingMatchesThePreOptimisationOrderIncludingTies() {
        for (seed in 1..20) {
            val (bookmarks, history) = data(seed, 300)
            for (q in listOf("g", "git", "GIT", "www.git", "exam", "gi", "x", "a.t", "loc")) {
                val expected = oldBookmarks(q, bookmarks).map { AddressSuggestion(it.url, it.title.ifBlank { displayHost(it.url) }, isBookmark = true) } +
                    oldHistory(q, history).map { AddressSuggestion(it.url, it.title.orEmpty().ifBlank { displayHost(it.url) }) }
                val actual = addressSuggestions(q, emptyList(), history, false, limit = Int.MAX_VALUE, bookmarks = bookmarks)
                assertEquals("seed=$seed q=$q", expected.distinctBy { it.url }, actual.rows)
                val completion = (oldBookmarks(q, bookmarks).map { it.url } + oldHistory(q, history).map { it.url }).firstOrNull()
                assertEquals("completion seed=$seed q=$q", completion?.let(::displayHost), actual.completionHosts.firstOrNull())
            }
        }
    }

    /** To be measured, opt-in (ZEN_BENCH=1): prints old vs new ranking time on this machine. */
    @Test fun rankingTimingOldVersusNew() {
        assumeTrue(System.getenv("ZEN_BENCH") != null)
        val (bookmarks, history) = data(7, 3000)
        repeat(3) { oldBookmarks("g", bookmarks); oldHistory("g", history); addressSuggestions("g", emptyList(), history, false, bookmarks = bookmarks) }
        fun ms(block: () -> Unit): Double { val t = System.nanoTime(); repeat(20) { block() }; return (System.nanoTime() - t) / 20e6 }
        val old = ms { oldBookmarks("g", bookmarks); oldHistory("g", history) }
        val new = ms { addressSuggestions("g", emptyList(), history, false, bookmarks = bookmarks) }
        println("ZEN-BENCH ranking ${bookmarks.size} bookmarks + ${history.size} history rows, query 'g': old=%.2f ms, new=%.2f ms".format(old, new))
    }
}
