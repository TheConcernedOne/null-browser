/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** All 16 combinations: the innermost open layer always wins, and only a bare page can exit. */
@RunWith(Parameterized::class)
class BackNavigationTest(
    private val fullscreen: Boolean,
    private val tabsPanelOpen: Boolean,
    private val addressFocused: Boolean,
    private val canGoBack: Boolean,
    private val expected: BackAction,
) {
    @Test
    fun resolvesHighestPriorityAction() {
        assertEquals(expected, resolveBackAction(fullscreen, tabsPanelOpen, addressFocused, canGoBack))
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "fullscreen={0}, tabs={1}, address={2}, history={3} -> {4}")
        fun cases(): List<Array<Any>> = listOf(
            arrayOf(false, false, false, false, BackAction.EXIT),
            arrayOf(false, false, false, true,  BackAction.PAGE_BACK),
            arrayOf(false, false, true,  false, BackAction.CLEAR_ADDRESS_FOCUS),
            arrayOf(false, false, true,  true,  BackAction.CLEAR_ADDRESS_FOCUS),
            arrayOf(false, true,  false, false, BackAction.CLOSE_TABS_PANEL),
            arrayOf(false, true,  false, true,  BackAction.CLOSE_TABS_PANEL),
            arrayOf(false, true,  true,  false, BackAction.CLOSE_TABS_PANEL),
            arrayOf(false, true,  true,  true,  BackAction.CLOSE_TABS_PANEL),
            arrayOf(true,  false, false, false, BackAction.EXIT_FULLSCREEN),
            arrayOf(true,  false, false, true,  BackAction.EXIT_FULLSCREEN),
            arrayOf(true,  false, true,  false, BackAction.EXIT_FULLSCREEN),
            arrayOf(true,  false, true,  true,  BackAction.EXIT_FULLSCREEN),
            arrayOf(true,  true,  false, false, BackAction.EXIT_FULLSCREEN),
            arrayOf(true,  true,  false, true,  BackAction.EXIT_FULLSCREEN),
            arrayOf(true,  true,  true,  false, BackAction.EXIT_FULLSCREEN),
            arrayOf(true,  true,  true,  true,  BackAction.EXIT_FULLSCREEN),
        )
    }
}
