/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import app.zen.browser.model.DownloadJob
import app.zen.browser.model.DownloadJobState
import app.zen.browser.model.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadNamingTest {

    private fun name(url: String, disposition: String? = null, type: String? = null) =
        resolveDownloadName(url, disposition, type)

    @Test
    fun quotedFilename_isUsed() {
        assertEquals(
            DownloadName("My Report.pdf", "application/pdf"),
            name("https://x.com/get?id=1", "attachment; filename=\"My Report.pdf\"", "application/pdf"),
        )
    }

    @Test
    fun utf8FilenameStar_winsOverFilename() {
        val header = "attachment; filename=\"fallback.txt\"; filename*=UTF-8''na%C3%AFve%20caf%C3%A9.txt"
        assertEquals("naïve café.txt", name("https://x.com/a", header, "text/plain").fileName)
    }

    @Test
    fun latin1FilenameStar_isDecoded() {
        assertEquals("éuro.txt", fileNameFromContentDisposition("attachment; filename*=ISO-8859-1''%E9uro.txt"))
    }

    @Test
    fun unquotedFilename_andEscapedQuotes() {
        assertEquals("a.zip", fileNameFromContentDisposition("attachment; filename=a.zip; size=3"))
        assertEquals("say \"hi\".txt", fileNameFromContentDisposition("attachment; filename=\"say \\\"hi\\\".txt\""))
        assertNull(fileNameFromContentDisposition("inline"))
    }

    @Test
    fun noHeader_usesUrlSegmentWithoutQuery() {
        assertEquals(
            DownloadName("dummy.pdf", "application/pdf"),
            name("https://www.w3.org/files/dummy.pdf?x=1&y=2#page=3", type = "application/pdf"),
        )
        assertEquals("my file.pdf", name("https://x.com/docs/my%20file.pdf").fileName)
    }

    @Test
    fun typeFromExtension_whenServerSaysNothing() {
        assertEquals("application/pdf", name("https://x.com/a.pdf").mimeType)
        assertEquals("application/pdf", name("https://x.com/a.pdf", type = "application/octet-stream").mimeType)
        assertEquals(FALLBACK_MIME, name("https://x.com/a.unknownx").mimeType)
    }

    @Test
    fun missingExtension_isAddedFromType() {
        assertEquals("report.pdf", name("https://x.com/report", type = "application/pdf; charset=binary").fileName)
        assertEquals("download.png", name("https://x.com/", type = "image/png").fileName)
        assertEquals("v1.2.pdf", name("https://x.com/v1.2", type = "application/pdf").fileName)
    }

    @Test
    fun scriptName_takesTheServedType() {
        assertEquals("get.pdf", name("https://x.com/get.php?id=4", type = "application/pdf").fileName)
        assertEquals("photo.png", name("https://x.com/photo.jpg", type = "image/png").fileName)
        // A header name is the server's choice: keep it.
        assertEquals("a.jpg", name("https://x.com/x", "attachment; filename=a.jpg", "image/png").fileName)
        // Text types often serve .csv/.log files: keep them.
        assertEquals("data.csv", name("https://x.com/data.csv", type = "text/plain").fileName)
    }

    @Test
    fun blobAndDataUrls_fallBackToDownload() {
        assertEquals(DownloadName("download.png", "image/png"), name("data:image/png;base64,iVBORw0KGgo="))
        assertEquals("download.zip", name("blob:https://x.com/1b2c-33", type = "application/zip").fileName)
        assertEquals(DownloadName("download", FALLBACK_MIME), name("blob:https://x.com/1b2c-33"))
    }

    @Test
    fun pathsAndControlCharacters_areStripped() {
        assertEquals("passwd", name("https://x.com/a", "attachment; filename=\"../../etc/passwd\"").fileName)
        assertEquals("evil.exe", name("https://x.com/a", "attachment; filename=\"C:\\\\temp\\\\evil.exe\"").fileName)
        assertEquals("a_b_c.txt", name("https://x.com/a", "attachment; filename=\"a\tb:c.txt\"").fileName)
        assertEquals("hidden", sanitizeFileName(".hidden"))
        assertNull(sanitizeFileName("..."))
        // Nothing usable in the header: fall back to the URL.
        assertEquals("real.pdf", name("https://x.com/real.pdf", "attachment; filename=\"///\"").fileName)
    }

    @Test
    fun longNames_keepTheirExtension() {
        val long = "a".repeat(300) + ".pdf"
        val result = name("https://x.com/$long").fileName
        assertEquals(120, result.length)
        assertEquals(".pdf", result.takeLast(4))
    }

    @Test
    fun takenNames_getANumber() {
        val existing = setOf("a.pdf", "a (1).pdf", "notes")
        assertEquals("b.pdf", uniqueFileName("b.pdf", existing::contains))
        assertEquals("a (2).pdf", uniqueFileName("a.pdf", existing::contains))
        assertEquals("notes (1)", uniqueFileName("notes", existing::contains))
    }

    @Test
    fun fileSizes_areReadable() {
        assertEquals("512 B", formatFileSize(512))
        assertEquals("1.5 KB", formatFileSize(1536))
        assertEquals("2.1 MB", formatFileSize(2_200_000))
        assertEquals("15 MB", formatFileSize(15L * 1024 * 1024))
    }

    private fun offer(id: String, secret: Boolean = false) = DownloadOffer(
        id, "secret.pdf", "application/pdf", null, ByteArray(0).inputStream(), Tab(id = "tab-$id", url = "https://a.example/"), secret,
    )

    /** The group can be locked while the file still downloads, and opened again before it is done. */
    @Test fun aLockedTabsDownloadStopsNamingItsFile() {
        val secrets = SecretDownloads()
        secrets.add(offer("a"))
        secrets.add(offer("b"))
        assertEquals("secret (1).pdf", secrets.label("a", "secret (1).pdf"))
        assertEquals(listOf("a"), secrets.conceal({ it }) { it.id == "tab-a" })
        assertEquals("reported once", emptyList<String>(), secrets.conceal({ it }) { it.id == "tab-a" })
        secrets.conceal({ it }) { false }
        assertEquals(PRIVATE_FILE_LABEL, secrets.label("a", "secret (1).pdf"))
        assertEquals("secret.pdf", secrets.label("b", "secret.pdf"))
    }

    /** BUG-069: the copy from when the download began still said "no group". */
    @Test fun aClosedTabsDownloadFollowsTheGroupItWasLastIn() {
        val secrets = SecretDownloads()
        secrets.add(offer("a"))
        assertEquals(emptyList<String>(), secrets.conceal({ it.copy(parentId = "work") }) { false }) // moved into a group
        assertEquals(listOf("a"), secrets.conceal({ null }) { it.parentId == "work" }) // closed, then the group is locked
    }

    private fun job(id: String) = DownloadJob(id = id, url = "https://a.example/secret.pdf", fileName = "secret.pdf", mimeType = "application/pdf",
        destinationUri = "", totalBytes = null, bytesDone = 1, validator = null, state = DownloadJobState.PAUSED)

    /** The process ended while the download was paused, and its tab is closed. */
    @Test fun aRestoredDownloadStillFollowsItsGroup() {
        val before = SecretDownloads()
        before.add(offer("a"))
        val moves = mutableListOf<Pair<String, String?>>()
        repeat(2) { before.conceal({ it.copy(parentId = "work") }, { id, group -> moves += id to group }) { false } }
        assertEquals("told once, for the stored row", listOf<Pair<String, String?>>("a" to "work"), moves)
        val stored = before.toStore(job("a"))!!
        assertEquals("tab-a" to "work", stored.sourceTabId to stored.sourceGroupId)

        val after = SecretDownloads()
        after.restore(stored)
        assertEquals(stored, after.toStore(stored))
        assertEquals(listOf("a"), after.conceal({ null }) { it.parentId == "work" })
        assertNull("a secret download is not stored", after.toStore(stored))
    }

    /** BUG-068 */
    @Test fun aRunningDownloadWithClearedHistoryIsNotStoredAgain() {
        val secrets = SecretDownloads()
        secrets.add(offer("a"))
        secrets.add(offer("b"))
        secrets.historyCleared("a")
        assertNull(secrets.toStore(job("a")))
        assertEquals("secret.pdf", secrets.toStore(job("b"))?.fileName)
        assertEquals("cleared is not secret", "secret.pdf", secrets.label("a", "secret.pdf"))
    }

    @Test fun aPrivateDownloadIsNeverNamed() {
        val secrets = SecretDownloads()
        val offer = offer("a", secret = true)
        secrets.add(offer)
        assertEquals(PRIVATE_FILE_LABEL, offer.label())
        assertEquals(PRIVATE_FILE_LABEL, secrets.label("a", "secret.pdf"))
    }
}
