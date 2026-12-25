/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderPickerStateTest {
    private val folders = listOf(BookmarkFolder("a", "A", 0, 0), BookmarkFolder("b", "B", 1, 0))
    private fun mark(folderId: String?) = Bookmark("https://x/$folderId", "t", 0, folderId)

    @Test fun oneBookmarkMarksItsFolder() = assertEquals(setOf<String?>("a"), currentFolders(listOf(mark("a")), folders))

    @Test fun severalBookmarksMarkEveryFolderTheyAreIn() =
        assertEquals(setOf<String?>("a", null, "b"), currentFolders(listOf(mark("a"), mark(null), mark("b")), folders))

    @Test fun aMissingFolderReadsAsTheTopLevel() =
        assertEquals(setOf<String?>(null), currentFolders(listOf(mark("gone")), folders))
}
