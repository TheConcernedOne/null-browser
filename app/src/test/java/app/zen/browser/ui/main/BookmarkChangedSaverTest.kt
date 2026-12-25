/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.runtime.saveable.SaverScope
import app.zen.browser.model.Bookmark
import app.zen.browser.model.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkChangedSaverTest {
    private var locks = LockState(hasPasscode = true, lockedGroupIds = setOf("g"), open = setOf("g"))
    private val saver = bookmarkChangedSaver { locks.keyOf(it) != null }
    private val scope = SaverScope { true }
    private fun event(private: Boolean, tab: Tab? = null) = BrowserEvent.BookmarkChanged(
        Bookmark("https://a.example/", "A", 5L, "f"), BrowserEvent.BookmarkChanged.Kind.Saved, "Folder", private, tab)

    @Test fun aNormalSheetComesBack() {
        val saved = with(saver) { scope.save(event(false, Tab(id = "t", parentId = "ordinary"))) }!!
        assertEquals(event(false), saver.restore(saved))
    }

    @Test fun aPrivateSheetIsNeverSaved() {
        val saved = with(saver) { scope.save(event(true)) }!!
        assertNull(saver.restore(saved))
    }

    @Test fun aLockedGroupsSheetIsNeverSavedOpenOrNot() {
        val event = event(false, Tab(id = "t", parentId = "g"))
        assertNull(saver.restore(with(saver) { scope.save(event) }!!))
        locks = locks.copy(open = emptySet())
        assertNull(saver.restore(with(saver) { scope.save(event) }!!))
        locks = locks.copy(lockedGroupIds = emptySet()) // the lock was removed: an ordinary tab again
        assertEquals(event.copy(tab = null), saver.restore(with(saver) { scope.save(event) }!!))
    }

    /** The guard was `privateHidden`, which says nothing about a locked private tab or a group. */
    @Test fun aClosedLockHidesItsTabsWhileOrdinaryPrivateTabsAreOpen() {
        val state = locks.copy(open = emptySet(), lockedPrivateIds = setOf("p"))
        assertFalse(state.isPrivateHidden(locked = false))
        assertTrue(state.isHidden(Tab(id = "t", parentId = "g")))
        assertTrue(state.isHidden(Tab(id = "p", isIncognito = true)))
    }

    @Test fun whatIsTypedInTheSheetFollowsTheSameRule() {
        var keep = true
        val typed = savedWhile<String?> { keep }
        assertEquals("Title", typed.restore(with(typed) { scope.save("Title") }!!))
        keep = false
        assertNull(with(typed) { scope.save("Title") })
    }

    @Test fun nothingOpenStaysClosed() {
        val saved = with(saver) { scope.save(null) }!!
        assertNull(saver.restore(saved))
    }
}
