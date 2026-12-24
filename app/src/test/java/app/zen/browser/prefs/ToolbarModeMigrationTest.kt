/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolbarModeMigrationTest {
    @Test fun existingUserKeepsEveryOldCombination() {
        assertEquals(ToolbarMode.COMPACT, decideToolbarMode(true, hide = true, full = true))
        assertEquals(ToolbarMode.COMPACT, decideToolbarMode(true, hide = false, full = true))
        assertEquals(ToolbarMode.SCROLL, decideToolbarMode(true, hide = true, full = false))
        assertEquals(ToolbarMode.ALWAYS, decideToolbarMode(true, hide = false, full = false))
    }

    @Test fun absentKeysMeanTheOldDefaultsForAnExistingUser() {
        assertEquals(ToolbarMode.COMPACT, decideToolbarMode(true, null, null))
    }

    @Test fun freshInstallWritesNothing() = assertNull(decideToolbarMode(false, null, null))

    @Test fun onlyOneOldKeyPresentCountsAsExisting() {
        assertEquals(ToolbarMode.ALWAYS, decideToolbarMode(false, hide = false, full = false))
        assertEquals(ToolbarMode.SCROLL, decideToolbarMode(false, hide = null, full = false))
        assertEquals(ToolbarMode.COMPACT, decideToolbarMode(false, hide = false, full = null))
    }

    @Test fun unknownStoredValueIsScroll() {
        listOf(null, "", "full", "COMPACT").forEach { assertEquals(ToolbarMode.SCROLL, ToolbarMode.fromPref(it)) }
        ToolbarMode.entries.forEach { assertEquals(it, ToolbarMode.fromPref(it.pref)) }
    }

    @Test fun talkBackTurnsCompactIntoAlwaysOnly() {
        assertEquals(ToolbarMode.ALWAYS, effectiveToolbarMode(ToolbarMode.COMPACT, true))
        assertEquals(ToolbarMode.COMPACT, effectiveToolbarMode(ToolbarMode.COMPACT, false))
        assertEquals(ToolbarMode.SCROLL, effectiveToolbarMode(ToolbarMode.SCROLL, true))
        assertEquals(ToolbarMode.ALWAYS, effectiveToolbarMode(ToolbarMode.ALWAYS, true))
    }

    @Test fun migrationWritesFromOldKeysAndRunsOnce() = runBlocking {
        val prefs = FakePrefs(PrefKeys.HIDE_TOOLBAR_WHILE_SCROLLING to false, PrefKeys.FULLSCREEN_BROWSING to false)
        migrateToolbarMode(prefs)
        assertEquals("always", prefs.values[PrefKeys.TOOLBAR_MODE])
        assertEquals(true, prefs.values[PrefKeys.TOOLBAR_MODE_MIGRATED])
        prefs.update(PrefKeys.TOOLBAR_MODE, "compact") // the user chose another mode
        migrateToolbarMode(prefs)
        assertEquals("compact", prefs.values[PrefKeys.TOOLBAR_MODE])
    }

    @Test fun updatingUserWithNoOldKeysStoredBecomesCompact() = runBlocking {
        val prefs = FakePrefs(PrefKeys.ONBOARDING_DONE to true)
        migrateToolbarMode(prefs)
        assertEquals("compact", prefs.values[PrefKeys.TOOLBAR_MODE])
    }

    @Test fun storedFalseKeysAreSeenAsStored() = runBlocking {
        val prefs = FakePrefs(PrefKeys.FULLSCREEN_BROWSING to false)
        migrateToolbarMode(prefs)
        assertEquals("scroll", prefs.values[PrefKeys.TOOLBAR_MODE])
    }

    @Test fun freshInstallIsFlaggedButNotMigratedEvenAfterOnboarding() = runBlocking {
        val prefs = FakePrefs()
        migrateToolbarMode(prefs)
        assertNull(prefs.values[PrefKeys.TOOLBAR_MODE])
        assertEquals(true, prefs.values[PrefKeys.TOOLBAR_MODE_MIGRATED])
        prefs.update(PrefKeys.ONBOARDING_DONE, true)
        migrateToolbarMode(prefs)
        assertNull(prefs.values[PrefKeys.TOOLBAR_MODE])
    }

    @Test fun anExistingChoiceIsNeverOverwritten() = runBlocking {
        val prefs = FakePrefs(PrefKeys.ONBOARDING_DONE to true, PrefKeys.TOOLBAR_MODE to "always")
        migrateToolbarMode(prefs)
        assertEquals("always", prefs.values[PrefKeys.TOOLBAR_MODE])
        assertTrue(prefs.values[PrefKeys.TOOLBAR_MODE_MIGRATED] == true)
    }

    private class FakePrefs(vararg initial: Pair<String, Any>) : PreferencesRepository {
        val values = mutableMapOf<String, Any?>(*initial)
        override fun <T> observe(key: String, defaultValue: T): LiveData<T> = MutableLiveData(defaultValue)
        override suspend fun <T> update(key: String, value: T) { values[key] = value }
        @Suppress("UNCHECKED_CAST")
        override suspend fun <T> get(key: String, defaultValue: T): T = (values[key] as? T) ?: defaultValue
    }

    /** A Glance card over the page: the handle neither shows nor takes touches. */
    @Test fun handleIsOffWhileGlanceIsOpen() = assertTrue(
        java.io.File("src/main/java/app/zen/browser/ui/main/MainActivity.kt").readText()
            .contains("visible = hideBrowsingChrome && glance == null"),
    )
}
