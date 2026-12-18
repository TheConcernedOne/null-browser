/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import kotlin.math.abs

internal enum class PageSwipe { UP, DOWN }

internal fun pageSwipe(deltaX: Float, deltaY: Float, touchSlop: Float): PageSwipe? = when {
    abs(deltaY) <= touchSlop || abs(deltaY) <= abs(deltaX) -> null
    deltaY < 0 -> PageSwipe.UP
    else -> PageSwipe.DOWN
}
