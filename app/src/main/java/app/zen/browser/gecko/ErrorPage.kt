package app.zen.browser.gecko

import java.net.URLEncoder

/** Why a page failed to load, in terms a person can act on. */
enum class LoadFailure(val title: String, val hint: String) {
    NETWORK("Can't reach this site", "Check your connection, then try again."),
    SECURITY("Connection isn't secure", "A private connection to this site couldn't be established."),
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
body{font-family:sans-serif;margin:0;padding:48px 24px;background:#fbfaf9;color:#1c1b1f}
h1{font-size:1.4em;margin:0 0 12px}
p{line-height:1.5;margin:0 0 12px}
.url{color:#49454f;word-break:break-all;font-size:.9em}
a{display:inline-block;margin-top:20px;padding:12px 24px;border-radius:24px;background:#6750a4;color:#fff;text-decoration:none;font-weight:600}
@media (prefers-color-scheme:dark){body{background:#1c1b1f;color:#e6e1e5}.url{color:#cac4d0}a{background:#d0bcff;color:#381e72}}
</style></head><body>
<h1>${failure.title.escapeHtml()}</h1>
<p>${failure.hint.escapeHtml()}</p>
<p class="url">$shown</p>
${if (retry != null) "<a href=\"${retry.escapeHtml()}\">Try again</a>" else ""}
</body></html>"""
}

/** A `data:` URI for GeckoView's `onLoadError`, which loads the returned URI in place of the failed page. */
fun errorPageDataUri(failedUrl: String?, failure: LoadFailure): String =
    ERROR_PAGE_PREFIX + URLEncoder.encode(errorPageHtml(failedUrl, failure), "UTF-8").replace("+", "%20")
