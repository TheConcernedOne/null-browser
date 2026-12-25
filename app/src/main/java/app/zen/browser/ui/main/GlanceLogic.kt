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
    val hasShownPage: Boolean = false,
)

/** A private tab's Glance is private too and writes nothing to history; a normal one records visits. */
fun glanceRecordsHistory(isPrivate: Boolean): Boolean = !isPrivate

/** How many sessions to suspend: the Glance session counts against the same live budget as the tabs. */
fun sessionsOverBudget(tabSessions: Int, glanceOpen: Boolean, max: Int): Int =
    tabSessions + (if (glanceOpen) 1 else 0) - max

/** Gecko loads its own error document after a failure; that start must not clear the failed state. */
fun glanceFailedAfterPageStart(failed: Boolean, startedUrl: String): Boolean = failed && startedUrl.startsWith(ERROR_PAGE_PREFIX)

/** Open in tab hands the live page over only when the card shows a finished or loading page: not an error, a crash or a blank card. */
fun glanceCanAdopt(state: GlanceState, crashed: Boolean): Boolean = state.hasShownPage && !state.failed && !crashed

/**
 * Asked again when the new tab takes the page over: its private set may have changed since (a page must not bring another
 * cookie jar along), or its process may have died ([alive]). Then the tab loads the address.
 */
fun glanceStillAdoptable(contextId: String?, tabContextId: String?, alive: Boolean): Boolean = alive && contextId == tabContextId

/** Back inside Glance steps back one page; on the first page it closes the card. */
fun glanceBackClosesCard(canGoBack: Boolean): Boolean = !canGoBack

/** Only web links open in the card; other schemes (apps, downloads, file) stay out. */
fun glanceCanOpen(url: String): Boolean = url.startsWith("https://") || url.startsWith("http://")

/** Room for one more live session: only sessions that cannot be suspended (current tab, private keeper, prompts) block it. */
fun glanceHasRoom(liveSessions: Int, suspendable: Int, max: Int): Boolean = liveSessions - suspendable + 1 <= max

/** A download that arrives before any page was shown leaves nothing to look at, so the card closes. */
fun glanceClosesAfterDownload(hasShownPage: Boolean): Boolean = !hasShownPage

/** Prompts from the tab under the card wait (kept, not answered) until the card closes. */
fun <T> promptToShow(glanceOpen: Boolean, queue: List<T>?): T? = if (glanceOpen) null else queue?.firstOrNull()
