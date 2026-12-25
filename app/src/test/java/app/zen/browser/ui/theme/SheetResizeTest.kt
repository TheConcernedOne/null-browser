/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetResizeTest {
    @Test fun aDismissalRightAfterAResizeIsIgnored() = assertTrue(dismissFollowsResize(now = 10_500, resizedAt = 10_000))
    @Test fun aLaterDismissalIsTheUsers() = assertFalse(dismissFollowsResize(now = 12_000, resizedAt = 10_000))
    @Test fun neverResizedNeverIgnores() = assertFalse(dismissFollowsResize(now = 500, resizedAt = 0))
}
