/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.ui.main.TabSwipe.Engage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabSwipeTest {
    private val slop = 8f

    // Engage: slop first, then direction.
    @Test fun waitsInsideSlop() = assertEquals(Engage.WAIT, TabSwipe.engage(6f, 5f, slop))
    @Test fun engagesOnHorizontalPastSlop() = assertEquals(Engage.ENGAGED, TabSwipe.engage(-12f, 3f, slop))
    @Test fun rejectsVerticalFirst() = assertEquals(Engage.REJECTED, TabSwipe.engage(2f, 15f, slop))
    @Test fun rejectsDiagonalUnderRatio() = assertEquals(Engage.REJECTED, TabSwipe.engage(12f, 10f, slop))
    @Test fun ratioIsStrict() = assertEquals(Engage.REJECTED, TabSwipe.engage(15f, 10f, slop))
    @Test fun engagesJustOverRatio() = assertEquals(Engage.ENGAGED, TabSwipe.engage(15.1f, 10f, slop))

    // Direction and target.
    @Test fun leftIsNextInLtr() = assertEquals(4, TabSwipe.targetIndex(3, 7, -10f, rtl = false))
    @Test fun rightIsPreviousInLtr() = assertEquals(2, TabSwipe.targetIndex(3, 7, 10f, rtl = false))
    @Test fun rtlMirrorsLeft() = assertEquals(2, TabSwipe.targetIndex(3, 7, -10f, rtl = true))
    @Test fun rtlMirrorsRight() = assertEquals(4, TabSwipe.targetIndex(3, 7, 10f, rtl = true))
    @Test fun noTargetPastLast() = assertNull(TabSwipe.targetIndex(6, 7, -10f, rtl = false))
    @Test fun noTargetBeforeFirst() = assertNull(TabSwipe.targetIndex(0, 7, 10f, rtl = false))
    @Test fun rtlEnds() {
        assertNull(TabSwipe.targetIndex(0, 7, -10f, rtl = true))
        assertNull(TabSwipe.targetIndex(6, 7, 10f, rtl = true))
    }
    @Test fun noTargetWithOneOrZeroTabs() {
        assertNull(TabSwipe.targetIndex(0, 1, -10f, rtl = false))
        assertNull(TabSwipe.targetIndex(0, 0, 10f, rtl = false))
    }
    @Test fun noTargetWhenCurrentUnknown() {
        assertNull(TabSwipe.targetIndex(-1, 5, -10f, rtl = false))
        assertNull(TabSwipe.targetIndex(5, 5, -10f, rtl = false))
    }
    @Test fun noTargetWithoutMovement() = assertNull(TabSwipe.targetIndex(2, 5, 0f, rtl = false))

    // Pill travel.
    @Test fun pillFollowsAtGainWithNeighbour() = assertEquals(-72f, TabSwipe.pillOffset(-48f, true), 0.001f)
    @Test fun pillResistsAtTheEnd() {
        val one = TabSwipe.pillOffset(-20f, false)
        assertTrue(one < 0f && one > -28.5f)
        assertTrue(TabSwipe.pillOffset(-400f, false) >= -28.5f)
    }
    @Test fun endBandIsMirrored() = assertEquals(-TabSwipe.pillOffset(30f, false), TabSwipe.pillOffset(-30f, false), 0.001f)
    @Test fun endBandCapsNear28dp() = assertEquals(28.5f, TabSwipe.pillOffset(5000f, false), 0.01f)
    @Test fun endBandStartsAtZero() = assertEquals(0f, TabSwipe.pillOffset(0f, false), 0f)
    @Test fun capReachedAt19() {
        assertFalse(TabSwipe.hitResistCap(18.9f))
        assertTrue(TabSwipe.hitResistCap(-19f))
    }

    // Arming and release.
    @Test fun armsAt48() {
        assertFalse(TabSwipe.isArmed(-47.9f, true))
        assertTrue(TabSwipe.isArmed(-48f, true))
        assertTrue(TabSwipe.isArmed(60f, true))
    }
    @Test fun neverArmedWithoutNeighbour() = assertFalse(TabSwipe.isArmed(-200f, false))
    @Test fun commitsPast48() = assertTrue(TabSwipe.shouldCommit(-48f, 0f, true))
    @Test fun slowShortDragCancels() = assertFalse(TabSwipe.shouldCommit(-47f, -100f, true))
    @Test fun flickCommitsAfter24() = assertTrue(TabSwipe.shouldCommit(-24f, -500f, true))
    @Test fun flickUnder24Cancels() = assertFalse(TabSwipe.shouldCommit(-23f, -2000f, true))
    @Test fun slowFlickUnder500Cancels() = assertFalse(TabSwipe.shouldCommit(-30f, -499f, true))
    @Test fun flickAgainstTheDragCancelsEvenPast48() = assertFalse(TabSwipe.shouldCommit(-60f, 800f, true))
    @Test fun gentleReturnPast48StillCommits() = assertTrue(TabSwipe.shouldCommit(-60f, 200f, true))
    @Test fun rightwardsMirrors() {
        assertTrue(TabSwipe.shouldCommit(30f, 600f, true))
        assertFalse(TabSwipe.shouldCommit(30f, -600f, true))
    }
    @Test fun noNeighbourNeverCommits() {
        assertFalse(TabSwipe.shouldCommit(-300f, -3000f, false))
        assertFalse(TabSwipe.shouldCommit(0f, 0f, false))
    }
    @Test fun noTravelNeverCommits() = assertFalse(TabSwipe.shouldCommit(0f, 0f, true))

    // Cross-fade and labels.
    @Test fun fadeRunsOver220dp() {
        assertEquals(0f, TabSwipe.fadeProgress(0f), 0f)
        assertEquals(0.5f, TabSwipe.fadeProgress(-110f), 0.001f)
        assertEquals(1f, TabSwipe.fadeProgress(500f), 0f)
        assertEquals(1f, TabSwipe.currentAlpha(0f), 0f)
        assertEquals(0.4f, TabSwipe.currentAlpha(1f), 0.001f)
        assertEquals(0.4f, TabSwipe.neighbourAlpha(0f), 0.001f)
        assertEquals(1f, TabSwipe.neighbourAlpha(1f), 0.001f)
    }
    @Test fun chipTextWithAndWithoutGroup() {
        assertEquals("4 of 7", TabSwipe.chipText(3, 7, null))
        assertEquals("4 of 7 · Reading", TabSwipe.chipText(3, 7, "Reading"))
    }
    @Test fun announcementIsOneBased() = assertEquals("Tab 4 of 7, slowcooker.cafe", TabSwipe.announcement(3, 7, "slowcooker.cafe"))

    // Order: the tab manager's, groups spread in place.
    private fun tab(id: String, url: String = "https://$id.example/", group: String? = null) = Tab(id = id, url = url, parentId = group)

    @Test fun orderFollowsTheTray() {
        val tabs = listOf(tab("a"), tab("g1", group = "G"), tab("b"), tab("g2", group = "G"))
        val entries = swipeEntries(tabs, listOf(TabFolder(id = "G", title = "Reading", color = "BLUE")), isPrivate = false)
        assertEquals(listOf("a", "g1", "g2", "b"), entries.map { it.id })
        assertEquals(listOf(null, "Reading", "Reading", null), entries.map { it.groupName })
        assertEquals(GroupColor.BLUE, entries[1].group)
    }
    @Test fun privateModeKeepsListOrderAndIgnoresGroups() {
        val tabs = listOf(tab("p1", group = "G"), tab("p2"))
        val entries = swipeEntries(tabs, listOf(TabFolder(id = "G", title = "Reading")), isPrivate = true)
        assertEquals(listOf("p1", "p2"), entries.map { it.id })
        assertTrue(entries.all { it.groupName == null })
    }
    @Test fun hostsAndNewTabLabel() {
        val entries = swipeEntries(listOf(tab("a", "https://www.slowcooker.cafe/oats"), tab("b", NEW_TAB_URL)), emptyList(), false)
        assertEquals(listOf("slowcooker.cafe", "New tab"), entries.map { it.host })
    }
    @Test fun emptyListGivesNoEntries() = assertTrue(swipeEntries(emptyList(), emptyList(), false).isEmpty())
}
