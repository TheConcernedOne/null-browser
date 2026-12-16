/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.*
import org.junit.Test

class SelectionSearchTest {
    @Test fun selectionUsesTheChosenEngineAndEncodesText() {
        assertEquals("https://www.google.com/search?q=caf%C3%A9+%26+tea",
            selectionSearchUrl("  café & tea\n", "google", null))
        assertEquals("https://search.brave.com/search?q=two+words", selectionSearchUrl("two words", "brave", null))
        assertEquals("https://www.startpage.com/do/search?query=words", selectionSearchUrl("words", "startpage", null))
    }

    @Test fun addressLookingSelectionIsStillSearched() {
        assertEquals("https://duckduckgo.com/?q=https%3A%2F%2Fexample.com", selectionSearchUrl("https://example.com", "duckduckgo", null))
    }

    @Test fun customEngineUsesTheSameTemplateRulesAsTheAddressBar() {
        assertEquals("https://search.example.com/?q=a%2Bb", selectionSearchUrl("a+b", "custom", "https://search.example.com/?q=%s"))
        assertEquals("https://duckduckgo.com/?q=text", selectionSearchUrl("text", "custom", "javascript:%s"))
        assertEquals("https://duckduckgo.com/?q=text", selectionSearchUrl("text", "unknown", null))
    }

    @Test fun whitespaceOnlySelectionDoesNotOpenATab() {
        assertNull(selectionSearchUrl(" \n\t ", "google", null))
    }
}
