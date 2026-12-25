/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LauncherShortcutsTest {
    @Test fun knownActionsMap() {
        assertEquals(ShortcutRequest.NewTab, shortcutRequest(ACTION_NEW_TAB, 0))
        assertEquals(ShortcutRequest.NewPrivateTab, shortcutRequest(ACTION_NEW_PRIVATE_TAB, 0))
        assertEquals(ShortcutRequest.Bookmarks, shortcutRequest(ACTION_OPEN_BOOKMARKS, 0))
        assertEquals(ShortcutRequest.Downloads, shortcutRequest(ACTION_OPEN_DOWNLOADS, 0))
        assertEquals(ShortcutRequest.FocusAddress, shortcutRequest(ACTION_FOCUS_ADDRESS, 0))
    }

    @Test fun unknownOrNullIsIgnored() {
        assertNull(shortcutRequest("android.intent.action.VIEW", 0))
        assertNull(shortcutRequest(null, 0))
    }

    @Test fun relaunchFromRecentsIsIgnored() {
        assertNull(shortcutRequest(ACTION_NEW_TAB, Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY))
        assertNull(shortcutRequest(ACTION_NEW_PRIVATE_TAB, Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY or 0x10))
    }
}
