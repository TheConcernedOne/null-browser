/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.content.Intent

/** What a launcher shortcut asks for. */
enum class ShortcutRequest { NewTab, NewPrivateTab, Bookmarks, Downloads, FocusAddress }

const val ACTION_NEW_TAB = "app.zen.browser.action.NEW_TAB"
const val ACTION_NEW_PRIVATE_TAB = "app.zen.browser.action.NEW_PRIVATE_TAB"
const val ACTION_OPEN_BOOKMARKS = "app.zen.browser.action.OPEN_BOOKMARKS"
const val ACTION_OPEN_DOWNLOADS = "app.zen.browser.action.OPEN_DOWNLOADS"
/** From the home-screen widget: open the app with the address field focused. */
const val ACTION_FOCUS_ADDRESS = "app.zen.browser.action.FOCUS_ADDRESS"

/**
 * The shortcut an intent stands for, or null. Recents replays the launch intent, so an intent
 * relaunched from history is ignored: it must not open another tab each time.
 */
fun shortcutRequest(action: String?, flags: Int): ShortcutRequest? {
    if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    return when (action) {
        ACTION_NEW_TAB -> ShortcutRequest.NewTab
        ACTION_NEW_PRIVATE_TAB -> ShortcutRequest.NewPrivateTab
        ACTION_OPEN_BOOKMARKS -> ShortcutRequest.Bookmarks
        ACTION_OPEN_DOWNLOADS -> ShortcutRequest.Downloads
        ACTION_FOCUS_ADDRESS -> ShortcutRequest.FocusAddress
        else -> null
    }
}
