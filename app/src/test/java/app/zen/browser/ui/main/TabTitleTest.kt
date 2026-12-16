package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabTitleTest {
    @Test fun pageTitleWins() {
        assertEquals("Example Domain", tabTitleFor("Example Domain", "https://example.com/"))
    }

    @Test fun untitledPageFallsBackToItsHost() {
        assertEquals("httpbin.org", tabTitleFor("", "https://httpbin.org/uuid"))
        assertEquals("httpbin.org", tabTitleFor("   ", "https://httpbin.org/uuid"))
    }

    @Test fun nothingToShowBeforeTheFirstLocation() {
        assertNull(tabTitleFor("", null))
        assertNull(tabTitleFor("", "about:blank"))
    }
}
