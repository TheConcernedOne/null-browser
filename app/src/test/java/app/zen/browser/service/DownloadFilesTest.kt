/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Android 8-9, where downloads are plain files. */
class DownloadFilesTest {
    @get:Rule val tmp = TemporaryFolder()

    /** The name comes from the site, so no name may make a finished file look like a partial one. */
    @Test fun theCleanUpTakesOnlyUnknownPartialFiles() {
        val folder = DownloadFolder(tmp.root)
        val name = "notes.zenpart"
        val finished = folder.publish(folder.create(name).apply { writeText("done") }, name)
        val paused = folder.create(name)
        val orphan = folder.create(name)
        assertEquals("a partial file is not listed", listOf(finished), folder.finished())

        folder.deleteOrphans(listOf(paused))
        assertEquals("done", finished.readText())
        assertTrue(paused.isFile)
        assertFalse(orphan.exists())
        assertEquals("notes (1).zenpart", folder.publish(paused, name).name)
        assertEquals("no download can be called like the folder", "partial", sanitizeFileName(".partial"))
    }
}
