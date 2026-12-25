/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.DocumentsContract
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.zen.browser.BuildConfig
import app.zen.browser.backup.BackupError
import app.zen.browser.backup.BackupException
import app.zen.browser.backup.BackupFile
import app.zen.browser.backup.BackupRestore
import app.zen.browser.backup.DbBackup
import app.zen.browser.db.ZenDatabase
import app.zen.browser.importer.ImportFileException
import app.zen.browser.importer.NetscapeBookmarksHtml
import app.zen.browser.importer.copyCapped
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.prefs.passcodeMatches
import app.zen.browser.prefs.readPasscodeFailClosed
import app.zen.browser.service.Downloads
import app.zen.browser.ui.main.DEFAULT_WORKSPACE_ID
import app.zen.browser.ui.main.MainActivity
import app.zen.browser.ui.main.lockedGroupIds
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Where a restore stands. Nothing of the app's data changes before [Restoring]. */
sealed interface RestoreStep {
    data object Checking : RestoreStep
    data class Password(val wrong: Boolean = false, val busy: Boolean = false) : RestoreStep
    data object NotABackup : RestoreStep
    data class Newer(val version: String) : RestoreStep
    /** [lockedLeftOut]: the backup has locked groups and this phone has no passcode to lock them with. */
    data class Confirm(val createdAt: Long, val lockedLeftOut: Boolean = false) : RestoreStep
    data object Restoring : RestoreStep
}

/** The export sheet. Kept here, not in the saved state of the screen, which would write the password outside the app. */
class ExportForm(
    /** The passcode hash when there are locked groups, else "". The file's password must not be a way around it. */
    val lockedBy: String = "",
) {
    var passcode by mutableStateOf("")
    var wrongPasscode by mutableStateOf(false)
    var checking by mutableStateOf(false)
    var protect by mutableStateOf(false)
    var password by mutableStateOf("")
    var repeat by mutableStateOf("")
    val tooShort: Boolean get() = password.length < MIN_PASSWORD
    val differs: Boolean get() = password != repeat
    /** Locked groups go along only in a protected file and with the right passcode. Null: the passcode is wrong. Slow. */
    fun includesLocked(protect: Boolean = this.protect, passcode: String = this.passcode): Boolean? = when {
        !protect || lockedBy.isEmpty() || passcode.isEmpty() -> false
        else -> if (passcodeMatches(passcode, lockedBy)) true else null
    }
    val valid: Boolean get() = !protect || (!tooShort && !differs)

    companion object { const val MIN_PASSWORD = 8 }
}

/** One piece of work at a time on the working copies, also across a closed and reopened Settings screen. */
private val work = Mutex()

@HiltViewModel
class BackupViewModel @Inject constructor(
    app: Application,
    private val database: ZenDatabase,
    private val prefs: PreferencesRepository,
) : AndroidViewModel(app) {
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** The open export sheet. */
    var form by mutableStateOf<ExportForm?>(null)
        internal set
    /** Typed for the backup being opened. */
    var restorePassword by mutableStateOf("")
    private val _restore = MutableStateFlow<RestoreStep?>(null)
    val restore = _restore.asStateFlow()

    /** The choice made in the sheet, waiting for the file picker. Lost when the app is killed meanwhile. */
    internal class Export(val password: CharArray?, verifiedPasscode: String?) {
        /** The hash the passcode was checked against, to take the locked groups along. Never in a file that anyone can open. */
        val verifiedPasscode = verifiedPasscode.takeIf { password != null }
    }
    internal var export: Export? = null
        private set
    private var restoring: Job? = null
    private var manifestCreatedAt = 0L

    fun openExport() {
        viewModelScope.launch {
            val passcode = prefs.readPasscodeFailClosed()
            val locked = lockedGroupIds(database.folderDao().getAllFolders(DEFAULT_WORKSPACE_ID).first(), passcode)
            form = ExportForm(if (locked.isEmpty()) "" else passcode)
        }
    }
    fun closeExport() { form = null }

    /** True closes the sheet; [saveBackup] follows with the file the person picked. False: the passcode was wrong. */
    suspend fun confirmExport(): Boolean {
        val form = form?.takeIf { it.valid && !it.checking } ?: return false
        form.checking = true
        // Read once, before the slow check: the form can still change while that runs.
        val protect = form.protect
        val password = form.password
        val passcode = form.passcode
        val lockedGroups = try {
            withContext(Dispatchers.Default) { form.includesLocked(protect, passcode) }
        } finally {
            form.checking = false
        }
        if (this.form !== form) return false // closed meanwhile
        if (lockedGroups == null) { form.passcode = ""; form.wrongPasscode = true; return false }
        export?.password?.fill('\u0000')
        export = Export(if (protect) password.toCharArray() else null, form.lockedBy.takeIf { lockedGroups })
        this.form = null
        return true
    }

    fun saveBackup(uri: Uri?) {
        val chosen = export
        export = null
        if (uri == null) { chosen?.password?.fill('\u0000'); return }
        save(uri, "Backup saved", "Could not save the backup") { out ->
            // Without the choice (the app was killed behind the picker) an unprotected file could be the wrong one.
            val export = checkNotNull(chosen) { "The export was not confirmed" }
            writeBackup(out, export)
        }.invokeOnCompletion { chosen?.password?.fill('\u0000') } // also when no file could be opened, or nothing ran at all
    }

    fun saveBookmarks(uri: Uri?) {
        if (uri == null) return
        save(uri, "Bookmarks saved", "Could not save the bookmarks") { out ->
            val dao = database.bookmarkDao()
            out.write(NetscapeBookmarksHtml.write(dao.observeAll().first(), dao.folders()).toByteArray())
        }
    }

    fun pickerUnavailable() {
        saveBackup(null) // forgets the password of an export that cannot be saved
        _messages.trySend("Couldn't open the file picker. Try again.")
    }

    private fun save(uri: Uri, saved: String, failed: String, write: suspend (OutputStream) -> Unit): Job =
        viewModelScope.launch {
            // Leaving Settings does not stop it: a half-written file would look like a backup.
            val ok = withContext(NonCancellable + Dispatchers.IO) {
                work.withLock {
                    val resolver = getApplication<Application>().contentResolver
                    try {
                        (resolver.openOutputStream(uri, "wt") ?: throw IOException("No file to write to")).use { file ->
                            file.buffered().also { write(it) }.flush()
                        }
                        true
                    } catch (error: Exception) {
                        // Never the text of the error: it may name what is in the file.
                        Log.w(TAG, "Export failed: ${error.javaClass.simpleName}")
                        runCatching { DocumentsContract.deleteDocument(resolver, uri) }
                        false
                    }
                }
            }
            _messages.send(if (ok) saved else failed)
        }

    private fun writeBackup(out: OutputStream, export: Export) {
        val app = getApplication<Application>()
        val dir = File(DbBackup.workDir(app), "export")
        try {
            DbBackup.stageSanitised(app.getDatabasePath(DbBackup.DB_NAME), app.filesDir, dir, verifiedPasscode = export.verifiedPasscode) { from, to ->
                database.runInTransaction(Runnable { DbBackup.copyDatabase(from, to) })
            }
            val data = File(dir, DbBackup.DB_NAME)
            val settings = File(dir, DbBackup.PREFERENCES_NAME)
            check(data.isFile) { "No database to back up" }
            check(settings.isFile || !File(app.filesDir, DbBackup.PREFERENCES_PATH).isFile) { "No settings to back up" }
            BackupFile.write(
                out, listOf(data, settings).filter { it.isFile }, schema(),
                BuildConfig.VERSION_NAME.takeWhile { it.isDigit() || it == '.' }, System.currentTimeMillis(), export.password,
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun schema() = database.openHelper.readableDatabase.version

    // Restore. The steps run one after the other; [closeRestore] ends it at any of them but the last.

    private val picked get() = File(DbBackup.workDir(getApplication()), "picked.zbk")
    private val unpacked get() = File(DbBackup.workDir(getApplication()), "unpacked")

    fun openBackup(uri: Uri?) {
        if (uri == null || _restore.value != null) return
        _restore.value = RestoreStep.Checking
        restorePassword = ""
        step {
            BackupRestore.discard(getApplication())
            picked.parentFile?.mkdirs()
            val input = getApplication<Application>().contentResolver.openInputStream(uri) ?: throw IOException("No file to read")
            try {
                input.use { source -> picked.outputStream().use { copyCapped(source, it, BackupFile.MAX_FILE_BYTES) } }
            } catch (_: ImportFileException) {
                throw BackupException(BackupError.NOT_A_BACKUP) // too large for one
            }
            val manifest = BackupFile.readManifest(picked)
            manifestCreatedAt = manifest.createdAt
            when {
                manifest.isNewerThan(schema()) -> RestoreStep.Newer(manifest.appVersion)
                manifest.lock != null -> RestoreStep.Password()
                else -> unpack(null)
            }
        }
    }

    fun unlockBackup() {
        if ((_restore.value as? RestoreStep.Password)?.busy != false) return
        _restore.value = RestoreStep.Password(busy = true)
        val chars = restorePassword.toCharArray()
        step { try { unpack(chars) } finally { chars.fill('\u0000') } }
    }

    private suspend fun unpack(password: CharArray?): RestoreStep {
        unpacked.deleteRecursively()
        check(unpacked.mkdirs()) { "No room to unpack" }
        BackupFile.extract(picked, password, unpacked)
        BackupRestore.checkDatabase(getApplication(), File(unpacked, DbBackup.DB_NAME), database)
        val lockedLeftOut = prefs.readPasscodeFailClosed().isEmpty() && BackupRestore.hasLockedGroups(getApplication())
        return RestoreStep.Confirm(manifestCreatedAt, lockedLeftOut)
    }

    fun confirmRestore() {
        if (_restore.value !is RestoreStep.Confirm) return
        _restore.value = RestoreStep.Restoring
        restorePassword = ""
        step {
            withContext(NonCancellable) {
                // The restart ends every download; stopped now, they can go on after it.
                Downloads.pauseAll()
                BackupRestore.prepare(getApplication(), File(unpacked, DbBackup.PREFERENCES_NAME), database, prefs)
                restart()
            }
            RestoreStep.Restoring
        }
    }

    /** The data is put in place by [DbBackup.restorePendingOnStart], before anything opens it. */
    private fun restart() {
        val app = getApplication<Application>()
        app.startActivity(Intent.makeRestartActivityTask(ComponentName(app, MainActivity::class.java)))
        Process.killProcess(Process.myPid())
    }

    private fun step(block: suspend () -> RestoreStep) {
        restoring = viewModelScope.launch {
            _restore.value = try {
                withContext(Dispatchers.IO) { work.withLock { block() } }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Restore stopped: ${(error as? BackupException)?.error ?: error.javaClass.simpleName}")
                when ((error as? BackupException)?.error) {
                    BackupError.WRONG_PASSWORD -> RestoreStep.Password(wrong = true)
                    BackupError.NOT_A_BACKUP -> RestoreStep.NotABackup.also { discard() }
                    else -> {
                        discard()
                        _messages.trySend("Could not restore the backup. Nothing was changed.")
                        null
                    }
                }
            }
        }
    }

    fun closeRestore() {
        if (_restore.value == RestoreStep.Restoring) return
        restoring?.cancel()
        _restore.value = null
        restorePassword = ""
        discard()
    }

    /** Outlives this screen, and queues for the lock at once, so a restore started next is not the one it wipes. */
    private fun discard() {
        val app = getApplication<Application>()
        CoroutineScope(Dispatchers.IO).launch(start = CoroutineStart.UNDISPATCHED) {
            work.withLock { withContext(Dispatchers.IO) { BackupRestore.discard(app) } }
        }
    }

    override fun onCleared() {
        export?.password?.fill('\u0000')
        if (_restore.value != null) discard()
    }

    private companion object { const val TAG = "Backup" }
}
