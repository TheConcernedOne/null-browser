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

class DesktopSitesTest {
    @Test fun keyDropsWwwCaseAndPort() {
        assertEquals("example.com", siteKey("https://WWW.Example.com:8443/a?b#c"))
        assertEquals("example.com", siteKey("http://example.com"))
    }

    @Test fun ipv6HostLosesItsPortAndNeedsItsBracket() {
        assertEquals("[::1]", siteKey("https://[::1]/"))
        assertEquals("[::1]", siteKey("https://[::1]:8443/x"))
        assertNull(siteKey("http://[bad/"))
    }

    @Test fun keyIsPunycodeForIdn() {
        assertEquals("xn--bcher-kva.example", siteKey("https://bücher.example/"))
    }

    @Test fun keyIsNullForOtherSchemesAndGarbage() {
        assertNull(siteKey("about:blank"))
        assertNull(siteKey("file:///sdcard/a.html"))
        assertNull(siteKey("ftp://example.com"))
        assertNull(siteKey(null))
        assertNull(siteKey("http://"))
        assertNull(siteKey("not a url"))
    }

    @Test fun desiredFollowsListUnlessOverridden() {
        val sites = listOf("a.example")
        assertTrue(desiredDesktop(sites, "a.example", null))
        assertFalse(desiredDesktop(sites, "b.example", null))
        assertFalse(desiredDesktop(sites, "a.example", false))
        assertTrue(desiredDesktop(sites, "b.example", true))
        assertFalse(desiredDesktop(sites, null, null))
    }

    @Test fun privateAndLockedNeverWrite() {
        assertFalse(shouldSaveDesktopChoice(isSecret = true, host = "a.example"))
        assertFalse(shouldSaveDesktopChoice(isSecret = false, host = null))
        assertTrue(shouldSaveDesktopChoice(isSecret = false, host = "a.example"))
        val locks = LockState(hasPasscode = true, lockedGroupIds = setOf("g"), open = setOf("g"))
        assertFalse(shouldSaveDesktopChoice(isSecret = locks.keyOf(Tab(id = "t", parentId = "g")) != null, host = "a.example"))
    }

    @Test fun addRemoveAndCap() {
        assertEquals(listOf("b", "a"), desktopSitesWith(listOf("a", "b"), "a", true))
        assertEquals(listOf("b"), desktopSitesWith(listOf("a", "b"), "a", false))
        val full = (1..MAX_DESKTOP_SITES).map { "h$it" }
        val next = desktopSitesWith(full, "new", true)
        assertEquals(MAX_DESKTOP_SITES, next.size)
        assertEquals("new", next.last())
        assertFalse("h1" in next)
    }

    @Test fun parseTrimsAndDedupes() {
        assertEquals(listOf("a", "b"), parseDesktopSites(" a\n\nb\na\n"))
        assertEquals(emptyList<String>(), parseDesktopSites(""))
    }

    @Test fun aRestoredPageGetsItsSitesModeWithoutAReload() {
        assertEquals(true, desktopAfterLocation(desired = true, current = false))
        assertEquals(false, desktopAfterLocation(desired = false, current = true))
        assertNull(desktopAfterLocation(desired = true, current = true))
        assertNull(desktopAfterLocation(desired = false, current = false))
    }
}
