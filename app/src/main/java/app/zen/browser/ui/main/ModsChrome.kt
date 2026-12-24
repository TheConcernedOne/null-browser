/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.zen.browser.prefs.AddressShape
import app.zen.browser.prefs.ModsOptions
import app.zen.browser.prefs.ToolbarHeight
import app.zen.browser.ui.theme.ZenRadius

/** The Mods choices (Settings > Appearance > Mods) for the browser chrome. The defaults are how the chrome always looked. */
internal val LocalMods = staticCompositionLocalOf { ModsOptions() }

internal fun ToolbarHeight.height(): Dp = dp.dp

internal fun AddressShape.radius(): Dp = if (this == AddressShape.SQUARE) ZenRadius.s else AddressRadius

/** The system haptics, silent while the "Haptic feedback" Mod is off. Reads the switch live, so long-lived gesture lambdas stay current. */
@Composable
internal fun modsHaptics(): HapticFeedback {
    val real = LocalHapticFeedback.current
    val on = rememberUpdatedState(LocalMods.current.haptics)
    return remember(real) {
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                if (on.value) real.performHapticFeedback(hapticFeedbackType)
            }
        }
    }
}
