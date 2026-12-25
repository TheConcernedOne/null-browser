/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import android.app.Application
import app.zen.browser.model.DownloadJob
import app.zen.browser.model.DownloadJobState
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.WebRequestError
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Pausing and continuing: never a mixed-up file, and always a reason the person can read. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DownloadTransferTest {
    @get:Rule val tmp = TemporaryFolder()

    private val etag = "\"v1\""
    private val job = DownloadJob(id = "j", url = "https://example.com/f.zip", fileName = "f.zip", mimeType = "application/zip",
        destinationUri = "", totalBytes = 100, bytesDone = 40, validator = etag, state = DownloadJobState.PAUSED)
    private fun fail(reason: DownloadJobState) = ResumeStep.Fail(reason)

    @Test fun everyAnswerToARangeRequestHasOneMeaning() {
        val range = "Content-Range" to "bytes 40-99/100"
        val tag = "ETag" to etag
        val changed = fail(DownloadJobState.FILE_CHANGED)
        val refused = fail(DownloadJobState.SERVER_REFUSED)
        val table = listOf(
            Triple(206, mapOf(range, tag), ResumeStep.Append(100, 100)),
            Triple(206, mapOf("content-range" to "BYTES 40-99/*"), ResumeStep.Append(100, 100)),
            Triple(206, mapOf("Content-Range" to "bytes 40-79/100", tag), ResumeStep.Append(100, 80)),
            Triple(206, mapOf("Content-Range" to "bytes 40-39/100", tag), ResumeStep.Refetch),
            Triple(206, mapOf("Content-Range" to "bytes 40-100/100", tag), ResumeStep.Refetch),
            Triple(206, mapOf("Content-Range" to "bytes 40-100/*", tag), ResumeStep.Refetch),
            Triple(206, mapOf("Content-Range" to "bytes 41-99/100", tag), ResumeStep.Refetch),
            Triple(206, mapOf(tag), ResumeStep.Refetch),
            Triple(206, mapOf(range, "Content-Encoding" to "gzip"), ResumeStep.Refetch),
            Triple(206, mapOf("Content-Range" to "bytes 40-119/120", tag), changed),
            Triple(206, mapOf(range, "ETag" to "\"v2\""), changed),
            Triple(200, mapOf(tag, "Content-Length" to "100"), ResumeStep.Restart),
            Triple(200, emptyMap(), ResumeStep.Restart),
            Triple(200, mapOf("ETag" to "\"v2\"", "Content-Length" to "100"), changed),
            Triple(200, mapOf("Content-Length" to "120"), changed),
            Triple(200, mapOf("Content-Type" to "text/html; charset=utf-8"), refused),
            Triple(416, mapOf("Content-Range" to "bytes */40"), changed),
            Triple(416, mapOf("Content-Range" to "bytes */100"), changed),
            Triple(416, mapOf("Content-Range" to "bytes */120"), changed),
            Triple(416, emptyMap(), ResumeStep.Refetch),
            Triple(403, emptyMap(), refused),
            Triple(404, mapOf("Content-Type" to "text/html"), refused),
            Triple(500, emptyMap(), refused),
            Triple(0, emptyMap(), refused),
        )
        for ((status, headers, expected) in table) assertEquals("$status $headers", expected, resumeStep(status, headers, 40, job))
    }

    @Test fun aFileIsOnlyCompleteAtItsRecordedLength() {
        val end = mapOf("Content-Range" to "bytes */40")
        for (total in listOf(40L, null)) {
            assertEquals(ResumeStep.Complete, resumeStep(416, end, 40, job.copy(totalBytes = total)))
            assertEquals(ResumeStep.Complete, resumeStep(416, end + ("ETag" to etag), 40, job.copy(totalBytes = total)))
            assertEquals(fail(DownloadJobState.FILE_CHANGED), resumeStep(416, end + ("ETag" to "\"v2\""), 40, job.copy(totalBytes = total)))
        }
    }

    @Test fun aRequestForTheWholeFileTakesOnlyTheWholeFile() {
        assertEquals("another version is fine: nothing of the old one is kept", ResumeStep.Restart, resumeStep(200, mapOf("ETag" to "\"v2\""), 0, job))
        for (status in listOf(206, 416, 404)) assertEquals(fail(DownloadJobState.SERVER_REFUSED), resumeStep(status, emptyMap(), 0, job))
        assertEquals(ResumeStep.Restart, resumeStep(200, mapOf("Content-Type" to "text/html"), 0, job.copy(mimeType = "text/html")))
    }

    @Test fun onlyAProofOfTheSameBytesCounts() {
        assertEquals(etag, downloadValidator(mapOf("etag" to etag, "Last-Modified" to "Mon")))
        assertEquals("a weak tag allows other bytes", "Mon", downloadValidator(mapOf("ETag" to "W/\"v1\"", "Last-Modified" to "Mon")))
        assertNull(downloadValidator(mapOf("ETag" to "W/\"v1\"")))
        assertNull("offsets in a packed body mean nothing", downloadValidator(mapOf("ETag" to etag, "Content-Encoding" to "gzip")))
        assertEquals(etag, downloadValidator(mapOf("ETag" to etag, "Content-Encoding" to "identity")))
        assertEquals(5L, downloadSize(mapOf("content-length" to " 5 ")))
        assertNull(downloadSize(mapOf("Content-Length" to "5", "Content-Encoding" to "br")))
        assertNull(downloadSize(mapOf("Content-Length" to "-1")))
    }

    // The transfer itself, on real files

    private inner class Files(private val broken: IOException? = null) : PartialFiles {
        var made = 0
        override fun create(job: DownloadJob): String = File(tmp.root, "part${made++}").apply { createNewFile() }.path
        override fun size(uri: String): Long? = File(uri).takeIf { uri.isNotEmpty() && it.isFile }?.length()
        override fun open(uri: String, offset: Long): OutputStream {
            broken?.let { throw it }
            return FileOutputStream(uri, true).also { it.channel.truncate(offset) }
        }
    }

    private val content = ByteArray(200_000) { (it / 7).toByte() }
    private fun partial(bytes: Int): DownloadJob {
        val file = tmp.newFile().apply { writeBytes(content.copyOf(bytes)) }
        return job.copy(destinationUri = file.path, bytesDone = bytes.toLong(), totalBytes = content.size.toLong())
    }

    private fun rest(from: Int) = Reply(206, mapOf("ETag" to etag, "Content-Range" to "bytes $from-${content.size - 1}/${content.size}"),
        ByteArrayInputStream(content, from, content.size - from))
    private val whole get() = Reply(200, mapOf("ETag" to etag, "Content-Length" to "${content.size}"), ByteArrayInputStream(content))

    private suspend fun run(
        start: DownloadJob, first: InputStream? = null, files: Files = Files(), signal: StopSignal = StopSignal(),
        onJob: (DownloadJob) -> Unit = {}, fetch: suspend (DownloadJob, Long) -> Reply = { _, _ -> throw AssertionError("no request expected") },
    ): DownloadJob {
        first?.let(signal::hold)
        return transfer(start, first, files, signal, fetch, onJob)
    }

    private suspend fun failure(block: suspend () -> Unit): DownloadJobState = try {
        block()
        throw AssertionError("should have failed")
    } catch (error: IOException) {
        failureOf(error)
    }

    @Test fun theFirstAnswerIsSavedWithoutAnotherRequest() = runTest {
        val seen = mutableListOf<Long>()
        val done = run(job.copy(bytesDone = 0, totalBytes = content.size.toLong()), ByteArrayInputStream(content), onJob = { seen += it.bytesDone })
        assertTrue(content.contentEquals(File(done.destinationUri).readBytes()))
        assertEquals(seen.sorted(), seen)
        assertEquals(content.size.toLong(), done.bytesDone)
    }

    @Test fun aStoppedDownloadGoesOnWhereItWas() = runTest {
        val offsets = mutableListOf<Long>()
        val done = run(partial(70_000)) { _, offset -> offsets += offset; rest(offset.toInt()) }
        assertEquals(listOf(70_000L), offsets)
        assertTrue(content.contentEquals(File(done.destinationUri).readBytes()))
    }

    @Test fun theShorterOfFileAndNoteIsTrusted() = runTest {
        val written = partial(70_000)
        // More in the file than was noted, and the other way round.
        for ((start, expected) in listOf(written.copy(bytesDone = 60_000) to 60_000L, partial(50_000).copy(bytesDone = 60_000) to 50_000L)) {
            val done = run(start) { _, offset -> assertEquals(expected, offset); rest(offset.toInt()) }
            assertTrue(content.contentEquals(File(done.destinationUri).readBytes()))
        }
    }

    /** The part from [from], announced up to [to] (not included) but with [sent] bytes in the body. */
    private fun part(from: Int, to: Int, total: String, sent: Int = to - from) = Reply(206,
        mapOf("ETag" to etag, "Content-Range" to "bytes $from-${to - 1}/$total"), ByteArrayInputStream(content.copyOfRange(from, from + sent)))

    @Test fun anAnswerThatIsOnlyAPartIsFollowedByTheRest() = runTest {
        for (total in listOf("${content.size}", "*")) {
            val offsets = mutableListOf<Long>()
            val start = partial(70_000).let { if (total == "*") it.copy(totalBytes = null) else it }
            val done = run(start) { _, offset ->
                offsets += offset
                when (offset) {
                    70_000L -> part(70_000, 90_000, total)
                    90_000L -> part(90_000, content.size, total)
                    else -> Reply(416, mapOf("Content-Range" to "bytes */$offset"), null)
                }
            }
            assertEquals(if (total == "*") listOf(70_000L, 90_000L, 200_000L) else listOf(70_000L, 90_000L), offsets)
            assertTrue(content.contentEquals(File(done.destinationUri).readBytes()))
            assertEquals(content.size.toLong(), done.totalBytes)
        }
    }

    @Test fun aRangeBodyHasExactlyTheAnnouncedLength() = runTest {
        val start = partial(70_000).copy(totalBytes = null)
        assertEquals(DownloadJobState.CONNECTION_LOST, failure { run(start) { _, _ -> part(70_000, 90_000, "*", sent = 10_000) } })
        assertEquals(DownloadJobState.FILE_CHANGED, failure { run(partial(70_000)) { _, _ -> part(70_000, 90_000, "${content.size}", sent = 30_000) } })
    }

    @Test fun aServerWithoutRangesStartsOverInTheSameFile() = runTest {
        val start = partial(70_000)
        val done = run(start) { _, _ -> whole }
        assertEquals(start.destinationUri, done.destinationUri)
        assertTrue(content.contentEquals(File(done.destinationUri).readBytes()))
    }

    @Test fun aUselessRangeAnswerIsAskedAgainOnceForTheWholeFile() = runTest {
        val offsets = mutableListOf<Long>()
        val done = run(partial(70_000)) { _, offset -> offsets += offset; if (offset > 0) Reply(416, emptyMap(), null) else whole }
        assertEquals(listOf(70_000L, 0L), offsets)
        assertTrue(content.contentEquals(File(done.destinationUri).readBytes()))
        offsets.clear()
        assertEquals(DownloadJobState.SERVER_REFUSED, failure { run(partial(70_000)) { _, offset -> offsets += offset; Reply(416, emptyMap(), null) } })
        assertEquals(2, offsets.size)
    }

    @Test fun withoutAProofTheDownloadStartsOver() = runTest {
        val done = run(partial(70_000).copy(validator = null)) { _, offset -> assertEquals(0L, offset); whole }
        assertTrue(content.contentEquals(File(done.destinationUri).readBytes()))
        assertEquals("the new answer's proof is kept", etag, done.validator)
    }

    @Test fun aMissingFileIsMadeAgain() = runTest {
        val start = partial(70_000)
        File(start.destinationUri).delete()
        val done = run(start) { _, offset -> assertEquals(0L, offset); whole }
        assertTrue(content.contentEquals(File(done.destinationUri).readBytes()))
    }

    @Test fun aFinishedFileNeedsNoMoreBytes() = runTest {
        val done = run(partial(content.size)) { _, offset -> Reply(416, mapOf("Content-Range" to "bytes */$offset"), null) }
        assertEquals(content.size.toLong(), done.bytesDone)
    }

    @Test fun aFileThatGotShorterIsNotPublished() = runTest {
        assertEquals(DownloadJobState.FILE_CHANGED,
            failure { run(partial(70_000)) { _, offset -> Reply(416, mapOf("Content-Range" to "bytes */$offset"), null) } })
    }

    @Test fun aStreamThatEndsEarlyIsALostConnection() = runTest {
        var last: DownloadJob? = null
        val reason = failure { run(partial(0).copy(validator = null), onJob = { last = it }) { _, _ ->
            Reply(200, mapOf("ETag" to etag, "Content-Length" to "${content.size}"), ByteArrayInputStream(content, 0, 90_000))
        } }
        assertEquals(DownloadJobState.CONNECTION_LOST, reason)
        assertEquals("what came is kept for Retry", 90_000L, last!!.failed(reason).bytesDone)
    }

    @Test fun aChangedFileKeepsNothingOfTheOldOne() {
        val kept = job.failed(DownloadJobState.FILE_CHANGED)
        assertEquals(0L, kept.bytesDone)
        assertNull(kept.validator)
        assertNull(kept.totalBytes)
        assertEquals(etag, job.failed(DownloadJobState.CONNECTION_LOST).validator)
    }

    /** Pause must not wait for a read that Gecko cannot interrupt, and that read must not write any more. */
    @Test fun nothingIsWrittenAfterAStop() = runTest {
        val signal = StopSignal()
        var closed = false
        var reads = 0
        val body = object : InputStream() {
            override fun read(): Int = throw AssertionError()
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (++reads == 2) assertTrue(signal.stop()) // while this read is waiting
                return 1000
            }
            override fun close() { closed = true }
        }
        val seen = mutableListOf<DownloadJob>()
        try {
            run(job.copy(bytesDone = 0, totalBytes = null), body, signal = signal, onJob = { seen += it })
            fail("should have stopped")
        } catch (_: CancellationException) {
        }
        assertEquals(1000L, seen.last().bytesDone)
        assertEquals(1000L, File(seen.last().destinationUri).length())
        assertTrue(closed)
    }

    @Test fun aFinishedDownloadCannotBeStopped() = runTest {
        val signal = StopSignal()
        run(job.copy(bytesDone = 0, totalBytes = null), ByteArrayInputStream(content), signal = signal)
        assertFalse(signal.stop())
    }

    @Test fun everyErrorHasAReason() = runTest {
        assertEquals(DownloadJobState.STORAGE_FULL,
            failure { run(partial(10), files = Files(IOException("write failed: ENOSPC (No space left on device)"))) { _, offset -> rest(offset.toInt()) } })
        assertEquals(DownloadJobState.STORAGE_FULL, failureOf(IOException("x", IOException("No space left on device"))))
        assertEquals(DownloadJobState.CONNECTION_LOST, failureOf(IOException("Timed out")))
        assertEquals(DownloadJobState.SERVER_REFUSED,
            failureOf(WebRequestError(WebRequestError.ERROR_SECURITY_BAD_CERT, WebRequestError.ERROR_CATEGORY_SECURITY)))
        assertEquals(DownloadJobState.CONNECTION_LOST,
            failureOf(WebRequestError(WebRequestError.ERROR_NET_TIMEOUT, WebRequestError.ERROR_CATEGORY_NETWORK)))
    }

    // What the person sees

    @Test fun textsNameTheProgressOrTheReason() {
        val mb = 1024L * 1024
        assertEquals("6.1 of 18 MB", progressText((6.1 * mb).toLong(), 18 * mb))
        assertEquals("900 KB of 18 MB", progressText(900L * 1024, 18 * mb))
        assertEquals("6.1 MB", progressText((6.1 * mb).toLong(), null))
        val paused = job.copy(bytesDone = 41 * mb, totalBytes = 66 * mb)
        assertEquals("41 of 66 MB", paused.statusText(running = true))
        assertEquals("Paused, 41 of 66 MB", paused.statusText(running = false))
        val texts = DownloadJobState.entries.drop(1).map { paused.failed(it).statusText(running = false) }
        assertEquals(listOf("Failed, connection lost", "Failed, storage full", "Failed, server refused", "Failed, file changed"), texts)
        assertEquals(400, job.permille)
        assertNull(job.copy(totalBytes = null).permille)
        assertNull(job.copy(totalBytes = 0).permille)
    }

    @Test fun eachStateHasItsButtons() {
        assertEquals(listOf(DownloadAction.PAUSE), Download(job, running = true).actions())
        assertEquals("a file made on the phone cannot be asked for again", listOf(DownloadAction.CANCEL), Download(job.copy(url = "blob:x"), running = true).actions())
        assertEquals(listOf(DownloadAction.RESUME, DownloadAction.CANCEL), Download(job, running = false).actions())
        for (reason in DownloadJobState.entries.drop(1)) assertEquals(listOf(DownloadAction.RETRY), Download(job.failed(reason), running = false).actions())
    }

    /** A locked private tab has its own cookies, and the rest could only be asked for without them. */
    @Test fun aDownloadWithCookiesNobodyElseHasCannotBePaused() {
        val ordinary = Download(job, running = true, isPrivate = true, fetchFlags = GeckoWebExecutor.FETCH_FLAGS_PRIVATE)
        assertEquals(listOf(DownloadAction.PAUSE), ordinary.actions())
        val locked = ordinary.copy(fetchFlags = GeckoWebExecutor.FETCH_FLAGS_PRIVATE or GeckoWebExecutor.FETCH_FLAGS_ANONYMOUS)
        assertEquals(listOf(DownloadAction.CANCEL), locked.actions())
        assertFalse("a failed one gets no Retry", locked.canPause)
    }
}
