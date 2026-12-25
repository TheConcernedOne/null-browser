/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BUG-067: a blank new tab opened the keyboard. */
class NewTabKeyboardTest {
    @Test fun onlyAnOrdinaryBlankTabFromInsideTheBrowserStaysQuiet() {
        assertFalse(newTabOpensKeyboard(NewTabChoice.BLANK, isPrivate = false, fromLauncher = false))
        assertTrue(newTabOpensKeyboard(NewTabChoice.BLANK, isPrivate = true, fromLauncher = false))
        assertTrue(newTabOpensKeyboard(NewTabChoice.BLANK, isPrivate = false, fromLauncher = true))
        assertTrue(newTabOpensKeyboard(NewTabChoice.ESSENTIALS, isPrivate = false, fromLauncher = false))
        assertTrue(newTabOpensKeyboard(NewTabChoice.BOOKMARKS, isPrivate = false, fromLauncher = false))
    }
}
