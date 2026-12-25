/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import app.zen.browser.prefs.hashPasscode
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFormTest {
    @Test fun exportWaitsForTwoEqualPasswordsOfEightCharacters() {
        val form = ExportForm()
        assertTrue("no password is a choice too", form.valid)
        form.protect = true
        assertFalse(form.valid)
        form.password = "1234567"; form.repeat = "1234567"
        assertTrue(form.tooShort)
        assertFalse(form.valid)
        form.password = "12345678"
        assertTrue(form.differs)
        assertFalse(form.valid)
        form.repeat = "12345678"
        assertTrue(form.valid)
    }

    /** Else the file's own password would be a way around the passcode. */
    @Test fun lockedGroupsNeedThePasscodeAndAProtectedFile() {
        val form = ExportForm(lockedBy = hashPasscode("2468"))
        form.passcode = "2468"
        assertEquals(false, form.includesLocked())
        form.protect = true
        assertEquals(true, form.includesLocked())
        form.passcode = "1111"
        assertNull(form.includesLocked())
        form.passcode = ""
        assertEquals("left out, not refused", false, form.includesLocked())
        assertEquals("nothing is locked", false, ExportForm().apply { protect = true; passcode = "2468" }.includesLocked())
    }

    @Test fun dialogsNameTheVersionAndTheDate() {
        assertEquals("This backup is from Pocket Zen 1.4.0. Update the app to restore it.", newerText("1.4.0"))
        assertEquals("This backup is from a newer Pocket Zen. Update the app to restore it.", newerText(""))
        val (locale, zone) = Locale.getDefault() to TimeZone.getDefault()
        try {
            Locale.setDefault(Locale.UK)
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertTrue(replaceText(1_766_275_200_000).contains("(made 21 Dec 2025). Pocket Zen restarts."))
            assertTrue(replaceText(0, lockedLeftOut = true).endsWith("\n\nLocked groups are left out: this phone has no passcode."))
        } finally {
            Locale.setDefault(locale)
            TimeZone.setDefault(zone)
        }
    }
}
