/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import app.zen.browser.ui.settings.SettingsViewModel.ClearTarget
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mozilla.geckoview.StorageController.ClearFlags

class BrowsingDataFlagsTest {
    @Test
    fun noEngineSelections_hasNoFlags() {
        assertEquals(0L, browsingDataFlags(emptySet()))
        assertEquals(0L, browsingDataFlags(setOf(ClearTarget.OPEN_TABS, ClearTarget.HISTORY, ClearTarget.PASSWORDS)))
    }

    @Test
    fun eachEngineSelection_usesItsGeckoFlag() {
        assertEquals(ClearFlags.SITE_DATA, browsingDataFlags(setOf(ClearTarget.SITE_DATA)))
        assertEquals(ClearFlags.ALL_CACHES, browsingDataFlags(setOf(ClearTarget.CACHE)))
        assertEquals(ClearFlags.PERMISSIONS, browsingDataFlags(setOf(ClearTarget.PERMISSIONS)))
    }

    @Test
    fun cacheAndPermissions_doNotAddSiteData() {
        assertEquals(
            ClearFlags.ALL_CACHES or ClearFlags.PERMISSIONS,
            browsingDataFlags(setOf(ClearTarget.CACHE, ClearTarget.PERMISSIONS)),
        )
    }

    @Test
    fun overlappingSiteDataAndCacheFlags_areCombinedWithOr() {
        assertEquals(
            ClearFlags.SITE_DATA or ClearFlags.ALL_CACHES,
            browsingDataFlags(setOf(ClearTarget.HISTORY, ClearTarget.SITE_DATA, ClearTarget.CACHE)),
        )
    }

    @Test
    fun allSelections_useOnlyTheThreeRequestedEngineFlags() {
        assertEquals(
            ClearFlags.SITE_DATA or ClearFlags.ALL_CACHES or ClearFlags.PERMISSIONS,
            browsingDataFlags(ClearTarget.entries.toSet()),
        )
    }
}
