/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A session opened early must not turn the new-tab page into a blank web page. */
class WarmNewTabTest {
    private val blank = Tab(id = "a", url = NEW_TAB_URL)

    @Test
    fun newTabWithoutASessionIsUnused() = assertTrue(isUnusedNewTab(blank, emptySet(), emptySet(), null))

    @Test
    fun newTabWithAWarmSessionIsStillUnused() = assertTrue(isUnusedNewTab(blank, setOf("a"), emptySet(), "a"))

    @Test
    fun newTabThatLoadedSomethingIsUsed() = assertFalse(isUnusedNewTab(blank, setOf("a"), emptySet(), null))

    @Test
    fun anotherTabsWarmSessionDoesNotCount() = assertFalse(isUnusedNewTab(blank, setOf("a", "b"), emptySet(), "b"))

    @Test
    fun suspendedTabIsUsed() = assertFalse(isUnusedNewTab(blank, emptySet(), setOf("a"), null))

    @Test
    fun tabWithAPageIsUsed() =
        assertFalse(isUnusedNewTab(blank.copy(url = "https://example.com/"), emptySet(), emptySet(), null))
}
