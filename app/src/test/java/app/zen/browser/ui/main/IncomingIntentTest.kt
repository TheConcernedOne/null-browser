/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.ui.main.IncomingTarget.Ignore
import app.zen.browser.ui.main.IncomingTarget.Open
import app.zen.browser.ui.main.IncomingTarget.Search
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingIntentTest {
    private val send = "android.intent.action.SEND"
    private val process = "android.intent.action.PROCESS_TEXT"

    private fun shared(text: CharSequence?) = incomingIntentTarget(send, text, null)
    private fun selected(text: CharSequence?) = incomingIntentTarget(process, null, text)

    @Test fun urlOnlyOpens() {
        assertEquals(Open("https://example.com/a?b=1"), shared("https://example.com/a?b=1"))
        assertEquals(Open("http://example.com"), shared("  http://example.com\n"))
    }

    @Test fun textWithUrlOpensTheFirstUrl() {
        assertEquals(Open("https://a.example/x"), shared("Look at this https://a.example/x and https://b.example/y"))
        assertEquals(Open("HTTPS://EXAMPLE.COM"), shared("see HTTPS://EXAMPLE.COM"))
    }

    @Test fun punctuationAroundTheUrlIsDropped() {
        assertEquals(Open("https://example.com"), shared("See https://example.com."))
        assertEquals(Open("https://example.com/p"), shared("(https://example.com/p)"))
        assertEquals(Open("https://en.wikipedia.org/wiki/Zen_(disambiguation)"), shared("https://en.wikipedia.org/wiki/Zen_(disambiguation)"))
    }

    @Test fun nonBreakingSpaceEndsTheUrl() {
        assertEquals(Open("https://example.com"), shared("https://example.com\u00A0is great"))
    }

    @Test fun bareAddressOpensOverHttps() {
        assertEquals(Open("https://example.com"), selected("example.com"))
    }

    @Test fun plainWordsAreSearched() {
        assertEquals(Search("best pizza near me"), shared("  best pizza near me "))
        assertEquals(Search("zen browser"), selected("zen browser"))
    }

    @Test fun nonWebSchemesAreOnlyEverSearched() {
        listOf("javascript:alert(1)", "file:///etc/passwd", "moz-extension://abc/page.html", "data:text/html,hi", "ftp://example.com/x", "https://")
            .forEach { assertEquals(it, Search(it), shared(it)) }
        assertEquals(Search("run javascript:alert(1) now"), shared("run javascript:alert(1) now"))
    }

    @Test fun emptyOrMissingTextIsIgnored() {
        assertEquals(Ignore, shared(null))
        assertEquals(Ignore, shared(""))
        assertEquals(Ignore, selected(" \n\t "))
    }

    @Test fun onlyTheExtraOfTheMatchingActionIsRead() {
        assertEquals(Ignore, incomingIntentTarget(send, null, "https://example.com"))
        assertEquals(Ignore, incomingIntentTarget(process, "https://example.com", null))
    }

    @Test fun viewAndOtherActionsAreNotHandledHere() {
        assertEquals(Ignore, incomingIntentTarget("android.intent.action.VIEW", "https://example.com", "https://example.com"))
        assertEquals(Ignore, incomingIntentTarget(null, "hello", "hello"))
        assertEquals(Ignore, incomingIntentTarget("app.zen.browser.action.REPLAY_WELCOME", "hello", "hello"))
    }

    @Test fun hugeTextIsCutBeforeSearching() {
        val target = shared("word ".repeat(100_000)) as Search
        assertTrue(target.text.length <= INCOMING_TEXT_LIMIT)
        assertTrue(target.text.startsWith("word word"))
    }

    @Test fun aLongUrlIsOpenedWholeNotCutAtTheTextLimit() {
        val url = "https://example.com/?q=" + "a".repeat(3_000) // longer than INCOMING_TEXT_LIMIT, within the URL limit
        assertEquals(Open(url), shared(url))
        assertEquals(Open(url), shared("look at $url please"))
    }

    @Test fun aUrlStraddlingTheTextLimitIsNotOpenedCut() {
        val url = "https://example.com/?q=" + "b".repeat(500)
        val text = "x ".repeat((INCOMING_TEXT_LIMIT - 100) / 2) + url
        assertEquals(Open(url), shared(text))
    }

    @Test fun aUrlOverTheUrlLimitIsSearchedNeverOpenedCut() {
        val url = "https://example.com/?q=" + "c".repeat(INCOMING_URL_LIMIT)
        val target = shared(url) as Search
        assertTrue(target.text.length <= INCOMING_TEXT_LIMIT)
        assertTrue(shared("see $url") is Search)
    }

    @Test fun aUrlCutByTheScanLimitIsSearched() {
        val text = "w ".repeat(INCOMING_SCAN_LIMIT / 2 - 10) + "https://example.com/" + "d".repeat(2_000)
        assertTrue(shared(text) is Search)
    }

    @Test fun aBareAddressLongerThanTheTextLimitIsSearchedNotOpenedCut() {
        assertTrue(shared("example.com/" + "e".repeat(3_000)) is Search)
        assertEquals(Open("https://example.com/path"), shared("example.com/path"))
    }

    @Test fun nonStringCharSequencesWork() {
        assertEquals(Open("https://example.com"), shared(StringBuilder("https://example.com")))
    }
}
