/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect

/** Root-space destination of the regular new-tab mark; Welcome owns it only during a flight. */
@Stable
class ZenMarkAnchor {
    var bounds: Rect? by mutableStateOf(null)
    var handoff: Boolean by mutableStateOf(false)
}

val LocalZenMarkAnchor = staticCompositionLocalOf<ZenMarkAnchor?> { null }
