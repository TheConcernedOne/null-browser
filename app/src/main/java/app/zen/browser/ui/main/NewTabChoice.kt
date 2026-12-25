/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder

/** What a new tab shows (Settings > Tabs). Stored in [app.zen.browser.prefs.PrefKeys.NEW_TAB_PAGE]; private tabs have their own page. */
enum class NewTabChoice(val pref: String, val label: String) {
    ESSENTIALS("essentials", "Essentials"),
    BOOKMARKS("bookmarks", "Bookmarks"),
    BLANK("blank", "Blank");

    companion object {
        fun fromPref(value: String?) = entries.firstOrNull { it.pref == value } ?: ESSENTIALS
    }
}

internal const val BOOKMARKS_PAGE_ROWS = 5

/**
 * The Bookmarks page: the newest ones of the folder chosen for new tabs, or of all bookmarks when there is no such folder
 * or it is empty. Null with no bookmarks: the new tab then shows the Essentials page. [all] is newest first.
 */
internal fun bookmarksPage(all: List<Bookmark>, folders: List<BookmarkFolder>, chosenId: String): NewTabBookmarksData? =
    newTabBookmarks(all, folders, chosenId, BOOKMARKS_PAGE_ROWS)?.let {
        if (it.folderName != null) it else NewTabBookmarksData("Bookmarks", all.take(BOOKMARKS_PAGE_ROWS))
    }

/** Before the bookmarks are read: only the mark, so the Essentials do not flash by. */
internal val BookmarksPageLoading = NewTabBookmarksData("", emptyList())
