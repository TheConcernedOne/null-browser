/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

/**
 * At most one session opened before its tab loads anything. The rest of the app never sees it, so it cannot be shown,
 * saved for Undo or report a crash; [take] hands it over at the first load.
 */
internal class EarlySession<S : Any>(private val discard: (tabId: String, session: S) -> Unit) {
    private var held: Pair<String, S>? = null
    val tabId: String? get() = held?.first

    fun open(tabId: String, create: () -> S) {
        if (held?.first == tabId) return
        keepOnly(null)
        held = tabId to create()
    }

    fun take(tabId: String): S? = held?.takeIf { it.first == tabId }?.second?.also { held = null }

    /** Discards the session unless it belongs to [tabId]. */
    fun keepOnly(tabId: String?) {
        val (id, session) = held?.takeIf { it.first != tabId } ?: return
        held = null
        discard(id, session)
    }
}
