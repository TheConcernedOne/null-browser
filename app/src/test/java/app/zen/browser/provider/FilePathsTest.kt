/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.provider

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** Audit S4: the file provider never exposes the whole cache directory. */
class FilePathsTest {
    private val roots = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File("src/main/res/xml/file_paths.xml")).documentElement.childNodes.let { nodes ->
            (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }
        }

    @Test fun everyRootIsASubfolder() {
        roots.forEach { assertTrue("${it.tagName} ${it.getAttribute("path")}", it.getAttribute("path").let { p -> p.endsWith("/") && p != "/" && p != "./" && p != "." }) }
    }

    @Test fun cacheRootIsOnlyTheSharedSubfolder() {
        val cache = roots.filter { it.tagName == "cache-path" }
        assertEquals(listOf("shared/"), cache.map { it.getAttribute("path") })
    }
}
