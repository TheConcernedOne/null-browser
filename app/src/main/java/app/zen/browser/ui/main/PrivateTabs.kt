/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab

/** Look up only open tabs. Unknown/closed ids must never default to a persistent tab. */
internal fun findOpenTab(normalTabs: List<Tab>, privateTabs: List<Tab>, id: String?): Tab? =
    privateTabs.firstOrNull { it.id == id } ?: normalTabs.firstOrNull { it.id == id }

/** Stay in the selected tab's mode, using the configured neighbour, before falling back to the other mode. */
internal fun tabAfterClosing(
    normalTabs: List<Tab>,
    privateTabs: List<Tab>,
    currentId: String?,
    closingIds: Set<String>,
    selectNext: Boolean,
): Tab? {
    val current = findOpenTab(normalTabs, privateTabs, currentId) ?: return null
    if (current.id !in closingIds) return current
    val mode = if (current.isIncognito) privateTabs else normalTabs
    val otherMode = if (current.isIncognito) normalTabs else privateTabs
    val index = mode.indexOfFirst { it.id == current.id }
    val remaining = mode.filterNot { it.id in closingIds }
    val neighbour = if (selectNext) {
        mode.drop(index + 1).firstOrNull { it.id !in closingIds } ?: remaining.lastOrNull()
    } else {
        mode.take(index).lastOrNull { it.id !in closingIds } ?: remaining.firstOrNull()
    }
    return neighbour ?: otherMode.filterNot { it.id in closingIds }.maxByOrNull { it.lastAccessed }
}

/** Keep one private session alive while private tabs are open, so trimming doesn't discard their cookies. */
internal fun suspendableSessionIds(sessionIds: List<String>, currentId: String?, privateIds: Set<String>,
    playingIds: Set<String> = emptySet()): List<String> {
    val privateKeeper = currentId?.takeIf { it in privateIds && it in sessionIds }
        ?: sessionIds.lastOrNull { it in privateIds }
    return sessionIds.filter { it != currentId && it != privateKeeper && it !in playingIds }
}

/** Closing the last loaded private page must retain cookies if blank/suspended private tabs remain. */
internal fun needsPrivateCookieKeeper(privateIds: Set<String>, remainingPrivateIds: Set<String>, sessionIds: Set<String>): Boolean =
    remainingPrivateIds.isNotEmpty() && sessionIds.any { it in privateIds } && sessionIds.none { it in remainingPrivateIds }

/** Private tab ids by cookie jar: the ordinary ones and the locked ones. */
internal data class PrivateSets(val ordinary: Set<String>, val locked: Set<String>)

/**
 * The cookie jars (Gecko session contexts) of ordinary and of locked private tabs, so neither sees the other's logins.
 * Gecko deletes private data only when the last private session closes, whatever its jar: one live session (the cookie
 * keeper) keeps both jars, and a set whose last tab closes first needs its own end. Its jar is cleared and its next tab
 * gets a new one.
 */
internal class PrivateJars(private val clear: (contextId: String) -> Unit) {
    private var made = 0
    /** Null is Gecko's own private jar, the only one that GeckoWebExecutor downloads can use. */
    private var ordinary: String? = null
    private var locked = newId()

    private fun newId() = "zen-private-${++made}"

    fun contextId(isLocked: Boolean): String? = if (isLocked) locked else ordinary

    /** Call after the sessions of the tabs that left a set are closed. */
    fun changed(before: PrivateSets, after: PrivateSets) {
        if (before.ordinary.isNotEmpty() && after.ordinary.isEmpty()) {
            ordinary?.let(clear)
            // Gecko's own jar cannot be cleared while a locked tab is open, so the next ordinary tab must not reuse it either.
            ordinary = newId()
        }
        if (before.locked.isNotEmpty() && after.locked.isEmpty()) {
            clear(locked)
            locked = newId()
        }
        if (after.ordinary.isEmpty() && after.locked.isEmpty()) ordinary = null // the last private session closed
    }
}
