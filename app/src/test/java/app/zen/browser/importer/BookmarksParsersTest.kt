/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder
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
            ImportBookmark("https://example.com/?a=1&b=2", "Café & \"tea\" 'x' 😀", 1700000000000, "Folder"),
            ImportBookmark("https://other.example/", "https://other.example/", 2000, "Folder"),
        ), parsed.rows)
    }

    @Test fun writtenBookmarksComeBackWithTheirFolders() {
        val folders = listOf(BookmarkFolder("f1", "News & \"more\" <b>", 0, 1), BookmarkFolder("f2", "Empty", 1, 1))
        val bookmarks = listOf(
            Bookmark("https://example.com/?a=1&b=2&copy;=x'y", "Tom's <script>alert(1)</script> &amp; <!-- co -->", 1_700_000_000_000, "f1"),
            Bookmark("http://example.org/", "Größe 🙂", 1_600_000_000_000),
            Bookmark("https://gone.example/", "folder deleted", 1_500_000_000_000, "missing"),
            Bookmark("about:config", "not a web page", 1),
            Bookmark("javascript:alert(1)", "a script", 1),
        )
        val html = NetscapeBookmarksHtml.write(bookmarks, folders)
        val parsed = NetscapeBookmarksHtml.parse(html)
        assertEquals(0, parsed.invalid)
        assertEquals(
            listOf(
                ImportBookmark(bookmarks[0].url, bookmarks[0].title, 1_700_000_000_000, importFolderName(folders[0].name)),
                ImportBookmark(bookmarks[1].url, bookmarks[1].title, 1_600_000_000_000, null),
                ImportBookmark(bookmarks[2].url, bookmarks[2].title, 1_500_000_000_000, null),
            ),
            parsed.rows,
        )
        assertTrue(NetscapeBookmarksHtml.parse(NetscapeBookmarksHtml.write(emptyList(), emptyList())).rows.isEmpty())
        assertTrue("saved pages are never left out silently",
            NetscapeBookmarksHtml.write(listOf(Bookmark("https://example.com/?q=a|b", "pipe", 1)), emptyList()).contains("?q=a|b"))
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
            ImportBookmark("https://other.example/", "https://other.example/", 42, "Imported"),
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

    private val longName = "x".repeat(60)

    @Test fun htmlRealFirefoxExportMenuFoldersAndRootsFlattenToTheTopFolder() {
        // Firefox writes the Bookmarks Menu as the outer list; Toolbar and Other Bookmarks are H3 roots inside it.
        val html = """
            <!DOCTYPE NETSCAPE-Bookmark-file-1><H1>Bookmarks Menu</H1>
            <DL><p>
              <DT><A HREF="https://loose.example/">Loose</A>
              <DT><H3>Reading</H3><DL><p>
                <DT><A HREF="https://a.example/">A</A>
                <DT><H3>Long</H3><DL><p><DT><A HREF="https://b.example/">B</A></DL><p>
              </DL><p>
              <DT><H3>   </H3><DL><p><DT><A HREF="https://blank.example/">Blank</A></DL><p>
              <DT><H3>$longName</H3><DL><p><DT><A HREF="https://long.example/">Long name</A></DL><p>
              <DT><H3 ADD_DATE="1" PERSONAL_TOOLBAR_FOLDER="true">Bookmarks Toolbar</H3><DL><p>
                <DT><A HREF="https://bar.example/">Bar</A>
                <DT><H3>Recipes</H3><DL><p><DT><A HREF="https://soup.example/">Soup</A></DL><p>
              </DL><p>
              <DT><H3 UNFILED_BOOKMARKS_FOLDER="true">Other Bookmarks</H3><DL><p><DT><A HREF="https://other.example/">Other</A></DL><p>
            </DL>
        """.trimIndent()
        val rows = NetscapeBookmarksHtml.parse(html, now = 1).rows
        assertEquals(
            listOf(null, "Reading", "Reading", "Imported", "x".repeat(40), null, "Recipes", null),
            rows.map { it.folder },
        )
    }

    @Test fun htmlHeadingWithoutAListDoesNotNameTheNextList() {
        val html = """<!DOCTYPE NETSCAPE-Bookmark-file-1><DL><DT><H3>Empty</H3><DT><A HREF="https://a.example/">A</A><DL><A HREF="https://b.example/">B</A></DL></DL>"""
        assertEquals(listOf<String?>(null, "Imported"), NetscapeBookmarksHtml.parse(html).rows.map { it.folder })
    }

    @Test fun folderNamesNeverEndInASplitEmoji() {
        assertEquals("x".repeat(39), importFolderName("x".repeat(39) + "😀"))
        assertEquals("Imported", importFolderName("  "))
    }

    @Test fun htmlUnbalancedClosingListsDoNotCrash() {
        val rows = NetscapeBookmarksHtml.parse("""<!DOCTYPE NETSCAPE-Bookmark-file-1><DL></DL></DL></DL><A HREF="https://a.example/">A</A>""").rows
        assertEquals(listOf<String?>(null), rows.map { it.folder })
    }

    @Test fun jsonFolderUnderARootBecomesAFolderAndDeeperOnesFlatten() {
        val json = """{"type":"text/x-moz-place-container","children":[
            {"type":"text/x-moz-place-container","title":"menu","children":[
                {"type":"text/x-moz-place","uri":"https://loose.example/","title":"Loose"},
                {"type":"text/x-moz-place-container","title":"Reading","children":[
                    {"type":"text/x-moz-place","uri":"https://a.example/","title":"A"},
                    {"type":"text/x-moz-place-container","title":"Long","children":[
                        {"type":"text/x-moz-place","uri":"https://b.example/","title":"B"}]}]},
                {"type":"text/x-moz-place-container","title":"$longName","children":[
                    {"type":"text/x-moz-place","uri":"https://long.example/","title":"L"}]}]}]}"""
        val rows = FirefoxBookmarksJson.parse(json).rows
        assertEquals(listOf(null, "Reading", "Reading", "x".repeat(40)), rows.map { it.folder })
    }
}
