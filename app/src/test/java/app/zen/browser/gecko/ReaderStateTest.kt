/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderStateTest {
    @Test fun waitsForEligibilityAndAcknowledgement() {
        val initial = ReaderState()
        assertNull(initial.command())
        val ready = initial.message("readerable", true)
        assertEquals("show", ready.command())
        assertFalse(ready.active)
        val shown = ready.message("shown")
        assertTrue(shown.active)
        assertEquals("hide", shown.command())
        assertTrue(shown.message("readerable", false).readerable)
        val hidden = shown.message("hidden")
        assertFalse(hidden.active)
        assertEquals("show", hidden.command())
    }

    @Test fun failureClearsActiveStateAndUnknownMessagesAreIgnored() {
        val active = ReaderState().message("shown")
        assertEquals(ReaderState(), active.message("failed"))
        assertNull(ReaderState().command())
        assertEquals(active, active.message("unexpected"))
        assertNull(ReaderState().message("readerable", false).command())
    }

    @Test fun internalExtensionsAreExcludedFromUserExtensionPaths() {
        assertFalse(isUserExtension(READER_EXTENSION_ID, false))
        assertFalse(isUserExtension(READER_EXTENSION_ID, true))
        assertFalse(isUserExtension("other-internal@example", true))
        assertTrue(isUserExtension(UBLOCK_EXTENSION_ID, false))
    }
}
