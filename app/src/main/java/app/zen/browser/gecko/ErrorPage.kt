/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import java.net.URLEncoder

/** Why a page failed to load, in terms a person can act on. */
enum class LoadFailure(val title: String, val hint: String) {
    OFFLINE("You're offline", "Connect to Wi-Fi or mobile data, then try again."),
    NETWORK("Can't reach this site", "The site didn't respond. Check the address or try again in a moment."),
    SECURITY("Connection isn't secure", "A private connection to this site couldn't be established."),
    HTTPS_ONLY(
        "No secure version of this site",
        "HTTPS-Only mode is on, and this site doesn't support HTTPS. You can turn the mode off in Settings, Privacy and security."
    ),
    ADDRESS("That address doesn't look right", "Check the address for typos."),
    GENERIC("Can't open this page", "Something went wrong while loading it. Try again in a moment.")
}

const val ERROR_PAGE_PREFIX = "data:text/html;charset=utf-8,"

private fun String.escapeHtml() = buildString(length) {
    for (c in this@escapeHtml) {
        when (c) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&#39;")
            else -> append(c)
        }
    }
}

/** Only http(s) targets get a retry link; anything else (javascript:, data:, ...) must never become an href. */
private fun retryHref(failedUrl: String?): String? =
    failedUrl?.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }

fun errorPageHtml(failedUrl: String?, failure: LoadFailure): String {
    val retry = retryHref(failedUrl)
    val shown = (failedUrl ?: "").escapeHtml()
    return """<!doctype html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${failure.title.escapeHtml()}</title>
<style>
:root{color-scheme:light dark}
body{font-family:sans-serif;margin:0;padding:56px 24px;background:#fcfaf8;color:#231e22}
svg{display:block;margin:0 0 24px}.r1{stroke:#9a4f28}.r2,.r3{stroke:#231e22}
h1{font-size:1.4em;margin:0 0 12px}
p{line-height:1.5;margin:0 0 12px}
.url{color:#5a5156;word-break:break-all;font-size:.9em}
a{display:inline-block;margin-top:20px;padding:13px 24px;border-radius:14px;background:#9a4f28;color:#fff;text-decoration:none;font-weight:600}
@media (prefers-color-scheme:dark){body{background:#211e24;color:#ede7ec}.url{color:#b8afb6}a{background:#f4b48a;color:#4a2612}.r1{stroke:#f4b48a}.r2,.r3{stroke:#ede7ec}}
</style></head><body>
<svg width="48" height="48" viewBox="0 0 48 48" fill="none" aria-hidden="true"><circle class="r1" cx="24" cy="24" r="22" stroke-width="2"/><circle class="r2" cx="24" cy="24" r="15" stroke-width="1.5" opacity=".4"/><circle class="r3" cx="24" cy="24" r="8.5" stroke-width="1.25" opacity=".22"/></svg>
<h1>${failure.title.escapeHtml()}</h1>
<p>${failure.hint.escapeHtml()}</p>
<p class="url">$shown</p>
${if (retry != null) "<a href=\"${retry.escapeHtml()}\">Try again</a>" else ""}
</body></html>"""
}

/** A `data:` URI for GeckoView's `onLoadError`, which loads the returned URI in place of the failed page. */
fun errorPageDataUri(failedUrl: String?, failure: LoadFailure): String =
    ERROR_PAGE_PREFIX + URLEncoder.encode(errorPageHtml(failedUrl, failure), "UTF-8").replace("+", "%20")
