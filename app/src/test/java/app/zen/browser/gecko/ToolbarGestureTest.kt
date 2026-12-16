/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.*
import org.junit.Test

class ToolbarGestureTest {
    @Test fun scrollDownAccumulatesAndClamps() {
        assertEquals(30f, toolbarHiddenOffset(10f, 20f, 60f, false, true, false), 0f)
        assertEquals(60f, toolbarHiddenOffset(30f, 100f, 60f, false, true, false), 0f)
    }
    @Test fun scrollingUpOrReachingTopReveals() {
        assertEquals(0f, toolbarHiddenOffset(60f, -1f, 60f, false, true, false), 0f)
        assertEquals(0f, toolbarHiddenOffset(60f, 0f, 60f, true, true, false), 0f)
    }
    @Test fun settingAndForcedVisibilityOverrideScrolling() {
        assertEquals(0f, toolbarHiddenOffset(60f, 100f, 60f, false, false, false), 0f)
        assertEquals(0f, toolbarHiddenOffset(60f, 100f, 60f, false, true, true), 0f)
    }
    @Test fun zeroHeightCannotHide() {
        assertEquals(0f, toolbarHiddenOffset(0f, 100f, 0f, false, true, false), 0f)
    }
    @Test fun clippingUsesNegativeHiddenDistanceForBothPositions() {
        assertEquals(0, toolbarClipping(0f, 60))
        assertEquals(-30, toolbarClipping(30f, 60))
        assertEquals(-60, toolbarClipping(100f, 60))
        assertEquals(0, toolbarClipping(100f, 0))
    }
    @Test fun onlyBrowserOwnedGestureAtTopCanPull() {
        assertTrue(canStartPull(true, true, false, true))
        assertFalse(canStartPull(false, true, false, true))
        assertFalse(canStartPull(true, false, false, true))
        assertFalse(canStartPull(true, true, true, true))
        assertFalse(canStartPull(true, true, false, false))
    }
    @Test fun slopHorizontalAndIneligibleGesturesDoNotPull() {
        assertEquals(0f, pullDistance(5f, 0f, 10f, 72f, true), 0f)
        assertEquals(0f, pullDistance(100f, 120f, 10f, 72f, true), 0f)
        assertEquals(0f, pullDistance(200f, 0f, 10f, 72f, false), 0f)
        assertEquals(0f, pullDistance(-200f, 0f, 10f, 72f, true), 0f)
    }
    @Test fun resistedDistanceArmsAtThresholdAndClamps() {
        assertFalse(shouldRefresh(pullDistance(153f, 0f, 10f, 72f, true), 72f, false))
        assertTrue(shouldRefresh(pullDistance(154f, 0f, 10f, 72f, true), 72f, false))
        assertEquals(108f, pullDistance(1000f, 0f, 10f, 72f, true), 0f)
    }
    @Test fun cancelledOrReversedPullDoesNotReload() {
        assertFalse(shouldRefresh(100f, 72f, true))
        assertFalse(shouldRefresh(pullDistance(40f, 0f, 10f, 72f, true), 72f, false))
        assertFalse(shouldRefresh(100f, 0f, false))
    }
}
