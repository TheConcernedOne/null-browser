/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.prefs.CloseInactiveTabs
import app.zen.browser.prefs.PASSCODE_UNREADABLE
import app.zen.browser.prefs.PasscodeChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TabLocksTest {
    private val plain = Tab(id = "plain")
    private val inOpenGroup = Tab(id = "in-ordinary", parentId = "ordinary")
    private val inA = Tab(id = "in-a", parentId = "a")
    private val inB = Tab(id = "in-b", parentId = "b")
    private val priv = Tab(id = "private", isIncognito = true)
    private val lockedPrivate = Tab(id = "locked-private", isIncognito = true)
    private val all = listOf(plain, inOpenGroup, inA, inB, priv, lockedPrivate)
    private val groups = listOf(
        TabFolder(id = "ordinary", title = "Ordinary"),
        TabFolder(id = "a", title = "A", isLocked = true),
        TabFolder(id = "b", title = "B", isLocked = true),
    )

    /** The "hash" is the passcode itself; [duringCheck] runs while a passcode is being checked. */
    private fun newLocks(
        passcode: String = "1234", lockAllPrivate: Boolean = false, loaded: Boolean = true, duringCheck: () -> Unit = {},
    ) = TabLocks(passcode, lockAllPrivate, PasscodeChecker(Dispatchers.Unconfined) { input, stored -> duringCheck(); input == stored })
        .also {
            it.lockPrivateTabs(listOf("locked-private"))
            if (loaded) it.setGroups(groups)
        }

    private fun TabLocks.shown() = state.value.visible(all).map { it.id }

    @Test fun lockedGroupsAndLockedPrivateTabsStartHidden() {
        val locks = newLocks()
        assertEquals(listOf("plain", "in-ordinary", "private"), locks.shown())
        assertEquals(setOf("a", "b"), locks.state.value.hiddenGroupIds)
        assertEquals(listOf("a", "b"), groups.filter { locks.state.value.isGroupHidden(it) }.map { it.id })
        assertFalse(locks.privateHidden.value) // ordinary private tabs need no passcode
        assertFalse(locks.state.value.contentOpen)
    }

    @Test fun eachLockOpensOnItsOwn() = runTest {
        val locks = newLocks()
        assertFalse(locks.unlock("a", "9999"))
        assertFalse(locks.state.value.contentOpen)

        assertTrue(locks.unlock("a", "1234"))
        assertEquals(listOf("plain", "in-ordinary", "in-a", "private"), locks.shown())
        assertEquals(setOf("b"), locks.state.value.hiddenGroupIds)
        assertTrue(locks.state.value.contentOpen)

        assertTrue(locks.unlock(PRIVATE_LOCK, "1234"))
        assertEquals(listOf("plain", "in-ordinary", "in-a", "private", "locked-private"), locks.shown())

        locks.lock("a")
        assertEquals(listOf("plain", "in-ordinary", "private", "locked-private"), locks.shown())
    }

    @Test fun lockAllClosesEverythingButTheException() = runTest {
        val locks = newLocks()
        listOf("a", "b", PRIVATE_LOCK).forEach { locks.unlock(it, "1234") }
        assertEquals(all.map { it.id }, locks.shown())

        locks.lockAll(except = locks.state.value.keyOf(inB))
        assertEquals(listOf("plain", "in-ordinary", "in-b", "private"), locks.shown())
        locks.lockAll(except = locks.state.value.keyOf(plain))
        assertEquals(listOf("plain", "in-ordinary", "private"), locks.shown())
        assertFalse(locks.state.value.contentOpen)
    }

    /** The app left the screen while the slow check ran: nothing may open behind it, but the text is still the passcode. */
    @Test fun aCheckThatEndsAfterLockAllOpensNothing() = runTest {
        lateinit var locks: TabLocks
        locks = newLocks { locks.lockAll() }
        assertTrue(locks.unlock("a", "1234"))
        assertFalse(locks.state.value.contentOpen)
    }

    /** An update must not show private tabs that the passcode hid: the setting is on until the user turns it off. */
    @Test fun withLockAllPrivateEveryPrivateTabIsHidden() = runTest {
        val locks = newLocks(lockAllPrivate = true)
        assertEquals(listOf("plain", "in-ordinary"), locks.shown())
        assertTrue(locks.privateHidden.value)
        assertTrue(locks.state.value.isPrivateHidden(locked = false))

        locks.unlock(PRIVATE_LOCK, "1234")
        assertEquals(listOf("plain", "in-ordinary", "private", "locked-private"), locks.shown())
        assertFalse(locks.privateHidden.value)

        locks.lockAll()
        locks.setLockAllPrivate(false)
        assertEquals(listOf("plain", "in-ordinary", "private"), locks.shown())
        assertTrue(locks.state.value.isPrivateHidden(locked = true))
    }

    @Test fun withoutAPasscodeNothingIsLocked() = runTest {
        val locks = newLocks(passcode = "", lockAllPrivate = true)
        assertSame(all, locks.state.value.visible(all))
        assertFalse(locks.privateHidden.value)
        assertFalse(locks.unlock("a", "1234"))
        assertNull(locks.state.value.keyOf(inA))
    }

    @Test fun removingThePasscodeUnlocksAndANewOneStartsLocked() = runTest {
        val locks = newLocks()
        locks.unlock("a", "1234")
        locks.setPasscode("")
        assertEquals(all.map { it.id }, locks.shown())
        assertFalse(locks.state.value.contentOpen)

        locks.setPasscode("5678")
        assertEquals(listOf("plain", "in-ordinary", "private"), locks.shown())
    }

    @Test fun changingThePasscodeKeepsWhatIsOpen() = runTest {
        val locks = newLocks()
        locks.unlock("a", "1234")
        locks.setPasscode("5678")
        assertEquals(setOf("a"), locks.state.value.open)
        assertFalse(locks.unlock("b", "1234"))
        assertTrue(locks.unlock("b", "5678"))
    }

    @Test fun unreadableSettingsLockEverythingAndNothingOpensIt() = runTest {
        val locks = newLocks(passcode = PASSCODE_UNREADABLE, lockAllPrivate = false)
        assertEquals(listOf("plain", "in-ordinary"), locks.shown())
        // A failed read reports the defaults; neither may switch the locks off.
        locks.setPasscode("")
        locks.setLockAllPrivate(false)
        assertEquals(listOf("plain", "in-ordinary"), locks.shown())
        assertTrue(locks.privateHidden.value)
        // With the real check: the stand-in for the hash accepts nothing, not even itself.
        val real = TabLocks(PASSCODE_UNREADABLE, false).apply { setGroups(groups) }
        assertFalse(real.unlock("a", "1234"))
        assertFalse(real.unlock("a", PASSCODE_UNREADABLE))
    }

    @Test fun beforeTheGroupsAreKnownEveryGroupedTabIsHidden() {
        val locks = newLocks(loaded = false)
        assertEquals(listOf("plain", "private"), locks.shown())
        locks.setGroups(groups)
        assertEquals(listOf("plain", "in-ordinary", "private"), locks.shown())
    }

    @Test fun aRemovedLockIsNotOpenAnyMore() = runTest {
        val locks = newLocks()
        locks.unlock("a", "1234")
        locks.setGroups(groups.map { if (it.id == "a") it.copy(isLocked = false) else it })
        assertEquals(listOf("plain", "in-ordinary", "in-a", "private"), locks.shown())
        assertFalse(locks.state.value.contentOpen)

        locks.setGroups(groups) // locked again: closed
        assertEquals(setOf("a", "b"), locks.state.value.hiddenGroupIds)
    }

    /** "Close all", the inactive-tab rule and the tab shown after closing all work on the visible list. */
    @Test fun hiddenTabsAreNeitherClosedNorSelected() {
        val shown = newLocks(lockAllPrivate = true).state.value.visible(all)
        assertEquals(setOf("plain", "in-ordinary"), closeAllIds(shown, isPrivate = false))
        assertEquals(emptySet<String>(), closeAllIds(shown, isPrivate = true))
        val old = shown.map { it.copy(lastAccessed = 0) }
        assertTrue(inactiveTabIds(old, null, CloseInactiveTabs.WEEK, System.currentTimeMillis())
            .none { it == "in-a" || it == "in-b" })
        val (normal, rest) = shown.partition { !it.isIncognito }
        assertNull(tabAfterClosing(normal, rest, "plain", setOf("plain", "in-ordinary"), selectNext = false))
    }

    @Test fun lockedGroupIdsForCodeWithoutLocks() {
        assertEquals(setOf("a", "b"), lockedGroupIds(groups, "hash"))
        assertEquals(setOf("a", "b"), lockedGroupIds(groups, PASSCODE_UNREADABLE))
        assertEquals(emptySet<String>(), lockedGroupIds(groups, ""))
    }

    /** What is deleted for a locked tab must wait until the groups are known: before that every group counts as locked. */
    @Test fun lockedIdsAreEmptyUntilTheGroupsAreKnown() = runTest {
        val locks = newLocks(loaded = false)
        assertEquals(emptySet<String>(), locks.state.value.lockedIds(all))
        locks.setGroups(groups)
        val locked = setOf("in-a", "in-b", "locked-private")
        assertEquals(locked, locks.state.value.lockedIds(all))
        locks.unlock("a", "1234")
        assertEquals(locked, locks.state.value.lockedIds(all)) // open is still locked
        locks.setPasscode("")
        assertEquals(emptySet<String>(), locks.state.value.lockedIds(all))
    }

    @Test fun aPageOpenedFromALockedTabStaysInThatLock() {
        val state = newLocks().state.value
        assertEquals("a", state.lockForPageFrom(inA, isPrivate = false))
        assertEquals(PRIVATE_LOCK, state.lockForPageFrom(inA, isPrivate = true))
        assertEquals(PRIVATE_LOCK, state.lockForPageFrom(lockedPrivate, isPrivate = true))
        assertEquals(PRIVATE_LOCK, state.lockForPageFrom(lockedPrivate, isPrivate = false))
        listOf(null, plain, inOpenGroup, priv).forEach { assertNull(state.lockForPageFrom(it, isPrivate = true)) }
    }

    @Test fun lockAllSwitchedOffUnlocksOnlyWhatIsOpen() = runTest {
        val hidden = newLocks(lockAllPrivate = true)
        assertFalse(hidden.setLockAllPrivate(false))

        val open = newLocks(lockAllPrivate = true)
        open.unlock(PRIVATE_LOCK, "1234")
        assertFalse(open.setLockAllPrivate(true)) // no change
        assertTrue(open.setLockAllPrivate(false))
        assertFalse(open.setLockAllPrivate(false))

        open.unlockPrivateTabs(open.state.value.lockedPrivateIds)
        open.lockAll()
        assertEquals(listOf("plain", "in-ordinary", "private", "locked-private"), open.shown())
    }

    @Test fun removingThePasscodeIsNotSwitchingLockAllOff() = runTest {
        val locks = newLocks(lockAllPrivate = true)
        locks.unlock(PRIVATE_LOCK, "1234")
        locks.setPasscode("")
        assertFalse(locks.setLockAllPrivate(false))
    }

    @Test fun privateTabsLockAndUnlockOneByOne() = runTest {
        val locks = newLocks()
        locks.lockPrivateTabs(listOf("private"))
        assertEquals(PrivateSets(ordinary = emptySet(), locked = setOf("private", "locked-private")),
            locks.state.value.privateSets(listOf(priv, lockedPrivate)))
        assertEquals(PrivateSummary(open = false, ordinary = 0, locked = 2), locks.state.value.privateSummary(listOf(priv, lockedPrivate)))

        locks.unlock(PRIVATE_LOCK, "1234")
        locks.unlockPrivateTabs(listOf("locked-private"))
        assertEquals(PrivateSummary(open = true, ordinary = 1, locked = 1), locks.state.value.privateSummary(listOf(priv, lockedPrivate)))
        locks.lockAll()
        assertEquals(listOf("plain", "in-ordinary", "locked-private"), locks.shown())
    }

    /** Messages and dialogs are dismissed then, and only then. */
    @Test fun hidesMoreThanSeesEveryLockThatCloses() = runTest {
        val locks = newLocks()
        var before = locks.state.value
        fun hides(change: () -> Unit): Boolean {
            change()
            return locks.state.value.hidesMoreThan(before).also { before = locks.state.value }
        }
        locks.unlock("a", "1234")
        assertFalse(hides {})
        assertTrue(hides { locks.lock("a") })
        assertTrue(hides { locks.lockPrivateTabs(listOf("private")) })
        assertFalse(hides { locks.unlockPrivateTabs(listOf("private")) })
        assertTrue(hides { locks.setLockAllPrivate(true) })
        assertFalse(hides { locks.setLockAllPrivate(false) })
        assertTrue(hides { locks.setGroups(groups.map { it.copy(isLocked = true) }) })
        assertFalse(hides { locks.setGroups(groups) })
        assertFalse(hides { locks.setPasscode("") })
        assertTrue(hides { locks.setPasscode("5678") })

        val starting = newLocks(loaded = false)
        val unknown = starting.state.value
        starting.setGroups(groups)
        assertFalse(starting.state.value.hidesMoreThan(unknown)) // they were hidden already
    }

    @Test fun ordinaryPrivateTabsNeedThePasscodeOnlyWithLockAll() {
        assertTrue(ordinaryPrivateAllowed("", null))
        assertTrue(ordinaryPrivateAllowed("hash", false))
        assertFalse(ordinaryPrivateAllowed("hash", true))
        assertFalse(ordinaryPrivateAllowed("hash", null)) // not read yet
        assertFalse(ordinaryPrivateAllowed(null, false))
    }
}
