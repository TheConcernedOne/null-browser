/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.ui.settings.lockAllBody
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the tab manager shows of locked groups and private tabs. */
class LockedTrayTest {
    private val pinned = Tab(id = "pinned", isPinned = true, title = "Mail")
    private val plain = Tab(id = "plain", title = "News")
    private val work = TabFolder(id = "w", title = "Work", isLocked = true)
    private val state = LockState(hasPasscode = true, lockedGroupIds = setOf("w"))

    private fun locks(state: LockState) = TrayLocks(
        state, listOf(work), { true }, { _, _ -> true }, { _, _ -> RemoveLockResult.REMOVED }, { _, _ -> true }, {}, { true }, {}, {}, {},
    )

    @Test fun aHiddenGroupIsACardAfterThePinnedTabs() {
        val hidden = locks(state).hiddenGroups
        val entries = trayEntries(listOf(pinned, plain), emptyList(), hidden)
        assertEquals(listOf(TrayEntry.Single(pinned), TrayEntry.Locked(work), TrayEntry.Single(plain)), entries)
        assertEquals(listOf<TrayEntry>(TrayEntry.Locked(work)), trayEntries(emptyList(), emptyList(), hidden))
    }

    @Test fun anOpenGroupIsAnOrdinaryCard() {
        val open = locks(state.copy(open = setOf("w")))
        assertTrue(open.hiddenGroups.isEmpty())
        assertTrue(open.isOpenLocked(work))
        assertFalse(locks(state).isOpenLocked(work))
        assertFalse("no passcode, no lock", locks(LockState()).isOpenLocked(work))
    }

    /** A failed write closed the sheet as if the lock was gone. */
    @Test fun onlyARemovedLockClosesThePasscodeSheet() {
        assertEquals(listOf(null, "Wrong passcode", REMOVE_LOCK_FAILED), RemoveLockResult.entries.map { it.sheetError() })
    }

    @Test fun searchNeverAnswersForAHiddenGroup() {
        val entries = trayEntries(listOf(plain), emptyList(), listOf(work))
        assertEquals(entries, filterTrayEntries(entries, " "))
        assertEquals(emptyList<TrayEntry>(), filterTrayEntries(entries, "Work"))
    }

    @Test fun aTabCannotBeDroppedOnAHiddenGroupOrAHeading() {
        assertNull(dropTarget(TrayEntry.Locked(work).key))
        assertNull(dropTarget(2))
        assertEquals("plain", dropTarget("plain"))
        assertEquals(groupKey("w"), dropTarget(groupKey("w")))
    }

    @Test fun lockedPrivateTabsShowOnlyAfterThePasscode() {
        assertFalse(locks(LockState()).privateRevealed)
        assertFalse(locks(state).privateRevealed)
        val revealed = locks(state.copy(open = setOf(PRIVATE_LOCK), lockedPrivateIds = setOf("p")))
        assertTrue(revealed.privateRevealed)
        assertTrue(revealed.isLocked(Tab(id = "p", isIncognito = true)))
        assertFalse(revealed.isLocked(Tab(id = "q", isIncognito = true)))
    }

    @Test fun scrollingCountsTheHeadings() {
        val both = PrivateSections(ordinary = 2, showLocked = true, showEmpty = false) {}
        assertEquals(listOf(1, 1, 2), (0..2).map(both::headingsBefore))
        val lockedOnly = PrivateSections(ordinary = 0, showLocked = true, showEmpty = false) {}
        assertEquals(1, lockedOnly.headingsBefore(0))
    }

    @Test fun theQuestionCountsTheOrdinaryTabs() {
        assertEquals("New private tabs open locked.", lockAllBody(0))
        assertEquals("1 open private tab moves to Locked. New private tabs open locked.", lockAllBody(1))
        assertEquals("2 open private tabs move to Locked. New private tabs open locked.", lockAllBody(2))
    }

    /** Typed passcodes stay out of saved instance state, keyboard suggestions and password managers. */
    @Test fun typedPasscodesLeaveNoTrace() {
        val dialog = File("src/main/java/app/zen/browser/ui/settings/PasscodeDialog.kt").readText()
        val sheets = File("src/main/java/app/zen/browser/ui/main/LockSheets.kt").readText()
        for (source in listOf(dialog, sheets)) assertFalse(source.contains("rememberSaveable"))
        assertTrue(dialog.contains("IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS"))
        assertTrue(dialog.contains("autoCorrectEnabled = false, keyboardType = KeyboardType.Password"))
        assertTrue(dialog.contains("LifecycleEventEffect(Lifecycle.Event.ON_STOP) { text.value = \"\" }"))
    }
}
