/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AddressFieldStateTest {
    /** Suggestions arrive after the edit they belong to: text left by a deletion, a paste or the app must stay as it is. */
    @Test fun lateSuggestionsCompleteOnlyATypedKey() {
        val field = AddressFieldState("").apply { hosts = listOf("github.com") }
        field.set("gi")
        field.completeLate("gi")
        assertEquals("gi", field.text)
    }

    @Test fun leavingSiteSearchBringsTheNameBack() {
        val site = checkNotNull(matchSearchSite("youtube"))
        val field = AddressFieldState("youtube")
        field.enterSite(site)
        assertEquals("", field.text)
        field.exitSite(restoreName = true)
        assertNull(field.site)
        assertEquals("youtube", field.text)
    }
}
