/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import androidx.lifecycle.LiveData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ModsTest {
    /** A map-backed store; observe is not needed here. */
    private class FakePrefs(val values: MutableMap<String, Any> = mutableMapOf()) : PreferencesRepository {
        override fun <T> observe(key: String, defaultValue: T): LiveData<T> = throw UnsupportedOperationException()
        override suspend fun <T> update(key: String, value: T) { values[key] = value as Any }
        @Suppress("UNCHECKED_CAST")
        override suspend fun <T> get(key: String, defaultValue: T): T = values[key] as T? ?: defaultValue
    }

    @Test fun nothingStoredMeansToday() {
        assertEquals(ModsOptions(), ModsOptions.of(emptyMap()))
        assertEquals(ModsOptions(), ModsOptions.of(ModsOptions.defaults))
    }

    @Test fun unknownOrWrongTypedValuesReadAsTheDefault() {
        val junk = ModsOptions.defaults.keys.associateWith<String, Any?> { "bogus" } + (PrefKeys.MODS_HAPTICS to 7)
        assertEquals(ModsOptions(), ModsOptions.of(junk))
        assertEquals(ReaderFont.SERIF, ReaderFont.fromPref(null))
        assertEquals(ReaderWidth.MEDIUM, ReaderWidth.fromPref("48em"))
    }

    @Test fun knownValuesAreRead() {
        val chosen = ModsOptions.of(mapOf(
            PrefKeys.MODS_TOOLBAR_HEIGHT to "snug", PrefKeys.MODS_ADDRESS_SHAPE to "square",
            PrefKeys.MODS_READER_FONT to "mono", PrefKeys.MODS_READER_SPACING to "loose", PrefKeys.MODS_READER_WIDTH to "narrow",
            PrefKeys.TAB_SWIPE to false, PrefKeys.MODS_PULL_TO_REFRESH to false, PrefKeys.MODS_HAPTICS to false,
        ))
        assertEquals(ModsOptions(ToolbarHeight.SNUG, AddressShape.SQUARE, ReaderOptions(ReaderFont.MONO, ReaderSpacing.LOOSE, ReaderWidth.NARROW),
            tabSwipe = false, pullToRefresh = false, haptics = false), chosen)
    }

    @Test fun resetWritesOnlyTheEightKeysAndUndoRestoresThem() = runTest {
        val prefs = FakePrefs(mutableMapOf(
            PrefKeys.THEME to "light", PrefKeys.PALETTE to "sage", PrefKeys.TOOLBAR_POSITION to "top",
            PrefKeys.MODS_TOOLBAR_HEIGHT to "snug", PrefKeys.MODS_READER_FONT to "mono", PrefKeys.TAB_SWIPE to false,
        ))
        val others = prefs.values.filterKeys { it !in ModsOptions.defaults }
        val before = prefs.resetMods()
        assertEquals(8, ModsOptions.defaults.size)
        assertEquals(ModsOptions.defaults, prefs.values.filterKeys { it in ModsOptions.defaults })
        assertEquals(others, prefs.values.filterKeys { it !in ModsOptions.defaults })
        assertEquals("snug", before[PrefKeys.MODS_TOOLBAR_HEIGHT])
        prefs.restoreMods(before)
        assertEquals("snug", prefs.values[PrefKeys.MODS_TOOLBAR_HEIGHT])
        assertEquals("mono", prefs.values[PrefKeys.MODS_READER_FONT])
        assertEquals(false, prefs.values[PrefKeys.TAB_SWIPE])
        assertEquals(others, prefs.values.filterKeys { it !in ModsOptions.defaults })
    }

    @Test fun resetDoesNotSwallowCancellation() = runTest {
        val cancelled = object : PreferencesRepository by FakePrefs() {
            override suspend fun <T> get(key: String, defaultValue: T): T = throw kotlinx.coroutines.CancellationException("left")
        }
        try { cancelled.resetMods(); org.junit.Assert.fail("cancellation was swallowed") } catch (_: kotlinx.coroutines.CancellationException) { }
    }
}
