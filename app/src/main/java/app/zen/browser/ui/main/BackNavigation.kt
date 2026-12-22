/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

/** What a system Back press does on the browser screen, from the innermost UI layer outwards. */
enum class BackAction { EXIT_FULLSCREEN, LEAVE_EDIT, CLOSE_TABS_PANEL, CLEAR_ADDRESS_FOCUS, PAGE_BACK, EXIT }

fun resolveBackAction(
    fullscreen: Boolean,
    tabsPanelOpen: Boolean,
    addressFocused: Boolean,
    canGoBack: Boolean,
    editingEssentials: Boolean = false,
): BackAction = when {
    fullscreen -> BackAction.EXIT_FULLSCREEN
    editingEssentials -> BackAction.LEAVE_EDIT
    tabsPanelOpen -> BackAction.CLOSE_TABS_PANEL
    addressFocused -> BackAction.CLEAR_ADDRESS_FOCUS
    canGoBack -> BackAction.PAGE_BACK
    else -> BackAction.EXIT
}
