/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderUrlsTest {
    @Test fun wrapsAndUnwrapsAnArticleWithoutLosingQueryOrFragment() {
        val article = "https://example.com/über?a=one%20two&b=+three#part-2"
        val reader = readerUrl(article)!!
        assertTrue(reader.startsWith("about:reader?url=https%3A%2F%2F"))
        assertEquals(article, readerArticleUrl(reader))
        assertEquals(article, articleUrl(reader))
        assertEquals(reader, readerUrl(reader))
    }

    @Test fun resolvesReaderFragmentAgainstTheArticleLikeGecko() {
        val reader = readerUrl("https://example.com/article?x=1#old")!!
        assertEquals("https://example.com/article?x=1#new", readerArticleUrl("$reader#new"))
        assertEquals("https://example.com/article?x=1#", readerArticleUrl("$reader#"))
    }

    @Test fun acceptsWebPagesAndRejectsInternalOrMalformedReaderUrls() {
        assertTrue(isHttpPage("HTTPS://example.com/article"))
        listOf("about:blank", "file:///article", "data:text/html,article", "https:example.com", "https://").forEach {
            assertNull(it, readerUrl(it))
        }
        listOf("about:reader", "about:reader?url=", "about:reader?url=%ZZ",
            "about:reader?url=about%3Aconfig", "about:reader?url=javascript%3Aalert(1)",
            "about:reader?url=about%3Areader%3Furl%3Dhttps%253A%252F%252Fexample.com").forEach {
            assertNull(it, readerArticleUrl(it))
        }
        assertFalse(isHttpPage("about:reader?url=https%3A%2F%2Fexample.com"))
        assertEquals("about:config", articleUrl("about:config"))
    }
}
