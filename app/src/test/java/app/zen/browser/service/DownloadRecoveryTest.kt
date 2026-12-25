/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import android.app.Application
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.DownloadJob
import app.zen.browser.model.DownloadJobState
import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

/** What a killed process left in the list of stopped downloads. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [29])
class DownloadRecoveryTest {
    private lateinit var database: ZenDatabase
    private lateinit var media: Media
    private lateinit var files: DownloadFiles
    private val dao get() = database.downloadJobDao()
    private val job = DownloadJob(id = "j", url = "https://example.com/f.zip", fileName = "f.zip", mimeType = "application/zip",
        destinationUri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, 1).toString(),
        totalBytes = 4, bytesDone = 4, validator = "\"v1\"", state = DownloadJobState.PAUSED)

    @Before fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ZenDatabase::class.java).allowMainThreadQueries().build()
        media = Media(File(context.cacheDir, "f.zip").apply { writeText("done") })
        media.attachInfo(context, ProviderInfo().apply { authority = "media" })
        ShadowContentResolver.registerProviderInternal("media", media)
        files = DownloadFiles(context)
    }

    @After fun close() = database.close()

    @Test fun aFinishedFileIsNotAPausedDownload() = runTest {
        dao.upsert(job)
        assertEquals("a partial file can go on", listOf(job), recoverJobs(dao, files, hasPasscode = false))

        files.publish(job) // and the process dies before the row goes
        assertEquals(emptyList<DownloadJob>(), recoverJobs(dao, files, hasPasscode = false))
        assertNull(dao.get(job.id))
        assertTrue(media.exists)
    }

    @Test fun onlyAPartialFileCanBeDeleted() {
        files.publish(job)
        files.delete(job.destinationUri)
        assertTrue("a finished file stays", media.exists)

        media.pending = true
        files.delete(job.destinationUri)
        assertFalse(media.exists)
    }

    @Test fun aGroupLockedJustBeforeTheKillHidesItsDownloads() = runTest {
        database.folderDao().insertFolder(TabFolder(id = "locked", title = "L", isLocked = true))
        database.folderDao().insertFolder(TabFolder(id = "open", title = "O"))
        database.tabDao().insertTab(Tab(id = "movedIn", parentId = "locked"))
        database.tabDao().insertTab(Tab(id = "movedOut", parentId = "open"))
        for ((tab, group) in listOf("movedIn" to "open", "movedOut" to "locked", "closedIn" to "locked", "closedOut" to "open", "single" to null)) {
            dao.upsert(job.copy(id = tab, sourceTabId = tab, sourceGroupId = group))
        }
        dao.upsert(job.copy(id = "unknown"))
        val present = object : PartialFiles {
            override fun create(job: DownloadJob): String = throw AssertionError()
            override fun size(uri: String): Long? = 4
            override fun open(uri: String, offset: Long): OutputStream = throw AssertionError()
        }

        assertEquals("a lock without a passcode has no effect", 6, recoverJobs(dao, present, hasPasscode = false).size)
        val shown = setOf("movedOut", "closedOut", "single", "unknown")
        assertEquals(shown, recoverJobs(dao, present, hasPasscode = true).map { it.id }.toSet())
        assertEquals("the others are not stored any more", shown, dao.observeAll().first().map { it.id }.toSet())
    }

    /** Killed before the queued update of the stored download: the close itself must have written the tab's last group. */
    @Test fun aTabMovedAndClosedJustBeforeTheKillStillHidesItsDownload() = runTest {
        database.folderDao().insertFolder(TabFolder(id = "old", title = "O"))
        database.folderDao().insertFolder(TabFolder(id = "new", title = "N"))
        database.tabDao().insertTab(Tab(id = "t", parentId = "old"))
        dao.upsert(job.copy(sourceTabId = "t", sourceGroupId = "old"))

        database.tabDao().setTabsParent(listOf("t"), "new")
        database.recentlyClosedDao().close(emptyList(), listOf("t"), limit = 25, olderThan = 0)
        database.folderDao().setFolderLocked("new", true)

        assertEquals(emptyList<DownloadJob>(), recoverJobs(dao, files, hasPasscode = true))
    }

    @Test fun aDownloadPausedBeforeItHadAFileStartsFromZero() = runTest {
        val early = job.copy(destinationUri = "", bytesDone = 0)
        dao.upsert(early)
        assertEquals(listOf(early), recoverJobs(dao, files, hasPasscode = true))
        assertEquals(early, dao.get(job.id))

        dao.upsert(job.copy(destinationUri = "")) // bytes of a file nobody knows
        assertEquals(emptyList<DownloadJob>(), recoverJobs(dao, files, hasPasscode = true))

        database.folderDao().insertFolder(TabFolder(id = "locked", title = "L", isLocked = true))
        dao.upsert(early.copy(sourceTabId = "closed", sourceGroupId = "locked"))
        assertEquals(emptyList<DownloadJob>(), recoverJobs(dao, files, hasPasscode = true))
    }

    /** One MediaStore row. */
    private class Media(private val file: File) : ContentProvider() {
        var pending = true
        var exists = true

        override fun onCreate() = true
        override fun getType(uri: Uri) = "application/zip"
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))

        override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
            selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
            val columns = requireNotNull(projection)
            return MatrixCursor(columns).apply {
                if (exists) addRow(columns.map { if (it == MediaStore.MediaColumns.IS_PENDING) (if (pending) 1 else 0) else file.name })
            }
        }

        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
            pending = requireNotNull(values).getAsInteger(MediaStore.MediaColumns.IS_PENDING) == 1
            return 1
        }

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
            if (selection == "${MediaStore.MediaColumns.IS_PENDING} = 1" && !pending) return 0
            exists = false
            return 1
        }
    }
}
