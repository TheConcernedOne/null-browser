/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.app.Application
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ThumbnailDeletionTest {
    @Test
    fun delete_removesCachedPictureFilesAndVersion() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = ThumbnailStore(context)
        val tabId = "deleted-tab"
        store.save(tabId, Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))
        assertNotNull(store.load(tabId))
        val pendingFile = File(context.cacheDir, "thumbnails/$tabId.tmp")
        pendingFile.writeText("pending capture")

        assertTrue(store.delete(tabId))

        assertNull(store.load(tabId))
        assertFalse(File(context.cacheDir, "thumbnails/$tabId.webp").exists())
        assertFalse(pendingFile.exists())
        assertFalse(store.versions.value.containsKey(tabId))
    }

    @Test
    fun lateCapture_cannotRecreateADeletedPicture() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = ThumbnailStore(context)
        val tabId = "late-capture"
        store.delete(tabId)

        store.save(tabId, Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))

        assertNull(store.load(tabId))
        assertFalse(File(context.cacheDir, "thumbnails/$tabId.webp").exists())
        assertFalse(store.versions.value.containsKey(tabId))
    }

    /** Whichever gets the lock first, the closed tab's picture must not survive the sweep. */
    @Test
    fun saveRacingTheSweep_leavesNoFile() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = ThumbnailStore(context)
        repeat(20) { round ->
            // Undispatched: the save is asked for before the sweep starts, then both compete for the lock.
            val late = listOf("closed$round", "kept").map { id ->
                launch(start = CoroutineStart.UNDISPATCHED) {
                    store.save(id, Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))
                }
            }
            assertTrue(store.deleteExcept(setOf("kept")))
            late.forEach { it.join() }

            assertFalse(File(context.cacheDir, "thumbnails/closed$round.webp").exists())
            assertNull(store.load("closed$round"))
            assertTrue(File(context.cacheDir, "thumbnails/kept.webp").exists())
        }
    }

    @Test
    fun sweep_forgetsThePictureButLetsALaterSaveThrough() = runTest {
        val store = ThumbnailStore(ApplicationProvider.getApplicationContext<Application>())
        store.save("tab", Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))

        store.deleteExcept(emptySet())
        assertNull(store.load("tab"))
        assertFalse(store.versions.value.containsKey("tab"))

        store.save("tab", Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))
        assertNotNull(store.load("tab"))
    }

    @Test
    fun save_freesTheFullSizeCaptureButKeepsASmallOne() = runTest {
        val store = ThumbnailStore(ApplicationProvider.getApplicationContext<Application>())
        val big = Bitmap.createBitmap(720, 1280, Bitmap.Config.ARGB_8888)
        val small = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)

        store.save("big", big)
        store.save("small", small)

        assertTrue(big.isRecycled)
        assertFalse(small.isRecycled)
        assertNotNull(store.load("big"))
    }

    @Test
    fun slowDecode_neverShowsAPictureThatWasReplacedMeanwhile() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        lateinit var store: ThumbnailStore
        var decodes = 0
        store = ThumbnailStore(context) {
            // While the first decode runs, a newer picture is saved and then dropped from memory.
            val size = if (decodes++ == 0) 4 else 8
            if (size == 4) runBlocking {
                store.save("raced", Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888))
                store.trimMemory()
            }
            Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        }
        store.save("raced", Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))
        store.trimMemory()

        assertEquals(8, store.load("raced")?.width)
        assertEquals(8, store.load("raced")?.width)
        assertEquals(2, decodes)
    }

    @Test
    fun trimMemory_dropsTheMemoryCopyOnly() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = ThumbnailStore(context)
        store.save("trimmed", Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))
        // With the file gone, only the memory copy can answer.
        File(context.cacheDir, "thumbnails/trimmed.webp").delete()
        assertNotNull(store.load("trimmed"))

        store.trimMemory()

        assertNull(store.load("trimmed"))
    }

    /** The tab's group was locked: old and waiting pictures go; once the lock is removed new ones are kept. */
    @Test
    fun forget_refusesWaitingSavesButNotLaterOnes() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = ThumbnailStore(context)
        repeat(20) { round ->
            val id = "locked$round"
            store.save(id, Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))
            val waiting = launch(start = CoroutineStart.UNDISPATCHED) {
                store.save(id, Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))
            }
            assertTrue(store.forget(setOf(id)))
            waiting.join()
            assertNull(store.load(id))
            assertFalse(File(context.cacheDir, "thumbnails/$id.webp").exists())

            store.save(id, Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))
            assertNotNull(store.load(id))
        }
    }

    /** A restored backup may hold any text as an id. */
    @Test
    fun anIdThatLeavesTheFolderTouchesNoFile() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        var decoded = 0
        val store = ThumbnailStore(context) { decoded++; Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888) }
        val outside = File(context.cacheDir, "outside.webp").apply { writeText("not a thumbnail") }
        for (id in listOf("../outside", "sub/../../outside")) {
            File(context.cacheDir, "thumbnails/sub").mkdirs()
            store.save(id, Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))
            assertNull(store.load(id))
            assertTrue(store.delete(id))
            assertTrue(store.forget(setOf(id)))
            assertEquals("not a thumbnail", outside.readText())
        }
        assertEquals(0, decoded)

        val uuid = "0b5e2c1a-7d3f-4a52-9c1e-8f6a2b3c4d5e"
        store.save(uuid, Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))
        assertTrue("the name of existing pictures stays", File(context.cacheDir, "thumbnails/$uuid.webp").isFile)
    }
}
