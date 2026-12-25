/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavePdfTest {
    @Test fun nameUsesTitleThenHost() {
        assertEquals("My page.pdf", pdfFileName("My page", "example.com"))
        assertEquals("example.com.pdf", pdfFileName("", "example.com"))
        assertEquals("example.com.pdf", pdfFileName(null, "example.com"))
        assertEquals("page.pdf", pdfFileName(null, null))
    }

    @Test fun slashesAndBadCharactersAreRemoved() {
        assertEquals("b.pdf", pdfFileName("a/b", null))
        assertEquals("page.pdf", pdfFileName("???", null))
    }

    @Test fun longTitleIsCappedWithoutSplittingAnEmoji() {
        val name = pdfFileName("a".repeat(99) + "\uD83D\uDE00" + "z", null)
        assertTrue(name.length <= 104)
        assertEquals("a".repeat(99) + ".pdf", name)
    }

    @Test fun rowRule() {
        assertTrue(canSavePdf(hasPage = true, isPrivate = false, brokenPage = false, isPdf = false))
        assertFalse(canSavePdf(false, false, false, false))
        assertFalse(canSavePdf(true, true, false, false))
        assertFalse(canSavePdf(true, false, true, false))
        assertFalse(canSavePdf(true, false, false, true))
        assertFalse(canSavePdf(true, false, false, false, loading = true))
        assertFalse(showSavePdf(isPrivate = true))
        assertTrue(showSavePdf(isPrivate = false))
    }

    @Test fun aSaveStopsWhenItsPageLeavesTheScreenOrCloses() {
        assertFalse(shouldCancelPdf(null, "a"))
        assertFalse(shouldCancelPdf("a", "a"))
        assertTrue(shouldCancelPdf("a", "b"))
        assertTrue(shouldCancelPdf("a", null))
        assertTrue(shouldCancelPdf("a", "a", closing = setOf("a")))
        assertFalse(shouldCancelPdf("a", "a", closing = setOf("b")))
    }

    @Test fun pdfUrls() {
        assertTrue(isPdfUrl("https://a.example/x.PDF?dl=1#p2"))
        assertFalse(isPdfUrl("https://a.example/x.html"))
    }
}
