/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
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

    @Test fun downloadsThatFinishTogetherKeepTheirOwnFile() {
        val count = 8
        val pool = Executors.newFixedThreadPool(count)
        try {
            repeat(50) { round ->
                val together = CyclicBarrier(count)
                val files = pool.invokeAll(List(count) { index ->
                    Callable {
                        val folder = DownloadFolder(tmp.root) // each download has its own
                        together.await()
                        val file = folder.create("$round.txt").apply { writeText("$index") }
                        together.await()
                        folder.publish(file, "$round.txt")
                    }
                }).map { it.get() }
                assertEquals(List(count) { "$it" }, files.map { it.readText() })
            }
        } finally {
            pool.shutdownNow()
        }
    }
}
