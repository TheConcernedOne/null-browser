package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabStripTest {
    @Test fun phonesHaveNoStrip() {
        assertFalse(showsTabStrip(360))
        assertFalse(showsTabStrip(599))
    }

    @Test fun tabletsHaveTheStrip() {
        assertTrue(showsTabStrip(600))
        assertTrue(showsTabStrip(800))
    }

    @Test fun fewTabsStayAtTheWideLimit() {
        assertEquals(240, stripTabWidthDp(stripWidthDp = 900, tabCount = 2))
    }

    @Test fun tabsShareTheStripEvenly() {
        assertEquals(180, stripTabWidthDp(stripWidthDp = 900, tabCount = 5))
    }

    @Test fun manyTabsStopAtTheNarrowLimitAndScroll() {
        assertEquals(140, stripTabWidthDp(stripWidthDp = 900, tabCount = 30))
    }

    @Test fun noTabsIsSafe() {
        assertEquals(240, stripTabWidthDp(stripWidthDp = 900, tabCount = 0))
    }
}
