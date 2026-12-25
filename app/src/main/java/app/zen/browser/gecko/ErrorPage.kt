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

/** The logo, the same shapes as `ic_pocket_zen.xml` (a test compares them); a page in Gecko cannot use that drawable. */
private const val LOGO = """<svg width="56" height="56" viewBox="0 0 108 108" fill="none" aria-hidden="true"><defs><linearGradient id="g" gradientUnits="userSpaceOnUse" x1="40.03" y1="1.84" x2="67.97" y2="106.16"><stop offset="0" stop-color="#3C3C3C"/><stop offset="0.25" stop-color="#292929"/><stop offset="0.5" stop-color="#1D1D1D"/><stop offset="0.75" stop-color="#161616"/><stop offset="1" stop-color="#0F0F0F"/></linearGradient></defs>
<path fill="url(#g)" d="M23.7,0L84.3,0C98.5,0 108,9.5 108,23.7L108,84.3C108,98.5 98.5,108 84.3,108L23.7,108C9.5,108 0,98.5 0,84.3L0,23.7C0,9.5 9.5,0 23.7,0Z"/>
<g stroke="#F1EDE1">
<path stroke-width="3.38" d="M74.02,91.01L33.98,91.01A6.94,6.94 0 0 1 27.38,86.22L15,48.13A6.94,6.94 0 0 1 17.52,40.37L49.92,16.84A6.94,6.94 0 0 1 58.08,16.84L90.48,40.37A6.94,6.94 0 0 1 93,48.13L80.62,86.22A6.94,6.94 0 0 1 74.02,91.01Z"/>
<path stroke-width="3.04" d="M71.58,81.76L41.17,84.48A5.69,5.69 0 0 1 35.42,81.04L23.44,52.95A5.69,5.69 0 0 1 24.93,46.42L47.95,26.35A5.69,5.69 0 0 1 54.62,25.75L80.82,41.44A5.69,5.69 0 0 1 83.45,47.59L76.63,77.36A5.69,5.69 0 0 1 71.58,81.76Z"/>
<path stroke-width="2.3" d="M69.29,72.89L48.11,78.13A4.55,4.55 0 0 1 43.15,76.12L31.63,57.59A4.55,4.55 0 0 1 32.01,52.26L46.06,35.57A4.55,4.55 0 0 1 51.25,34.28L71.47,42.49A4.55,4.55 0 0 1 74.29,47.03L72.73,68.79A4.55,4.55 0 0 1 69.29,72.89Z"/>
<path stroke-width="1.99" d="M61.28,69.45L46.72,69.45A2.91,2.91 0 0 1 43.95,67.43L39.45,53.59A2.91,2.91 0 0 1 40.51,50.33L52.29,41.77A2.91,2.91 0 0 1 55.71,41.77L67.49,50.33A2.91,2.91 0 0 1 68.55,53.59L64.05,67.43A2.91,2.91 0 0 1 61.28,69.45Z"/>
</g></svg>"""

fun errorPageHtml(failedUrl: String?, failure: LoadFailure): String {
    val retry = retryHref(failedUrl)
    val shown = (failedUrl ?: "").escapeHtml()
    return """<!doctype html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${failure.title.escapeHtml()}</title>
<style>
:root{color-scheme:light dark}
body{font-family:sans-serif;margin:0;padding:56px 24px;background:#fcfaf8;color:#231e22}
svg{display:block;margin:0 0 24px}
h1{font-size:1.4em;margin:0 0 12px}
p{line-height:1.5;margin:0 0 12px}
.url{color:#5a5156;word-break:break-all;font-size:.9em}
a{display:inline-block;margin-top:20px;padding:13px 24px;border-radius:14px;background:#9a4f28;color:#fff;text-decoration:none;font-weight:600}
@media (prefers-color-scheme:dark){body{background:#211e24;color:#ede7ec}.url{color:#b8afb6}a{background:#f4b48a;color:#4a2612}}
</style></head><body>
$LOGO
<h1>${failure.title.escapeHtml()}</h1>
<p>${failure.hint.escapeHtml()}</p>
<p class="url">$shown</p>
${if (retry != null) "<a href=\"${retry.escapeHtml()}\">Try again</a>" else ""}
</body></html>"""
}

/** A `data:` URI for GeckoView's `onLoadError`, which loads the returned URI in place of the failed page. */
fun errorPageDataUri(failedUrl: String?, failure: LoadFailure): String =
    ERROR_PAGE_PREFIX + URLEncoder.encode(errorPageHtml(failedUrl, failure), "UTF-8").replace("+", "%20")
