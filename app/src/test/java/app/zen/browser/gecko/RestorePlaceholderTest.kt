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
