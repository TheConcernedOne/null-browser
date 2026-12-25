/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import kotlinx.coroutines.flow.MutableStateFlow
import org.mozilla.geckoview.GeckoSession

/** Normal metadata only, retained until process death even if the browser activity is finished and reopened. */
internal object RecentlyClosedStore {
    val tabs = MutableStateFlow<List<Tab>>(emptyList())
    val states = mutableMapOf<String, GeckoSession.SessionState?>()

    /** Clear on exit: closed tabs keep URLs, titles and page state, so they go with history and open tabs. */
    fun clear() {
        tabs.value = emptyList()
        states.clear()
    }
}

/** Newest close batch first; within a batch, the most recently used tab first. Private metadata never enters it. */
internal fun recentlyClosedTabs(previous: List<Tab>, closing: List<Tab>): List<Tab> =
    (closing.sortedByDescending { it.lastAccessed } + previous).filterNot { it.isIncognito }.distinctBy { it.id }.take(10)
