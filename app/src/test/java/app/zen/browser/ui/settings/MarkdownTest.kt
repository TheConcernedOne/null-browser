/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MarkdownTest {
    @Test fun parsesHeadingsParagraphsListsAndTables() {
        val blocks = parseMarkdown(
            "# Title\r\n\r\nFirst line\r\nsecond line.\r\n\r\n## Libs\r\n\r\n- one\r\n1. two\r\n\r\n" +
                "| Library | License |\r\n|---|---|\r\n| OkHttp | Apache-2.0 |\r\n\r\nAfter.\r\n",
        )
        assertEquals(
            listOf(
                MdBlock.Heading(1, "Title"),
                MdBlock.Paragraph("First line second line."),
                MdBlock.Heading(2, "Libs"),
                MdBlock.Item("•", "one"),
                MdBlock.Item("1.", "two"),
                MdBlock.Row(listOf("Library", "License"), listOf("OkHttp", "Apache-2.0")),
                MdBlock.Paragraph("After."),
            ),
            blocks,
        )
    }

    @Test fun realNoticeFileParsesToRowsForEveryLibrary() {
        val blocks = parseMarkdown(File("../NOTICE.md").readText())
        val rows = blocks.filterIsInstance<MdBlock.Row>()
        assertTrue(rows.all { it.cells.size == 2 })
        assertTrue(rows.any { it.cells[0].startsWith("Readability") && it.cells[1] == "Apache-2.0" })
        assertTrue(blocks.any { it is MdBlock.Heading && it.text == "Design" })
    }

    @Test fun realPrivacyFileParses() {
        val blocks = parseMarkdown(File("../PRIVACY.md").readText())
        assertEquals(MdBlock.Heading(1, "Privacy notice"), blocks.first())
        assertTrue(blocks.filterIsInstance<MdBlock.Row>().size > 20)
        assertTrue(blocks.none { it is MdBlock.Paragraph && it.text.startsWith("|") })
    }
}
