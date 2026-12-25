/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.db.FolderDao
import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.prefs.PASSCODE_UNREADABLE
import app.zen.browser.prefs.PasscodeChecker
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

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

    /**
     * The ids of [tabs] that belong to a lock, open or not. None until the groups are known, because the caller deletes
     * what it kept of these tabs.
     */
    fun lockedIds(tabs: List<Tab>): Set<String> =
        if (lockedGroupIds == null) emptySet() else tabs.filter { keyOf(it) != null }.mapTo(HashSet()) { it.id }

    /**
     * The lock a page opened from [opener] goes into, so nothing leaves a lock by opening a link: the same group, or the
     * locked private tabs. Null: an ordinary tab.
     */
    fun lockForPageFrom(opener: Tab?, isPrivate: Boolean): String? {
        val key = opener?.let(::keyOf) ?: return null
        return if (isPrivate) PRIVATE_LOCK else key
    }

    /** By cookie jar. */
    internal fun privateSets(privateTabs: List<Tab>): PrivateSets {
        val (locked, ordinary) = privateTabs.map { it.id }.partition { it in lockedPrivateIds }
        return PrivateSets(ordinary.toSet(), locked.toSet())
    }

    /** Something that could be shown in [before] is hidden now: messages and dialogs about it must go. */
    fun hidesMoreThan(before: LockState): Boolean =
        !open.containsAll(before.open) ||
            (before.lockedGroupIds != null && !before.hiddenGroupIds.containsAll(hiddenGroupIds)) ||
            (isPrivateHidden(locked = false) && !before.isPrivateHidden(locked = false)) ||
            (isPrivateHidden(locked = true) && !before.lockedPrivateIds.containsAll(lockedPrivateIds))

    /** For Settings, which has no [TabLocks]. */
    fun privateSummary(privateTabs: List<Tab>): PrivateSummary = privateSets(privateTabs).let {
        PrivateSummary(open = PRIVATE_LOCK in open, ordinary = it.ordinary.size, locked = it.locked.size)
    }

    fun isHidden(tab: Tab): Boolean = keyOf(tab)?.let { it !in open } ?: false

    /** Whether a page of [tab] may start an add-on install, which is browser-wide. Never a locked private tab, open or not. */
    fun mayInstallFrom(tab: Tab): Boolean = !isHidden(tab) && keyOf(tab) != PRIVATE_LOCK

    /** [tabs] without the hidden ones. */
    fun visible(tabs: List<Tab>): List<Tab> = if (tabs.none { isHidden(it) }) tabs else tabs.filterNot { isHidden(it) }

    /** From the stored row too, so a group's name is never shown before [lockedGroupIds] is known. */
    fun isGroupLocked(group: TabFolder): Boolean = hasPasscode && (group.isLocked || group.id in lockedGroupIds.orEmpty())

    fun isGroupHidden(group: TabFolder): Boolean = isGroupLocked(group) && group.id !in open

    val hiddenGroupIds: Set<String> get() = if (hasPasscode) lockedGroupIds.orEmpty() - open else emptySet()

    /** Whether a private tab, [locked] or ordinary, can only be opened after the passcode. */
    fun isPrivateHidden(locked: Boolean): Boolean = hasPasscode && (locked || lockAllPrivate) && PRIVATE_LOCK !in open

    /** Something locked is open, so its tabs can be on screen: the window must refuse screenshots. */
    val contentOpen: Boolean get() = open.isNotEmpty()
}

/** What became of "Remove lock". */
enum class RemoveLockResult { REMOVED, NOT_OPENED, NOT_STORED }

/** What became of a typed passcode. */
enum class PasscodeResult {
    WRONG,
    /** It is the passcode, so it must not be used as ordinary text, but something was locked while it was checked: it opens nothing. */
    LATE,
    OPENED,
}

/** The tab an address was typed in and, if that tab is locked, which lock and how often one had closed by then. */
internal data class AddressOrigin(val tabId: String?, val lock: String?, val lockings: Int)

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
    /** Counts [lock] and [lockAll] calls, so a passcode check that was still running cannot open anything after one. */
    private var lockings = 0
    /** Null until the database has answered. */
    private var storedLockedGroups: Set<String>? = null
    /** Groups the user locked whose stored rows do not say so yet. */
    private var lockingGroups = emptySet<String>()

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

    /**
     * True when this switched it off while the locked private tabs were open: the caller makes them ordinary ones. If they
     * were closed they stay locked, so nothing shows without the passcode.
     */
    fun setLockAllPrivate(on: Boolean): Boolean {
        val before = _state.value
        lockAllSetting = on
        set(withSettings(before))
        return before.lockAllPrivate && !_state.value.lockAllPrivate && PRIVATE_LOCK in before.open
    }

    /** The stored groups changed. A lock that is gone is no longer open either. */
    fun setGroups(groups: List<TabFolder>) {
        val (locked, unlocked) = groups.partition { it.isLocked }
        storedLockedGroups = locked.mapTo(HashSet()) { it.id }
        lockingGroups = lockingGroups intersect unlocked.map { it.id }.toSet()
        applyGroups()
    }

    private fun applyGroups() {
        val locked = storedLockedGroups?.plus(lockingGroups) ?: return
        set(_state.value.let { it.copy(lockedGroupIds = locked, open = it.open.filterTo(HashSet()) { key -> key == PRIVATE_LOCK || key in locked }) })
    }

    /** Holds from now on, whatever an older answer of the database still says. The caller stores it. */
    fun lockGroup(id: String) {
        lockingGroups = lockingGroups + id
        lock(id)
        applyGroups()
    }

    /** The lock could not be stored, or was removed again: only the stored rows count. */
    fun forgetGroupLock(id: String) {
        lockingGroups = lockingGroups - id
        applyGroups()
    }

    /** Only marks them. The view model also moves open tabs to the other cookie jar. */
    fun lockPrivateTabs(ids: Collection<String>) =
        set(_state.value.let { it.copy(lockedPrivateIds = it.lockedPrivateIds + ids) })

    /** See [lockPrivateTabs]. */
    fun unlockPrivateTabs(ids: Collection<String>) =
        set(_state.value.let { it.copy(lockedPrivateIds = it.lockedPrivateIds - ids.toSet()) })

    /** Opens [key] if [input] is the passcode and nothing was locked while that was checked. */
    suspend fun unlock(key: String, input: String): PasscodeResult {
        val stored = passcode
        val before = lockings
        if (!checker.matches(input, stored)) return PasscodeResult.WRONG
        val state = _state.value
        val known = key == PRIVATE_LOCK || key in state.lockedGroupIds.orEmpty()
        if (!known || stored != passcode || before != lockings) return PasscodeResult.LATE
        set(state.copy(open = state.open + key))
        return PasscodeResult.OPENED
    }

    /** Whether [input] is the passcode. Suspends while it is checked; the text must not be searched before that. */
    suspend fun isPasscode(input: String): Boolean = checker.matches(input, passcode)

    /** Compare two of these to know whether a submitted address may still load. */
    internal fun originOf(tabId: String?, tab: Tab?): AddressOrigin {
        val lock = tab?.let { _state.value.keyOf(it) }
        return AddressOrigin(tabId, lock, if (lock == null) 0 else lockings)
    }

    /** The answer of [work], or null if a lock changed while it ran: it may name what is hidden now. */
    suspend fun <T : Any> underSameLocks(work: suspend (LockState) -> T): T? {
        val before = _state.value
        return work(before).takeIf { _state.value == before }
    }

    fun lock(key: String) {
        lockings++
        set(_state.value.let { it.copy(open = it.open - key) })
    }

    fun lockAll() {
        lockings++
        set(_state.value.copy(open = emptySet()))
    }
}

/**
 * Stores a lock change and then [apply]s it in memory. Closing the screen that asked cancels neither, so the two cannot
 * differ. False when it could not be stored; then nothing is applied.
 */
internal suspend fun <T> storeLockChange(store: suspend () -> T, apply: (T) -> Unit): Boolean = withContext(NonCancellable) {
    val stored = try { store() } catch (_: Exception) { return@withContext false }
    apply(stored)
    true
}

/** Makes an open locked group an ordinary one. A group whose row is gone was not changed either. */
internal suspend fun removeGroupLock(groupId: String, folders: FolderDao, locks: TabLocks): RemoveLockResult {
    val stored = storeLockChange({ check(folders.setFolderLocked(groupId, false) > 0) }) { locks.forgetGroupLock(groupId) }
    return if (stored) RemoveLockResult.REMOVED else RemoveLockResult.NOT_STORED
}

/** How many private tabs are open in each set, and whether the locked ones may be shown. */
data class PrivateSummary(val open: Boolean = false, val ordinary: Int = 0, val locked: Int = 0)

/** Whether an ordinary private tab opens without the passcode, for code that has no [TabLocks]. Null: not read yet. */
internal fun ordinaryPrivateAllowed(passcode: String?, lockAllPrivate: Boolean?): Boolean =
    passcode != null && (passcode.isEmpty() || lockAllPrivate == false)

/** The groups [passcode] locks, for code that has no [TabLocks]. It cannot know which are open, so it gets all of them. */
internal fun lockedGroupIds(groups: List<TabFolder>, passcode: String): Set<String> =
    if (passcode.isEmpty()) emptySet() else groups.filter { it.isLocked }.mapTo(HashSet()) { it.id }
