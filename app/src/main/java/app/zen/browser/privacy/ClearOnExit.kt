/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.privacy

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Process
import android.util.Log
import app.zen.browser.ZenBrowserApp
import app.zen.browser.db.ZenDatabase
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.service.Downloads
import app.zen.browser.service.Downloads
import app.zen.browser.ui.main.MainActivity
import app.zen.browser.ui.main.ThumbnailStore
import app.zen.browser.ui.settings.SettingsViewModel.ClearTarget
import app.zen.browser.ui.settings.browsingDataFlags
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.mozilla.geckoview.GeckoRuntime
import java.io.File
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

/**
 * What "Clear on exit" can delete. Passwords and bookmarks are not in this list on purpose: [clearTargetsFor] drops
 * them (and anything unknown) even if a hand-edited or restored setting names them.
 */
enum class ExitClearItem(val pref: String, val target: ClearTarget?) {
    HISTORY("history", ClearTarget.HISTORY),
    SITE_DATA("site_data", ClearTarget.SITE_DATA),
    CACHE("cache", ClearTarget.CACHE),
    /** Normal tabs only, those of locked groups too; Essentials and pinned tabs stay. Handled by [ExitClear], not by [clearBrowsingData]. */
    OPEN_TABS("open_tabs", null),
}

val DEFAULT_EXIT_CLEAR: Set<ExitClearItem> = setOf(ExitClearItem.HISTORY, ExitClearItem.SITE_DATA, ExitClearItem.CACHE)

/** The items a stored setting names. Null or empty (never chosen) means the default; unknown, "passwords" and "bookmarks" entries are dropped. */
fun clearTargetsFor(stored: Set<String>?): Set<ExitClearItem> =
    if (stored.isNullOrEmpty()) DEFAULT_EXIT_CLEAR else ExitClearItem.entries.filter { it.pref in stored }.toSet()

/** The shared deletion targets of the chosen items; never passwords. */
fun exitClearTargets(items: Set<ExitClearItem>): Set<ClearTarget> = items.mapNotNull { it.target }.toSet()

/**
 * A browser clears at the start only what a run the user left behind did not clear. A browser recreated in the same
 * process (Android destroyed the stopped activity and the user came back) must not read its own run's flag as "the user left".
 */
fun shouldClearOnStart(enabled: Boolean, pending: Boolean, lastRunLeft: Boolean): Boolean = enabled && pending && lastRunLeft

/** The items to store when the user turns the feature on: the saved ones, or the default if none usable are left. */
fun itemsToEnable(current: Set<ExitClearItem>): Set<ExitClearItem> = current.ifEmpty { DEFAULT_EXIT_CLEAR }

/**
 * Deletes the chosen browsing data and returns the targets that failed. The one body behind the manual
 * "Delete browsing data" button and Clear on exit. Open tabs are not handled here.
 */
suspend fun clearBrowsingData(
    runtime: GeckoRuntime, database: ZenDatabase, thumbnails: ThumbnailStore, selected: Set<ClearTarget>,
): List<ClearTarget> {
    val failed = mutableListOf<ClearTarget>()
    val flags = browsingDataFlags(selected)
    if (flags != 0L) {
        try {
            clearEngineData(runtime, flags)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed += selected.filter { it.flags != 0L }
        }
    }
    if (ClearTarget.HISTORY in selected) {
        try {
            if (!clearHistory(database, thumbnails)) failed += ClearTarget.HISTORY
            Downloads.forget(ZenBrowserApp.getInstance()) { true }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed += ClearTarget.HISTORY
        }
    }
    if (ClearTarget.PASSWORDS in selected) {
        try {
            database.loginDao().deleteAll()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed += ClearTarget.PASSWORDS
        }
    }
    return failed
}

/** Visits, closed tabs, and the page pictures of tabs that are not open. False when a picture is left. */
internal suspend fun clearHistory(database: ZenDatabase, thumbnails: ThumbnailStore): Boolean = withContext(Dispatchers.IO) {
    database.historyDao().deleteAll()
    database.recentlyClosedDao().clear()
    thumbnails.deleteExcept(database.tabDao().allTabs().mapTo(HashSet()) { it.id })
}

private suspend fun clearEngineData(runtime: GeckoRuntime, flags: Long) = untilAnswered<Unit> { answer ->
    // Exactly one global engine call, with the union of the selected GeckoView flags.
    runtime.storageController.clearData(flags).accept(
        { answer.resume(Unit) },
        { error -> answer.resumeWithException(error ?: IllegalStateException("Gecko data deletion failed")) },
    )
}

/**
 * Waits for the engine even when cancelled: a clear it has started cannot be stopped, so whoever waits for this coroutine
 * must not go on and write data that the clear would still delete.
 */
internal suspend fun <T> untilAnswered(ask: (Continuation<T>) -> Unit): T =
    withContext(NonCancellable) { suspendCoroutine { ask(it) } }

/**
 * Clear on exit. "Exit" is: Quit, backing out of the last screen (both end in [clearIfPending] from
 * MainActivity.onDestroy), or the next start ([startGate]) after a swipe from Recents, a kill or a crash, or when the
 * user is back before the clear finished.
 * Going to another app, rotating or recreating the activity never clears.
 *
 * The pending flag is a file in noBackupFilesDir (a restore must not bring it back). It exists while this run has data
 * that is not yet cleared and the feature is on; a finished clear removes it.
 */
class ExitClear(
    private val context: Context,
    private val database: ZenDatabase,
    private val prefs: PreferencesRepository,
    /** The browser's own store, so a picture it is still saving cannot outlive the clear. */
    private val thumbnails: ThumbnailStore,
    private val stuckAfterMs: Long = STUCK_AFTER_MS,
    private val restart: suspend () -> Unit = { restartApp(context) },
    /** Deletes the shared targets and returns the ones that failed ([clearBrowsingData]). */
    private val clearData: suspend (Set<ClearTarget>) -> List<ClearTarget>,
) {
    private val pendingFile get() = File(context.noBackupFilesDir, "clear_pending")
    /** The last start had to restart the app because the engine did not answer. */
    private val stuckFile get() = File(context.noBackupFilesDir, "clear_stuck")
    private val mutex = Mutex()
    /** The user left the last run and no new one has started. True in a new process: whatever ran before is gone. */
    @Volatile private var left = true
    private var exitJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private suspend fun items(): Set<ExitClearItem>? {
        if (!prefs.get(PrefKeys.CLEAR_ON_EXIT, false)) return null
        return clearTargetsFor(prefs.get(PrefKeys.CLEAR_ON_EXIT_DATA, emptySet<String>())).takeIf { it.isNotEmpty() }
    }

    /** Settings turned the switch on or off. */
    fun setEnabled(enabled: Boolean) {
        if (enabled) mark() else {
            exitJob?.cancel()
            pendingFile.delete()
        }
    }

    /** The browser screen is finishing. The next start then clears what [clearIfPending] has not. */
    fun leave() { left = true }

    private fun mark(file: File = pendingFile) {
        try { file.createNewFile() } catch (error: Exception) { Log.w(TAG, "Could not set a clear flag", error) }
    }

    /** Call with [mutex] held. True when everything chosen was deleted. Removes the flag only on success. */
    private suspend fun clear(items: Set<ExitClearItem>): Boolean {
        if (!pendingFile.exists()) return true
        val targets = exitClearTargets(items)
        check(ClearTarget.PASSWORDS !in targets) { "Clear on exit must never delete passwords" }
        var ok = clearData(targets).isEmpty()
        val openTabs = ExitClearItem.OPEN_TABS in items
        if (openTabs || ExitClearItem.HISTORY in items) {
            ok = try {
                withContext(Dispatchers.IO) {
                    val dao = database.tabDao()
                    if (openTabs) {
                        // Locked groups too (owner): whoever chose this wants nothing left behind.
                        dao.allTabs().filter { !it.isIncognito && !it.isEssential && !it.isPinned }.forEach {
                            // The page picture goes first; if it cannot be deleted its tab row stays, so the retry still finds it.
                            if (thumbnails.delete(it.id)) dao.deleteTab(it.id) else ok = false
                        }
                    }
                    database.recentlyClosedDao().clear() // closed tabs keep URLs, titles and page history
                    // They have no row any more, but their page pictures can still be on disk.
                    if (!thumbnails.deleteExcept(dao.allTabs().mapTo(HashSet()) { it.id })) ok = false
                }
                ok
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
        }
        if (ok) pendingFile.delete()
        return ok
    }

    /**
     * The app is finishing: clear now, in the application's scope so closing the screen cannot cancel it. Does nothing
     * once a new run has started: that run's start did the clearing, and the data is now its own.
     */
    fun clearIfPending(): Job = scope.launch {
        try {
            mutex.withLock { if (left) items()?.let { clear(it) } }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Clear on exit failed; it runs again at the next start", error)
        }
    }.also { exitJob = it }

    /**
     * Before the first tab is restored: clear what the last run left, then flag this run. Returns false when it failed; the
     * flag stays, so the next start tries again.
     *
     * It never opens while the engine is still clearing. An engine that does not answer in [stuckAfterMs] is only gone for
     * sure with its process: the app restarts, and that start skips the clear, so nobody is locked out of the browser.
     */
    suspend fun startGate(setClearing: (Boolean) -> Unit): Boolean = coroutineScope {
        val watchdog = launch {
            delay(stuckAfterMs)
            Log.w(TAG, "The engine did not answer; restarting without the clear")
            mark(stuckFile)
            restart()
        }
        // An exit clear still running would delete what this run is about to restore. Its flag stays, so it is redone here.
        if (exitJob?.isActive == true || mutex.isLocked) setClearing(true)
        exitJob?.cancelAndJoin()
        val cleared = mutex.withLock {
            val lastRunLeft = left
            left = false
            val wasStuck = stuckFile.delete()
            try {
                // An unreadable setting must keep the flag, not read as "off".
                val enabled = prefs.getOrNull(PrefKeys.CLEAR_ON_EXIT, false) ?: return@withLock false
                val items = if (enabled) items() else null
                if (items == null) { pendingFile.delete(); return@withLock true }
                var ok = true
                if (shouldClearOnStart(true, pendingFile.exists(), lastRunLeft)) {
                    setClearing(true)
                    ok = !wasStuck && try { clear(items) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { false }
                }
                mark()
                ok
            } catch (cancelled: CancellationException) {
                if (lastRunLeft) left = true // closed before it restored anything: the next start still has to clear
                throw cancelled
            }
        }
        watchdog.cancel()
        setClearing(false)
        cleared
    }

    private companion object {
        const val TAG = "ClearOnExit"
        /** Far longer than a clear takes. */
        const val STUCK_AFTER_MS = 60_000L
    }
}

private suspend fun restartApp(context: Context) {
    // A running download would lose its partial file; stopped, it can go on after the restart.
    withTimeoutOrNull(3_000) { Downloads.pauseAll() }
    context.startActivity(Intent.makeRestartActivityTask(ComponentName(context, MainActivity::class.java)))
    Process.killProcess(Process.myPid())
}
