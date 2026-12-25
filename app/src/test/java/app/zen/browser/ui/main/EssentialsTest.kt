/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import app.zen.browser.prefs.CloseInactiveTabs
import app.zen.browser.ui.settings.openTabsSummary
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Essentials rules: what can be added, order, undo, labels, columns, and which surfaces leave them alone. */
class EssentialsTest {
    private fun page(id: String, pinned: Boolean = false, group: String? = null) =
        Tab(id = id, url = "https://$id.example/", title = id, isPinned = pinned, parentId = group, lastAccessed = 1)
    private fun essential(id: String) = page(id).copy(isEssential = true, homeUrl = "https://$id.example/")
    private fun ids(tabs: List<Tab>) = tabs.map { it.id }
    private fun essentials(count: Int) = List(count) { essential("e$it") }

    // Splitting

    @Test fun splitKeepsBothOrdersAndPutsPinnedTabsFirst() {
        val open = splitEssentials(listOf(page("a"), essential("e1"), page("p", pinned = true), essential("e2")))
        assertEquals(listOf("p", "a"), ids(open.normal))
        assertEquals(listOf("e1", "e2"), ids(open.essentials))
        assertEquals(listOf("e1", "e2"), open.tiles.map { it.id })
        assertEquals(listOf("e1", "e2", "p", "a"), ids(open.all))
    }

    // Adding

    @Test fun addingMovesTheTabToTheEndWithItsPageAsHome() {
        val after = withEssential(OpenTabs(listOf(page("a"), page("b")), listOf(essential("e"))), "a")!!
        assertEquals(listOf("b"), ids(after.normal))
        assertEquals(listOf("e", "a"), ids(after.essentials))
        assertEquals("https://a.example/", after.essentials.last().homeUrl)
        assertTrue(after.essentials.last().isEssential)
    }

    @Test fun theLivePageIsTheHomePageWhenItIsAWebPage() {
        val open = OpenTabs(listOf(page("a")))
        assertEquals("https://a.example/now", withEssential(open, "a", "https://a.example/now")!!.essentials.single().homeUrl)
        assertEquals("https://a.example/", withEssential(open, "a", "about:blank")!!.essentials.single().homeUrl)
    }

    @Test fun addingLeavesPinAndGroup() {
        for (tab in listOf(page("a", pinned = true), page("a", group = "g"))) {
            assertEquals("https://a.example/p?id=7", withoutOneTimeParams("https://a.example/p?%63ode=abc&state=q&%75tm_source=x&id=7"))
        assertEquals("https://a.example/locations?state=CA", withoutOneTimeParams("https://a.example/locations?state=CA"))
        assertEquals("https://a.example/f?code=A1", withoutOneTimeParams("https://a.example/f?code=A1"))
        assertEquals("https://a.example/", withoutOneTimeParams("https://a.example/?state=CA&id_token=x"))
        assertEquals("https://old.example/x?k=1", splitEssentials(listOf(essential("o").copy(homeUrl = "https://old.example/x?code=1&state=2&k=1"))).essentials.single().homeUrl)
        val added = withEssential(OpenTabs(listOf(tab)), "a")!!.essentials.single()
            assertFalse(added.isPinned)
            assertNull(added.parentId)
        }
    }

    @Test fun addingTheLastTabLeavesNone() {
        val after = withEssential(OpenTabs(listOf(page("a"))), "a")!!
        assertTrue(after.normal.isEmpty())
        assertEquals(0, visibleTabCount(after.normal, onEssential = true))
        assertEquals(1, visibleTabCount(after.normal))
    }

    @Test fun eightIsTheLimit() {
        assertNotNull(withEssential(OpenTabs(listOf(page("a")), essentials(7)), "a"))
        assertNull(withEssential(OpenTabs(listOf(page("a")), essentials(8)), "a"))
    }

    @Test fun onlyWebPagesInNormalTabsCanBeAdded() {
        assertTrue(canBeEssential(page("a")))
        assertTrue(canBeEssential(page("a").copy(url = "HTTP://a.example/?q=a|b")))
        for (url in listOf(NEW_TAB_URL, "about:config", "file:///a", "moz-extension://a/b", "https://", "")) {
            assertFalse(url, canBeEssential(page("a").copy(url = url)))
            assertNull(url, withEssential(OpenTabs(listOf(page("a").copy(url = url))), "a"))
        }
        assertFalse(canBeEssential(page("a").copy(isIncognito = true)))
        assertFalse(canBeEssential(essential("a")))
    }

    @Test fun candidatesAreAddableTabsNewestFirst() {
        val tabs = listOf(page("old"), Tab(id = "blank"), page("new").copy(lastAccessed = 9), page("mid", pinned = true).copy(lastAccessed = 5))
        assertEquals(listOf("new", "mid", "old"), ids(essentialCandidates(tabs)))
    }

    // Removing

    @Test fun removingMakesItTheFirstUnpinnedTabOnItsLivePage() {
        val moved = essential("e").copy(url = "https://elsewhere.example/")
        val after = withoutEssential(OpenTabs(listOf(page("p", pinned = true), page("a")), listOf(moved)), "e")!!
        assertEquals(listOf("p", "e", "a"), ids(after.normal))
        val tab = after.normal[1]
        assertFalse(tab.isEssential)
        assertNull(tab.homeUrl)
        assertEquals("https://elsewhere.example/", tab.url)
        assertTrue(after.essentials.isEmpty())
    }

    @Test fun removingAnUnknownTabChangesNothing() = assertNull(withoutEssential(OpenTabs(listOf(page("a"))), "a"))

    // Undo

    private fun undoAdd(before: OpenTabs, id: String, groups: Set<String> = setOf("g")): OpenTabs? =
        withEssentialUndone(withEssential(before, id)!!, before.all.first { it.id == id }, ids(before.all), groups)

    @Test fun undoingAnAddRestoresPinGroupAndPlace() {
        val before = OpenTabs(listOf(page("p1", pinned = true), page("p2", pinned = true), page("a"), page("b", group = "g"), page("c")))
        assertEquals(before, undoAdd(before, "p1"))
        assertEquals(before, undoAdd(before, "b"))
    }

    @Test fun undoingAnAddDoesNotReturnToADeletedGroup() {
        val before = OpenTabs(listOf(page("a"), page("b", group = "g")))
        assertNull(undoAdd(before, "b", groups = emptySet())!!.normal.first { it.id == "b" }.parentId)
    }

    @Test fun undoingARemovalRestoresHomeAndPlace() {
        val before = OpenTabs(listOf(page("a")), essentials(3))
        val removed = withoutEssential(before, "e1")!!
        assertEquals(before, withEssentialUndone(removed, before.essentials[1], ids(before.all), emptySet()))
    }

    @Test fun undoKeepsTheLivePageAndPutsNewerTabsLast() {
        val before = OpenTabs(listOf(page("a"), page("b")))
        val added = withEssential(before, "a")!!
        val since = OpenTabs(added.normal + page("new"), added.essentials.map { it.copy(url = "https://a.example/deep") })
        val undone = withEssentialUndone(since, before.normal[0], ids(before.all), emptySet())!!
        assertEquals(listOf("a", "b", "new"), ids(undone.normal))
        assertEquals("https://a.example/deep", undone.normal[0].url)
    }

    @Test fun undoKeepsMovesMadeSince() {
        val before = OpenTabs(listOf(page("a")), essentials(4))
        val moved = movedEssential(withoutEssential(before, "e1")!!, "e3", -1)!!
        assertEquals(listOf("e0", "e3", "e2"), ids(moved.essentials))
        assertEquals(
            listOf("e0", "e1", "e3", "e2"),
            ids(withEssentialUndone(moved, before.essentials[1], ids(before.all), emptySet())!!.essentials),
        )
    }

    @Test fun privateSuggestionsLeaveEssentialsOut() {
        val tabs = listOf(essential("mail"), page("mailing"))
        fun shown(isPrivate: Boolean) = addressSuggestions("mail", tabs, emptyList(), isPrivate).rows.size
        assertEquals(2, shown(isPrivate = false))
        assertEquals(1, shown(isPrivate = true))
    }

    @Test fun undoDoesNothingWhenClosedDoneOrFull() {
        val before = OpenTabs(listOf(page("a")), essentials(8))
        val removed = withoutEssential(before, "e0")!!
        val refilled = withEssential(removed, "a")!!
        assertNull(withEssentialUndone(refilled, before.essentials[0], ids(before.all), emptySet()))
        assertNull(withEssentialUndone(before, before.essentials[0], ids(before.all), emptySet()))
        assertNull(withEssentialUndone(OpenTabs(), before.essentials[0], ids(before.all), emptySet()))
    }

    // Order

    @Test fun movesOnePlaceAndStopsAtTheEnds() {
        val open = OpenTabs(essentials = essentials(3))
        assertEquals(listOf("e1", "e0", "e2"), ids(movedEssential(open, "e0", 1)!!.essentials))
        assertEquals(listOf("e0", "e2", "e1"), ids(movedEssential(open, "e2", -1)!!.essentials))
        assertNull(movedEssential(open, "e0", -1))
        assertNull(movedEssential(open, "e2", 1))
        assertNull(movedEssential(open, "gone", 1))
    }

    // Tiles

    @Test fun tileShowsTheHomePageAfterTheTabMovedOn() {
        val tile = essentialTiles(listOf(
            Tab(id = "e", title = "Login", url = "https://accounts.other.org/x", isEssential = true, homeUrl = "https://www.mail.example.com/inbox/"),
        )).single()
        assertEquals("example", tile.label)
        assertEquals("mail.example.com", tile.host)
        assertEquals("mail.example.com/inbox", tile.address)
        assertEquals("Login", tile.title)
        assertEquals("E", tile.avatar.letter)
        assertEquals("mail.example.com", essentialTiles(listOf(essential("x").copy(homeUrl = "https://mail.example.com/", title = " "))).single().title)
    }

    @Test fun labels() {
        val expected = mapOf(
            "example.com" to "example", "docs.example.com" to "example", "m.example.com" to "example",
            "news.bbc.co.uk" to "bbc", "bbc.co.uk" to "bbc", "m.co" to "m", "x.com" to "X", "gov.uk" to "gov",
            "en.wikipedia.org" to "Wikipedia", "github.com" to "GitHub", "Example.COM" to "example",
            "localhost" to "localhost", "192.168.1.10" to "192.168.1.10", "[::1]" to "[::1]", "" to "",
        )
        expected.forEach { (host, label) -> assertEquals(host, label, essentialLabels(listOf(host)).single()) }
    }

    @Test fun sitesThatShareANameUseTheSubdomain() {
        assertEquals(
            listOf("docs", "blog", "example.org", "example.net", "Gmail", "Calendar", "Proton Mail"),
            essentialLabels(
                listOf("docs.site.com", "blog.site.com", "example.org", "example.net", "mail.google.com", "calendar.google.com", "mail.proton.me"),
            ),
        )
    }

    @Test fun aSignInPageStandsForTheSiteItLeadsTo() {
        val signIn = "https://accounts.google.com/v3/signin/identifier?flow=x&continue="
        assertEquals("https://mail.google.com/mail/u/0/", pastGoogleSignIn(signIn + "https%3A%2F%2Fmail.google.com%2Fmail%2Fu%2F0%2F&hl=en"))
        assertEquals("https://mail.google.com/mail/u/0/", pastGoogleSignIn(signIn + "https://mail.google.com/mail/u/0/"))
        for (kept in listOf(
            signIn + "https%3A%2F%2Fevil.example%2F", signIn + "https%3A%2F%2Fnotgoogle.com%2F",
            signIn + "http%3A%2F%2Fmail.google.com%2F", signIn + "https%3A%2F%2Fmail.google.com%40evil.example%2F",
            signIn + "%zz", "https://accounts.google.com/", signIn + "https%3A%2F%2Fevil.example%5C%40mail.google.com%2F",
            signIn + "https%3A%2F%2Fmail.google.com%5C.evil.example%2F",
            "https://accounts.google.com.evil.example/?continue=https%3A%2F%2Fmail.google.com%2F",
        )) assertEquals(kept, pastGoogleSignIn(kept))
        assertEquals("https://www.google.co.uk/", pastGoogleSignIn(signIn + "https%3A%2F%2Fwww.google.co.uk%2F"))
        val tab = page("a").copy(url = signIn + "https%3A%2F%2Fmail.google.com%2Fmail%2F")
        assertEquals("Gmail", withEssential(OpenTabs(listOf(tab)), "a")!!.tiles.single().label)
    }

    @Test fun searchFindsTheNameOnTheTile() {
        val gmail = Tab(id = "g", title = "Sign in", url = "https://accounts.google.com/", isEssential = true, homeUrl = "https://mail.google.com/")
        assertEquals(1, filterEssentials(essentialTiles(listOf(gmail)), "gmail").size)
    }

    @Test fun messagesStayOnAShortScreen() {
        assertEquals(500, messageLift(toolbar = 100, essentials = 400, screen = 2000, message = 150))
        assertEquals(650, messageLift(toolbar = 100, essentials = 1200, screen = 800, message = 150))
        assertEquals(100, messageLift(toolbar = 100, essentials = 400, screen = 200, message = 150))
    }

    @Test fun deletingOpenTabsCountsEssentials() {
        assertEquals("0 tabs, 1 Essential", openTabsSummary(essentials(1)))
        assertEquals("1 tab, 2 Essentials", openTabsSummary(essentials(2) + page("a")))
        assertEquals("2 tabs", openTabsSummary(listOf(page("a"), page("b"), page("p").copy(isIncognito = true))))
    }

    @Test fun everyRowIsFull() {
        val expected = listOf(emptyList(), listOf(1), listOf(2), listOf(3), listOf(4), listOf(3, 2), listOf(3, 3), listOf(4, 3), listOf(4, 4))
        assertEquals(expected, (0..MAX_ESSENTIALS).map { essentialRows(it, 4) })
        assertEquals(listOf(3, 3, 2), essentialRows(8, 3))
        assertEquals(listOf(2, 1), essentialRows(3, 2))
    }

    @Test fun onlyTheRealAddressGetsTheLogo() {
        assertEquals("GitHub", siteLogo("github.com")?.name)
        assertEquals("Gmail", siteLogo("mail.google.com")?.name)
        assertEquals("Wikipedia", siteLogo("en.wikipedia.org")?.name)
        for (host in listOf("github.com.evil.example", "mygithub.com", "github.io", "example.com", "")) assertNull(host, siteLogo(host))
    }

    @Test fun columnsFollowTextSize() {
        assertEquals(listOf(4, 4, 3, 3, 2), listOf(1f, 1.29f, 1.3f, 1.99f, 2f).map(::essentialColumns))
    }

    @Test fun searchFindsTitleHomeAndLivePage() {
        val tiles = essentialTiles(listOf(essential("mail").copy(title = "Inbox", url = "https://login.other/"), essential("cal")))
        assertEquals(tiles, filterEssentials(tiles, "  "))
        for (query in listOf("inbox", " MAIL.example ", "login")) assertEquals(query, listOf("mail"), filterEssentials(tiles, query).map { it.id })
        assertTrue(filterEssentials(tiles, "absent").isEmpty())
    }

    // The surfaces that leave Essentials alone

    @Test fun nothingClosesAnEssential() {
        val tabs = listOf(essential("e"), page("a"))
        assertEquals(setOf("a"), closeAllIds(tabs, isPrivate = false))
        assertEquals(setOf("a"), closableIds(tabs, setOf("e", "a")))
        assertEquals(setOf("a"), inactiveTabIds(tabs, null, CloseInactiveTabs.DAY, Long.MAX_VALUE))
    }

    @Test fun swipeAndClosingFallbackUseNormalTabsOnly() {
        val open = splitEssentials(listOf(essential("e"), page("a"), page("b")))
        assertEquals(listOf("a", "b"), swipeEntries(open.normal, emptyList(), isPrivate = false).map { it.id })
        assertNull(tabAfterClosing(listOf(page("a")), emptyList(), "a", setOf("a"), selectNext = false))
    }

    @Test fun stripPlacesFollowEssentialsAndDividers() {
        val tabs = listOf(page("p", pinned = true), page("a"))
        assertEquals(1, stripIndex(tabs, listOf("e0", "e1"), "e1"))
        assertEquals(3, stripIndex(tabs, listOf("e0", "e1"), "p"))
        assertEquals(5, stripIndex(tabs, listOf("e0", "e1"), "a"))
        assertEquals(2, stripIndex(tabs, emptyList(), "a"))
        assertEquals(0, stripIndex(tabs, emptyList(), "p"))
        assertEquals(-1, stripIndex(tabs, listOf("e0"), null))
    }

    @Test fun backLeavesEditBeforeAnythingButFullscreen() {
        fun back(fullscreen: Boolean) =
            resolveBackAction(fullscreen, tabsPanelOpen = true, addressFocused = true, canGoBack = true, editingEssentials = true)
        assertEquals(BackAction.LEAVE_EDIT, back(fullscreen = false))
        assertEquals(BackAction.EXIT_FULLSCREEN, back(fullscreen = true))
    }

    // Data

    @Test fun tabsSavedBeforeEssentialsStillDecode() {
        val tab = Json.decodeFromString<Tab>("""{"id":"old","url":"https://a.example/","isPinned":true}""")
        assertFalse(tab.isEssential)
        assertNull(tab.homeUrl)
        assertTrue(tab.isPinned)
    }

    @Test fun savedAddressDropsOneTimeParamsOnly() {
        assertEquals("https://a.example/p?id=7&lang=en", withoutOneTimeParams("https://a.example/p?utm_source=x&id=7&fbclid=Z&code=abc&state=q&lang=en"))
        assertEquals("https://a.example/p", withoutOneTimeParams("https://a.example/p?access_token=t&gclid=1"))
        assertEquals("https://a.example/#top", withoutOneTimeParams("https://a.example/?ticket=1#top"))
        assertEquals("https://a.example/cb", withoutOneTimeParams("https://a.example/cb#access_token=t&token_type=bearer"))
        for (keep in listOf("https://a.example/", "https://a.example/watch?v=abc&t=10", "https://a.example/s?q=code+state")) assertEquals(keep, withoutOneTimeParams(keep))
        val added = withEssential(OpenTabs(listOf(page("a").copy(url = "https://a.example/x?token=s3&k=1"))), "a")!!.essentials.single()
        assertEquals("https://a.example/x?k=1", added.homeUrl)
    }

    @Test fun redditChallengeParamsGoOnRedditOnly() {
        val challenge = "?solution=ab12&js_challenge=1&jsc_token=t0&jsc_orig_r=&captcha=1"
        assertEquals("https://www.reddit.com/r/a", withoutOneTimeParams("https://www.reddit.com/r/a$challenge"))
        assertEquals("https://old.reddit.com/r/a?sort=new", withoutOneTimeParams("https://old.reddit.com/r/a?sort=new&solution=ab12&js_challenge=1"))
        assertEquals("https://a.example/x?solution=42&captcha=1", withoutOneTimeParams("https://a.example/x?solution=42&captcha=1"))
        assertEquals("https://notreddit.com/x?solution=42", withoutOneTimeParams("https://notreddit.com/x?solution=42"))
    }
}
