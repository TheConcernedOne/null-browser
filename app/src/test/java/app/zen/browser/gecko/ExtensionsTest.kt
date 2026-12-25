/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionsTest {
    @Test
    fun mapsPersistedFlagsAndOperationStateWithoutOptimisticChanges() {
        val info = extensionInfo(
            UBLOCK_EXTENSION_ID, "uBlock Origin", "1.70.0", enabled = false, allowedInPrivate = true,
            optionsPageUrl = "moz-extension://uuid/dashboard.html", isBusy = true, error = "Try again",
        )
        assertEquals(UBLOCK_EXTENSION_ID, info.id)
        assertEquals("uBlock Origin", info.name)
        assertEquals("1.70.0", info.version)
        assertFalse(info.enabled)
        assertTrue(info.allowedInPrivate)
        assertEquals("moz-extension://uuid/dashboard.html", info.optionsPageUrl)
        assertTrue(info.isBusy)
        assertEquals("Try again", info.error)
    }

    @Test
    fun missingMetadataHasStableFallbacksAndHidesEmptyOptions() {
        val info = extensionInfo("other@example.com", " ", null, false, false, "")
        assertEquals("other@example.com", info.name)
        assertEquals("", info.version)
        assertNull(info.optionsPageUrl)
        assertFalse(info.isBusy)
        assertNull(info.error)
        assertEquals("id", extensionInfo("id", null, null, false, false, null).name)
    }

    @Test
    fun recognizesUblockByIdEvenIfTheNameChanges() {
        val renamed = extensionInfo(UBLOCK_EXTENSION_ID, "Renamed", "1", true, false, null)
        val lookalike = extensionInfo("other@example.com", "uBlock Origin", "1", true, false, null)
        assertTrue(renamed.id == UBLOCK_EXTENSION_ID)
        assertFalse(lookalike.id == UBLOCK_EXTENSION_ID)
    }

    @Test
    fun updateGateIncludesFirstRunAndExactDayBoundary() {
        val last = 1_800_000_000_000L
        assertTrue(extensionUpdateDue(0L, last))
        assertFalse(extensionUpdateDue(last, last))
        assertFalse(extensionUpdateDue(last, last + EXTENSION_UPDATE_INTERVAL_MS - 1))
        assertTrue(extensionUpdateDue(last, last + EXTENSION_UPDATE_INTERVAL_MS))
        assertTrue(extensionUpdateDue(last, last + 2 * EXTENSION_UPDATE_INTERVAL_MS))
    }

    @Test
    fun clockRollbackDoesNotTriggerRepeatedUpdates() {
        assertFalse(extensionUpdateDue(1_800_000_000_000L, 1_700_000_000_000L))
    }

    @Test
    fun describesUblockPermissionsAndDeduplicatesOverlappingRequests() {
        val descriptions = extensionPermissionDescriptions(
            listOf("webRequest", "webRequestBlocking", "storage", "tabs", "privacy", "storage"),
            listOf("<all_urls>", "*://*/*"), emptyList(),
        )
        assertTrue(descriptions.contains("Read network requests"))
        assertTrue(descriptions.contains("Block network requests"))
        assertEquals(1, descriptions.count { it == "Read and change data on all websites" })
        assertEquals(1, descriptions.count { it == "Save extension settings on this device" })
        assertTrue(descriptions.contains("Read your open tabs"))
        assertTrue(descriptions.contains("Read and change browser privacy settings"))
    }

    @Test
    fun disclosesSpecificHostsUnknownPermissionsAndDataCollection() {
        val descriptions = extensionPermissionDescriptions(
            listOf("newPermission"), listOf("https://*.example.com/*"),
            listOf("technicalAndInteraction", "newCategory"),
        )
        assertTrue(descriptions.any { it.contains("newPermission") })
        assertTrue(descriptions.contains("Read and change data on example.com and its subdomains"))
        assertTrue(descriptions.contains("Collect technical information and how you use the extension"))
        assertTrue(descriptions.any { it.contains("newCategory") })
        assertTrue(extensionPermissionDescriptions(emptyList(), emptyList(), emptyList()).isEmpty())
    }

    @Test
    fun hidingTheTabThatAskedCancelsItsInstallOnce() {
        val source = InstallSource()
        source.start("tab")
        assertFalse(source.hide { it == "other" })
        assertFalse(source.cancelled)
        assertTrue(source.hide { it == "tab" })
        assertTrue(source.cancelled)
        assertFalse(source.hide { true })

        source.start(null) // from Settings: no lock can hide it
        assertFalse(source.cancelled)
        assertFalse(source.hide { true })
    }
}
