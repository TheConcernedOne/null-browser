/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

internal const val READER_EXTENSION_ID = "reader@zen.browser"
internal const val READER_NATIVE_APP = "zenReader"

/** State belongs to one connected document. Only a script acknowledgement activates reader chrome. */
internal data class ReaderState(val readerable: Boolean = false, val active: Boolean = false) {
    fun message(type: String, value: Boolean = false): ReaderState = when (type) {
        "readerable" -> copy(readerable = value || active)
        "shown" -> ReaderState(readerable = true, active = true)
        "hidden" -> copy(active = false)
        "failed" -> ReaderState()
        else -> this
    }

    fun command(): String? = when {
        active -> "hide"
        readerable -> "show"
        else -> null
    }
}

/** Internal helpers never enter the add-on manager, action delegates, or AMO update loop. */
internal fun isUserExtension(id: String, builtIn: Boolean): Boolean = !builtIn && id != READER_EXTENSION_ID
