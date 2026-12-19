/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.content.ComponentCallbacks2

/** What the app gives back when Android asks it to trim memory. */
internal data class TrimResponse(val dropThumbnails: Boolean, val closeSessions: Boolean)

/**
 * UI hidden (the user left the app): the tray's pictures are only needed on screen and can be decoded again, so drop
 * them, but keep the web pages so coming back is instant. Under real pressure (running low, or the process is
 * cached in the background) also close the hidden pages. RUNNING_MODERATE and the old LOW levels change nothing.
 */
@Suppress("DEPRECATION")
internal fun trimResponse(level: Int): TrimResponse {
    val closeSessions = level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
        level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
    return TrimResponse(
        dropThumbnails = closeSessions || level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN,
        closeSessions = closeSessions,
    )
}
