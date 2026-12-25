/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.db.RecentlyClosedDao
import app.zen.browser.model.RecentlyClosedTab
import app.zen.browser.model.Tab
import app.zen.browser.model.toRecentlyClosed
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

const val RECENTLY_CLOSED_LIMIT = 25
const val RECENTLY_CLOSED_MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000
private const val EXPIRY_CHECK_MS = 60_000L
private const val MIN_WAIT_MS = 1_000L

/**
 * Recently closed tabs, kept in Room so they survive a restart: the last [RECENTLY_CLOSED_LIMIT] closed in the last 30
 * days. Normal tabs outside a locked group only. Every method returns the ids that left the list, so the caller can
 * delete their page pictures. Page history comes and goes as a string; Gecko types stay with the caller.
 */
internal class RecentlyClosedStore(private val dao: RecentlyClosedDao, private val clock: () -> Long = System::currentTimeMillis) {
    private val writes = Mutex()

    /** Also emits when an entry gets too old while the list stays open. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val tabs: Flow<List<Tab>> = dao.observeAll().transformLatest { rows ->
        while (true) {
            val listed = rows.filter { it.closedAt >= oldest() }
            emit(listed.map { it.toTab() })
            val oldest = listed.minOfOrNull { it.closedAt } ?: break
            val now = clock()
            // A stored time can be anything, so one in the future counts as now: no overflow.
            val left = RECENTLY_CLOSED_MAX_AGE_MS + 1 - (now - minOf(oldest, now))
            // At most a minute: delay() stands still while the phone sleeps, the clock does not. Never zero: that would spin.
            delay(left.coerceIn(MIN_WAIT_MS, EXPIRY_CHECK_MS))
        }
    }.distinctUntilChanged()

    private fun oldest() = clock() - RECENTLY_CLOSED_MAX_AGE_MS

    /** The ids stored before and after a batch was added and the list was pruned. */
    data class Change(val before: Set<String>, val after: Set<String>)

    /**
     * [closed]: tab and its page history string. Private tabs have no row ([toRecentlyClosed]). The open tabs [closing]
     * go in the same write, so a tab is always in the list or open; it also names the ones that are not listed.
     */
    suspend fun add(closed: List<Pair<Tab, String?>>, closing: List<String> = emptyList()): Change = writes.withLock {
        val now = clock()
        val before = dao.ids().toSet()
        dao.close(closed.mapNotNull { (tab, state) -> tab.toRecentlyClosed(now, state) }, closing, RECENTLY_CLOSED_LIMIT, oldest())
        Change(before, dao.ids().toSet())
    }

    /** For reopening; the row stays until [reopen]. Null when it is too old. */
    suspend fun get(id: String): RecentlyClosedTab? = dao.get(id)?.takeIf { it.closedAt >= oldest() }

    /** Opens [tabs] again, chosen from the list or by Undo. In one write, so a tab is always in the list or open. */
    suspend fun reopen(tabs: List<Tab>) { if (tabs.isNotEmpty()) writes.withLock { dao.reopen(tabs) } }

    /** At start and when the app leaves the screen: what is older than 30 days goes. */
    suspend fun prune(): Set<String> = writes.withLock {
        val before = dao.ids().toSet()
        dao.prune(RECENTLY_CLOSED_LIMIT, oldest())
        before - dao.ids().toSet()
    }

    suspend fun ids(): Set<String> = dao.ids().toSet()

    /** The Delete browsing data / Clear on exit paths call [RecentlyClosedDao.clear] directly. */
    suspend fun clear(): Set<String> = writes.withLock { dao.ids().toSet().also { dao.clear() } }

    /** History range: entries closed at or after [since], or all of them for null. */
    suspend fun deleteSince(since: Long?): Set<String> = if (since == null) clear() else writes.withLock {
        dao.idsSince(since).toSet().also { dao.deleteIds(it.toList()) }
    }

    /** With the lock of a tab group: a locked tab is never listed. */
    suspend fun deleteGroups(groupIds: Collection<String>): Set<String> = writes.withLock {
        dao.idsInGroups(groupIds.toList()).toSet().also { dao.deleteIds(it.toList()) }
    }

    /** History: one address deleted. Returns the ids of the rows that went; rows that only passed through it lose their page history. */
    suspend fun forgetUrl(url: String): Set<String> = writes.withLock {
        val (drop, strip) = rowsForgetting(dao.all(), url)
        strip.forEach { dao.dropState(it) }
        dao.deleteIds(drop.toList())
        drop
    }
}

/** What to do with the rows when [url] is deleted from history: delete the ones at that address, strip the history of the ones that pass through it. */
internal fun rowsForgetting(rows: List<RecentlyClosedTab>, url: String): Pair<Set<String>, Set<String>> {
    val drop = rows.filter { it.url == url }.mapTo(HashSet()) { it.id }
    val strip = rows.filter { it.id !in drop && it.sessionState?.let { s -> stateMentions(s, url) } == true }.mapTo(HashSet()) { it.id }
    return drop to strip
}

/** Gecko writes the history as JSON, which may escape slashes. */
internal fun stateMentions(state: String, url: String): Boolean = state.contains(url) || state.replace("\\/", "/").contains(url)

/** Normal tabs outside a locked group are the only ones that may be written down. */
internal fun tabsToRemember(closing: List<Tab>, locked: (Tab) -> Boolean): List<Tab> = closing.filterNot { it.isIncognito || locked(it) }

/** Pictures to delete after a close: tabs that were in the list or the last Undo and are in neither now. */
internal fun closedPicturesToDelete(before: Set<String>, previousUndo: Set<String>, after: Set<String>, undo: Set<String>): Set<String> =
    (before + previousUndo) - after - undo
