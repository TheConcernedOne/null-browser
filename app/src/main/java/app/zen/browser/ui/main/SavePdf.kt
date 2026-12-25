/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.service.sanitizeFileName
import kotlinx.coroutines.suspendCancellableCoroutine
import org.mozilla.geckoview.GeckoResult
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

const val PDF_SAVE_TIMEOUT_MS = 60_000L
private const val MAX_PDF_TITLE = 100

/** "Save as PDF" is shown for normal tabs only: a private page never gets a file on disk or a Downloads entry. */
fun showSavePdf(isPrivate: Boolean): Boolean = !isPrivate

/** Enabled on a loaded page that is not an error page, not crashed, not still loading and not already a PDF. */
fun canSavePdf(hasPage: Boolean, isPrivate: Boolean, brokenPage: Boolean, isPdf: Boolean, loading: Boolean = false): Boolean =
    hasPage && !isPrivate && !brokenPage && !isPdf && !loading

fun isPdfUrl(url: String): Boolean = url.substringBefore('#').substringBefore('?').endsWith(".pdf", ignoreCase = true)

/** The page title, else the host, else "page", made safe for a file name, plus `.pdf`. */
fun pdfFileName(title: String?, host: String?): String {
    val base = title?.let(::sanitizeFileName) ?: host?.let(::sanitizeFileName) ?: "page"
    var cut = base.take(MAX_PDF_TITLE)
    if (cut.isNotEmpty() && cut.last().isHighSurrogate()) cut = cut.dropLast(1) // do not split an emoji
    return "${cut.trim().ifEmpty { "page" }}.pdf"
}

/** A save in progress. [tabId] is the page being turned into a PDF. */
data class PdfSaving(val tabId: String, val fileName: String)

/** The save belongs to a page that is no longer on screen or is closing: nobody is waiting for it. */
fun shouldCancelPdf(savingTabId: String?, shownTabId: String?, closing: Set<String> = emptySet()): Boolean =
    savingTabId != null && (savingTabId in closing || savingTabId != shownTabId)

/** Waits for a Gecko result; cancelling the coroutine cancels the Gecko work. */
suspend fun <T> GeckoResult<T>.await(): T? = suspendCancellableCoroutine { continuation ->
    accept(
        { value ->
            if (continuation.isActive) continuation.resume(value)
            else (value as? java.io.Closeable)?.close() // a stream that arrives after a cancel or timeout is not leaked
        },
        { error -> if (continuation.isActive) continuation.resumeWithException(error ?: IllegalStateException("Gecko failed")) },
    )
    continuation.invokeOnCancellation { cancel() }
}
