/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.runtime.saveable.SaverScope
import app.zen.browser.model.Bookmark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookmarkChangedSaverTest {
    private val scope = SaverScope { true }
    private fun event(private: Boolean) = BrowserEvent.BookmarkChanged(
        Bookmark("https://a.example/", "A", 5L, "f"), BrowserEvent.BookmarkChanged.Kind.Saved, "Folder", private)

    @Test fun aNormalSheetComesBack() {
        val saved = with(BookmarkChangedSaver) { scope.save(event(false)) }!!
        assertEquals(event(false), BookmarkChangedSaver.restore(saved))
    }

    @Test fun aPrivateSheetIsNeverSaved() {
        val saved = with(BookmarkChangedSaver) { scope.save(event(true)) }!!
        assertNull(BookmarkChangedSaver.restore(saved))
    }

    @Test fun nothingOpenStaysClosed() {
        val saved = with(BookmarkChangedSaver) { scope.save(null) }!!
        assertNull(BookmarkChangedSaver.restore(saved))
    }
}
