/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.bookmarks

import app.zen.browser.db.FolderCount
import app.zen.browser.model.BookmarkFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookmarkFoldersTest {
    private val reading = BookmarkFolder("a", "Reading", 0, 1)
    private val recipes = BookmarkFolder("b", "Recipes", 1, 2)

    @Test fun rowsKeepFolderOrderAndCountEmptyFoldersAsZero() {
        val rows = folderRows(listOf(reading, recipes), listOf(FolderCount("a", 4), FolderCount("gone", 9)))
        assertEquals(listOf(FolderRow(reading, 4), FolderRow(recipes, 0)), rows)
    }

    @Test fun talkBackReadsNameKindAndCount() {
        assertEquals("Reading, folder, 4 bookmarks", folderDescription(FolderRow(reading, 4)))
        assertEquals("Recipes, folder, 1 bookmark", folderDescription(FolderRow(recipes, 1)))
    }

    @Test fun deleteLineCountsBookmarksAndEmptyFolderHasNoDialog() {
        assertEquals("Its 4 bookmarks move to Bookmarks.", deleteFolderLine(4))
        assertEquals("Its 1 bookmark moves to Bookmarks.", deleteFolderLine(1))
        assertNull(deleteFolderLine(0))
    }
}
