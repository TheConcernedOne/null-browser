/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import org.junit.Assert.*
import org.junit.Test

class BookmarksParsersTest {
    @Test fun htmlFlattensFoldersDecodesTitlesAndAttributesAndConvertsSeconds() {
        val html = """
            <!DOCTYPE NETSCAPE-Bookmark-file-1>
            <DL><p><DT><H3>Folder</H3><DL><p>
            <DT><A HREF="https://example.com/?a=1&amp;b=2" ADD_DATE="1700000000">Caf&eacute; &amp; &quot;tea&quot; &#39;x&#39; &#x1F600;</A>
            <DT><H3>Nested</H3><DL><DT><a href='https://other.example/' add_date='2'></a></DL>
            <DT><A HREF="place:folder=1">Internal</A>
            <DT><A HREF="https://invalid.example/" ADD_DATE="bad">Invalid</A>
            <!-- <A HREF="https://comment.example/">Comment</A> -->
            </DL></DL>
        """.trimIndent()
        val parsed = NetscapeBookmarksHtml.parse(html)
        assertEquals(2, parsed.invalid)
        assertEquals(listOf(
            ImportBookmark("https://example.com/?a=1&b=2", "Café & \"tea\" 'x' 😀", 1700000000000),
            ImportBookmark("https://other.example/", "https://other.example/", 2000),
        ), parsed.rows)
    }

    @Test fun htmlMissingDateFallsBackAndDoesNotDoubleDecode() {
        val parsed = NetscapeBookmarksHtml.parse("""<!DOCTYPE NETSCAPE-Bookmark-file-1><DL><A HREF="https://example.com/">&amp;lt; &lt;title&gt; &copy;</A></DL>""", now = 42)
        assertEquals(ImportBookmark("https://example.com/", "&lt; <title> ©", 42), parsed.rows.single())
    }

    @Test fun htmlHandlesLargeFirefoxFaviconAttributes() {
        val icon = "a".repeat(100_000)
        val parsed = NetscapeBookmarksHtml.parse("""<!DOCTYPE NETSCAPE-Bookmark-file-1><DL><A HREF="https://example.com/" ICON="data:image/png;base64,$icon">Example</A></DL>""")
        assertEquals("Example", parsed.rows.single().title)
    }

    @Test fun jsonRejectsExcessiveNestingBeforeLibraryRecursion() {
        assertThrows(ImportFileException::class.java) { FirefoxBookmarksJson.parse("[".repeat(300) + "]".repeat(300)) }
    }

    @Test fun jsonFlattensChildrenFiltersLeavesAndConvertsMicroseconds() {
        val json = """{"type":"text/x-moz-place-container","children":[
            {"type":"text/x-moz-place-container","title":"Folder","children":[
                {"type":"text/x-moz-place","uri":"https://example.com/","title":"Title & more","dateAdded":1700000000123456},
                {"type":"text/x-moz-place-container","children":[{"type":"text/x-moz-place","uri":"https://other.example/","title":""}]}]},
            {"type":"text/x-moz-place","uri":"about:config","dateAdded":1},
            {"type":"text/x-moz-place","uri":"https://invalid.example/","dateAdded":-1},
            {"type":"text/x-moz-place-separator"}] }"""
        val parsed = FirefoxBookmarksJson.parse(json, now = 42)
        assertEquals(2, parsed.invalid)
        assertEquals(listOf(
            ImportBookmark("https://example.com/", "Title & more", 1700000000123),
            ImportBookmark("https://other.example/", "https://other.example/", 42),
        ), parsed.rows)
    }

    @Test fun wrongFilesAreRejectedButValidEmptyExportsAreAllowed() {
        listOf("", "<html><a href='https://example.com/'>Website</a></html>", "image bytes").forEach {
            assertThrows(ImportFileException::class.java) { NetscapeBookmarksHtml.parse(it) }
        }
        listOf("", "{}", "[]", "{broken", "mozLz40\u0000compressed", "{\"children\":[]}").forEach {
            assertThrows(ImportFileException::class.java) { FirefoxBookmarksJson.parse(it) }
        }
        assertTrue(NetscapeBookmarksHtml.parse("<!DOCTYPE NETSCAPE-Bookmark-file-1><DL></DL>").rows.isEmpty())
        assertTrue(FirefoxBookmarksJson.parse("""{"type":"text/x-moz-place-container","children":[]}""").rows.isEmpty())
    }
}
