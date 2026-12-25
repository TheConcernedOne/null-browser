/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import java.io.File
import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorPageTest {
    private fun decode(uri: String) = URLDecoder.decode(uri.removePrefix(ERROR_PAGE_PREFIX), "UTF-8")

    @Test
    fun dataUriRoundTripsAndKeepsSpaces() {
        val uri = errorPageDataUri("https://example.com/a b", LoadFailure.NETWORK)
        assertTrue(uri.startsWith(ERROR_PAGE_PREFIX))
        assertFalse("raw spaces/plus must be percent-encoded", uri.removePrefix(ERROR_PAGE_PREFIX).contains(' '))
        // Copy is HTML-escaped, so the apostrophe appears as an entity.
        assertTrue(decode(uri).contains("Can&#39;t reach this site"))
    }

    /** The page draws the logo itself, so a new logo must reach it too. */
    @Test
    fun showsTheLogoOfTheApp() {
        val paths = Regex("android:pathData=\"([^\"]+)\"").findAll(File("src/main/res/drawable/ic_pocket_zen.xml").readText()).map { it.groupValues[1] }.toList()
        assertEquals(6, paths.size) // tile, thin edge and four pentagons
        val html = decode(errorPageDataUri("https://example.com/", LoadFailure.OFFLINE))
        for (path in paths - paths[1]) assertTrue(path, html.contains("d=\"$path\""))
        assertFalse(html.contains("<circle"))
    }

    @Test
    fun retryLinkOnlyForWebUrls() {
        assertTrue(errorPageHtml("https://example.com/", LoadFailure.GENERIC).contains("href=\"https://example.com/\""))
        assertTrue(errorPageHtml("http://example.com/", LoadFailure.GENERIC).contains("Try again"))
        for (bad in listOf("javascript:alert(1)", "data:text/html,x", "file:///sdcard/a.html", null)) {
            assertFalse("no retry for $bad", errorPageHtml(bad, LoadFailure.GENERIC).contains("<a "))
        }
    }

    @Test
    fun failedUrlIsHtmlEscaped() {
        val html = errorPageHtml("https://example.com/?a=1&b=\"><script>x</script>", LoadFailure.ADDRESS)
        assertFalse(html.contains("<script>x"))
        assertTrue(html.contains("&lt;script&gt;"))
        assertTrue(html.contains("&amp;b=&quot;"))
    }

    @Test
    fun everyFailureHasDistinctCopy() {
        assertEquals(LoadFailure.entries.size, LoadFailure.entries.map { it.title }.toSet().size)
    }
}
