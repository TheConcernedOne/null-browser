/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.prefs.PASSCODE_UNREADABLE
import app.zen.browser.prefs.PasscodeChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The key of the locked private tabs. The key of a locked tab group is its id (a UUID, so never this). */
const val PRIVATE_LOCK = "private"

/**
 * What is locked and what is open now. Without a passcode nothing is locked: a stored `isLocked` has no effect until a
 * passcode is set again, so removing the passcode in Settings unlocks the groups.
 */
data class LockState(
    val hasPasscode: Boolean = false,
    /** Every private tab is a locked one ("Lock all private tabs"). Always false without a passcode. */
    val lockAllPrivate: Boolean = false,
    /** Null until the database has answered; then every group counts as locked, so nothing shows too early. */
    val lockedGroupIds: Set<String>? = null,
    /** In memory only, like the private tabs. An id stays after its tab closes, so Undo brings it back locked. */
    val lockedPrivateIds: Set<String> = emptySet(),
    /** Keys opened with the passcode. */
    val open: Set<String> = emptySet(),
) {
    /** The locked thing [tab] belongs to, open or not; null when it is not locked. */
    fun keyOf(tab: Tab): String? = when {
        !hasPasscode -> null
        tab.isIncognito -> if (lockAllPrivate || tab.id in lockedPrivateIds) PRIVATE_LOCK else null
        else -> tab.parentId?.takeIf { lockedGroupIds == null || it in lockedGroupIds }
    }

    fun isHidden(tab: Tab): Boolean = keyOf(tab)?.let { it !in open } ?: false

    /** [tabs] without the hidden ones. */
    fun visible(tabs: List<Tab>): List<Tab> = if (tabs.none { isHidden(it) }) tabs else tabs.filterNot { isHidden(it) }

    /** From the stored row, so a group's name is never shown before [lockedGroupIds] is known. */
    fun isGroupHidden(group: TabFolder): Boolean = hasPasscode && group.isLocked && group.id !in open

    val hiddenGroupIds: Set<String> get() = if (hasPasscode) lockedGroupIds.orEmpty() - open else emptySet()

    /** Whether a private tab, [locked] or ordinary, can only be opened after the passcode. */
    fun isPrivateHidden(locked: Boolean): Boolean = hasPasscode && (locked || lockAllPrivate) && PRIVATE_LOCK !in open

    /** Something locked is open, so its tabs can be on screen: the window must refuse screenshots. */
    val contentOpen: Boolean get() = open.isNotEmpty()
}

/**
 * Owns the lock state of tab groups and private tabs. One passcode opens them, each on its own. Main thread only.
 * [lockAllPrivate] is the stored setting ([app.zen.browser.prefs.PrefKeys.LOCK_ALL_PRIVATE_TABS]).
 */
class TabLocks(
    storedPasscode: String,
    lockAllPrivate: Boolean,
    private val checker: PasscodeChecker = PasscodeChecker(),
) {
    /** The stored hash, `""` when none is set, or [PASSCODE_UNREADABLE]. */
    var passcode: String = storedPasscode
        private set
    private val startedUnreadable = storedPasscode == PASSCODE_UNREADABLE
    private var lockAllSetting = lockAllPrivate
    /** Counts [lockAll] calls, so a passcode check that was still running cannot open anything after one. */
    private var lockings = 0

    private val _state = MutableStateFlow(withSettings(LockState()))
    val state: StateFlow<LockState> = _state.asStateFlow()
    private val _privateHidden = MutableStateFlow(_state.value.isPrivateHidden(locked = false))
    /** Ordinary private tabs need the passcode too: private browsing is hidden as a whole. */
    val privateHidden: StateFlow<Boolean> = _privateHidden.asStateFlow()

    private fun set(state: LockState) {
        _state.value = state
        _privateHidden.value = state.isPrivateHidden(locked = false)
    }

    private fun withSettings(state: LockState) = state.copy(
        hasPasscode = passcode.isNotEmpty(),
        // Unreadable settings lock everything, whatever the switch reads as.
        lockAllPrivate = passcode.isNotEmpty() && (passcode == PASSCODE_UNREADABLE || lockAllSetting),
    )

    /** A first passcode starts locked. Changing one keeps what is open: the user just typed the old one. */
    fun setPasscode(stored: String) {
        // After a failed read the settings only report the default "": that must not switch the locks off.
        if (startedUnreadable && stored.isEmpty()) return
        val keepOpen = stored.isNotEmpty() && passcode.isNotEmpty()
        passcode = stored
        set(withSettings(_state.value).let { if (keepOpen) it else it.copy(open = emptySet()) })
    }

    fun setLockAllPrivate(on: Boolean) {
        lockAllSetting = on
        set(withSettings(_state.value))
    }

    /** The stored groups changed. A lock that is gone is no longer open either. */
    fun setGroups(groups: List<TabFolder>) {
        val locked = groups.filter { it.isLocked }.mapTo(HashSet()) { it.id }
        set(_state.value.let { it.copy(lockedGroupIds = locked, open = it.open.filterTo(HashSet()) { key -> key == PRIVATE_LOCK || key in locked }) })
    }

    /** Makes private tabs locked ones. There is no way back: closing them is. */
    fun lockPrivateTabs(ids: Collection<String>) =
        set(_state.value.let { it.copy(lockedPrivateIds = it.lockedPrivateIds + ids) })

    /**
     * True when [input] is the passcode; then [key] is open, unless everything was locked while the check ran. Such an
     * [input] is still the passcode and must not be used as ordinary text.
     */
    suspend fun unlock(key: String, input: String): Boolean {
        val stored = passcode
        val before = lockings
        if (!checker.matches(input, stored)) return false
        val state = _state.value
        val known = key == PRIVATE_LOCK || key in state.lockedGroupIds.orEmpty()
        if (known && stored == passcode && before == lockings) set(state.copy(open = state.open + key))
        return true
    }

    /** Whether [input] is the passcode. Suspends while it is checked; the text must not be searched before that. */
    suspend fun isPasscode(input: String): Boolean = checker.matches(input, passcode)

    fun lock(key: String) = set(_state.value.let { it.copy(open = it.open - key) })

    /** Locks everything, or everything but [except]. */
    fun lockAll(except: String? = null) {
        lockings++
        set(_state.value.let { it.copy(open = it.open.filterTo(HashSet()) { key -> key == except }) })
    }
}

/** The groups [passcode] locks, for code that has no [TabLocks]. It cannot know which are open, so it gets all of them. */
internal fun lockedGroupIds(groups: List<TabFolder>, passcode: String): Set<String> =
    if (passcode.isEmpty()) emptySet() else groups.filter { it.isLocked }.mapTo(HashSet()) { it.id }
