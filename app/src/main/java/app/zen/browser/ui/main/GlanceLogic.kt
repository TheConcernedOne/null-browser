/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.gecko.ERROR_PAGE_PREFIX

/** What the Glance card shows: one link in its own session, above the current tab. */
data class GlanceState(
    val url: String,
    val isPrivate: Boolean,
    val title: String? = null,
    val progress: Int? = 0,
    val canGoBack: Boolean = false,
    val failed: Boolean = false,
    val secure: Boolean = false,
)

/** A private tab's Glance is private too and writes nothing to history; a normal one records visits. */
fun glanceRecordsHistory(isPrivate: Boolean): Boolean = !isPrivate

/** How many sessions to suspend: the Glance session counts against the same live budget as the tabs. */
fun sessionsOverBudget(tabSessions: Int, glanceOpen: Boolean, max: Int): Int =
    tabSessions + (if (glanceOpen) 1 else 0) - max

/** Gecko loads its own error document after a failure; that start must not clear the failed state. */
fun glanceFailedAfterPageStart(failed: Boolean, startedUrl: String): Boolean = failed && startedUrl.startsWith(ERROR_PAGE_PREFIX)

/** Back inside Glance steps back one page; on the first page it closes the card. */
fun glanceBackClosesCard(canGoBack: Boolean): Boolean = !canGoBack

/** Only web links open in the card; other schemes (apps, downloads, file) stay out. */
fun glanceCanOpen(url: String): Boolean = url.startsWith("https://") || url.startsWith("http://")
