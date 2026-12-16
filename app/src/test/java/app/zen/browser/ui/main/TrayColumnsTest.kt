/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tab manager grid columns follow Firefox's breakpoints. */
class TrayColumnsTest {
    @Test fun phonePortrait() = assertEquals(2, trayColumns(411, landscape = false))
    @Test fun widePortrait() = assertEquals(3, trayColumns(600, landscape = false))
    @Test fun tabletPortrait() = assertEquals(4, trayColumns(800, landscape = false))
    @Test fun phoneLandscape() = assertEquals(3, trayColumns(890, landscape = true))
    @Test fun tabletLandscape() = assertEquals(4, trayColumns(1000, landscape = true))
    @Test fun largeLandscape() = assertEquals(5, trayColumns(1280, landscape = true))
}
