/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressSelectAllTest {
    @Test fun pendingSelectAllSurvivesOnlySelectionMoves() {
        assertTrue(keepSelectAll(true, "example.com", "example.com"))
        assertFalse(keepSelectAll(true, "example.com", "x"))
        assertFalse(keepSelectAll(false, "a", "a"))
    }

    /** The selection is made in onFocusChanged, not a frame later where a typed key could already be in the field. */
    @Test fun selectAllHappensOnFocusNotAFrameLater() {
        val src = File("src/main/java/app/zen/browser/ui/main/ZenChrome.kt").readText()
        assertTrue(src.substringAfter(".onFocusChanged {").substringBefore("singleLine").contains("selectAllPending = true"))
        assertFalse(src.substringAfter("LaunchedEffect(focused)").substringBefore("} else {").contains("selectAllPending = true"))
    }
}
