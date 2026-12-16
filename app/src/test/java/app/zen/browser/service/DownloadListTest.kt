/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import org.junit.Assert.*
import org.junit.Test

class DownloadListTest {
    @Test fun mapsMediaStoreSecondsToMilliseconds() {
        val item = mapDownload("content://downloads/1", "report.pdf", 2048, 1_700_000_000, "application/pdf")
        assertEquals("report.pdf", item.name)
        assertEquals(2048L, item.size)
        assertEquals(1_700_000_000_000L, item.dateMillis)
        assertEquals("application/pdf", item.mimeType)
        assertNull(item.filePath)
    }
    @Test fun missingMetadataHasUsableFallbacks() {
        val item = mapDownload("content://downloads/2", " ", -1, -1, null)
        assertEquals("Download", item.name)
        assertNull(item.size)
        assertEquals(0L, item.dateMillis)
        assertEquals("application/octet-stream", item.mimeType)
    }
    @Test fun zeroByteFilesAreNotUnknownSize() {
        assertEquals(0L, mapDownload("uri", "empty", 0, 1, "text/plain").size)
        assertNull(mapDownload("uri", null, null, 1, "").size)
    }
    @Test fun newestFirstAcrossBothStoragePaths() {
        val old = mapDownload("uri1", "old", 1, 1, null)
        val recent = DownloadItem("uri2", "new", 2, 2000, "text/plain", "/Download/new")
        assertEquals(listOf(recent, old), newestDownloads(listOf(old, recent)))
    }
    @Test fun tiesUseNameThenUriAndDoNotModifyInput() {
        val b = mapDownload("uri2", "b", null, 1, null)
        val a2 = mapDownload("uri2", "a", null, 1, null)
        val a1 = mapDownload("uri1", "a", null, 1, null)
        val input = listOf(b, a2, a1)
        assertEquals(listOf(a1, a2, b), newestDownloads(input))
        assertEquals(listOf(b, a2, a1), input)
        assertTrue(newestDownloads(emptyList()).isEmpty())
    }
}
