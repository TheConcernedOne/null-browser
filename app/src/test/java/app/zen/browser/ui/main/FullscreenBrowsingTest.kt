/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.gecko.PageSwipe
import app.zen.browser.gecko.pageSwipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FullscreenBrowsingTest {
    @Test fun upwardSwipeRevealsWithoutNeedingPageScroll() {
        val swipe = pageSwipe(deltaX = 4f, deltaY = -30f, touchSlop = 8f)
        assertEquals(PageSwipe.UP, swipe)
        assertEquals(100L, browsingChromeReveal(swipe, lastReveal = null, now = 100L))
    }

    @Test fun downwardSwipeDismissesAReveal() {
        val swipe = pageSwipe(deltaX = -4f, deltaY = 30f, touchSlop = 8f)
        assertEquals(PageSwipe.DOWN, swipe)
        assertNull(browsingChromeReveal(swipe, lastReveal = 100L, now = 200L))
    }

    @Test fun tapsAndHorizontalGesturesKeepHiddenChromeHidden() {
        assertNull(pageSwipe(deltaX = 1f, deltaY = -8f, touchSlop = 8f))
        assertNull(pageSwipe(deltaX = -30f, deltaY = -15f, touchSlop = 8f))
        assertNull(browsingChromeReveal(swipe = null, lastReveal = null, now = 200L))
    }

    @Test fun pageInteractionExtendsATemporaryReveal() {
        assertEquals(200L, browsingChromeReveal(swipe = null, lastReveal = 100L, now = 200L))
        assertEquals(300L, browsingChromeReveal(swipe = PageSwipe.UP, lastReveal = 200L, now = 300L))
    }
}
