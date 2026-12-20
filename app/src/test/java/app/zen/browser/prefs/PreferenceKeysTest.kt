/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import androidx.datastore.preferences.core.Preferences
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferenceKeysTest {
    /** Two keys with one name but different types make DataStore throw a ClassCastException on read. */
    @Test fun everyKeyHasItsOwnName() {
        val names = PreferenceKeys::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && Preferences.Key::class.java.isAssignableFrom(it.type) }
            .map { (it.get(null) as Preferences.Key<*>).name }
        assertTrue("no keys found", names.size > 10)
        val duplicates = names.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        assertEquals(emptySet<String>(), duplicates)
    }
}
