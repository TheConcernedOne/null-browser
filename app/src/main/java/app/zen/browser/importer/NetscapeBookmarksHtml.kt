/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder

object NetscapeBookmarksHtml {
    private val options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    private val anchors = Regex("""<A\b((?:[^>"']++|"[^"]*"|'[^']*')*+)>(.*?)</A\s*>""", options)
    // One pass over lists, folder titles and links, so a link knows which folder it sits in.
    private val tokens = Regex("""</?DL\b[^>]*>|<H3\b((?:[^>"']++|"[^"]*"|'[^']*')*+)>([^<]*)</H3\s*>|${anchors.pattern}""", options)
    private val rootFlag = Regex("""\b(?:PERSONAL_TOOLBAR_FOLDER|UNFILED_BOOKMARKS_FOLDER)\s*=\s*["']?true""", RegexOption.IGNORE_CASE)
    private val rootTitles = setOf("Bookmarks Menu", "Bookmarks Toolbar", "Other Bookmarks", "Unsorted Bookmarks", "Mobile Bookmarks")
    private val WEB = Regex("^https?://", RegexOption.IGNORE_CASE)
    private val attributes = Regex("""([\w-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""")

    fun parse(text: String, now: Long = System.currentTimeMillis()): ParsedImport<ImportBookmark> {
        if (!Regex("<!DOCTYPE\\s+NETSCAPE-Bookmark-file-1\\b", RegexOption.IGNORE_CASE).containsMatchIn(text) ||
            !Regex("<DL\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
            throw ImportFileException("Choose Firefox's Export Bookmarks to HTML file.")
        }
        val rows = mutableListOf<ImportBookmark>()
        var invalid = 0
        // Ignore comments so an example anchor in a comment cannot become a bookmark.
        val content = text.replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
        // One entry per open list: the title of the folder it belongs to and whether that folder is one of Firefox's own roots.
        // The file's own list is entry 0 (the Bookmarks Menu, whose <H1> is not a folder). A user folder is the first list after
        // it that is not a root, so Toolbar / Reading / Long and Menu-level Reading / Long both become "Reading".
        class Level(val title: String?, val root: Boolean)
        val levels = ArrayList<Level>()
        var heading: Level? = null
        for (token in tokens.findAll(content)) {
            if (token.value.startsWith("<DL", ignoreCase = true)) { levels.add(heading ?: Level(null, false)); heading = null; continue }
            if (token.value.startsWith("</DL", ignoreCase = true)) { if (levels.isNotEmpty()) levels.removeAt(levels.size - 1); heading = null; continue }
            if (token.value.startsWith("<H3", ignoreCase = true)) {
                val title = decodeEntities(token.groupValues[2]).trim()
                heading = Level(title, rootFlag.containsMatchIn(token.groupValues[1]) || title in rootTitles)
                continue
            }
            heading = null
            val folder = levels.drop(1).firstOrNull { !it.root }?.let { importFolderName(it.title) }
            val attrs = attributes.findAll(token.groupValues[3]).associate {
                it.groupValues[1].lowercase(java.util.Locale.ROOT) to decodeEntities(it.groups[2]?.value ?: it.groups[3]?.value ?: it.groupValues[4])
            }
            val url = attrs["href"].orEmpty()
            val seconds = attrs["add_date"]?.toLongOrNull()
            if (!isImportableUrl(url) || (attrs.containsKey("add_date") && (seconds == null || seconds < 0 || seconds > Long.MAX_VALUE / 1000))) { invalid++; continue }
            val title = decodeEntities(token.groupValues[4].replace(Regex("<[^>]*>"), "")).trim().ifEmpty { url }
            rows += ImportBookmark(url, title, seconds?.times(1000) ?: now, folder)
        }
        return ParsedImport(rows, invalid)
    }

    /**
     * The file every browser imports, web addresses only. A few of them [parse] itself refuses (a `|` in the address),
     * but leaving out a page the person saved would be worse.
     */
    fun write(bookmarks: List<Bookmark>, folders: List<BookmarkFolder>): String = buildString {
        fun line(bookmark: Bookmark, indent: String) {
            append(indent).append("<DT><A HREF=\"").append(escape(bookmark.url))
                .append("\" ADD_DATE=\"").append(bookmark.createdAt.coerceAtLeast(0) / 1000).append("\">")
                .append(escape(bookmark.title)).append("</A>\n")
        }
        append("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n")
        append("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n")
        append("<TITLE>Bookmarks</TITLE>\n<H1>Bookmarks</H1>\n<DL><p>\n")
        val known = folders.map { it.id }.toSet()
        // A bookmark whose folder is gone reads as top level, as in the app.
        val byFolder = bookmarks.filter { WEB.containsMatchIn(it.url) }.groupBy { it.folderId?.takeIf(known::contains) }
        for (folder in folders) {
            append("    <DT><H3>").append(escape(folder.name)).append("</H3>\n    <DL><p>\n")
            byFolder[folder.id]?.forEach { line(it, "        ") }
            append("    </DL><p>\n")
        }
        byFolder[null]?.forEach { line(it, "    ") }
        append("</DL><p>\n")
    }

    private fun escape(text: String): String = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&#39;")

    private val entities: Map<String, String> = buildMap {
        putAll(mapOf("amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'",
            "ndash" to "–", "mdash" to "—", "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”",
            "hellip" to "…", "bull" to "•", "euro" to "€", "trade" to "™"))
        val latin = "nbsp iexcl cent pound curren yen brvbar sect uml copy ordf laquo not shy reg macr deg plusmn sup2 sup3 acute micro para middot cedil sup1 ordm raquo frac14 frac12 frac34 iquest Agrave Aacute Acirc Atilde Auml Aring AElig Ccedil Egrave Eacute Ecirc Euml Igrave Iacute Icirc Iuml ETH Ntilde Ograve Oacute Ocirc Otilde Ouml times Oslash Ugrave Uacute Ucirc Uuml Yacute THORN szlig agrave aacute acirc atilde auml aring aelig ccedil egrave eacute ecirc euml igrave iacute icirc iuml eth ntilde ograve oacute ocirc otilde ouml divide oslash ugrave uacute ucirc uuml yacute thorn yuml"
        latin.split(' ').forEachIndexed { index, name -> put(name, (160 + index).toChar().toString()) }
    }

    internal fun decodeEntities(value: String): String = Regex("&(#[xX][0-9a-fA-F]+|#[0-9]+|[a-zA-Z][a-zA-Z0-9]+);").replace(value) { match ->
        val name = match.groupValues[1]
        if (name.startsWith('#')) {
            val code = if (name.startsWith("#x", true)) name.substring(2).toIntOrNull(16) else name.substring(1).toIntOrNull()
            if (code != null && code in 1..0x10FFFF && code !in 0xD800..0xDFFF) String(Character.toChars(code)) else match.value
        } else entities[name] ?: match.value
    }
}
