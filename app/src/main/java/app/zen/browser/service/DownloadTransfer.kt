/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import android.system.ErrnoException
import android.system.OsConstants
import app.zen.browser.model.DownloadJob
import app.zen.browser.model.DownloadJobState
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import kotlinx.coroutines.CancellationException
import org.mozilla.geckoview.WebRequestError

// How a download is moved, stopped and continued. No Android services here, so all of it is unit-tested.

/** What a server answered. Whoever gets one closes [body]. */
internal class Reply(val status: Int, val headers: Map<String, String>, val body: InputStream?)

internal fun header(headers: Map<String, String>, name: String): String? =
    headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.trim()?.takeIf { it.isNotEmpty() }

/** Gecko unpacks an encoded body, so its byte positions and length say nothing about the file we write. */
private fun encoded(headers: Map<String, String>): Boolean =
    header(headers, "Content-Encoding")?.equals("identity", ignoreCase = true) == false

/** The file's size as the server gave it; null when it did not say. */
internal fun downloadSize(headers: Map<String, String>): Long? =
    if (encoded(headers)) null else header(headers, "Content-Length")?.toLongOrNull()?.takeIf { it >= 0 }

/**
 * What proves later that the server still has the same file: a strong ETag, else Last-Modified. Null when there is
 * neither, or the body was encoded; such a download starts over instead of continuing.
 */
internal fun downloadValidator(headers: Map<String, String>): String? = when {
    encoded(headers) -> null
    else -> header(headers, "ETag")?.takeIf { it.startsWith('"') } ?: header(headers, "Last-Modified")
}

/** What to do with the answer to a request for the rest of a file. */
internal sealed interface ResumeStep {
    /** The body goes after the bytes we have and brings the file to [end] bytes, which can be less than [total]. */
    data class Append(val total: Long?, val end: Long) : ResumeStep
    /** The body is the whole file: write it from the start. */
    data object Restart : ResumeStep
    /** Useless answer: ask for the whole file. */
    data object Refetch : ResumeStep
    /** We already have every byte. */
    data object Complete : ResumeStep
    data class Fail(val reason: DownloadJobState) : ResumeStep
}

private val CONTENT_RANGE = Regex("""bytes\s+(\d+)-(\d+)/(\d+|\*)""", RegexOption.IGNORE_CASE)
private val UNSATISFIED = Regex("""bytes\s+\*/(\d+)""", RegexOption.IGNORE_CASE)

/** [offset] is where the request asked to start; 0 means that it asked for the whole file. */
internal fun resumeStep(status: Int, headers: Map<String, String>, offset: Long, job: DownloadJob): ResumeStep {
    val validator = downloadValidator(headers)
    val changed = validator != null && job.validator != null && validator != job.validator
    // A sign-in or error page instead of the file.
    val page = header(headers, "Content-Type").orEmpty().startsWith("text/html", ignoreCase = true) &&
        !job.mimeType.startsWith("text/html", ignoreCase = true)
    val fileChanged = ResumeStep.Fail(DownloadJobState.FILE_CHANGED)
    return when {
        page && status in 200..299 -> ResumeStep.Fail(DownloadJobState.SERVER_REFUSED)
        status == 200 && offset == 0L -> ResumeStep.Restart
        status == 200 -> {
            val size = downloadSize(headers)
            if (changed || (size != null && job.totalBytes != null && size != job.totalBytes)) fileChanged else ResumeStep.Restart
        }
        offset == 0L -> ResumeStep.Fail(DownloadJobState.SERVER_REFUSED)
        status == 206 -> {
            val range = header(headers, "Content-Range")?.let(CONTENT_RANGE::matchEntire)
            val total = range?.groupValues?.get(3)?.toLongOrNull()
            val size = total ?: job.totalBytes
            val last = range?.groupValues?.get(2)?.toLongOrNull()
            when {
                changed || (total != null && job.totalBytes != null && total != job.totalBytes) -> fileChanged
                range == null || encoded(headers) || range.groupValues[1].toLongOrNull() != offset -> ResumeStep.Refetch
                last == null || last < offset || last == Long.MAX_VALUE || (size != null && last >= size) -> ResumeStep.Refetch
                else -> ResumeStep.Append(size, last + 1)
            }
        }
        status == 416 -> {
            val length = header(headers, "Content-Range")?.let(UNSATISFIED::matchEntire)?.groupValues?.get(1)?.toLongOrNull()
            when {
                length == null -> ResumeStep.Refetch
                // Our part can be as long as a file that got shorter since: then it is not that file.
                changed || length != offset || (job.totalBytes != null && length != job.totalBytes) -> fileChanged
                else -> ResumeStep.Complete
            }
        }
        else -> ResumeStep.Fail(DownloadJobState.SERVER_REFUSED)
    }
}

internal class DownloadFailure(val reason: DownloadJobState) : IOException(reason.name)

/** The reason shown for [error]; anything unknown counts as a lost connection. */
internal fun failureOf(error: Throwable): DownloadJobState {
    val causes = generateSequence(error) { it.cause }.take(8).toList()
    causes.firstNotNullOfOrNull { (it as? DownloadFailure)?.reason }?.let { return it }
    val full = causes.any {
        (it is ErrnoException && it.errno == OsConstants.ENOSPC) || it.message.orEmpty().contains("ENOSPC") ||
            it.message.orEmpty().contains("No space left", ignoreCase = true)
    }
    val refused = causes.any {
        it is WebRequestError && it.category in setOf(
            WebRequestError.ERROR_CATEGORY_SECURITY, WebRequestError.ERROR_CATEGORY_CONTENT, WebRequestError.ERROR_CATEGORY_SAFEBROWSING,
        )
    }
    return if (full) DownloadJobState.STORAGE_FULL else if (refused) DownloadJobState.SERVER_REFUSED else DownloadJobState.CONNECTION_LOST
}

/**
 * Stops a transfer from another thread, at once. A blocked read cannot be interrupted (Gecko's stream only times out),
 * so [stop] does not wait for it: whatever that read still returns is never written, because writes go through [guard].
 */
internal class StopSignal {
    private var stopped = false
    private var done = false
    private var body: InputStream? = null

    /** False when the last byte was already in: too late to stop. */
    fun stop(): Boolean {
        val open = synchronized(this) {
            if (done) return false
            stopped = true
            body
        }
        try { open?.close() } catch (_: IOException) { }
        return true
    }

    fun <T> guard(block: () -> T): T = synchronized(this) {
        if (stopped) throw CancellationException("The download was stopped")
        block()
    }

    fun hold(input: InputStream) {
        try { guard { body = input } } catch (stopped: CancellationException) { input.close(); throw stopped }
    }

    fun finish() = guard { done = true }
}

/** The partly written file. */
internal interface PartialFiles {
    fun create(job: DownloadJob): String
    /** Null when it is gone. */
    fun size(uri: String): Long?
    /** Cuts the file to [offset] bytes and writes on from there. */
    fun open(uri: String, offset: Long): OutputStream
}

/**
 * Brings [start] to its last byte and returns it. With [first] (the answer Gecko already has, held by [signal]) from the
 * beginning, else by asking [fetch] for the part after what is in the file; [fetch] gets the job and the offset, 0 for
 * the whole file. An answer that is only a part of that is followed by another request.
 * [onJob] hears of every change, and is never called after [signal] was stopped. Throws [DownloadFailure] or what
 * [failureOf] can read.
 */
internal suspend fun transfer(
    start: DownloadJob,
    first: InputStream?,
    files: PartialFiles,
    signal: StopSignal,
    fetch: suspend (DownloadJob, Long) -> Reply,
    onJob: (DownloadJob) -> Unit,
): DownloadJob {
    var job = start
    fun change(next: DownloadJob) = signal.guard { job = next; onJob(next) }
    val size = files.size(job.destinationUri)
    if (size == null) signal.guard {
        job = job.copy(destinationUri = files.create(job), bytesDone = 0)
        onJob(job)
    }
    var body = first
    var offset = if (first != null || job.validator == null) 0 else minOf(job.bytesDone, size ?: 0)
    while (true) {
        var end: Long? = null
        while (body == null) {
            val reply = fetch(job, offset)
            reply.body?.let(signal::hold)
            when (val step = resumeStep(reply.status, reply.headers, offset, job)) {
                is ResumeStep.Append -> {
                    change(job.copy(totalBytes = step.total, bytesDone = offset))
                    body = reply.body ?: throw DownloadFailure(DownloadJobState.CONNECTION_LOST)
                    end = step.end
                }
                ResumeStep.Restart -> {
                    offset = 0
                    change(job.copy(totalBytes = downloadSize(reply.headers), validator = downloadValidator(reply.headers), bytesDone = 0))
                    body = reply.body ?: throw DownloadFailure(DownloadJobState.CONNECTION_LOST)
                }
                ResumeStep.Refetch -> { reply.body?.close(); offset = 0 } // at most once: only a request with an offset gets this answer
                ResumeStep.Complete -> {
                    reply.body?.close()
                    change(job.copy(totalBytes = offset, bytesDone = offset))
                    signal.finish()
                    return job
                }
                is ResumeStep.Fail -> { reply.body?.close(); throw DownloadFailure(step.reason) }
            }
        }
        val limit = end
        body.use { input ->
            signal.guard { files.open(job.destinationUri, offset) }.use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    // More than the server announced: nothing says which bytes are right, so Retry starts over.
                    if (limit != null && job.bytesDone + read > limit) throw DownloadFailure(DownloadJobState.FILE_CHANGED)
                    signal.guard {
                        output.write(buffer, 0, read)
                        job = job.copy(bytesDone = job.bytesDone + read)
                        onJob(job)
                    }
                }
            }
        }
        if (limit == null) break
        if (job.bytesDone < limit) throw DownloadFailure(DownloadJobState.CONNECTION_LOST)
        if (limit == job.totalBytes) break
        offset = limit
        body = null
    }
    // Gecko ends the stream the same way when the connection drops.
    if (job.totalBytes.let { it != null && job.bytesDone < it }) throw DownloadFailure(DownloadJobState.CONNECTION_LOST)
    signal.finish()
    return job
}

/** The job to keep after [reason]. A changed file has no usable start, so its retry begins at zero. */
internal fun DownloadJob.failed(reason: DownloadJobState): DownloadJob =
    if (reason == DownloadJobState.FILE_CHANGED) copy(state = reason, bytesDone = 0, totalBytes = null, validator = null) else copy(state = reason)

/** "6.1 of 18 MB", or "6.1 MB" while the size is unknown. */
internal fun progressText(done: Long, total: Long?): String {
    if (total == null || total <= 0) return formatFileSize(done)
    val whole = formatFileSize(total)
    val part = formatFileSize(done)
    return "${if (part.substringAfter(' ') == whole.substringAfter(' ')) part.substringBefore(' ') else part} of $whole"
}

internal fun DownloadJob.statusText(running: Boolean): String = when {
    running -> progressText(bytesDone, totalBytes)
    else -> when (state) {
        DownloadJobState.PAUSED -> "Paused, " + progressText(bytesDone, totalBytes)
        DownloadJobState.CONNECTION_LOST -> "Failed, connection lost"
        DownloadJobState.STORAGE_FULL -> "Failed, storage full"
        DownloadJobState.SERVER_REFUSED -> "Failed, server refused"
        DownloadJobState.FILE_CHANGED -> "Failed, file changed"
    }
}

/** 0 to 1000, or null while the size is unknown. */
internal val DownloadJob.permille: Int?
    get() = totalBytes?.takeIf { it > 0 }?.let { (bytesDone.toDouble() / it * 1000).toInt().coerceIn(0, 1000) }

enum class DownloadAction { PAUSE, RESUME, RETRY, CANCEL;
    val label: String = name.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase(Locale.ROOT) }
}

/** The buttons of a download, the same in its row and its notification. */
internal fun Download.actions(): List<DownloadAction> = when {
    running -> listOf(if (canPause) DownloadAction.PAUSE else DownloadAction.CANCEL)
    job.state == DownloadJobState.PAUSED -> listOf(DownloadAction.RESUME, DownloadAction.CANCEL)
    else -> listOf(DownloadAction.RETRY)
}
