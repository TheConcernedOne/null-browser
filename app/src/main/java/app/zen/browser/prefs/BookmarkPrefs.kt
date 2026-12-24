/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import androidx.lifecycle.LiveData

/**
 * The two bookmark-folder preferences. Ids that no longer match a folder are ignored by the readers (the new tab and
 * the star), so deleting a folder needs no clean-up here.
 */

/** The folder shown on the new tab ("" = none). The folder menu's "Show on new tab" row calls [setNewTabFolder]. */
fun PreferencesRepository.observeNewTabFolder(): LiveData<String> = observe(PrefKeys.BOOKMARKS_NEWTAB_FOLDER, "")

/** One folder at a time: choosing a folder replaces the old one. Pass null to clear ("Show on new tab" turned off). */
suspend fun PreferencesRepository.setNewTabFolder(folderId: String?) = update(PrefKeys.BOOKMARKS_NEWTAB_FOLDER, folderId.orEmpty())

/** The folder the star saves to. Not for private tabs: they save to the top level and leave no folder trace. */
suspend fun PreferencesRepository.setLastBookmarkFolder(folderId: String?) = update(PrefKeys.BOOKMARKS_LAST_FOLDER, folderId.orEmpty())
