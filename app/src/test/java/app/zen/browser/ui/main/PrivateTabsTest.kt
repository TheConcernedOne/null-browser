/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateTabsTest {
    private val a = Tab(id = "a", lastAccessed = 10)
    private val b = Tab(id = "b", lastAccessed = 20)
    private val c = Tab(id = "c", lastAccessed = 30)
    // Deliberately use ordinary ids: routing must use membership, never an id prefix.
    private val p = Tab(id = "p", isIncognito = true, lastAccessed = 40)
    private val q = Tab(id = "q", isIncognito = true, lastAccessed = 50)
    private val r = Tab(id = "r", isIncognito = true, lastAccessed = 60)
    private val normal = listOf(a, b, c)
    private val incognito = listOf(p, q, r)

    @Test
    fun findsPrivateTabByMembership() = assertEquals(q, findOpenTab(normal, incognito, q.id))

    @Test
    fun findsNormalTabByMembership() = assertEquals(b, findOpenTab(normal, incognito, b.id))

    @Test
    fun unknownIdHasNoPersistentFallback() = assertNull(findOpenTab(normal, incognito, "closed"))

    @Test
    fun noSelectedIdHasNoTab() = assertNull(findOpenTab(normal, incognito, null))

    @Test
    fun closedPrivateIdHasNoPersistentFallback() = assertNull(findOpenTab(normal, emptyList(), q.id))

    @Test
    fun closingPrivateTabSelectsPreviousPrivateTab() =
        assertEquals(p, tabAfterClosing(normal, incognito, q.id, setOf(q.id), selectNext = false))

    @Test
    fun closingPrivateTabSelectsNextPrivateTab() =
        assertEquals(r, tabAfterClosing(normal, incognito, q.id, setOf(q.id), selectNext = true))

    @Test
    fun previousFallsForwardAtStartOfPrivateList() =
        assertEquals(q, tabAfterClosing(normal, incognito, p.id, setOf(p.id), selectNext = false))

    @Test
    fun nextFallsBackAtEndOfPrivateList() =
        assertEquals(q, tabAfterClosing(normal, incognito, r.id, setOf(r.id), selectNext = true))

    @Test
    fun skipsOtherClosingPrivateTabs() =
        assertEquals(r, tabAfterClosing(normal, incognito, q.id, setOf(p.id, q.id), selectNext = false))

    @Test
    fun closingAllPrivateTabsFallsBackToMostRecentNormalTab() =
        assertEquals(c, tabAfterClosing(normal, incognito, q.id, incognito.map { it.id }.toSet(), selectNext = false))

    @Test
    fun closingAllNormalTabsFallsBackToMostRecentPrivateTab() =
        assertEquals(r, tabAfterClosing(normal, incognito, b.id, normal.map { it.id }.toSet(), selectNext = true))

    @Test
    fun closingOtherModeDoesNotChangeSelection() =
        assertEquals(q, tabAfterClosing(normal, incognito, q.id, normal.map { it.id }.toSet(), selectNext = false))

    @Test
    fun normalTabsKeepPreviousBehaviour() =
        assertEquals(a, tabAfterClosing(normal, incognito, b.id, setOf(b.id), selectNext = false))

    @Test
    fun normalTabsKeepNextBehaviour() =
        assertEquals(c, tabAfterClosing(normal, incognito, b.id, setOf(b.id), selectNext = true))

    @Test
    fun closingBothModesExcludesClosingFallbacks() =
        assertEquals(a, tabAfterClosing(normal, incognito, q.id, setOf(p.id, q.id, r.id, b.id, c.id), selectNext = false))

    @Test
    fun closingEveryTabShowsEmptyNormalPage() =
        assertNull(tabAfterClosing(normal, incognito, q.id, (normal + incognito).map { it.id }.toSet(), selectNext = false))

    @Test
    fun missingSelectionDoesNotSelectFromOtherMode() =
        assertNull(tabAfterClosing(normal, incognito, "closed", setOf(q.id), selectNext = false))

    @Test
    fun trimmingKeepsCurrentNormalAndMostRecentPrivateSession() =
        assertEquals(listOf("a", "p", "b"), suspendableSessionIds(listOf("a", "p", "b", "q", "c"), "c", setOf("p", "q")))

    @Test
    fun trimmingCurrentPrivateSessionCanSuspendOtherPrivateSessions() =
        assertEquals(listOf("a", "p"), suspendableSessionIds(listOf("a", "p", "q"), "q", setOf("p", "q")))

    @Test
    fun trimmingNeedsNoSecondPrivateKeeperWhenCurrentPrivateSessionIsOlder() =
        assertEquals(listOf("a", "q"), suspendableSessionIds(listOf("a", "p", "q"), "p", setOf("p", "q")))

    @Test
    fun normalOnlyTrimmingKeepsExistingOrderAndCurrentSession() =
        assertEquals(listOf("a", "b"), suspendableSessionIds(listOf("a", "b", "c"), "c", emptySet()))

    @Test
    fun blankPrivateTabsDoNotPreventNormalSessionTrimming() =
        assertEquals(listOf("a", "b"), suspendableSessionIds(listOf("a", "b", "c"), "c", setOf("p")))

    @Test
    fun closingLastLoadedPrivateTabRetainsCookiesForBlankOrSuspendedTabs() =
        assertTrue(needsPrivateCookieKeeper(setOf("p", "q"), setOf("q"), setOf("a", "p")))

    @Test
    fun closingAllPrivateTabsDoesNotRetainCookies() =
        assertFalse(needsPrivateCookieKeeper(setOf("p", "q"), emptySet(), setOf("a", "p", "q")))

    @Test
    fun remainingLivePrivateSessionAlreadyRetainsCookies() =
        assertFalse(needsPrivateCookieKeeper(setOf("p", "q"), setOf("q"), setOf("a", "p", "q")))

    @Test
    fun blankPrivateTabsWithNoPrivateSessionHaveNoCookiesToRetain() =
        assertFalse(needsPrivateCookieKeeper(setOf("p", "q"), setOf("q"), setOf("a")))

    private val none = PrivateSets(emptySet(), emptySet())
    private val both = PrivateSets(ordinary = setOf("p"), locked = setOf("q"))

    @Test
    fun lockedPrivateTabsHaveTheirOwnCookieJar() {
        val jars = PrivateJars { }
        assertNull(jars.contextId(isLocked = false))
        assertEquals(jars.contextId(isLocked = true), jars.contextId(isLocked = true))
        assertTrue(jars.contextId(isLocked = true) != null)
    }

    @Test
    fun theLockedJarIsClearedWithItsLastTabAndNotUsedAgain() {
        val cleared = mutableListOf<String>()
        val jars = PrivateJars { cleared += it }
        val first = jars.contextId(isLocked = true)
        jars.changed(both, both.copy(locked = setOf("q", "r")))
        assertEquals(emptyList<String>(), cleared)

        jars.changed(both, both.copy(locked = emptySet()))
        assertEquals(listOf(first), cleared)
        assertTrue(jars.contextId(isLocked = true) != first)
        assertNull(jars.contextId(isLocked = false)) // the ordinary tabs keep their cookies
    }

    /** Gecko's own private jar lives on while a locked tab is open, so later ordinary tabs must not find old logins in it. */
    @Test
    fun ordinaryTabsGetAFreshJarAfterTheirLastOneCloses() {
        val cleared = mutableListOf<String>()
        val jars = PrivateJars { cleared += it }
        jars.changed(both, both.copy(ordinary = emptySet()))
        val second = jars.contextId(isLocked = false)
        assertTrue(second != null && second != jars.contextId(isLocked = true))

        jars.changed(both, both.copy(ordinary = emptySet()))
        assertEquals(listOf(second), cleared)
        assertTrue(jars.contextId(isLocked = false) != second)

        jars.changed(PrivateSets(emptySet(), setOf("q")), none)
        assertNull(jars.contextId(isLocked = false)) // no private session is left: Gecko dropped its jar
    }
}
