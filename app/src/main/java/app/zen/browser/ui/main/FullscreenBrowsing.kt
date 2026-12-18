/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.gecko.PageSwipe

internal const val BROWSING_CHROME_TIMEOUT_MS = 3_000L

internal fun browsingChromeReveal(
    swipe: PageSwipe?,
    lastReveal: Long?,
    now: Long,
): Long? = when (swipe) {
    PageSwipe.UP -> now
    PageSwipe.DOWN -> null
    null -> lastReveal?.let { now }
}
