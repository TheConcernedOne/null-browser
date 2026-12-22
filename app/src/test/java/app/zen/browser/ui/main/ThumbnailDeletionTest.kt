/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.app.Application
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import java.io.File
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
}
