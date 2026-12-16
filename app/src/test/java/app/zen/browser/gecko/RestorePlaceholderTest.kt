/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestorePlaceholderTest {
    @Test
    fun whileRestoring_interimBlankIsIgnored() {
        assertTrue(isRestorePlaceholder(true, "about:blank"))
        assertTrue(isRestorePlaceholder(true, null))
    }

    @Test
    fun realPagesAndNormalNavigation_areReported() {
        assertFalse(isRestorePlaceholder(true, "https://www.iana.org/help/example-domains"))
        assertFalse(isRestorePlaceholder(false, "about:blank"))
        assertFalse(isRestorePlaceholder(false, "https://example.com/"))
    }
}
