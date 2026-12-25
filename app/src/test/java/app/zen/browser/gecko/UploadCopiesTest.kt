/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** BUG-063: copies of chosen files, from private tabs too, stayed in the cache. */
class UploadCopiesTest {
    @get:Rule val temp = TemporaryFolder()

    private val deleteNow: (List<File>) -> Unit = { folders -> folders.forEach { it.deleteRecursively() } }
    private fun copy(name: String) = File(temp.root, name).apply { mkdirs(); File(this, "file.txt").writeText("x") }

    @Test fun copiesStayWhileTheTabIsOpenAndGoWithIt() {
        val uploads = UploadCopies(deleteNow)
        val first = copy("first")
        val second = copy("second")
        uploads.settle(first, handed = true)
        uploads.settle(second, handed = true)
        assertTrue(first.exists() && second.exists())
        uploads.close()
        assertFalse(first.exists() || second.exists())
    }

    @Test fun copiesNobodyWillReadGoAtOnce() {
        val uploads = UploadCopies(deleteNow)
        val cancelled = copy("cancelled")
        uploads.settle(cancelled, handed = false)
        assertFalse(cancelled.exists())

        uploads.close()
        val late = copy("late") // still being copied when the tab closed
        uploads.settle(late, handed = true)
        assertFalse(late.exists())
    }

    @Test fun aNewProcessKeepsNothing() {
        copy("a")
        copy("b")
        deleteOldUploads(temp.root, deleteNow)
        assertEquals(0, temp.root.list()!!.size)
        deleteOldUploads(File(temp.root, "missing")) { error("nothing to delete") }
    }
}
