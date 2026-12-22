/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EarlySessionTest {
    private val discarded = mutableListOf<String>()
    private val early = EarlySession<String> { id, session -> discarded += "$id:$session" }

    @Test
    fun takeHandsTheSessionOverOnce() {
        early.open("a") { "one" }

        assertEquals("one", early.take("a"))
        assertNull(early.take("a"))
        early.keepOnly(null)
        assertEquals(emptyList<String>(), discarded)
    }

    @Test
    fun anotherTabCannotTakeIt() {
        early.open("a") { "one" }

        assertNull(early.take("b"))
        assertEquals("a", early.tabId)
    }

    @Test
    fun openingAgainForTheSameTabKeepsTheFirst() {
        early.open("a") { "one" }
        early.open("a") { "two" }

        assertEquals("one", early.take("a"))
    }

    @Test
    fun openingForAnotherTabDiscardsTheFirst() {
        early.open("a") { "one" }
        early.open("b") { "two" }

        assertEquals(listOf("a:one"), discarded)
        assertEquals("b", early.tabId)
    }

    @Test
    fun leavingTheTabDiscardsIt() {
        early.open("a") { "one" }
        early.keepOnly("a")
        assertEquals(emptyList<String>(), discarded)

        early.keepOnly("b")

        assertEquals(listOf("a:one"), discarded)
        assertNull(early.tabId)
    }
}
