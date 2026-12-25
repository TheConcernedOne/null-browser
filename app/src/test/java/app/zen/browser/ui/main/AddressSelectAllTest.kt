/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source checks: the behaviour needs the Compose text field, which a unit test cannot drive. */
class AddressSelectAllTest {
    private val chrome = File("src/main/java/app/zen/browser/ui/main/ZenChrome.kt").readText()
    private val field = File("src/main/java/app/zen/browser/ui/main/AddressField.kt").readText()

    /** The selection is made in onFocusChanged, not a frame later where a typed key could already be in the field. */
    @Test fun selectAllHappensOnFocusNotAFrameLater() {
        assertTrue(chrome.substringAfter(".onFocusChanged {").substringBefore("inputTransformation").contains("field.focusGained()"))
        assertTrue(field.substringAfter("fun focusGained()").substringBefore("\n").contains("selectAllPending = true"))
        assertFalse(chrome.substringAfter("LaunchedEffect(focused)").substringBefore("} else {").contains("focusGained"))
    }

    /** A selection-only change keeps everything selected while pending; any text change ends it. */
    @Test fun pendingSelectAllIsKeptInsideTheEdit() {
        val body = field.substringAfter("val transformation").substringBefore("changes.changeCount == 0 ||")
        assertTrue(body.contains("if (changes.changeCount == 0) { selectAll()"))
        assertTrue(body.contains("selectAllPending = false"))
    }

    /** Completion is applied inside the key's own edit, never by a later write of the whole field (the lost-key race). */
    @Test fun fieldIsStateBasedAndNeverRewrittenAfterAKey() {
        assertFalse(chrome.contains("TextFieldValue"))
        assertFalse(chrome.contains("LaunchedEffect(suggestions"))
        assertTrue(chrome.contains("inputTransformation = field.transformation"))
    }
}
