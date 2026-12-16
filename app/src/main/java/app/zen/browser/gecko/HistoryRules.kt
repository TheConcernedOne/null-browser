/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.mozilla.geckoview.GeckoSession.HistoryDelegate

internal fun shouldRecordVisit(url: String, flags: Int): Boolean {
    val excluded = HistoryDelegate.VISIT_REDIRECT_SOURCE or
        HistoryDelegate.VISIT_REDIRECT_SOURCE_PERMANENT or HistoryDelegate.VISIT_UNRECOVERABLE_ERROR
    return flags and HistoryDelegate.VISIT_TOP_LEVEL != 0 && flags and excluded == 0 &&
        (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true))
}

/**
 * GeckoView 162 reports no top-level visit for a page sent with `Cross-Origin-Opener-Policy` (the load switches
 * content process; seen on iana.org and mozilla.org). Such a page is recorded when it finishes loading instead, unless
 * Gecko already reported a top-level visit for that URL in this tab.
 */
internal fun needsFallbackVisit(url: String?, loadSucceeded: Boolean, lastReportedTopLevelUrl: String?): Boolean =
    url != null && loadSucceeded && url != lastReportedTopLevelUrl &&
        shouldRecordVisit(url, HistoryDelegate.VISIT_TOP_LEVEL)

/** Session callbacks hand history to the owner of the persistence scope. */
interface HistoryRecorder {
    fun onVisit(url: String)
    fun onTitle(url: String, title: String)
}
